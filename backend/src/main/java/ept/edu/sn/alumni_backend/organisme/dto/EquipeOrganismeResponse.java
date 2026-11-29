package ept.edu.sn.alumni_backend.organisme.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Équipe d'un organisme vue par l'un de ses comptes actifs (#215). Les demandes et invitations ne sont remplies que
 * pour un administrateur de l'organisme.
 */
public record EquipeOrganismeResponse(
    UUID organismeId,
    String organismeNom,
    String monRole,
    List<Membre> membres,
    List<Demande> demandes,
    List<Invitation> invitations
) {
    public record Membre(UUID id, String prenom, String nom, String email, String urlPhoto, String role, String statut,
                         boolean moi) {}

    public record Demande(UUID id, String prenom, String nom, String email, Instant dateDemande) {}

    public record Invitation(UUID id, String email, String role, String inviteePar, Instant expireLe) {}
}
