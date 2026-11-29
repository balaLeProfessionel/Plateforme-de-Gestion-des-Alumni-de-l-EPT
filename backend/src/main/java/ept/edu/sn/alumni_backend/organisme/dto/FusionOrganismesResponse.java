package ept.edu.sn.alumni_backend.organisme.dto;

import java.util.Map;
import java.util.UUID;

/** Résultat d'une fusion : l'organisme gardé et le nombre d'éléments rattachés, par nature. */
public record FusionOrganismesResponse(UUID gardeId, String nom, Map<String, Long> rattaches) {}
