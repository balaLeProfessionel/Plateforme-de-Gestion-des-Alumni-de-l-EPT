package ept.edu.sn.alumni_backend.organisme;

/** Rôle d'un compte au sein de l'organisme qu'il représente (#215). */
public enum RoleOrganisme {
    /** Gère l'équipe (invitations, demandes, rôles, retraits) et la fiche de l'organisme, en plus des offres. */
    ADMINISTRATEUR,
    /** Gère les offres et les candidatures de l'organisme. */
    RECRUTEUR
}
