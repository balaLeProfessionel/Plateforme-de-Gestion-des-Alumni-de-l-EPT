package ept.edu.sn.alumni_backend.organisme.fusion;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ept.edu.sn.alumni_backend.admin.TypeActionAdmin;
import ept.edu.sn.alumni_backend.admin.entity.ActionAdmin;
import ept.edu.sn.alumni_backend.admin.repository.ActionAdminRepository;
import ept.edu.sn.alumni_backend.enums.StatutCompte;
import ept.edu.sn.alumni_backend.organisme.dto.DoublonOrganismesResponse;
import ept.edu.sn.alumni_backend.organisme.dto.FusionOrganismesResponse;
import ept.edu.sn.alumni_backend.organisme.dto.OrganismeAdminResponse;
import ept.edu.sn.alumni_backend.organisme.dto.ResumeOrganismeResponse;
import ept.edu.sn.alumni_backend.organisme.entity.Organisme;
import ept.edu.sn.alumni_backend.organisme.equipe.NomsOrganismes;
import ept.edu.sn.alumni_backend.organisme.exception.ConflitEquipeOrganismeException;
import ept.edu.sn.alumni_backend.organisme.exception.OrganismeIntrouvableException;
import ept.edu.sn.alumni_backend.organisme.repository.OrganismeRepository;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import ept.edu.sn.alumni_backend.utilisateur.UtilisateurRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.EntityType;
import lombok.RequiredArgsConstructor;

/**
 * Repérage et fusion des organismes en double (#215), par l'administration de l'EPT (droit Gérer les comptes).
 * La fusion rattache à l'organisme gardé tout ce qui désigne le doublon, complète ses champs vides, la trace dans le
 * journal, puis supprime le doublon.
 */
@Service
@RequiredArgsConstructor
public class FusionOrganismesService {
    /** Libellés du compte rendu, par « Entité.attribut » ; une entité ajoutée plus tard est rattachée quand même. */
    private static final Map<String, String> LIBELLES = Map.ofEntries(
        Map.entry("Utilisateur.organisme", "comptes"),
        Map.entry("Utilisateur.organismeDemande", "demandes"),
        Map.entry("OffreStage.organisme", "offres de stage"),
        Map.entry("OffreEmploi.organisme", "offres d'emploi"),
        Map.entry("OffreMobilite.organisme", "offres de mobilité"),
        Map.entry("Mobilite.organisme", "mobilités"),
        Map.entry("Stage.organisme", "stages"),
        Map.entry("ConventionPartenariat.organisme", "conventions"),
        Map.entry("AccordCollaboration.organisme", "accords"),
        Map.entry("ExperienceProfessionelle.organisme", "expériences"),
        Map.entry("Formation.organisme", "formations"),
        Map.entry("InvitationOrganisme.organisme", "invitations"),
        Map.entry("ActionAdmin.organismeCible", "entrées du journal"));

    private final OrganismeRepository organismeRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final ActionAdminRepository actionAdminRepository;

    @PersistenceContext
    private EntityManager entityManager;

    // ==================== LECTURE ====================

    @Transactional(readOnly = true)
    public List<ResumeOrganismeResponse> rechercher(String q) {
        String motif = q == null ? "" : q.trim();
        List<Organisme> trouves = motif.isEmpty() ? List.of() : organismeRepository.findByNomContainingIgnoreCase(motif);
        Map<UUID, Long> comptes = comptesParOrganisme();
        return trouves.stream()
            .sorted(Comparator.comparing(Organisme::getNom, String.CASE_INSENSITIVE_ORDER))
            .limit(20)
            .map(organisme -> resume(organisme, comptes))
            .toList();
    }

