package ept.edu.sn.alumni_backend.enquete.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.BatchSize;

import ept.edu.sn.alumni_backend.enquete.TypeQuestion;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

@Entity
@Table(name = "questions_enquete",
    indexes = @Index(name = "ix_question_enquete_section", columnList = "section_id"))
@Getter
@Setter
public class QuestionEnquete {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "section_id", nullable = false)
    private SectionQuestionnaire section;

    @Column(nullable = false, length = 300)
    private String libelle;

    /** Texte d'aide affiché sous la question. */
    @Column(length = 500)
    private String aide;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeQuestion type;

    @Column(nullable = false)
    private boolean obligatoire;

    @Column(nullable = false)
    private int ordre;

    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordre")
    @BatchSize(size = 50)
    private List<OptionQuestion> options = new ArrayList<>();

    public void ajouterOption(OptionQuestion option) {
        option.setQuestion(this);
        option.setOrdre(options.size());
        options.add(option);
    }
}
