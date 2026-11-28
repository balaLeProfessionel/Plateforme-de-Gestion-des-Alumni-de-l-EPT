package ept.edu.sn.alumni_backend.enquete.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.hibernate.annotations.BatchSize;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

/**
 * Valeur donnée à une question. Selon le type : texte (texte court ou long), nombre (nombre ou échelle 1 à 5),
 * date, ou options cochées (choix unique : une seule ; choix multiple : plusieurs).
 */
@Entity
@Table(name = "reponses_question_enquete",
    uniqueConstraints = @UniqueConstraint(name = "uk_reponse_question_enquete", columnNames = {"reponse_id", "question_id"}),
    indexes = @Index(name = "ix_reponse_question_enquete_question", columnList = "question_id"))
@Getter
@Setter
public class ReponseQuestion {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reponse_id", nullable = false)
    private ReponseEnquete reponse;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private QuestionEnquete question;

    @Column(length = 4000)
    private String texte;

    @Column(precision = 15, scale = 2)
    private BigDecimal nombre;

    private LocalDate date;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "reponse_question_option_enquete", joinColumns = @JoinColumn(name = "reponse_question_id"),
        inverseJoinColumns = @JoinColumn(name = "option_id"))
    @BatchSize(size = 50)
    private Set<OptionQuestion> options = new HashSet<>();
}
