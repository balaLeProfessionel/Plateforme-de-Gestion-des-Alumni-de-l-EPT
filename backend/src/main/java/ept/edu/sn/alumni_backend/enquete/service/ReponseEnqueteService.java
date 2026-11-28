package ept.edu.sn.alumni_backend.enquete.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ept.edu.sn.alumni_backend.enquete.StatutCampagne;
import ept.edu.sn.alumni_backend.enquete.StatutReponse;
import ept.edu.sn.alumni_backend.enquete.TypeQuestion;
import ept.edu.sn.alumni_backend.enquete.dto.EnqueteARemplirResponse;
import ept.edu.sn.alumni_backend.enquete.dto.EnqueteResponse;
import ept.edu.sn.alumni_backend.enquete.dto.ReponsesRequest;
import ept.edu.sn.alumni_backend.enquete.dto.ValeurReponse;
import ept.edu.sn.alumni_backend.enquete.entity.CampagneEnquete;
import ept.edu.sn.alumni_backend.enquete.entity.InvitationEnquete;
import ept.edu.sn.alumni_backend.enquete.entity.OptionQuestion;
import ept.edu.sn.alumni_backend.enquete.entity.QuestionEnquete;
import ept.edu.sn.alumni_backend.enquete.entity.ReponseEnquete;
import ept.edu.sn.alumni_backend.enquete.entity.ReponseQuestion;
import ept.edu.sn.alumni_backend.enquete.exception.CampagneIntrouvableException;
import ept.edu.sn.alumni_backend.enquete.exception.ConflitCampagneException;
import ept.edu.sn.alumni_backend.enquete.repository.InvitationEnqueteRepository;
import ept.edu.sn.alumni_backend.enquete.repository.ReponseEnqueteRepository;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import lombok.RequiredArgsConstructor;

/**
 * Réponse d'une personne invitée (#53, GAEPT-118). Seules les personnes invitées voient l'enquête (404 sinon).
 * La saisie est enregistrée au fil de l'eau (brouillon) ; la soumission vérifie les questions obligatoires et fige la
 * réponse. Une seule réponse par invitation : la ligne d'invitation est verrouillée pendant l'écriture.
 */
@Service
@RequiredArgsConstructor
public class ReponseEnqueteService {
    static final int LONGUEUR_TEXTE_COURT = 300;
    static final int LONGUEUR_TEXTE_LONG = 4000;
    private static final BigDecimal NOMBRE_MAX = new BigDecimal("1000000000000");

    private final InvitationEnqueteRepository invitationRepository;
    private final ReponseEnqueteRepository reponseRepository;
    private final QuestionnaireMapper questionnaireMapper;

