package ept.edu.sn.alumni_backend.cv.dto;

import java.util.List;
import java.util.UUID;

import ept.edu.sn.alumni_backend.cv.extraction.ProfilExtrait.ExperienceExtraite;
import ept.edu.sn.alumni_backend.cv.extraction.ProfilExtrait.FormationExtraite;

/**
 * Ce qu'un nouveau CV apporterait au profil : éléments absents (NOUVEAU) ou déjà là mais différents (MODIFIE).
 * Chaque proposition porte une clé que le membre renvoie s'il l'accepte ; ce qui est identique n'apparaît pas.
 * Dates « AAAA-MM » ou « AAAA » (à la précision du CV) ; une date de fin absente signifie « en cours ».
 */
public record DifferencesCvResponse(
    UUID importId,
    List<ChampIdentite> identite,
    List<ElementFormation> formations,
    List<ElementExperience> experiences,
    List<CompetenceNouvelle> competences,
    List<LangueProposee> langues
) {
    public enum Nature { NOUVEAU, MODIFIE }

    /** {@code champ} : bio, villeResidence, paysResidence, posteActuel, lienLinkedin, lienPortfolio ou telephone. */
    public record ChampIdentite(String cle, String champ, String actuel, String propose) {}

    /** {@code champ} : libelle, poste, typeFormation, typeContrat, dateDebut, dateFin ou description. */
    public record Changement(String champ, String actuel, String propose) {}

    public record ElementFormation(String cle, Nature nature, UUID existanteId, String organismeActuel,
        FormationExtraite propose, List<Changement> changements) {}

    public record ElementExperience(String cle, Nature nature, UUID existanteId, String organismeActuel,
        ExperienceExtraite propose, List<Changement> changements) {}

    public record CompetenceNouvelle(String cle, String libelle) {}

    public record LangueProposee(String cle, Nature nature, String code, String niveauActuel, String niveauPropose) {}
}
