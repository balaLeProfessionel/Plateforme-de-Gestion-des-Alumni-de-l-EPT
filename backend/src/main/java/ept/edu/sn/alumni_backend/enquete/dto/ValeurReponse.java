package ept.edu.sn.alumni_backend.enquete.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Réponse à une question, dans le champ qui correspond à son type : texte (textes), nombre (nombre, échelle),
 * date, ou identifiants des options cochées (choix). Les autres champs sont ignorés.
 */
public record ValeurReponse(
    @NotNull UUID questionId,
    @Size(max = 4000, message = "Une réponse fait au plus 4000 caractères") String texte,
    BigDecimal nombre,
    LocalDate date,
    @Size(max = 20) List<@NotNull UUID> optionIds
) {}
