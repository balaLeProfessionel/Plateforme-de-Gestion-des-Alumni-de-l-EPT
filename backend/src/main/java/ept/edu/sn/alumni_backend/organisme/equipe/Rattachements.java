package ept.edu.sn.alumni_backend.organisme.equipe;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import ept.edu.sn.alumni_backend.admin.evenement.NotificationCompte;
import ept.edu.sn.alumni_backend.enums.StatutCompte;
import ept.edu.sn.alumni_backend.organisme.RoleOrganisme;
import ept.edu.sn.alumni_backend.organisme.entity.Organisme;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import ept.edu.sn.alumni_backend.utilisateur.UtilisateurRepository;
import lombok.RequiredArgsConstructor;

/**
 * Règles de rattachement d'un compte à un organisme (#215), partagées par l'équipe de l'organisme et par
 * l'administration de l'EPT.
 */
@Component
@RequiredArgsConstructor
public class Rattachements {
    private final UtilisateurRepository utilisateurRepository;
    private final ApplicationEventPublisher evenements;

    /** L'organisme a au moins un administrateur actif : c'est lui qui décide des demandes. */
    public boolean aUnAdministrateurActif(UUID organismeId) {
        return compterAdministrateursActifs(organismeId) > 0;
    }

    public long compterAdministrateursActifs(UUID organismeId) {
        return utilisateurRepository.countByOrganismeIdAndStatutCompteAndRoleOrganisme(
            organismeId, StatutCompte.ACTIF, RoleOrganisme.ADMINISTRATEUR);
    }

    /**
     * Accepte la demande du compte : il représente désormais l'organisme demandé. Sans rôle choisi, il devient
     * recruteur, ou administrateur si l'organisme n'en a encore aucun d'actif (il y a toujours un administrateur).
     */
    public Organisme accepterDemande(Utilisateur compte, RoleOrganisme roleChoisi) {
        Organisme organisme = compte.getOrganismeDemande();
        RoleOrganisme role = roleChoisi != null ? roleChoisi
            : aUnAdministrateurActif(organisme.getId()) ? RoleOrganisme.RECRUTEUR : RoleOrganisme.ADMINISTRATEUR;
        compte.setOrganisme(organisme);
        compte.setRoleOrganisme(role);
        compte.setOrganismeDemande(null);
        compte.setStatutCompte(StatutCompte.ACTIF);
        return organisme;
    }

    /** Prévient les administrateurs actifs de l'organisme d'une demande à examiner (cloche et e-mail). */
    public void signalerDemande(Utilisateur demandeur) {
        Organisme organisme = demandeur.getOrganismeDemande();
        if (organisme == null) return;
        String message = "Bonjour, " + demandeur.getPrenom() + " " + demandeur.getNom()
            + " demande à représenter " + organisme.getNom()
            + " sur EPT Alumni. Acceptez ou refusez sa demande dans Mon organisme › Équipe.";
        utilisateurRepository.findByOrganismeIdOrderByDateCreationAsc(organisme.getId()).stream()
            .filter(compte -> compte.getStatutCompte() == StatutCompte.ACTIF && compte.getRoleOrganisme() == RoleOrganisme.ADMINISTRATEUR)
            .forEach(admin -> evenements.publishEvent(new NotificationCompte(admin.getId(), admin.getEmail(),
                "Nouvelle demande pour rejoindre " + organisme.getNom(), message)));
    }
}
