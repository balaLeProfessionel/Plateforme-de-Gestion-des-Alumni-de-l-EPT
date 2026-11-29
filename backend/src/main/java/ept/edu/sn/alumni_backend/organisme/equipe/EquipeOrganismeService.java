package ept.edu.sn.alumni_backend.organisme.equipe;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ept.edu.sn.alumni_backend.admin.NomCompte;
import ept.edu.sn.alumni_backend.admin.TypeActionAdmin;
import ept.edu.sn.alumni_backend.admin.entity.ActionAdmin;
import ept.edu.sn.alumni_backend.admin.evenement.NotificationCompte;
import ept.edu.sn.alumni_backend.admin.repository.ActionAdminRepository;
import ept.edu.sn.alumni_backend.enums.StatutCompte;
import ept.edu.sn.alumni_backend.enums.TypeRole;
import ept.edu.sn.alumni_backend.organisme.RoleOrganisme;
import ept.edu.sn.alumni_backend.organisme.dto.ApercuInvitationResponse;
import ept.edu.sn.alumni_backend.organisme.dto.EquipeOrganismeResponse;
import ept.edu.sn.alumni_backend.organisme.dto.OrganismeRechercheResponse;
import ept.edu.sn.alumni_backend.organisme.dto.RattachementResponse;
import ept.edu.sn.alumni_backend.organisme.entity.InvitationOrganisme;
import ept.edu.sn.alumni_backend.organisme.entity.Organisme;
import ept.edu.sn.alumni_backend.organisme.exception.ConflitEquipeOrganismeException;
import ept.edu.sn.alumni_backend.organisme.exception.InvitationIntrouvableException;
import ept.edu.sn.alumni_backend.organisme.exception.OrganismeIntrouvableException;
import ept.edu.sn.alumni_backend.organisme.repository.InvitationOrganismeRepository;
import ept.edu.sn.alumni_backend.organisme.repository.OrganismeRepository;
import ept.edu.sn.alumni_backend.security.RefreshTokenService;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import ept.edu.sn.alumni_backend.utilisateur.UtilisateurRepository;
import lombok.RequiredArgsConstructor;

/**
 * Équipe d'un organisme (#215) : plusieurs comptes le représentent. Un administrateur de l'organisme invite ses
 * collègues, accepte ou refuse les demandes, change les rôles et retire ceux qui sont partis ; il reste toujours au
 * moins un administrateur actif.
 */
@Service
@RequiredArgsConstructor
public class EquipeOrganismeService {
    static final Duration VALIDITE_INVITATION = Duration.ofDays(7);
    private static final SecureRandom ALEA = new SecureRandom();

    private final UtilisateurRepository utilisateurRepository;
    private final OrganismeRepository organismeRepository;
    private final InvitationOrganismeRepository invitationRepository;
    private final ActionAdminRepository actionAdminRepository;
    private final RefreshTokenService refreshTokenService;
    private final Rattachements rattachements;
    private final ApplicationEventPublisher evenements;

    @Value("${app.frontend.url:http://localhost:4200}")
    private String urlFrontend;

    // ==================== LECTURE ====================

    @Transactional(readOnly = true)
    public RattachementResponse monRattachement(UtilisateurPrincipal principal) {
        Utilisateur moi = recharger(principal);
        if (moi.getOrganisme() != null) {
            return new RattachementResponse("RATTACHE", moi.getOrganisme().getId(), moi.getOrganisme().getNom(),
                moi.getRoleOrganisme() == null ? null : moi.getRoleOrganisme().name());
        }
        if (moi.getOrganismeDemande() != null && moi.getStatutCompte() == StatutCompte.EN_ATTENTE) {
            return new RattachementResponse("DEMANDE_EN_ATTENTE", moi.getOrganismeDemande().getId(),
                moi.getOrganismeDemande().getNom(), null);
        }
        return new RattachementResponse("AUCUN", null, null, null);
    }

