package ept.edu.sn.alumni_backend.enquete.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Toutes les réponses saisies jusqu'ici : elles remplacent celles déjà enregistrées. */
public record ReponsesRequest(
    @NotNull @Size(max = 200) List<@Valid @NotNull ValeurReponse> reponses
) {}
