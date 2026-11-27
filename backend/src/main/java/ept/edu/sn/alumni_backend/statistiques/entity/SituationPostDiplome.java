package ept.edu.sn.alumni_backend.statistiques.entity;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import ept.edu.sn.alumni_backend.statistiques.SourceSituation;
import ept.edu.sn.alumni_backend.utilisateur.SituationActuelle;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Une situation déclarée par un diplômé, à une date (ALU-16). Les lignes ne sont jamais modifiées : la suite des
 * déclarations forme l'historique ; utilisateur.situationActuelle garde la dernière.
 */
@Entity
@Table(name = "situation_post_diplome",
    indexes = @Index(name = "ix_situation_post_diplome_utilisateur", columnList = "utilisateur_id, declaree_le"))
@Getter
@NoArgsConstructor
public class SituationPostDiplome {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Données personnelles du membre : supprimées avec son compte (seul cas de cascade, voulu). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "utilisateur_id", nullable = false, foreignKey = @ForeignKey(name = "fk_situation_post_diplome_utilisateur"))
    private Utilisateur utilisateur;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SituationActuelle situation;

    @Column(name = "declaree_le", nullable = false)
    private Instant declareeLe;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SourceSituation source;

    public SituationPostDiplome(Utilisateur utilisateur, SituationActuelle situation, SourceSituation source) {
        this.utilisateur = utilisateur;
        this.situation = situation;
        this.source = source;
    }

    @PrePersist
    void dater() {
        if (declareeLe == null) {
            declareeLe = Instant.now();
        }
    }
}
