package ept.edu.sn.alumni_backend.enquete.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import ept.edu.sn.alumni_backend.enquete.entity.Questionnaire;

@Repository
public interface QuestionnaireRepository extends JpaRepository<Questionnaire, UUID> {
    boolean existsByCode(String code);
}