    @Transactional(readOnly = true)
    public List<EnqueteARemplirResponse> aRemplir(UtilisateurPrincipal principal) {
        List<InvitationEnquete> invitations = invitationRepository.findARemplir(principal.getUtilisateur().getId(), StatutCampagne.OUVERTE);
        Set<UUID> commencees = invitations.isEmpty() ? Set.of()
            : reponseRepository.findByInvitationIdIn(invitations.stream().map(InvitationEnquete::getId).toList()).stream()
                .map(r -> r.getInvitation().getId()).collect(Collectors.toSet());
        return invitations.stream().map(i -> new EnqueteARemplirResponse(i.getCampagne().getId(), i.getCampagne().getTitre(),
            i.getCampagne().getDateCloture(), commencees.contains(i.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public EnqueteResponse obtenir(UUID campagneId, UtilisateurPrincipal principal) {
        InvitationEnquete invitation = invitationDe(campagneId, principal);
        CampagneEnquete campagne = invitation.getCampagne();
        Optional<ReponseEnquete> reponse = reponseRepository.findByInvitationId(invitation.getId());
        return new EnqueteResponse(campagne.getId(), campagne.getTitre(), campagne.getDescription(), campagne.isAnonyme(),
            campagne.getDateCloture(), campagne.getStatut(), reponse.map(ReponseEnquete::getStatut).orElse(null),
            reponse.map(ReponseEnquete::getSoumiseLe).orElse(null), questionnaireMapper.sections(campagne.getQuestionnaire()),
            reponse.map(r -> r.getReponses().stream().map(ReponseEnqueteService::versValeur).toList()).orElse(List.of()));
    }

    @Transactional
    public EnqueteResponse enregistrerBrouillon(UUID campagneId, ReponsesRequest requete, UtilisateurPrincipal principal) {
        ecrire(campagneId, requete, principal, false);
        return obtenir(campagneId, principal);
    }

    @Transactional
    public EnqueteResponse soumettre(UUID campagneId, ReponsesRequest requete, UtilisateurPrincipal principal) {
        ecrire(campagneId, requete, principal, true);
        return obtenir(campagneId, principal);
    }

    private void ecrire(UUID campagneId, ReponsesRequest requete, UtilisateurPrincipal principal, boolean soumission) {
        InvitationEnquete invitation = invitationRepository.findByIdForUpdate(invitationDe(campagneId, principal).getId())
            .orElseThrow(() -> new CampagneIntrouvableException("Cette enquête est introuvable."));
        CampagneEnquete campagne = invitation.getCampagne();
        if (campagne.getStatut() != StatutCampagne.OUVERTE || !campagne.getDateCloture().isAfter(Instant.now())) {
            throw new ConflitCampagneException("Cette enquête est clôturée : les réponses ne sont plus acceptées.");
        }
        ReponseEnquete reponse = reponseRepository.findByInvitationId(invitation.getId()).orElseGet(() -> {
            ReponseEnquete nouvelle = new ReponseEnquete();
            nouvelle.setInvitation(invitation);
            return nouvelle;
        });
        if (reponse.getStatut() == StatutReponse.SOUMISE) {
            throw new ConflitCampagneException("Vous avez déjà répondu à cette enquête : votre réponse ne se modifie plus.");
        }

        Map<UUID, QuestionEnquete> questions = new HashMap<>();
        campagne.getQuestionnaire().getSections().forEach(s -> s.getQuestions().forEach(q -> questions.put(q.getId(), q)));
        Map<UUID, ReponseQuestion> valeurs = new HashMap<>();
        for (ValeurReponse valeur : requete.reponses()) {
            QuestionEnquete question = questions.get(valeur.questionId());
            if (question == null) {
                throw new IllegalArgumentException("Une réponse porte sur une question qui n'appartient pas à cette enquête.");
            }
            if (valeurs.containsKey(question.getId())) {
                throw new IllegalArgumentException("La question « " + question.getLibelle() + " » a reçu deux réponses.");
            }
            ReponseQuestion reponseQuestion = lire(question, valeur);
            if (reponseQuestion != null) valeurs.put(question.getId(), reponseQuestion);
        }
        if (soumission) {
            campagne.getQuestionnaire().getSections().stream().flatMap(s -> s.getQuestions().stream())
                .filter(q -> q.isObligatoire() && !valeurs.containsKey(q.getId()))
                .findFirst()
                .ifPresent(q -> {
                    throw new IllegalArgumentException("Répondez à la question « " + q.getLibelle() + " » avant d'envoyer.");
                });
        }

        reponse.getReponses().clear();
        if (reponse.getId() != null) reponseRepository.flush();   // supprimer avant de réinsérer (unicité reponse+question)
        valeurs.values().forEach(v -> {
            v.setReponse(reponse);
            reponse.getReponses().add(v);
        });
        if (soumission) {
            reponse.setStatut(StatutReponse.SOUMISE);
            reponse.setSoumiseLe(Instant.now());
        }
        reponseRepository.saveAndFlush(reponse);
    }

    /** Valeur vide : pas de réponse (null). Valeur hors règles du type : 400. */
    private static ReponseQuestion lire(QuestionEnquete question, ValeurReponse valeur) {
        ReponseQuestion reponse = new ReponseQuestion();
        reponse.setQuestion(question);
        String libelle = question.getLibelle();
        switch (question.getType()) {
            case TEXTE_COURT, TEXTE_LONG -> {
                String texte = valeur.texte() == null ? "" : valeur.texte().trim();
                if (texte.isEmpty()) return null;
                int max = question.getType() == TypeQuestion.TEXTE_COURT ? LONGUEUR_TEXTE_COURT : LONGUEUR_TEXTE_LONG;
                if (texte.length() > max) {
                    throw new IllegalArgumentException("La réponse à « " + libelle + " » fait au plus " + max + " caractères.");
                }
                reponse.setTexte(texte);
            }
            case NOMBRE -> {
                if (valeur.nombre() == null) return null;
                if (valeur.nombre().abs().compareTo(NOMBRE_MAX) >= 0 || valeur.nombre().stripTrailingZeros().scale() > 2) {
                    throw new IllegalArgumentException("La réponse à « " + libelle + " » n'est pas un nombre accepté.");
                }
                reponse.setNombre(valeur.nombre());
            }
            case ECHELLE -> {
                if (valeur.nombre() == null) return null;
                BigDecimal note = valeur.nombre();
                if (note.stripTrailingZeros().scale() > 0 || note.compareTo(BigDecimal.ONE) < 0 || note.compareTo(BigDecimal.valueOf(5)) > 0) {
                    throw new IllegalArgumentException("La réponse à « " + libelle + " » est une note de 1 à 5.");
                }
                reponse.setNombre(note);
            }
            case DATE -> {
                if (valeur.date() == null) return null;
                if (valeur.date().getYear() < 1900 || valeur.date().getYear() > 2100) {
                    throw new IllegalArgumentException("La date donnée à « " + libelle + " » n'est pas valable.");
                }
                reponse.setDate(valeur.date());
            }
            case CHOIX_UNIQUE, CHOIX_MULTIPLE -> {
                Set<UUID> choisies = valeur.optionIds() == null ? Set.of() : new LinkedHashSet<>(valeur.optionIds());
                if (choisies.isEmpty()) return null;
                if (question.getType() == TypeQuestion.CHOIX_UNIQUE && choisies.size() > 1) {
                    throw new IllegalArgumentException("La question « " + libelle + " » n'accepte qu'un seul choix.");
                }
                Map<UUID, OptionQuestion> options = question.getOptions().stream()
                    .collect(Collectors.toMap(OptionQuestion::getId, o -> o));
                for (UUID id : choisies) {
                    OptionQuestion option = options.get(id);
                    if (option == null) {
                        throw new IllegalArgumentException("Un choix donné à « " + libelle + " » n'existe pas.");
                    }
                    reponse.getOptions().add(option);
                }
            }
        }
        return reponse;
    }

    private static ValeurReponse versValeur(ReponseQuestion reponse) {
        return new ValeurReponse(reponse.getQuestion().getId(), reponse.getTexte(), reponse.getNombre(), reponse.getDate(),
            reponse.getOptions().stream().sorted(java.util.Comparator.comparingInt(OptionQuestion::getOrdre))
                .map(OptionQuestion::getId).toList());
    }

    /** 404 pour une personne non invitée : l'existence de l'enquête ne lui est pas révélée. */
    private InvitationEnquete invitationDe(UUID campagneId, UtilisateurPrincipal principal) {
        return invitationRepository.findByCampagneIdAndUtilisateurId(campagneId, principal.getUtilisateur().getId())
            .orElseThrow(() -> new CampagneIntrouvableException("Cette enquête est introuvable."));
    }
}
