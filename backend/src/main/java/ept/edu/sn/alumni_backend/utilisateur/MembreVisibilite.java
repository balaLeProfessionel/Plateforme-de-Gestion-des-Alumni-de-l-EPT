package ept.edu.sn.alumni_backend.utilisateur;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.jpa.domain.Specification;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import ept.edu.sn.alumni_backend.enums.StatutCompte;
import ept.edu.sn.alumni_backend.enums.TypeRole;

public final class MembreVisibilite {
    public static final Set<TypeRole> ROLES_PROFIL_PUBLIC = Set.copyOf(EnumSet.of(
        TypeRole.ETUDIANT,
        TypeRole.ALUMNI,
        TypeRole.PERSONNEL,
        TypeRole.VISITEUR
    ));
    public static final Set<TypeRole> ROLES_ANNUAIRE = Set.copyOf(EnumSet.of(
        TypeRole.ETUDIANT,
        TypeRole.ALUMNI,
        TypeRole.PERSONNEL,
        TypeRole.VISITEUR,
        TypeRole.ORGANISME
    ));

    private MembreVisibilite() {
    }

    public static Specification<Utilisateur> visibleDansAnnuaire() {
        return (racine, requete, cb) -> cb.and(
            cb.isTrue(racine.get("emailVerifie")),
            racine.get("statutCompte").in(StatutCompte.ACTIF, StatutCompte.EN_ATTENTE),
            racine.get("role").in(ROLES_ANNUAIRE),
            cb.or(
                cb.notEqual(racine.get("role"), TypeRole.ORGANISME),
                cb.and(cb.isNotNull(racine.get("organisme")), cb.not(cb.exists(representantPlusAncien(racine, requete, cb))))
            )
        );
    }

    /**
     * Plusieurs comptes représentent un même organisme (#215) : l'annuaire n'en montre qu'une carte, celle du plus
     * ancien compte visible.
     */
    private static Subquery<UUID> representantPlusAncien(Root<Utilisateur> racine, CriteriaQuery<?> requete, CriteriaBuilder cb) {
        Subquery<UUID> sousRequete = requete.subquery(UUID.class);
        Root<Utilisateur> autre = sousRequete.from(Utilisateur.class);
        Path<LocalDateTime> sienne = racine.get("dateCreation");
        Path<LocalDateTime> autreDate = autre.get("dateCreation");
        return sousRequete.select(autre.get("id")).where(
            cb.equal(autre.get("organisme"), racine.get("organisme")),
            cb.equal(autre.get("role"), TypeRole.ORGANISME),
            cb.isTrue(autre.get("emailVerifie")),
            autre.get("statutCompte").in(StatutCompte.ACTIF, StatutCompte.EN_ATTENTE),
            cb.or(
                cb.lessThan(autreDate, sienne),
                cb.and(cb.equal(autreDate, sienne), cb.lessThan(autre.<UUID>get("id"), racine.<UUID>get("id")))
            ));
    }

    /**
     * Diplômés trouvables sans compte. Un compte créé par l'administration et jamais ouvert en est exclu :
     * son titulaire n'a pas encore eu accès au réglage de retrait.
     */
    public static Specification<Utilisateur> trouvableSansCompte() {
        return (racine, requete, cb) -> cb.and(
            cb.isTrue(racine.get("emailVerifie")),
            cb.equal(racine.get("statutCompte"), StatutCompte.ACTIF),
            cb.equal(racine.get("role"), TypeRole.ALUMNI),
            cb.isTrue(racine.get("recherchePublique")),
            cb.isFalse(racine.get("doitChangerMotDePasse"))
        );
    }

    public static Specification<Utilisateur> profilPublicVisible() {
        return (racine, requete, cb) -> cb.and(
            cb.isTrue(racine.get("emailVerifie")),
            racine.get("statutCompte").in(StatutCompte.ACTIF, StatutCompte.EN_ATTENTE),
            racine.get("role").in(ROLES_PROFIL_PUBLIC)
        );
    }
}
