package ept.edu.sn.alumni_backend.enquete.dto;

import java.time.Instant;
import java.util.UUID;

import ept.edu.sn.alumni_backend.enquete.StatutCampagne;

/** Ligne de la liste des campagnes. */
public record ResumeCampagneResponse(
    UUID id,
    String titre,
    String questionnaire,
    StatutCampagne statut,
    Instant dateOuverture,
    Instant dateCloture,
    boolean anonyme,
    int nombreInvites,
    long nombreSoumises
) {}
