package ept.edu.sn.alumni_backend.statistiques.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record SituationMembreRequest(
    @NotNull(message = "Choisissez une situation")
    @Pattern(regexp = "^(EN_POSTE|EN_RECHERCHE|EN_ETUDES|ENTREPRENEUR|AUTRE)$", message = "Situation inconnue")
    String situation) {
}
