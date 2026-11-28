package ept.edu.sn.alumni_backend.enquete.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import ept.edu.sn.alumni_backend.enquete.StatutCampagne;
import ept.edu.sn.alumni_backend.enquete.StatutReponse;

/** Enquête vue par une personne invitée : questions et réponses déjà enregistrées. */
public record EnqueteResponse(
    UUID campagneId,
    String titre,
    String description,
    boolean anonyme,
    Instant dateCloture,
    StatutCampagne statutCampagne,
    /** Vide si la personne n'a encore rien enregistré. */
    StatutReponse statutReponse,
    Instant soumiseLe,
    List<QuestionnaireResponse.SectionResponse> sections,
    List<ValeurReponse> reponses
) {}
