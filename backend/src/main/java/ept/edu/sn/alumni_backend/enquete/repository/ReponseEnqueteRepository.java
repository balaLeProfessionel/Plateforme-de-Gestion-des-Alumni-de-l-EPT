package ept.edu.sn.alumni_backend.enquete.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import ept.edu.sn.alumni_backend.enquete.StatutReponse;
import ept.edu.sn.alumni_backend.enquete.entity.ReponseEnquete;

@Repository
public interface ReponseEnqueteRepository extends JpaRepository<ReponseEnquete, UUID> {

    Optional<ReponseEnquete> findByInvitationId(UUID invitationId);

    List<ReponseEnquete> findByInvitationIdIn(Collection<UUID> invitationIds);

    long countByInvitationCampagneIdAndStatut(UUID campagneId, StatutReponse statut);

    /** Réponses soumises d'une campagne, dans l'ordre de soumission (résultats et export). */
    @EntityGraph(attributePaths = {"invitation", "invitation.utilisateur", "invitation.utilisateur.filiere"})
    List<ReponseEnquete> findByInvitationCampagneIdAndStatutOrderBySoumiseLe(UUID campagneId, StatutReponse statut);

    /** Nombre de réponses soumises par campagne, pour une page de campagnes (une seule requête). */
    @Query("""
        select reponse.invitation.campagne.id as campagneId, count(reponse.id) as nombre
        from ReponseEnquete reponse
        where reponse.invitation.campagne.id in :campagneIds and reponse.statut = :statut
        group by reponse.invitation.campagne.id
        """)
    List<NombreParCampagne> compterParCampagnes(@Param("campagneIds") Collection<UUID> campagneIds,
                                                @Param("statut") StatutReponse statut);

    interface NombreParCampagne {
        UUID getCampagneId();
        Long getNombre();
    }
}
