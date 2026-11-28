package ept.edu.sn.alumni_backend.enquete.dto;

import java.time.Instant;
import java.util.UUID;

/** Enquête ouverte que la personne n'a pas encore soumise (bandeau de l'accueil). */
public record EnqueteARemplirResponse(UUID campagneId, String titre, Instant dateCloture, boolean commencee) {}
