package ept.edu.sn.alumni_backend.enquete.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.BatchSize;

import ept.edu.sn.alumni_backend.enquete.StatutReponse;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

/**
 * Réponse d'une personne invitée (#53). EN_COURS tant qu'elle remplit (brouillon enregistré sur le serveur),
 * SOUMISE ensuite : elle ne change plus. Une seule par invitation (unicité en base).
 */
@Entity
@Table(name = "reponses_enquete",
    uniqueConstraints = @UniqueConstraint(name = "uk_reponse_enquete_invitation", columnNames = "invitation_id"))
@Getter
@Setter
public class ReponseEnquete {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invitation_id", nullable = false)
    private InvitationEnquete invitation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private StatutReponse statut = StatutReponse.EN_COURS;

    @OneToMany(mappedBy = "reponse", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 50)
    private List<ReponseQuestion> reponses = new ArrayList<>();

    @Column(nullable = false, updatable = false)
    private Instant commenceeLe;

    @Column(nullable = false)
    private Instant modifieeLe;

    private Instant soumiseLe;

    @PrePersist
    void initialiserDates() {
        commenceeLe = Instant.now();
        modifieeLe = commenceeLe;
    }

    @PreUpdate
    void mettreAJourDateModification() {
        modifieeLe = Instant.now();
    }
}
