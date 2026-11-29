package ept.edu.sn.alumni_backend.organisme.dto;

import java.util.List;
import java.util.UUID;

/** Organisme vu par l'administration de l'EPT (#215), avec les comptes qui le représentent ou demandent à le rejoindre. */
public record OrganismeAdminResponse(
    UUID id,
    String nom,
    String statut,
    boolean etablissementEpt,
    List<Compte> comptes,
    List<Compte> demandes
) {
    public record Compte(UUID id, String prenom, String nom, String email, String role, String statut) {}
}
