package ept.edu.sn.alumni_backend.enquete.entity;

import java.time.Instant;
import java.util.UUID;

import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

/**
 * Une personne ciblée par une campagne, créée à l'ouverture. Porte la règle « une réponse par personne et par
 * campagne » (unicité en base), sert au taux de réponse et aux relances. La réponse s'y rattache.
 */
@Entity
@Table(name = "invitations_enquete",
    uniqueConstraints = @UniqueConstraint(name = "uk_invitation_enquete", columnNames = {"campagne_id", "utilisateur_id"}),
    indexes = @Index(name = "ix_invitation_enquete_utilisateur", columnList = "utilisateur_id"))
@Getter
@Setter
public class InvitationEnquete {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "campagne_id", nullable = false)
    private CampagneEnquete campagne;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    private Utilisateur utilisateur;

    @Column(nullable = false, updatable = false)
    private Instant creeLe;

    @PrePersist
    void initialiserDate() {
        creeLe = Instant.now();
    }
}
