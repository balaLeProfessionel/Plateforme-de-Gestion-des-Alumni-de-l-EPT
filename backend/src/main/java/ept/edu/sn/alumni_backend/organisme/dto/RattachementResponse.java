package ept.edu.sn.alumni_backend.organisme.dto;

import java.util.UUID;

/**
 * Où en est un compte organisme (#215) : RATTACHE (il représente l'organisme), DEMANDE_EN_ATTENTE (sa demande attend
 * l'accord de l'organisme ou de l'EPT) ou AUCUN.
 */
public record RattachementResponse(String etat, UUID organismeId, String organismeNom, String role) {}
