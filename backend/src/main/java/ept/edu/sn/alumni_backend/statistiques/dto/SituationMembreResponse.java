package ept.edu.sn.alumni_backend.statistiques.dto;

import java.time.Instant;

/**
 * Situation du membre pour l'encart « Où en êtes-vous ? ». aDemander : l'encart doit s'afficher (alumni sans situation,
 * ou déclarée il y a plus d'un an, et pas reporté) ; posteEnCours : son parcours contient un poste hors stage en cours.
 */
public record SituationMembreResponse(String situation, Instant declareeLe, boolean posteEnCours, boolean aDemander) {
}
