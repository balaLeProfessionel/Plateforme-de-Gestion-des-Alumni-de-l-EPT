package ept.edu.sn.alumni_backend.cv.dto;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Clés des propositions acceptées par le membre ; les autres sont écartées. */
public record SelectionCvRequest(
    @NotNull
    @Size(max = 200, message = "Trop d'éléments sélectionnés")
    List<@NotBlank @Size(max = 120) String> cles
) {}
