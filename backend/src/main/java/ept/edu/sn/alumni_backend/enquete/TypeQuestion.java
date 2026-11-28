package ept.edu.sn.alumni_backend.enquete;

/** Types de questions d'un questionnaire d'enquête. */
public enum TypeQuestion {
    CHOIX_UNIQUE,
    CHOIX_MULTIPLE,
    TEXTE_COURT,
    TEXTE_LONG,
    NOMBRE,
    /** Échelle de 1 à 5 (satisfaction, adéquation…). */
    ECHELLE,
    DATE;

    /** Les deux types à choix sont les seuls à porter des options. */
    public boolean aDesOptions() {
        return this == CHOIX_UNIQUE || this == CHOIX_MULTIPLE;
    }
}
