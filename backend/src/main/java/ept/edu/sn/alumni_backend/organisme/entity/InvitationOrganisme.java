package ept.edu.sn.alumni_backend.organisme.entity;

import java.time.Instant;
import java.util.UUID;

import ept.edu.sn.alumni_backend.organisme.RoleOrganisme;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

/**
 * Invitation d'un collègue à représenter l'organisme (#215) : lien envoyé par e-mail, valable 7 jours, à usage unique,
 * réservé à l'adresse invitée. Seule l'empreinte SHA-256 du jeton est gardée : la base ne permet pas de l'utiliser.
 */
@Entity
@Getter
@Setter
@Table(name = "invitation_organisme",
    uniqueConstraints = @UniqueConstraint(name = "uk_invitation_organisme_empreinte", columnNames = "empreinte_jeton"),
    indexes = @Index(name = "ix_invitation_organisme_organisme", columnList = "organisme_id, email"))
public class InvitationOrganisme {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organisme_id", nullable = false)
    private Organisme organisme;

    @Column(nullable = false, length = 255)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RoleOrganisme role;

    @Column(name = "empreinte_jeton", nullable = false, length = 64)
    private String empreinteJeton;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invitee_par_id", nullable = false)
    private Utilisateur inviteePar;

    @Column(name = "creee_le", nullable = false)
    private Instant creeeLe;

    @Column(name = "expire_le", nullable = false)
    private Instant expireLe;

    @Column(name = "utilisee_le")
    private Instant utiliseeLe;

    @Column(name = "annulee_le")
    private Instant annuleeLe;

    @PrePersist
    void avantCreation() {
        if (creeeLe == null) creeeLe = Instant.now();
    }

    /** Encore utilisable : ni utilisée, ni annulée, ni expirée. */
    public boolean enCours(Instant maintenant) {
        return utiliseeLe == null && annuleeLe == null && maintenant.isBefore(expireLe);
    }
}
