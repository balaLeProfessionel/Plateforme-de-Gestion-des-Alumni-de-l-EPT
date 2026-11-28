package ept.edu.sn.alumni_backend.enquete.dto;

import java.time.Instant;
import java.util.UUID;

/** Ligne de la bibliothèque des questionnaires. */
public record ResumeQuestionnaireResponse(
    UUID id,
    String titre,
    String description,
    boolean modele,
    boolean verrouille,
    int nombreSections,
    int nombreQuestions,
    Instant modifieLe
) {}
