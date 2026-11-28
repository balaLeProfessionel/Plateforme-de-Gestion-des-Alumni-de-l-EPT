package ept.edu.sn.alumni_backend.enquete.service;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ept.edu.sn.alumni_backend.enquete.StatutCampagne;
import ept.edu.sn.alumni_backend.enquete.TypeRelance;
import ept.edu.sn.alumni_backend.enquete.entity.CampagneEnquete;
import ept.edu.sn.alumni_backend.enquete.entity.InvitationEnquete;
import ept.edu.sn.alumni_backend.enquete.entity.RelanceEnquete;
import ept.edu.sn.alumni_backend.enquete.evenement.EnvoiEnquete;
import ept.edu.sn.alumni_backend.enquete.exception.CampagneIntrouvableException;
import ept.edu.sn.alumni_backend.enquete.exception.ConflitCampagneException;
import ept.edu.sn.alumni_backend.enquete.repository.CampagneEnqueteRepository;
import ept.edu.sn.alumni_backend.enquete.repository.InvitationEnqueteRepository;
import ept.edu.sn.alumni_backend.enquete.repository.RelanceEnqueteRepository;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import lombok.RequiredArgsConstructor;

/**
 * Annonce et rappels d'une campagne (#54, GAEPT-119) par la cloche et l'e-mail :
 * <ul>
 *   <li>à l'ouverture, toutes les personnes invitées ;</li>
 *   <li>sept puis deux jours avant la clôture, celles qui n'ont pas soumis — une seule fois chacun, et pas si la campagne
 *       s'est ouverte après ce seuil (le rappel suivrait l'annonce de trop près) ;</li>
 *   <li>« Relancer maintenant » : au plus une fois par 24 h.</li>
 * </ul>
 * Chaque envoi est tracé dans relances_enquete.
 */
@Service
@RequiredArgsConstructor
public class RelancesEnqueteService {
    static final Duration DELAI_RELANCE_MANUELLE = Duration.ofHours(24);
    private static final ZoneId FUSEAU = ZoneId.of("Africa/Dakar");
    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy 'à' HH'h'mm", Locale.FRENCH);

    private final CampagneEnqueteRepository campagneRepository;
    private final InvitationEnqueteRepository invitationRepository;
    private final RelanceEnqueteRepository relanceRepository;
    private final ApplicationEventPublisher evenements;

    /** Appelé dans la transaction d'ouverture, une fois les invitations créées (public : appelé à travers le proxy). */
    @Transactional
    public void annoncerOuverture(CampagneEnquete campagne, List<InvitationEnquete> invitations) {
        envoyer(campagne, invitations, TypeRelance.OUVERTURE, null, "Nouvelle enquête : " + campagne.getTitre(),
            "Votre avis compte : répondez avant le " + dateCloture(campagne) + ".");
    }

    /** Rappels J-7 et J-2 des campagnes ouvertes ; sans effet s'ils sont déjà partis. */
    @Transactional
    public void envoyerRappelsAutomatiques(Instant maintenant) {
        for (CampagneEnquete campagne : campagneRepository.findByStatut(StatutCampagne.OUVERTE)) {
            if (!maintenant.isBefore(campagne.getDateCloture())) continue;   // la clôture s'en charge
            TypeRelance rappel = rappelDu(campagne, maintenant);
            if (rappel == null || relanceRepository.existsByCampagneIdAndType(campagne.getId(), rappel)) continue;
            envoyerRappel(campagne, rappel, null);
        }
    }

    @Transactional
    public int relancerMaintenant(UUID campagneId, UtilisateurPrincipal principal) {
        CampagneEnquete campagne = campagneRepository.findByIdForUpdate(campagneId)
            .orElseThrow(() -> new CampagneIntrouvableException("Cette campagne est introuvable."));
        if (campagne.getStatut() != StatutCampagne.OUVERTE) {
            throw new ConflitCampagneException("Seule une campagne ouverte peut être relancée.");
        }
        Instant maintenant = Instant.now();
        relanceRepository.findFirstByCampagneIdAndTypeOrderByEnvoyeeLeDesc(campagneId, TypeRelance.MANUELLE)
            .map(RelanceEnquete::getEnvoyeeLe)
            .filter(derniere -> derniere.plus(DELAI_RELANCE_MANUELLE).isAfter(maintenant))
            .ifPresent(derniere -> {
                throw new ConflitCampagneException("Une relance est déjà partie le "
                    + FORMAT_DATE.format(derniere.atZone(FUSEAU)) + " : attendez 24 heures entre deux relances.");
            });
        int nombre = envoyerRappel(campagne, TypeRelance.MANUELLE, principal);
        if (nombre == 0) {
            throw new ConflitCampagneException("Toutes les personnes invitées ont déjà répondu.");
        }
        return nombre;
    }

    /** J-2 l'emporte sur J-7 : une campagne courte ou un serveur arrêté ne déclenchent jamais deux rappels d'affilée. */
    static TypeRelance rappelDu(CampagneEnquete campagne, Instant maintenant) {
        Instant ouverte = campagne.getOuverteLe() == null ? campagne.getDateOuverture() : campagne.getOuverteLe();
        Instant seuilJ2 = campagne.getDateCloture().minus(Duration.ofDays(2));
        Instant seuilJ7 = campagne.getDateCloture().minus(Duration.ofDays(7));
        if (!maintenant.isBefore(seuilJ2)) {
            return ouverte.isBefore(seuilJ2) ? TypeRelance.J_MOINS_2 : null;
        }
        if (!maintenant.isBefore(seuilJ7)) {
            return ouverte.isBefore(seuilJ7) ? TypeRelance.J_MOINS_7 : null;
        }
        return null;
    }

    private int envoyerRappel(CampagneEnquete campagne, TypeRelance type, UtilisateurPrincipal principal) {
        List<InvitationEnquete> nonRepondants = invitationRepository.findNonRepondants(campagne.getId());
        if (nonRepondants.isEmpty() && type == TypeRelance.MANUELLE) return 0;
        envoyer(campagne, nonRepondants, type, principal, "Rappel : enquête « " + campagne.getTitre() + " »",
            "Il vous reste jusqu'au " + dateCloture(campagne) + " pour répondre. Votre réponse est enregistrée au fil de la saisie.");
        return nonRepondants.size();
    }

    private void envoyer(CampagneEnquete campagne, List<InvitationEnquete> invitations, TypeRelance type,
                         UtilisateurPrincipal principal, String titre, String message) {
        RelanceEnquete relance = new RelanceEnquete();
        relance.setCampagne(campagne);
        relance.setType(type);
        relance.setNombreDestinataires(invitations.size());
        relance.setEnvoyeeLe(Instant.now());
        relance.setEnvoyeePar(principal == null ? null : principal.getUtilisateur());
        relanceRepository.save(relance);
        if (invitations.isEmpty()) return;
        evenements.publishEvent(new EnvoiEnquete(
            invitations.stream().map(i -> new EnvoiEnquete.Destinataire(i.getUtilisateur().getId(), i.getUtilisateur().getEmail())).toList(),
            titre, message, "/enquetes/" + campagne.getId()));
    }

    private static String dateCloture(CampagneEnquete campagne) {
        return FORMAT_DATE.format(campagne.getDateCloture().atZone(FUSEAU));
    }
}