    /** Paires d'organismes au nom semblable (mêmes mots, accents et forme juridique mis à part). */
    @Transactional(readOnly = true)
    public List<DoublonOrganismesResponse> doublons() {
        List<Organisme> tous = organismeRepository.findAll().stream()
            .sorted(Comparator.comparing(Organisme::getNom, String.CASE_INSENSITIVE_ORDER))
            .toList();
        Map<UUID, Long> comptes = comptesParOrganisme();
        List<DoublonOrganismesResponse> paires = new ArrayList<>();
        for (int i = 0; i < tous.size(); i++) {
            for (int j = i + 1; j < tous.size(); j++) {
                Organisme premier = tous.get(i);
                Organisme second = tous.get(j);
                if (premier.isEtablissementEpt() && second.isEtablissementEpt()) continue;
                if (NomsOrganismes.semblables(premier.getNom(), second.getNom())) {
                    paires.add(new DoublonOrganismesResponse(resume(premier, comptes), resume(second, comptes)));
                }
            }
        }
        return paires;
    }

    @Transactional(readOnly = true)
    public OrganismeAdminResponse fiche(UUID id) {
        Organisme organisme = organismeRepository.findById(id).orElseThrow(OrganismeIntrouvableException::new);
        Function<Utilisateur, OrganismeAdminResponse.Compte> versCompte = compte -> new OrganismeAdminResponse.Compte(compte.getId(),
            compte.getPrenom(), compte.getNom(), compte.getEmail(),
            compte.getRoleOrganisme() == null ? null : compte.getRoleOrganisme().name(), compte.getStatutCompte().name());
        List<OrganismeAdminResponse.Compte> representants = utilisateurRepository.findByOrganismeIdOrderByDateCreationAsc(id)
            .stream().map(versCompte).toList();
        List<OrganismeAdminResponse.Compte> demandes = utilisateurRepository
            .findByOrganismeDemandeIdAndStatutCompteOrderByDateCreationAsc(id, StatutCompte.EN_ATTENTE)
            .stream().filter(Utilisateur::isEmailVerifie).map(versCompte).toList();
        return new OrganismeAdminResponse(organisme.getId(), organisme.getNom(), statut(organisme), organisme.isEtablissementEpt(),
            representants, demandes);
    }

    // ==================== FUSION ====================

    @Transactional
    public FusionOrganismesResponse fusionner(UUID gardeId, UUID doublonId, UtilisateurPrincipal principal) {
        if (gardeId.equals(doublonId)) {
            throw new IllegalArgumentException("Choisissez deux organismes différents.");
        }
        // Verrous dans l'ordre des identifiants : deux fusions croisées passent l'une après l'autre.
        boolean gardeDAbord = gardeId.compareTo(doublonId) < 0;
        Organisme premier = verrouiller(gardeDAbord ? gardeId : doublonId);
        Organisme second = verrouiller(gardeDAbord ? doublonId : gardeId);
        Organisme garde = gardeDAbord ? premier : second;
        Organisme doublon = gardeDAbord ? second : premier;
        if (doublon.isEtablissementEpt()) {
            throw new ConflitEquipeOrganismeException("L'École polytechnique de Thiès ne peut pas être fusionnée dans un autre organisme : "
                + "gardez-la et fusionnez le doublon dans elle.");
        }

        completer(garde, doublon);
        if (garde.getStatutValidation() == StatutCompte.EN_ATTENTE && doublon.getStatutValidation() == StatutCompte.ACTIF) {
            garde.setStatutValidation(StatutCompte.ACTIF);
        }
        String nomDoublon = doublon.getNom();
        entityManager.flush();

        Map<String, Long> rattaches = rattacher(garde, doublon);
        String detail = "« " + nomDoublon + " » fusionné"
            + (rattaches.isEmpty() ? "" : " : " + rattaches.entrySet().stream()
                .map(entree -> entree.getValue() + " " + entree.getKey()).collect(Collectors.joining(", ")));
        actionAdminRepository.save(ActionAdmin.surOrganisme(principal.getUtilisateur(), garde, TypeActionAdmin.FUSION_ORGANISMES,
            detail.length() <= 200 ? detail : detail.substring(0, 199) + "…"));
        entityManager.flush();
        entityManager.clear();
        entityManager.createQuery("delete from Organisme o where o.id = :id").setParameter("id", doublonId).executeUpdate();
        return new FusionOrganismesResponse(gardeId, garde.getNom(), rattaches);
    }

