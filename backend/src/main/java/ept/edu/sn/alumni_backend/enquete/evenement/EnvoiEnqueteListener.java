package ept.edu.sn.alumni_backend.enquete.evenement;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import ept.edu.sn.alumni_backend.auth.EmailService;
import ept.edu.sn.alumni_backend.notification.NotificationService;
import ept.edu.sn.alumni_backend.notification.NouvelleNotification;
import ept.edu.sn.alumni_backend.notification.TypeNotification;
import lombok.RequiredArgsConstructor;

/** Après commit : une notification dans la cloche et un e-mail par destinataire. */
@Component
@RequiredArgsConstructor
public class EnvoiEnqueteListener {
    private final NotificationService notificationService;
    private final EmailService emailService;

    @TransactionalEventListener
    public void envoyer(EnvoiEnquete envoi) {
        for (EnvoiEnquete.Destinataire destinataire : envoi.destinataires()) {
            notificationService.enregistrer(new NouvelleNotification(destinataire.id(), TypeNotification.ENQUETE,
                envoi.titre(), envoi.message(), envoi.lien()));
            emailService.envoyerNotification(destinataire.email(), envoi.titre(), envoi.message());
        }
    }
}
