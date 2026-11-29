package ept.edu.sn.alumni_backend.statistiques.repository;

import java.util.UUID;

import ept.edu.sn.alumni_backend.enums.TypeDiplome;
import ept.edu.sn.alumni_backend.utilisateur.Genre;
import ept.edu.sn.alumni_backend.utilisateur.SituationActuelle;

/** Un diplômé tel que le lisent les statistiques. */
public record LigneDiplome(UUID id, UUID filiereId, String nomFiliere, TypeDiplome diplome, Integer anneeSortie,
    SituationActuelle situation, String paysResidence, Genre genre, String nationalite) {
}
