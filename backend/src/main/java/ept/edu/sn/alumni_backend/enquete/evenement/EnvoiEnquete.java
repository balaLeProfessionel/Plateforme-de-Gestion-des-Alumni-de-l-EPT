package ept.edu.sn.alumni_backend.enquete.evenement;

import java.util.List;
import java.util.UUID;

/**
 * Annonce ou rappel d'une enquête, publié dans la transaction qui le décide et envoyé après son commit :
 * aucun message pour une ouverture annulée. Le lien mène à la page de saisie.
 */
public record EnvoiEnquete(List<Destinataire> destinataires, String titre, String message, String lien) {
    public record Destinataire(UUID id, String email) {}
}
