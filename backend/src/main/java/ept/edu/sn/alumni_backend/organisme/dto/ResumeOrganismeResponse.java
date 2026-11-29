package ept.edu.sn.alumni_backend.organisme.dto;

import java.util.UUID;

/** Organisme dans une liste d'administration (recherche, doublons). */
public record ResumeOrganismeResponse(UUID id, String nom, String statut, boolean etablissementEpt, long comptes) {}
