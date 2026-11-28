package ept.edu.sn.alumni_backend.enquete;

/** Envois liés à une campagne (#54). Les trois premiers n'ont lieu qu'une fois par campagne. */
public enum TypeRelance {
    /** Annonce à l'ouverture, à toutes les personnes invitées. */
    OUVERTURE,
    /** Rappel sept jours avant la clôture, aux personnes qui n'ont pas soumis. */
    J_MOINS_7,
    /** Rappel deux jours avant la clôture, aux personnes qui n'ont pas soumis. */
    J_MOINS_2,
    /** « Relancer maintenant » de l'administration, au plus une fois par 24 h. */
    MANUELLE
}
