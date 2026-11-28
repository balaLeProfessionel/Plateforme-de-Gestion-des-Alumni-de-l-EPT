package ept.edu.sn.alumni_backend.enquete.dto;

import java.util.Set;
import java.util.UUID;

import ept.edu.sn.alumni_backend.enums.Classe;
import ept.edu.sn.alumni_backend.enums.TypeRole;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Population d'une campagne : un ou plusieurs rôles, puis des filtres facultatifs. La filière vaut pour tous ;
 * la promotion (année de sortie) ne filtre que les alumni, la classe que les étudiants. Un filtre vide n'exclut personne.
 */
public record CiblageRequest(
    @NotEmpty(message = "Choisissez au moins un public : alumni, étudiants ou personnel")
    Set<@NotNull TypeRole> roles,

    @Size(max = 50) Set<@NotNull UUID> filiereIds,

    @Size(max = 80) Set<@NotNull @Min(1950) @Max(2100) Integer> promotions,

    @Size(max = 20) Set<@NotNull Classe> classes
) {
    public static final Set<TypeRole> ROLES_CIBLABLES = Set.of(TypeRole.ALUMNI, TypeRole.ETUDIANT, TypeRole.PERSONNEL);

    @AssertTrue(message = "Une enquête s'adresse aux alumni, aux étudiants ou au personnel")
    public boolean isRolesCiblables() {
        return roles == null || ROLES_CIBLABLES.containsAll(roles);
    }

    public Set<UUID> filiereIdsOuVide() {
        return filiereIds == null ? Set.of() : filiereIds;
    }

    public Set<Integer> promotionsOuVide() {
        return promotions == null ? Set.of() : promotions;
    }

    public Set<Classe> classesOuVide() {
        return classes == null ? Set.of() : classes;
    }
}