    @Transactional(readOnly = true)
    public EquipeOrganismeResponse equipe(UtilisateurPrincipal principal) {
        Utilisateur moi = membreActif(principal);
        Organisme organisme = moi.getOrganisme();
        boolean administrateur = moi.getRoleOrganisme() == RoleOrganisme.ADMINISTRATEUR;
        List<EquipeOrganismeResponse.Membre> membres = utilisateurRepository.findByOrganismeIdOrderByDateCreationAsc(organisme.getId())
            .stream()
            .filter(compte -> compte.getStatutCompte() != StatutCompte.SUSPENDU)
            .map(compte -> new EquipeOrganismeResponse.Membre(compte.getId(), compte.getPrenom(), compte.getNom(), compte.getEmail(),
                compte.getUrlPhoto(), compte.getRoleOrganisme() == null ? null : compte.getRoleOrganisme().name(),
                compte.getStatutCompte().name(), compte.getId().equals(moi.getId())))
            .toList();
        List<EquipeOrganismeResponse.Demande> demandes = administrateur ? demandesEnAttente(organisme.getId()).stream()
            .map(compte -> new EquipeOrganismeResponse.Demande(compte.getId(), compte.getPrenom(), compte.getNom(), compte.getEmail(),
                compte.getDateCreation() == null ? null : compte.getDateCreation().atZone(java.time.ZoneId.systemDefault()).toInstant()))
            .toList() : List.of();
        List<EquipeOrganismeResponse.Invitation> invitations = administrateur
            ? invitationRepository.enCours(organisme.getId(), Instant.now()).stream()
                .map(invitation -> new EquipeOrganismeResponse.Invitation(invitation.getId(), invitation.getEmail(),
                    invitation.getRole().name(), NomCompte.complet(invitation.getInviteePar()), invitation.getExpireLe()))
                .toList()
            : List.of();
        return new EquipeOrganismeResponse(organisme.getId(), organisme.getNom(), moi.getRoleOrganisme().name(), membres, demandes,
            invitations);
    }

    /**
     * Organismes qu'une inscription peut rejoindre : ni l'EPT ni un organisme suspendu, au moins deux lettres saisies,
     * dix au plus. Seuls l'identifiant et le nom sortent, la page étant publique.
     */
    @Transactional(readOnly = true)
    public List<OrganismeRechercheResponse> organismesARejoindre(String q) {
        String motif = q == null ? "" : q.trim();
        if (motif.length() < 2) return List.of();
        String cle = NomsOrganismes.cle(motif);
        return organismeRepository.findAll().stream()
            .filter(organisme -> !organisme.isEtablissementEpt() && organisme.getStatutValidation() != StatutCompte.SUSPENDU)
            .filter(organisme -> organisme.getNom() != null && (organisme.getNom().toLowerCase(Locale.ROOT).contains(motif.toLowerCase(Locale.ROOT))
                || (!cle.isEmpty() && NomsOrganismes.cle(organisme.getNom()).contains(cle))))
            .sorted(java.util.Comparator.comparing(Organisme::getNom, String.CASE_INSENSITIVE_ORDER))
            .limit(10)
            .map(organisme -> new OrganismeRechercheResponse(organisme.getId(), organisme.getNom()))
            .toList();
    }

    // ==================== INVITATIONS ====================

    @Transactional
    public EquipeOrganismeResponse.Invitation inviter(UtilisateurPrincipal principal, String emailSaisi, RoleOrganisme role) {
        Utilisateur moi = administrateurActif(principal);
        Organisme organisme = verrouiller(moi);
        String email = emailSaisi.trim().toLowerCase(Locale.ROOT);
        if (utilisateurRepository.existsByEmail(email)) {
            throw new ConflitEquipeOrganismeException("Cette adresse a déjà un compte sur EPT Alumni : "
                + "la personne peut demander à rejoindre l'organisme depuis son inscription, ou contacter l'administration de l'EPT.");
        }
        Instant maintenant = Instant.now();
        // Une nouvelle invitation à la même adresse remplace la précédente : un seul lien utilisable à la fois.
        invitationRepository.enCours(organisme.getId(), maintenant).stream()
            .filter(ancienne -> ancienne.getEmail().equals(email))
            .forEach(ancienne -> ancienne.setAnnuleeLe(maintenant));

        String jeton = nouveauJeton();
        InvitationOrganisme invitation = new InvitationOrganisme();
        invitation.setOrganisme(organisme);
        invitation.setEmail(email);
        invitation.setRole(role);
        invitation.setEmpreinteJeton(empreinte(jeton));
        invitation.setInviteePar(moi);
        invitation.setCreeeLe(maintenant);
        invitation.setExpireLe(maintenant.plus(VALIDITE_INVITATION));
        invitation = invitationRepository.save(invitation);

        evenements.publishEvent(new InvitationOrganismeCreee(email, organisme.getNom(), NomCompte.complet(moi),
            role == RoleOrganisme.ADMINISTRATEUR ? "administrateur" : "recruteur",
            urlFrontend + "/inscription/formulaire/ORGANISME?invitation=" + jeton));
        return new EquipeOrganismeResponse.Invitation(invitation.getId(), email, role.name(), NomCompte.complet(moi),
            invitation.getExpireLe());
    }

    @Transactional
    public void annulerInvitation(UtilisateurPrincipal principal, UUID invitationId) {
        Utilisateur moi = administrateurActif(principal);
        verrouiller(moi);
        InvitationOrganisme invitation = invitationRepository.findById(invitationId)
            .filter(trouvee -> trouvee.getOrganisme().getId().equals(moi.getOrganisme().getId()))
            .filter(trouvee -> trouvee.enCours(Instant.now()))
            .orElseThrow(InvitationIntrouvableException::new);
        invitation.setAnnuleeLe(Instant.now());
    }

