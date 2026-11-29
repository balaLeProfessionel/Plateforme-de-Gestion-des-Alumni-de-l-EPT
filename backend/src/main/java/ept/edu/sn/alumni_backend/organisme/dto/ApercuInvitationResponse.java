package ept.edu.sn.alumni_backend.organisme.dto;

/** Ce que la page d'inscription montre d'une invitation valable, avant toute connexion. */
public record ApercuInvitationResponse(String organismeNom, String email, String role) {}
