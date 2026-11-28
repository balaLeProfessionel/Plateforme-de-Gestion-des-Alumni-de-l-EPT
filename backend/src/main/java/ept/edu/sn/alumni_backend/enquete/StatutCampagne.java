package ept.edu.sn.alumni_backend.enquete;

import java.util.Set;

/**
 * Cycle de vie d'une campagne d'enquête :
 * BROUILLON → PROGRAMMEE → OUVERTE → CLOTUREE → ARCHIVEE, avec retour PROGRAMMEE → BROUILLON.
 * L'ouverture et la clôture se font aux dates prévues ; l'administration peut clôturer plus tôt.
 */
public enum StatutCampagne {
    BROUILLON,
    PROGRAMMEE,
    OUVERTE,
    CLOTUREE,
    ARCHIVEE;

    /** Statuts où le questionnaire est figé (des invitations ou des réponses peuvent s'y rattacher). */
    public static final Set<StatutCampagne> LANCEES = Set.of(PROGRAMMEE, OUVERTE, CLOTUREE, ARCHIVEE);

    public boolean peutPasserA(StatutCampagne cible) {
        return switch (this) {
            case BROUILLON -> cible == PROGRAMMEE || cible == OUVERTE;
            case PROGRAMMEE -> cible == BROUILLON || cible == OUVERTE;
            case OUVERTE -> cible == CLOTUREE;
            case CLOTUREE -> cible == ARCHIVEE;
            case ARCHIVEE -> false;
        };
    }
}
