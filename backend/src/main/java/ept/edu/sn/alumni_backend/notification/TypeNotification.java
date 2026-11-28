package ept.edu.sn.alumni_backend.notification;

/** Rubrique d'origine d'une notification : elle choisit l'icône affichée dans la cloche. */
public enum TypeNotification {
    MENTORAT,
    EVENEMENT,
    COMPTE,
    MESSAGE,
    MOBILITE,
    PARTENARIAT,
    EMPLOI,
    /** Enquête ouverte ou rappel avant clôture (#53, #54). */
    ENQUETE
}
