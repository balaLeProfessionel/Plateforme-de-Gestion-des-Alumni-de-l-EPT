package ept.edu.sn.alumni_backend.admin;

/** Actions de l'administration consignées dans le journal (qui, quand, pourquoi). */
public enum TypeActionAdmin {
    VALIDATION_INSCRIPTION,
    REFUS_INSCRIPTION,
    SUSPENSION,
    REACTIVATION,
    CREATION_COMPTE,
    CHANGEMENT_ROLE,
    DIPLOMATION,
    /** Un administrateur corrige son propre nom : le journal garde l'ancien, puisqu'il affiche le nom actuel de l'auteur. */
    MODIFICATION_IDENTITE,
    /** Responsabilités d'un administrateur cochées par un super administrateur (TRA-13) : « avant → après ». */
    MODIFICATION_RESPONSABILITES,
    /** Compte du personnel désigné chef du département d'une filière (TRA-14) ; le détail nomme la filière. */
    DESIGNATION_CHEF_DEPARTEMENT,
    /** Fin de la mission de chef de département : remplacé par un autre ou retiré. */
    RETRAIT_CHEF_DEPARTEMENT,
    /** Classe d'un étudiant modifiée par l'administration (passage en classe supérieure, correction) : « avant → après ». */
    MODIFICATION_CLASSE,
    /** Offre d'emploi d'un organisme non validé publiée après vérification (#224) ; la cible est son auteur, le détail son titre. */
    PUBLICATION_OFFRE_EMPLOI,
    /** Offre d'emploi en attente refusée, avec un motif (#224). */
    REFUS_OFFRE_EMPLOI,
    /** Offre d'emploi publiée retirée par l'administration, avec un motif (#224). */
    RETRAIT_OFFRE_EMPLOI,
    /** Signalements d'une offre d'emploi classés : l'offre reste publiée (#224). */
    CLASSEMENT_SIGNALEMENTS_OFFRE_EMPLOI,
    /** Demande de rattachement à un organisme acceptée (#215) ; la cible est le compte, le détail l'organisme. */
    RATTACHEMENT_ORGANISME,
    /** Demande de rattachement à un organisme refusée (#215) : le compte est désactivé. */
    REFUS_RATTACHEMENT_ORGANISME,
    /** Compte retiré de l'équipe d'un organisme (#215) : il est désactivé, ses offres restent à l'organisme. */
    RETRAIT_EQUIPE_ORGANISME,
    /** Rôle d'un compte dans son organisme changé (#215) : « RECRUTEUR → ADMINISTRATEUR ». */
    CHANGEMENT_ROLE_ORGANISME,
    /** Deux organismes en double fusionnés (#215) ; la cible est l'organisme gardé, le détail ce qui a été rattaché. */
    FUSION_ORGANISMES
}