    /** Aperçu public d'une invitation, pour la page d'inscription. */
    @Transactional(readOnly = true)
    public ApercuInvitationResponse apercu(String jeton) {
        InvitationOrganisme invitation = invitationValable(jeton);
        return new ApercuInvitationResponse(invitation.getOrganisme().getNom(), invitation.getEmail(), invitation.getRole().name());
    }

    /**
     * Invitation encore utilisable, réservée à l'adresse invitée ; elle est consommée par l'inscription qui l'utilise.
     * Toute invitation inutilisable donne la même réponse, pour ne rien révéler.
     */
    @Transactional
    public InvitationOrganisme consommer(String jeton, String email) {
        InvitationOrganisme invitation = invitationValable(jeton);
        if (!invitation.getEmail().equalsIgnoreCase(email)) {
            throw new InvitationIntrouvableException();
        }
        invitation.setUtiliseeLe(Instant.now());
        return invitation;
    }

    private InvitationOrganisme invitationValable(String jeton) {
        if (jeton == null || jeton.isBlank() || jeton.length() > 100) throw new InvitationIntrouvableException();
        return invitationRepository.findByEmpreinteJeton(empreinte(jeton.trim()))
            .filter(invitation -> invitation.enCours(Instant.now()))
            .filter(invitation -> invitation.getOrganisme().getStatutValidation() == StatutCompte.ACTIF)
            .orElseThrow(InvitationIntrouvableException::new);
    }

    // ==================== DEMANDES ====================

    @Transactional
    public void accepterDemande(UtilisateurPrincipal principal, UUID compteId, RoleOrganisme role) {
        Utilisateur moi = administrateurActif(principal);
        verrouiller(moi);
        Utilisateur demandeur = demandeDe(moi, compteId);
        Organisme organisme = rattachements.accepterDemande(demandeur, role == null ? RoleOrganisme.RECRUTEUR : role);
        actionAdminRepository.save(new ActionAdmin(moi, demandeur, TypeActionAdmin.RATTACHEMENT_ORGANISME, null,
            limiter(organisme.getNom() + " · " + demandeur.getRoleOrganisme().name())));
        notifier(demandeur, "Vous représentez désormais " + organisme.getNom(),
            "Bonjour " + demandeur.getPrenom() + ", " + NomCompte.complet(moi) + " a accepté votre demande : vous représentez "
                + organisme.getNom() + " sur EPT Alumni.");
    }

    @Transactional
    public void refuserDemande(UtilisateurPrincipal principal, UUID compteId) {
        Utilisateur moi = administrateurActif(principal);
        verrouiller(moi);
        Utilisateur demandeur = demandeDe(moi, compteId);
        // L'organisme demandé reste noté : un réexamen par l'EPT remet la demande en attente.
        demandeur.setStatutCompte(StatutCompte.SUSPENDU);
        refreshTokenService.supprimerTousPour(demandeur);
        actionAdminRepository.save(new ActionAdmin(moi, demandeur, TypeActionAdmin.REFUS_RATTACHEMENT_ORGANISME, null,
            limiter(moi.getOrganisme().getNom())));
        notifier(demandeur, "Votre demande n'a pas été acceptée",
            "Bonjour " + demandeur.getPrenom() + ", " + moi.getOrganisme().getNom() + " n'a pas accepté votre demande. "
                + "Votre compte est désactivé ; contactez l'administration de l'EPT en cas d'erreur.");
    }

    // ==================== MEMBRES ====================

    @Transactional
    public void changerRole(UtilisateurPrincipal principal, UUID compteId, RoleOrganisme role) {
        Utilisateur moi = administrateurActif(principal);
        verrouiller(moi);
        Utilisateur membre = membreDe(moi, compteId);
        RoleOrganisme ancien = membre.getRoleOrganisme();
        if (ancien == role) return;
        if (ancien == RoleOrganisme.ADMINISTRATEUR && rattachements.compterAdministrateursActifs(moi.getOrganisme().getId()) <= 1) {
            throw new ConflitEquipeOrganismeException("L'organisme doit garder au moins un administrateur : nommez-en un autre d'abord.");
        }
        membre.setRoleOrganisme(role);
        actionAdminRepository.save(new ActionAdmin(moi, membre, TypeActionAdmin.CHANGEMENT_ROLE_ORGANISME, null,
            (ancien == null ? "AUCUN" : ancien.name()) + " → " + role.name()));
    }

