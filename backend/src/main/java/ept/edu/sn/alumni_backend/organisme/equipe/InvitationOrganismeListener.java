package ept.edu.sn.alumni_backend.organisme.equipe;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import ept.edu.sn.alumni_backend.auth.EmailService;
import lombok.RequiredArgsConstructor;

/** Envoie le lien d'invitation après le commit : rien ne part pour une invitation annulée par une erreur. */
@Component
@RequiredArgsConstructor
public class InvitationOrganismeListener {
    private final EmailService emailService;

    @TransactionalEventListener
    public void envoyer(InvitationOrganismeCreee invitation) {
        emailService.envoyerNotification(invitation.email(), "Invitation à rejoindre " + invitation.organismeNom() + " sur EPT Alumni",
            "Bonjour, " + invitation.inviteePar() + " vous invite à représenter " + invitation.organismeNom()
                + " sur EPT Alumni, comme " + invitation.role() + ". Créez votre compte avec ce lien, valable 7 jours : "
                + invitation.lien());
    }
}
