package ept.edu.sn.alumni_backend.auth.dto;

import jakarta.validation.constraints.AssertTrue;
import ept.edu.sn.alumni_backend.statistiques.service.CodesPays;
import ept.edu.sn.alumni_backend.utilisateur.Genre;
import ept.edu.sn.alumni_backend.enums.Classe;
import ept.edu.sn.alumni_backend.enums.TypeRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreerCompteRequest(
    @NotBlank(message = "Le nom est obligatoire") @Size(max = 100) String nom,
    @NotBlank(message = "Le prénom est obligatoire") @Size(max = 100) String prenom,
    @Email(message = "Format d'email invalide") @NotBlank(message = "L'email est obligatoire") String email,
    @NotNull(message = "Le rôle est obligatoire") TypeRole role,
    @Min(value = 1975, message = "Année d'entrée invalide") @Max(value = 2200, message = "Année d'entrée invalide") Integer anneeEntree,
    @Size(max = 120) String filiere,
    @Min(value = 1975, message = "Année de sortie invalide") @Max(value = 2200, message = "Année de sortie invalide") Integer anneeSortie,
    /** Facultative ; seulement pour un compte étudiant. */
    Classe classe,
    @NotNull(message = "Le genre est obligatoire : indiquez F ou H.") Genre genre,
    /** Code ISO (SN) ou nom du pays (Sénégal), ramené au code à l'enregistrement. */
    @NotBlank(message = "La nationalité est obligatoire.") @Size(max = 60) String nationalite
) {
    /** Lu par la validation : un pays que CodesPays ne reconnaît pas est refusé. */
    @AssertTrue(message = "Nationalité inconnue : indiquez un pays, par exemple SN ou Sénégal.")
    public boolean isNationaliteConnue() {
        return nationalite == null || nationalite.isBlank() || CodesPays.normaliser(nationalite) != null;
    }

    /** Compte d'étudiant ou d'un autre membre sans année de sortie ni classe connues. */
    public CreerCompteRequest(String nom, String prenom, String email, TypeRole role, Integer anneeEntree, String filiere) {
        this(nom, prenom, email, role, anneeEntree, filiere, null, null, null, null);
    }
}