    @Transactional
    public void retirer(UtilisateurPrincipal principal, UUID compteId) {
        Utilisateur moi = administrateurActif(principal);
        verrouiller(moi);
        if (moi.getId().equals(compteId)) {
            throw new ConflitEquipeOrganismeException("Vous ne pouvez pas vous retirer vous-même : demandez-le à un autre administrateur.");
        }
        Utilisateur membre = membreDe(moi, compteId);
        if (membre.getRoleOrganisme() == RoleOrganisme.ADMINISTRATEUR && membre.getStatutCompte() == StatutCompte.ACTIF
                && rattachements.compterAdministrateursActifs(moi.getOrganisme().getId()) <= 1) {
            throw new ConflitEquipeOrganismeException("L'organisme doit garder au moins un administrateur.");
        }
        Organisme organisme = moi.getOrganisme();
        // Le compte quitte l'organisme ; ses offres restent à l'organisme, qui les gère toujours.
        membre.setOrganisme(null);
        membre.setRoleOrganisme(null);
        membre.setStatutCompte(StatutCompte.SUSPENDU);
        refreshTokenService.supprimerTousPour(membre);
        actionAdminRepository.save(new ActionAdmin(moi, membre, TypeActionAdmin.RETRAIT_EQUIPE_ORGANISME, null, limiter(organisme.getNom())));
        notifier(membre, "Vous ne représentez plus " + organisme.getNom(),
            "Bonjour " + membre.getPrenom() + ", " + NomCompte.complet(moi) + " vous a retiré de l'équipe de " + organisme.getNom()
                + " sur EPT Alumni. Votre compte est désactivé.");
    }

    // ==================== OUTILS ====================

    private List<Utilisateur> demandesEnAttente(UUID organismeId) {
        // Une adresse pas encore vérifiée n'est pas une demande : l'inscription n'est pas finie.
        return utilisateurRepository.findByOrganismeDemandeIdAndStatutCompteOrderByDateCreationAsc(organismeId, StatutCompte.EN_ATTENTE)
            .stream().filter(Utilisateur::isEmailVerifie).toList();
    }

    private Utilisateur demandeDe(Utilisateur moi, UUID compteId) {
        return utilisateurRepository.findByIdForUpdate(compteId)
            .filter(compte -> compte.getOrganismeDemande() != null
                && compte.getOrganismeDemande().getId().equals(moi.getOrganisme().getId())
                && compte.getStatutCompte() == StatutCompte.EN_ATTENTE && compte.isEmailVerifie())
            .orElseThrow(() -> new ConflitEquipeOrganismeException("Cette demande a déjà été traitée."));
    }

    private Utilisateur membreDe(Utilisateur moi, UUID compteId) {
        return utilisateurRepository.findByIdForUpdate(compteId)
            .filter(compte -> compte.getOrganisme() != null && compte.getOrganisme().getId().equals(moi.getOrganisme().getId()))
            .orElseThrow(() -> new ConflitEquipeOrganismeException("Ce compte ne fait plus partie de l'équipe."));
    }

    private Utilisateur recharger(UtilisateurPrincipal principal) {
        return utilisateurRepository.findById(principal.getUtilisateur().getId()).orElseThrow(OrganismeIntrouvableException::new);
    }

    /** Compte actif qui représente un organisme ; sinon l'équipe n'existe pas pour lui (404). */
    private Utilisateur membreActif(UtilisateurPrincipal principal) {
        Utilisateur moi = recharger(principal);
        if (moi.getRole() != TypeRole.ORGANISME || moi.getOrganisme() == null || moi.getStatutCompte() != StatutCompte.ACTIF
                || moi.getRoleOrganisme() == null) {
            throw new OrganismeIntrouvableException();
        }
        return moi;
    }

    private Utilisateur administrateurActif(UtilisateurPrincipal principal) {
        Utilisateur moi = membreActif(principal);
        if (moi.getRoleOrganisme() != RoleOrganisme.ADMINISTRATEUR) {
            throw new SecurityException("Seul un administrateur de l'organisme gère son équipe.");
        }
        return moi;
    }

    /** Deux administrateurs qui modifient l'équipe en même temps passent l'un après l'autre. */
    private Organisme verrouiller(Utilisateur moi) {
        return organismeRepository.findByIdForUpdate(moi.getOrganisme().getId()).orElseThrow(OrganismeIntrouvableException::new);
    }

    private void notifier(Utilisateur compte, String sujet, String message) {
        evenements.publishEvent(new NotificationCompte(compte.getId(), compte.getEmail(), sujet, message));
    }

    private static String limiter(String texte) {
        return texte.length() <= 200 ? texte : texte.substring(0, 199) + "…";
    }

    private static String nouveauJeton() {
        byte[] octets = new byte[32];
        ALEA.nextBytes(octets);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
    }

    static String empreinte(String jeton) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(jeton.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
