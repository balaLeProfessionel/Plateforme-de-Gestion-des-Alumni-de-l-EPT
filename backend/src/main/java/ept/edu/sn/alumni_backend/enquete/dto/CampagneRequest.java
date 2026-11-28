package ept.edu.sn.alumni_backend.enquete.dto;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Création ou modification d'une campagne. Selon le statut, certains champs ne changent plus (le service le vérifie) :
 * questionnaire et anonymat en brouillon seulement, population et ouverture jusqu'à l'ouverture, clôture jusqu'à la clôture.
 */
public record CampagneRequest(
    @NotBlank(message = "Donnez un titre à la campagne")
    @Size(max = 160, message = "Le titre fait au plus 160 caractères")
    String titre,

    @Size(max = 1000, message = "L'introduction fait au plus 1000 caractères")
    String description,

    @NotNull(message = "Choisissez un questionnaire")
    UUID questionnaireId,

    @NotNull(message = "Indiquez la date d'ouverture")
    Instant dateOuverture,

    @NotNull(message = "Indiquez la date de clôture")
    Instant dateCloture,

    boolean anonyme,

    @NotNull @Valid
    CiblageRequest ciblage,

    Long version
) {
    @AssertTrue(message = "La clôture doit suivre l'ouverture")
    public boolean isChronologieValide() {
        return dateOuverture == null || dateCloture == null || dateCloture.isAfter(dateOuverture);
    }
}
