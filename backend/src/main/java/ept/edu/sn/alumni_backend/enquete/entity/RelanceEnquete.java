package ept.edu.sn.alumni_backend.enquete.entity;

import java.time.Instant;
import java.util.UUID;

import ept.edu.sn.alumni_backend.enquete.TypeRelance;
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
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Trace d'un envoi (annonce ou rappel) : empêche d'envoyer deux fois le même rappel et limite la relance manuelle. */
@Entity
@Table(name = "relances_enquete", indexes = @Index(name = "ix_relance_enquete_campagne", columnList = "campagne_id"))
@Getter
@Setter
public class RelanceEnquete {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "campagne_id", nullable = false)
    private CampagneEnquete campagne;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private TypeRelance type;

    @Column(nullable = false)
    private int nombreDestinataires;

    @Column(nullable = false)
    private Instant envoyeeLe;

    /** Administrateur à l'origine d'une relance manuelle ; vide pour les envois automatiques. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "envoyee_par_id")
    private Utilisateur envoyeePar;
}
