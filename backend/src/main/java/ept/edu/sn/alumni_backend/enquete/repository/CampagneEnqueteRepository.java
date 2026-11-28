package ept.edu.sn.alumni_backend.enquete.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import ept.edu.sn.alumni_backend.enquete.StatutCampagne;
import ept.edu.sn.alumni_backend.enquete.entity.CampagneEnquete;
import jakarta.persistence.LockModeType;

@Repository
public interface CampagneEnqueteRepository extends JpaRepository<CampagneEnquete, UUID> {

    @EntityGraph(attributePaths = "questionnaire")
    Page<CampagneEnquete> findByStatutIn(Collection<StatutCampagne> statuts, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select campagne from CampagneEnquete campagne where campagne.id = :id")
    Optional<CampagneEnquete> findByIdForUpdate(@Param("id") UUID id);

    boolean existsByQuestionnaireId(UUID questionnaireId);

    boolean existsByQuestionnaireIdAndStatutInAndIdNot(UUID questionnaireId, Collection<StatutCampagne> statuts, UUID id);

    List<CampagneEnquete> findByStatutAndDateOuvertureLessThanEqual(StatutCampagne statut, Instant date);

    List<CampagneEnquete> findByStatutAndDateClotureLessThanEqual(StatutCampagne statut, Instant date);

    List<CampagneEnquete> findByStatut(StatutCampagne statut);
}
