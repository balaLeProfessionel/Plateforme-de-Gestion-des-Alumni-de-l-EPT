package ept.edu.sn.alumni_backend.enquete.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import ept.edu.sn.alumni_backend.enquete.entity.CampagneEnquete;
import ept.edu.sn.alumni_backend.enums.Classe;
import ept.edu.sn.alumni_backend.enums.StatutCompte;
import ept.edu.sn.alumni_backend.enums.TypeRole;
import ept.edu.sn.alumni_backend.filiere.entity.Filiere;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import ept.edu.sn.alumni_backend.utilisateur.UtilisateurRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;

/**
 * Population ciblée par une campagne : comptes actifs à l'adresse vérifiée, dans les rôles choisis. La filière filtre
 * tout le monde ; la promotion (année de sortie) ne filtre que les alumni ; la classe, que les étudiants.
 */
@Component
@RequiredArgsConstructor
public class CiblageEnquete {
    private final UtilisateurRepository utilisateurRepository;

    public long compter(Set<TypeRole> roles, Set<UUID> filiereIds, Set<Integer> promotions, Set<Classe> classes) {
        return utilisateurRepository.count(specification(roles, filiereIds, promotions, classes));
    }

    public List<Utilisateur> population(CampagneEnquete campagne) {
        return utilisateurRepository.findAll(specification(campagne));
    }

    public long compter(CampagneEnquete campagne) {
        return utilisateurRepository.count(specification(campagne));
    }

    private static Specification<Utilisateur> specification(CampagneEnquete campagne) {
        return specification(campagne.getRoles(), campagne.getFilieres().stream().map(Filiere::getId).collect(java.util.stream.Collectors.toSet()),
            campagne.getPromotions(), campagne.getClasses());
    }

    static Specification<Utilisateur> specification(Set<TypeRole> roles, Set<UUID> filiereIds, Set<Integer> promotions,
                                                    Set<Classe> classes) {
        return (racine, requete, cb) -> {
            List<Predicate> parRole = new ArrayList<>();
            for (TypeRole role : roles) {
                Predicate estDuRole = cb.equal(racine.get("role"), role);
                if (role == TypeRole.ALUMNI && !promotions.isEmpty()) {
                    estDuRole = cb.and(estDuRole, racine.get("anneeSortie").in(promotions));
                } else if (role == TypeRole.ETUDIANT && !classes.isEmpty()) {
                    estDuRole = cb.and(estDuRole, racine.get("classe").in(classes));
                }
                parRole.add(estDuRole);
            }
            List<Predicate> conditions = new ArrayList<>(List.of(
                cb.isTrue(racine.get("emailVerifie")),
                cb.equal(racine.get("statutCompte"), StatutCompte.ACTIF),
                parRole.isEmpty() ? cb.disjunction() : cb.or(parRole.toArray(Predicate[]::new))));
            if (!filiereIds.isEmpty()) {
                conditions.add(racine.get("filiere").get("id").in(filiereIds));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }
}
