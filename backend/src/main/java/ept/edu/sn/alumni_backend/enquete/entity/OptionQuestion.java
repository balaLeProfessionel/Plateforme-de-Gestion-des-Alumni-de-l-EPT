package ept.edu.sn.alumni_backend.enquete.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Choix proposé par une question à choix unique ou multiple. */
@Entity
@Table(name = "options_question_enquete",
    indexes = @Index(name = "ix_option_question_enquete", columnList = "question_id"))
@Getter
@Setter
public class OptionQuestion {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private QuestionEnquete question;

    @Column(nullable = false, length = 200)
    private String libelle;

    @Column(nullable = false)
    private int ordre;
}
