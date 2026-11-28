package ept.edu.sn.alumni_backend.enquete.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import ept.edu.sn.alumni_backend.enquete.TypeRelance;
import ept.edu.sn.alumni_backend.enquete.entity.RelanceEnquete;

@Repository
public interface RelanceEnqueteRepository extends JpaRepository<RelanceEnquete, UUID> {

    boolean existsByCampagneIdAndType(UUID campagneId, TypeRelance type);

    Optional<RelanceEnquete> findFirstByCampagneIdAndTypeOrderByEnvoyeeLeDesc(UUID campagneId, TypeRelance type);

    List<RelanceEnquete> findByCampagneIdOrderByEnvoyeeLeDesc(UUID campagneId);

    void deleteByCampagneId(UUID campagneId);
}