    /**
     * Toute association vers Organisme, dans toutes les entités, passe du doublon à l'organisme gardé : une entité
     * ajoutée plus tard est couverte sans modifier ce service.
     */
    private Map<String, Long> rattacher(Organisme garde, Organisme doublon) {
        Map<String, Long> rattaches = new LinkedHashMap<>();
        for (EntityType<?> entite : entityManager.getMetamodel().getEntities()) {
            for (Attribute<?, ?> attribut : entite.getAttributes()) {
                boolean versOrganisme = attribut.getJavaType().equals(Organisme.class)
                    && (attribut.getPersistentAttributeType() == Attribute.PersistentAttributeType.MANY_TO_ONE
                        || attribut.getPersistentAttributeType() == Attribute.PersistentAttributeType.ONE_TO_ONE);
                if (!versOrganisme) continue;
                int nombre = entityManager.createQuery("update " + entite.getName() + " e set e." + attribut.getName()
                        + " = :garde where e." + attribut.getName() + " = :doublon")
                    .setParameter("garde", garde)
                    .setParameter("doublon", doublon)
                    .executeUpdate();
                if (nombre > 0) {
                    String cle = entite.getName() + "." + attribut.getName();
                    rattaches.merge(LIBELLES.getOrDefault(cle, cle), (long) nombre, Long::sum);
                }
            }
        }
        // Les destinataires d'une sollicitation gardent l'identifiant de l'organisme en simple valeur.
        entityManager.createNativeQuery("update sollicitation_destinataire set organisme_id = :garde where organisme_id = :doublon")
            .setParameter("garde", garde.getId())
            .setParameter("doublon", doublon.getId())
            .executeUpdate();
        return rattaches;
    }

    /** Les champs vides de l'organisme gardé prennent la valeur du doublon ; rien de rempli n'est écrasé. */
    private static void completer(Organisme garde, Organisme doublon) {
        completer(garde, doublon, Organisme::getDescription, Organisme::setDescription);
        completer(garde, doublon, Organisme::getSecteurActivite, Organisme::setSecteurActivite);
        completer(garde, doublon, Organisme::getTypeOrganisme, Organisme::setTypeOrganisme);
        completer(garde, doublon, Organisme::getAdresse, Organisme::setAdresse);
        completer(garde, doublon, Organisme::getTelephone, Organisme::setTelephone);
        completer(garde, doublon, Organisme::getEmail, Organisme::setEmail);
        completer(garde, doublon, Organisme::getSiteWeb, Organisme::setSiteWeb);
        completer(garde, doublon, Organisme::getLogoUrl, Organisme::setLogoUrl);
        completer(garde, doublon, Organisme::getStatutJuridique, Organisme::setStatutJuridique);
        completer(garde, doublon, Organisme::getTrancheEffectif, Organisme::setTrancheEffectif);
        completer(garde, doublon, Organisme::getDateCreation, Organisme::setDateCreation);
        completer(garde, doublon, Organisme::getPays, Organisme::setPays);
    }

    private static <T> void completer(Organisme garde, Organisme doublon, Function<Organisme, T> lire, BiConsumer<Organisme, T> ecrire) {
        T actuel = lire.apply(garde);
        boolean vide = actuel == null || (actuel instanceof String texte && texte.isBlank());
        if (vide) ecrire.accept(garde, lire.apply(doublon));
    }

    private Organisme verrouiller(UUID id) {
        return organismeRepository.findByIdForUpdate(id).orElseThrow(OrganismeIntrouvableException::new);
    }

    private Map<UUID, Long> comptesParOrganisme() {
        return utilisateurRepository.compterComptesParOrganisme().stream()
            .collect(Collectors.toMap(UtilisateurRepository.ComptesParOrganisme::getOrganismeId,
                UtilisateurRepository.ComptesParOrganisme::getNombre));
    }

    private static ResumeOrganismeResponse resume(Organisme organisme, Map<UUID, Long> comptes) {
        return new ResumeOrganismeResponse(organisme.getId(), organisme.getNom(), statut(organisme), organisme.isEtablissementEpt(),
            comptes.getOrDefault(organisme.getId(), 0L));
    }

    private static String statut(Organisme organisme) {
        return organisme.getStatutValidation() == null ? StatutCompte.EN_ATTENTE.name() : organisme.getStatutValidation().name();
    }
}
