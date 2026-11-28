package ept.edu.sn.alumni_backend.enquete.service;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ept.edu.sn.alumni_backend.annuaire.dto.PageResponse;
import ept.edu.sn.alumni_backend.enquete.StatutCampagne;
import ept.edu.sn.alumni_backend.enquete.StatutReponse;
import ept.edu.sn.alumni_backend.enquete.dto.CampagneRequest;
import ept.edu.sn.alumni_backend.enquete.dto.CampagneResponse;
import ept.edu.sn.alumni_backend.enquete.dto.CiblageRequest;
import ept.edu.sn.alumni_backend.enquete.dto.ResumeCampagneResponse;
import ept.edu.sn.alumni_backend.enquete.entity.CampagneEnquete;
import ept.edu.sn.alumni_backend.enquete.entity.InvitationEnquete;
import ept.edu.sn.alumni_backend.enquete.entity.Questionnaire;
import ept.edu.sn.alumni_backend.enquete.exception.CampagneIntrouvableException;
import ept.edu.sn.alumni_backend.enquete.exception.ConflitCampagneException;
import ept.edu.sn.alumni_backend.enquete.exception.QuestionnaireIntrouvableException;
import ept.edu.sn.alumni_backend.enquete.repository.CampagneEnqueteRepository;
import ept.edu.sn.alumni_backend.enquete.repository.InvitationEnqueteRepository;
import ept.edu.sn.alumni_backend.enquete.repository.QuestionnaireRepository;
import ept.edu.sn.alumni_backend.enquete.repository.RelanceEnqueteRepository;
import ept.edu.sn.alumni_backend.enquete.repository.ReponseEnqueteRepository;
import ept.edu.sn.alumni_backend.filiere.entity.Filiere;
import ept.edu.sn.alumni_backend.filiere.repository.FiliereRepository;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import lombok.RequiredArgsConstructor;

