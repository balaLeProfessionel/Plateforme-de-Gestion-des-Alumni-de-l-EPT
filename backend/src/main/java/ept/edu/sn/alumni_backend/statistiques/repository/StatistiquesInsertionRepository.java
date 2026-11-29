package ept.edu.sn.alumni_backend.statistiques.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import ept.edu.sn.alumni_backend.enums.TypeDiplome;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;

/** Lectures des statistiques : deux requêtes à plat, l'agrégation se fait en mémoire dans le service. */
public interface StatistiquesInsertionRepository extends Repository<Utilisateur, UUID> {

    /** Diplômés non suspendus, filtrés par promotion et diplôme (null = tous). */
    @Query("""
        select new ept.edu.sn.alumni_backend.statistiques.repository.LigneDiplome(
            u.id, f.id, f.nom, u.diplome, u.anneeSortie, u.situationActuelle, u.paysResidence, u.genre, u.nationalite)
        from Utilisateur u left join u.filiere f
        where u.role = ept.edu.sn.alumni_backend.enums.TypeRole.ALUMNI
          and u.statutCompte <> ept.edu.sn.alumni_backend.enums.StatutCompte.SUSPENDU
          and (:promotion is null or u.anneeSortie = :promotion)
          and (:diplome is null or u.diplome = :diplome)
        """)
    List<LigneDiplome> diplomes(@Param("promotion") Integer promotion, @Param("diplome") TypeDiplome diplome);

    /** Étudiants non suspendus, pour la répartition par nationalité (promotion et diplôme ne s'appliquent pas). */
    @Query("""
        select new ept.edu.sn.alumni_backend.statistiques.repository.LigneNationalite(f.id, u.nationalite)
        from Utilisateur u left join u.filiere f
        where u.role = ept.edu.sn.alumni_backend.enums.TypeRole.ETUDIANT
          and u.statutCompte <> ept.edu.sn.alumni_backend.enums.StatutCompte.SUSPENDU
        """)
    List<LigneNationalite> etudiants();

    /** Expériences hors stage de tous les diplômés, avec leur organisme. */
    @Query("""
        select new ept.edu.sn.alumni_backend.statistiques.repository.LigneEmploi(
            e.utilisateur.id, e.dateDebut, e.dateFin, o.id, o.nom, o.secteur, o.pays, e.typeContrat, o.typeOrganisme)
        from ExperienceProfessionelle e join e.organisme o
        where e.estStage = false and e.utilisateur.role = ept.edu.sn.alumni_backend.enums.TypeRole.ALUMNI
        """)
    List<LigneEmploi> emplois();
}
