package ept.edu.sn.alumni_backend.organisme.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ept.edu.sn.alumni_backend.organisme.entity.InvitationOrganisme;

public interface InvitationOrganismeRepository extends JpaRepository<InvitationOrganisme, UUID> {
    @EntityGraph(attributePaths = "organisme")
    Optional<InvitationOrganisme> findByEmpreinteJeton(String empreinteJeton);

    /** Invitations encore utilisables d'un organisme, les plus récentes d'abord. */
    @EntityGraph(attributePaths = "inviteePar")
    @Query("""
        select i from InvitationOrganisme i
        where i.organisme.id = :organisme and i.utiliseeLe is null and i.annuleeLe is null and i.expireLe > :maintenant
        order by i.creeeLe desc
        """)
    List<InvitationOrganisme> enCours(@Param("organisme") UUID organisme, @Param("maintenant") Instant maintenant);
}
