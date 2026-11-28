package ept.edu.sn.alumni_backend.statistiques.dto;

import java.util.List;
import java.util.UUID;

import ept.edu.sn.alumni_backend.enums.TypeDiplome;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Rapport PDF : les filtres de la section exportée et les graphiques tels que le navigateur les a dessinés (PNG). */
public record ExportPdfRequest(
    UUID filiere,
    @Min(1950) @Max(2100) Integer promotion,
    TypeDiplome diplome,
    @NotNull @Size(max = 20, message = "20 graphiques au plus") List<@Valid Graphique> graphiques) {

    /** image : PNG en base64 (sans le préfixe data:), 3 Mo au plus. */
    public record Graphique(
        @NotBlank @Size(max = 160) String titre,
        @NotBlank @Size(max = 4_000_000, message = "Image de graphique trop lourde") String image) {
    }
}
