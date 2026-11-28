package ept.edu.sn.alumni_backend.enquete.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.BatchSize;

import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

/**
 * Questionnaire de la bibliothèque des enquêtes. Sections, questions et options forment un agrégat :
 * elles n'existent pas sans lui et sont enregistrées avec lui (cascade + orphanRemoval).
 * Un questionnaire utilisé par une campagne lancée est verrouillé : seuls ses textes changent encore.
 */
@Entity
@Table(name = "questionnaires_enquete",
    uniqueConstraints = @UniqueConstraint(name = "uk_questionnaire_enquete_code", columnNames = "code"))
@Getter
@Setter
public class Questionnaire {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 160)
    private String titre;

    @Column(length = 1000)
    private String description;

    /** Renseigné seulement pour un modèle fourni d'office (ex. INSERTION) ; sert à l'initialiseur idempotent. */
    @Column(length = 40)
    private String code;

    /** Modèle fourni par la plateforme : il ne se modifie ni ne se supprime, il se duplique. */
    @Column(nullable = false)
    private boolean modele = false;

    @Column(nullable = false)
    private boolean verrouille = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cree_par_id")
    private Utilisateur creePar;

    @OneToMany(mappedBy = "questionnaire", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordre")
    @BatchSize(size = 50)
    private List<SectionQuestionnaire> sections = new ArrayList<>();

    @Version
    private long version;

    @Column(nullable = false, updatable = false)
    private Instant creeLe;

    @Column(nullable = false)
    private Instant modifieLe;

    public void ajouterSection(SectionQuestionnaire section) {
        section.setQuestionnaire(this);
        section.setOrdre(sections.size());
        sections.add(section);
    }

    @PrePersist
    void initialiserDates() {
        creeLe = Instant.now();
        modifieLe = creeLe;
    }

    @PreUpdate
    void mettreAJourDateModification() {
        modifieLe = Instant.now();
    }
}
