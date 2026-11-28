package ept.edu.sn.alumni_backend.enquete.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import ept.edu.sn.alumni_backend.enquete.StatutCampagne;
import ept.edu.sn.alumni_backend.enquete.entity.InvitationEnquete;
import jakarta.persistence.LockModeType;

@Repository
public interface InvitationEnqueteRepository extends JpaRepository<InvitationEnquete, UUID> {

    @EntityGraph(attributePaths = "campagne")
    Optional<InvitationEnquete> findByCampagneIdAndUtilisateurId(UUID campagneId, UUID utilisateurId);

    /** Verrou de la ligne : deux soumissions simultanées de la même personne ne créent qu'une réponse. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select invitation from InvitationEnquete invitation where invitation.id = :id")
    Optional<InvitationEnquete> findByIdForUpdate(@Param("id") UUID id);

    /** Personnes invitées qui n'ont pas encore soumis : destinataires des rappels. */
    @Query("""
        select invitation from InvitationEnquete invitation join fetch invitation.utilisateur
        where invitation.campagne.id = :campagneId
          and not exists (select reponse.id from ReponseEnquete reponse
                          where reponse.invitation = invitation
                            and reponse.statut = ept.edu.sn.alumni_backend.enquete.StatutReponse.SOUMISE)
        """)
    List<InvitationEnquete> findNonRepondants(@Param("campagneId") UUID campagneId);

    @Query("select invitation from InvitationEnquete invitation join fetch invitation.utilisateur where invitation.campagne.id = :campagneId")
    List<InvitationEnquete> findAvecUtilisateurParCampagne(@Param("campagneId") UUID campagneId);

    /** Enquêtes ouvertes qu'une personne n'a pas encore soumises (bandeau de l'accueil). */
    @Query("""
        select invitation from InvitationEnquete invitation join fetch invitation.campagne campagne
        where invitation.utilisateur.id = :utilisateurId and campagne.statut = :statut
          and not exists (select reponse.id from ReponseEnquete reponse
                          where reponse.invitation = invitation
                            and reponse.statut = ept.edu.sn.alumni_backend.enquete.StatutReponse.SOUMISE)
        order by campagne.dateCloture
        """)
    List<InvitationEnquete> findARemplir(@Param("utilisateurId") UUID utilisateurId, @Param("statut") StatutCampagne statut);

    long countByCampagneId(UUID campagneId);

    void deleteByCampagneId(UUID campagneId);
}
