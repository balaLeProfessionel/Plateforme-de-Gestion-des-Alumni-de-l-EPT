package ept.edu.sn.alumni_backend.organisme.equipe;

/** Invitation enregistrée : l'e-mail part après le commit, avec le jeton en clair (jamais stocké). */
public record InvitationOrganismeCreee(String email, String organismeNom, String inviteePar, String role, String lien) {}
