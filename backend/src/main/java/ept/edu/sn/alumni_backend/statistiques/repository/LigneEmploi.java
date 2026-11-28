package ept.edu.sn.alumni_backend.statistiques.repository;

import java.time.LocalDate;
import java.util.UUID;

import ept.edu.sn.alumni_backend.enums.TypeContrat;
import ept.edu.sn.alumni_backend.enums.TypeOrganisme;
import ept.edu.sn.alumni_backend.organisme.SecteurActivite;

/** Une expérience hors stage d'un diplômé, avec son organisme. */
public record LigneEmploi(UUID utilisateurId, LocalDate dateDebut, LocalDate dateFin, UUID organismeId, String nomOrganisme,
    SecteurActivite secteur, String pays, TypeContrat typeContrat, TypeOrganisme typeOrganisme) {
}
