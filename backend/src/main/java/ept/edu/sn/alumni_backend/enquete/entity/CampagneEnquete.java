package ept.edu.sn.alumni_backend.enquete.entity;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.hibernate.annotations.BatchSize;

import ept.edu.sn.alumni_backend.enquete.StatutCampagne;
import ept.edu.sn.alumni_backend.enums.Classe;
import ept.edu.sn.alumni_backend.enums.TypeRole;
import ept.edu.sn.alumni_backend.filiere.entity.Filiere;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

/**
 * Campagne d'enquête (#51) : un questionnaire envoyé à une population ciblée pendant une période.
 * La population est figée à l'ouverture sous forme d'invitations (une par personne).
 */
@Entity
@Table(name = "campagnes_enquete", indexes = {
    @Index(name = "ix_campagne_enquete_statut", columnList = "statut"),
    @Index(name = "ix_campagne_enquete_questionnaire", columnList = "questionnaire_id")})
@Getter
@Setter
public class CampagneEnquete {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 160)
    private String titre;

    /** Texte d'introduction montré aux répondants. */
    @Column(length = 1000)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "questionnaire_id", nullable = false)
    private Questionnaire questionnaire;

    @Column(nullable = false)
    private Instant dateOuverture;

    @Column(nullable = false)
    private Instant dateCloture;

    /** Figé au lancement : l'API ne révèle alors jamais qui a répondu quoi. */
    @Column(nullable = false)
    private boolean anonyme;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutCampagne statut = StatutCampagne.BROUILLON;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "campagne_enquete_role", joinColumns = @JoinColumn(name = "campagne_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    @BatchSize(size = 50)
    private Set<TypeRole> roles = new HashSet<>();

    /** Vide : toutes les filières. */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "campagne_enquete_filiere", joinColumns = @JoinColumn(name = "campagne_id"),
        inverseJoinColumns = @JoinColumn(name = "filiere_id"))
    @BatchSize(size = 50)
    private Set<Filiere> filieres = new HashSet<>();

    /** Années de sortie des alumni ciblés ; vide : toutes les promotions. */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "campagne_enquete_promotion", joinColumns = @JoinColumn(name = "campagne_id"))
    @Column(name = "annee", nullable = false)
    @BatchSize(size = 50)
    private Set<Integer> promotions = new HashSet<>();

    /** Classes des étudiants ciblés ; vide : toutes les classes. */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "campagne_enquete_classe", joinColumns = @JoinColumn(name = "campagne_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "classe", nullable = false, length = 12)
    @BatchSize(size = 50)
    private Set<Classe> classes = new HashSet<>();

    /** Nombre d'invitations créées à l'ouverture : dénominateur du taux de réponse. */
    @Column(nullable = false)
    private int nombreInvites;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cree_par_id")
    private Utilisateur creePar;

    @Version
    private long version;

    @Column(nullable = false, updatable = false)
    private Instant creeLe;

    @Column(nullable = false)
    private Instant modifieLe;

    private Instant ouverteLe;
    private Instant clotureeLe;
    private Instant archiveeLe;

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
