package ept.edu.sn.alumni_backend.statistiques.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import ept.edu.sn.alumni_backend.statistiques.entity.SituationPostDiplome;

public interface SituationPostDiplomeRepository extends JpaRepository<SituationPostDiplome, UUID> {
    List<SituationPostDiplome> findByUtilisateur_IdOrderByDeclareeLeAsc(UUID utilisateurId);

    @Transactional
    void deleteByUtilisateur_Id(UUID utilisateurId);
}
