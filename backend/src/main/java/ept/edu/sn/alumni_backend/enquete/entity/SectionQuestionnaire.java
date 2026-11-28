package ept.edu.sn.alumni_backend.enquete.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.BatchSize;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Une page du questionnaire. */
@Entity
@Table(name = "sections_questionnaire_enquete",
    indexes = @Index(name = "ix_section_questionnaire_enquete", columnList = "questionnaire_id"))
@Getter
@Setter
public class SectionQuestionnaire {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "questionnaire_id", nullable = false)
    private Questionnaire questionnaire;

    @Column(nullable = false, length = 160)
    private String titre;

    @Column(length = 500)
    private String description;

    /** Position dans le questionnaire ; pas d'unicité en base (Hibernate insère avant de supprimer). */
    @Column(nullable = false)
    private int ordre;

    @OneToMany(mappedBy = "section", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordre")
    @BatchSize(size = 50)
    private List<QuestionEnquete> questions = new ArrayList<>();

    public void ajouterQuestion(QuestionEnquete question) {
        question.setSection(this);
        question.setOrdre(questions.size());
        questions.add(question);
    }
}
