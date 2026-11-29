package ept.edu.sn.alumni_backend.statistiques.repository;

import java.util.UUID;

/** Un étudiant tel que le lisent les statistiques de nationalité. */
public record LigneNationalite(UUID filiereId, String nationalite) {
}
