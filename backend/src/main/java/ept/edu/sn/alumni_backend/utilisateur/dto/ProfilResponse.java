package ept.edu.sn.alumni_backend.utilisateur.dto;

import java.time.LocalDate;
import java.util.UUID;

public record ProfilResponse(
    UUID id,
    String nom,
    String prenom,
    String email,
    String role,
    String statutCompte,
    String bio,
    String villeResidence,
    String posteActuel,
    String lienLinkedin,
    String lienPortfolio,
    String urlPhoto,
    String telephone,
    LocalDate dateNaissance,
    String filiere,
    String classe,
    Integer anneeSortie,
    boolean recherchePublique,
    String situationActuelle,
    String paysResidence,
    /** Visible de son seul titulaire : absent du profil public. */
    String genre,
    /** Comme le genre : visible de son seul titulaire. */
    String nationalite
) {}