/**
 * Campagnes d'enquête (#51, GAEPT-116). La permission GERER_ENQUETES est exigée par SecurityConfig.
 * <ul>
 *   <li>Brouillon : tout se modifie. Programmer verrouille le questionnaire et fige l'anonymat.</li>
 *   <li>Programmée : textes, dates et population se modifient encore ; retour au brouillon possible.</li>
 *   <li>Ouverte (à la date prévue, ou tout de suite si elle est passée) : la population est figée en invitations ;
 *       seuls les textes et la date de clôture changent.</li>
 *   <li>Clôturée (à la date prévue ou plus tôt), puis archivée : lecture seule.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class CampagneService {
    private static final Set<StatutCampagne> EN_COURS = Set.of(
        StatutCampagne.BROUILLON, StatutCampagne.PROGRAMMEE, StatutCampagne.OUVERTE, StatutCampagne.CLOTUREE);

    private final CampagneEnqueteRepository campagneRepository;
    private final QuestionnaireRepository questionnaireRepository;
    private final InvitationEnqueteRepository invitationRepository;
    private final ReponseEnqueteRepository reponseRepository;
    private final RelanceEnqueteRepository relanceRepository;
    private final FiliereRepository filiereRepository;
    private final CiblageEnquete ciblage;
    private final RelancesEnqueteService relances;
    private final CampagneMapper mapper;

    @Transactional(readOnly = true)
    public PageResponse<ResumeCampagneResponse> lister(boolean archivees, int page, int taille) {
        Set<StatutCampagne> statuts = archivees ? Set.of(StatutCampagne.ARCHIVEE) : EN_COURS;
        Page<CampagneEnquete> campagnes = campagneRepository.findByStatutIn(statuts,
            PageRequest.of(page, taille, Sort.by(Sort.Order.desc("dateOuverture"))));
        Map<UUID, Long> soumises = campagnes.isEmpty() ? Map.of()
            : reponseRepository.compterParCampagnes(campagnes.map(CampagneEnquete::getId).toList(), StatutReponse.SOUMISE)
                .stream().collect(Collectors.toMap(ReponseEnqueteRepository.NombreParCampagne::getCampagneId,
                    ReponseEnqueteRepository.NombreParCampagne::getNombre));
        return PageResponse.depuis(campagnes.map(c -> mapper.versResume(c, soumises.getOrDefault(c.getId(), 0L))));
    }

    @Transactional(readOnly = true)
    public CampagneResponse obtenir(UUID id) {
        return mapper.versResponse(charger(id));
    }

    @Transactional(readOnly = true)
    public long compterPopulation(CiblageRequest requete) {
        return ciblage.compter(requete.roles(), requete.filiereIdsOuVide(), requete.promotionsOuVide(), requete.classesOuVide());
    }

    @Transactional
    public CampagneResponse creer(CampagneRequest requete, UtilisateurPrincipal principal) {
        CampagneEnquete campagne = new CampagneEnquete();
        campagne.setCreePar(principal.getUtilisateur());
        campagne.setQuestionnaire(chargerQuestionnaire(requete.questionnaireId()));
        campagne.setAnonyme(requete.anonyme());
        appliquerTextes(campagne, requete);
        campagne.setDateOuverture(requete.dateOuverture());
        campagne.setDateCloture(requete.dateCloture());
        appliquerCiblage(campagne, requete.ciblage());
        return mapper.versResponse(campagneRepository.save(campagne));
    }

    @Transactional
    public CampagneResponse modifier(UUID id, CampagneRequest requete) {
        CampagneEnquete campagne = chargerPourModifier(id);
        if (requete.version() != null && requete.version() != campagne.getVersion()) {
            throw new ConflitCampagneException(
                "Cette campagne vient d'être modifiée par un autre administrateur. Rechargez-la avant d'enregistrer.");
        }
        StatutCampagne statut = campagne.getStatut();
        if (statut == StatutCampagne.ARCHIVEE) {
            throw new ConflitCampagneException("Une campagne archivée ne se modifie plus.");
        }
        boolean brouillon = statut == StatutCampagne.BROUILLON;
        boolean avantOuverture = brouillon || statut == StatutCampagne.PROGRAMMEE;

        if (!campagne.getQuestionnaire().getId().equals(requete.questionnaireId()) || campagne.isAnonyme() != requete.anonyme()) {
            exiger(brouillon, "Le questionnaire et l'anonymat sont figés depuis la programmation de la campagne.");
            campagne.setQuestionnaire(chargerQuestionnaire(requete.questionnaireId()));
            campagne.setAnonyme(requete.anonyme());
        }
        if (!campagne.getDateOuverture().equals(requete.dateOuverture())) {
            exiger(avantOuverture, "La campagne est déjà ouverte : sa date d'ouverture ne change plus.");
            campagne.setDateOuverture(requete.dateOuverture());
        }
        if (!memeCiblage(campagne, requete.ciblage())) {
            exiger(avantOuverture, "La campagne est déjà ouverte : les personnes invitées ne changent plus.");
            appliquerCiblage(campagne, requete.ciblage());
        }
        if (!campagne.getDateCloture().equals(requete.dateCloture())) {
            exiger(avantOuverture || statut == StatutCampagne.OUVERTE, "La campagne est clôturée : sa date de clôture ne change plus.");
            if (statut == StatutCampagne.OUVERTE && !requete.dateCloture().isAfter(Instant.now())) {
                throw new IllegalArgumentException("La nouvelle date de clôture doit être dans le futur. Pour arrêter "
                    + "la campagne maintenant, utilisez « Clôturer ».");
            }
            campagne.setDateCloture(requete.dateCloture());
        }
        appliquerTextes(campagne, requete);
        if (statut == StatutCampagne.PROGRAMMEE) {
            verifierProgrammable(campagne);
        }
        campagneRepository.flush();
        return mapper.versResponse(campagne);
    }

    /** Brouillon → programmée, ou ouverte tout de suite si la date d'ouverture est passée. */
    @Transactional
    public CampagneResponse programmer(UUID id) {
        CampagneEnquete campagne = chargerPourModifier(id);
        exigerStatut(campagne, StatutCampagne.BROUILLON, "Seul un brouillon se programme.");
        verifierProgrammable(campagne);
        campagne.getQuestionnaire().setVerrouille(true);
        if (!campagne.getDateOuverture().isAfter(Instant.now())) {
            ouvrir(campagne);
        } else {
            campagne.setStatut(StatutCampagne.PROGRAMMEE);
        }
        campagneRepository.flush();
        return mapper.versResponse(campagne);
    }

    @Transactional
    public CampagneResponse revenirAuBrouillon(UUID id) {
        CampagneEnquete campagne = chargerPourModifier(id);
        exigerStatut(campagne, StatutCampagne.PROGRAMMEE, "Seule une campagne programmée revient au brouillon.");
        campagne.setStatut(StatutCampagne.BROUILLON);
        deverrouillerSiLibre(campagne);
        campagneRepository.flush();
        return mapper.versResponse(campagne);
    }

    @Transactional
    public CampagneResponse cloturer(UUID id) {
        CampagneEnquete campagne = chargerPourModifier(id);
        exigerStatut(campagne, StatutCampagne.OUVERTE, "Seule une campagne ouverte se clôture.");
        cloturer(campagne, Instant.now());
        campagneRepository.flush();
        return mapper.versResponse(campagne);
    }

    @Transactional
    public CampagneResponse archiver(UUID id) {
        CampagneEnquete campagne = chargerPourModifier(id);
        exigerStatut(campagne, StatutCampagne.CLOTUREE, "Seule une campagne clôturée s'archive.");
        campagne.setStatut(StatutCampagne.ARCHIVEE);
        campagne.setArchiveeLe(Instant.now());
        campagneRepository.flush();
        return mapper.versResponse(campagne);
    }

    @Transactional
    public void supprimer(UUID id) {
        CampagneEnquete campagne = chargerPourModifier(id);
        if (campagne.getStatut() != StatutCampagne.BROUILLON && campagne.getStatut() != StatutCampagne.PROGRAMMEE) {
            throw new ConflitCampagneException("Une campagne ouverte ne se supprime plus : clôturez-la puis archivez-la.");
        }
        boolean programmee = campagne.getStatut() == StatutCampagne.PROGRAMMEE;
        campagne.setStatut(StatutCampagne.BROUILLON);   // pour que le déverrouillage ne la compte pas
        if (programmee) deverrouillerSiLibre(campagne);
        relanceRepository.deleteByCampagneId(id);
        campagneRepository.delete(campagne);
    }

    /** Appelé par le planificateur : ouvre une campagne programmée dont la date est arrivée. */
    @Transactional
    public void ouvrirSiEchue(UUID id, Instant maintenant) {
        campagneRepository.findByIdForUpdate(id)
            .filter(c -> c.getStatut() == StatutCampagne.PROGRAMMEE && !c.getDateOuverture().isAfter(maintenant))
            .ifPresent(this::ouvrir);
    }

    /** Appelé par le planificateur : clôture une campagne ouverte dont la date est passée. */
    @Transactional
    public void cloturerSiEchue(UUID id, Instant maintenant) {
        campagneRepository.findByIdForUpdate(id)
            .filter(c -> c.getStatut() == StatutCampagne.OUVERTE && !c.getDateCloture().isAfter(maintenant))
            .ifPresent(c -> cloturer(c, maintenant));
    }

    private void ouvrir(CampagneEnquete campagne) {
        List<Utilisateur> population = ciblage.population(campagne);
        List<InvitationEnquete> invitations = population.stream().map(utilisateur -> {
            InvitationEnquete invitation = new InvitationEnquete();
            invitation.setCampagne(campagne);
            invitation.setUtilisateur(utilisateur);
            return invitation;
        }).toList();
        invitationRepository.saveAll(invitations);
        campagne.setNombreInvites(invitations.size());
        campagne.setStatut(StatutCampagne.OUVERTE);
        campagne.setOuverteLe(Instant.now());
        relances.annoncerOuverture(campagne, invitations);
    }

    private static void cloturer(CampagneEnquete campagne, Instant maintenant) {
        campagne.setStatut(StatutCampagne.CLOTUREE);
        campagne.setClotureeLe(maintenant);
    }

    private void verifierProgrammable(CampagneEnquete campagne) {
        boolean sansQuestion = campagne.getQuestionnaire().getSections().stream().allMatch(s -> s.getQuestions().isEmpty());
        if (sansQuestion) {
            throw new ConflitCampagneException("Le questionnaire choisi ne contient aucune question.");
        }
        if (!campagne.getDateCloture().isAfter(Instant.now())) {
            throw new ConflitCampagneException("La date de clôture est déjà passée.");
        }
        if (ciblage.compter(campagne) == 0) {
            throw new ConflitCampagneException("Aucun membre actif ne correspond à cette population : élargissez les filtres.");
        }
    }

    /** Le questionnaire redevient modifiable s'il n'est plus utilisé par aucune autre campagne lancée. */
    private void deverrouillerSiLibre(CampagneEnquete campagne) {
        Questionnaire questionnaire = campagne.getQuestionnaire();
        if (!campagneRepository.existsByQuestionnaireIdAndStatutInAndIdNot(questionnaire.getId(), StatutCampagne.LANCEES,
                campagne.getId())) {
            questionnaire.setVerrouille(false);
        }
    }

    private void appliquerCiblage(CampagneEnquete campagne, CiblageRequest requete) {
        campagne.getRoles().clear();
        campagne.getRoles().addAll(requete.roles());
        campagne.getFilieres().clear();
        campagne.getFilieres().addAll(chargerFilieres(requete.filiereIdsOuVide()));
        campagne.getPromotions().clear();
        campagne.getPromotions().addAll(requete.promotionsOuVide());
        campagne.getClasses().clear();
        campagne.getClasses().addAll(requete.classesOuVide());
    }

    private static boolean memeCiblage(CampagneEnquete campagne, CiblageRequest requete) {
        Set<UUID> filieres = campagne.getFilieres().stream().map(Filiere::getId).collect(Collectors.toSet());
        return campagne.getRoles().equals(new HashSet<>(requete.roles()))
            && filieres.equals(new HashSet<>(requete.filiereIdsOuVide()))
            && campagne.getPromotions().equals(new HashSet<>(requete.promotionsOuVide()))
            && campagne.getClasses().equals(new HashSet<>(requete.classesOuVide()));
    }

    private List<Filiere> chargerFilieres(Set<UUID> ids) {
        if (ids.isEmpty()) return List.of();
        List<Filiere> filieres = filiereRepository.findAllById(ids);
        if (filieres.size() != ids.size()) {
            throw new IllegalArgumentException("Une des filières choisies n'existe pas.");
        }
        return filieres;
    }

    private static void appliquerTextes(CampagneEnquete campagne, CampagneRequest requete) {
        campagne.setTitre(requete.titre().trim());
        campagne.setDescription(requete.description() == null || requete.description().isBlank() ? null : requete.description().trim());
    }

    private Questionnaire chargerQuestionnaire(UUID id) {
        return questionnaireRepository.findById(id)
            .orElseThrow(() -> new QuestionnaireIntrouvableException("Ce questionnaire est introuvable."));
    }

    private CampagneEnquete charger(UUID id) {
        return campagneRepository.findById(id)
            .orElseThrow(() -> new CampagneIntrouvableException("Cette campagne est introuvable."));
    }

    private CampagneEnquete chargerPourModifier(UUID id) {
        return campagneRepository.findByIdForUpdate(id)
            .orElseThrow(() -> new CampagneIntrouvableException("Cette campagne est introuvable."));
    }

    private static void exigerStatut(CampagneEnquete campagne, StatutCampagne attendu, String message) {
        if (campagne.getStatut() != attendu) throw new ConflitCampagneException(message);
    }

    private static void exiger(boolean condition, String message) {
        if (!condition) throw new ConflitCampagneException(message);
    }
}
