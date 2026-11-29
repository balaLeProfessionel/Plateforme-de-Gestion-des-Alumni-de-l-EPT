package ept.edu.sn.alumni_backend.organisme.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** Fusion : l'organisme en double est rattaché à l'organisme gardé, puis supprimé. */
public record FusionOrganismesRequest(
    @NotNull(message = "L'organisme à garder est obligatoire") UUID gardeId,
    @NotNull(message = "L'organisme en double est obligatoire") UUID doublonId
) {}
