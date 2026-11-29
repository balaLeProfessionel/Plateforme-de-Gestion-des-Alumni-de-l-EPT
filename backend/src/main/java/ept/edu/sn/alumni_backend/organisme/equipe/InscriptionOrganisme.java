package ept.edu.sn.alumni_backend.organisme.equipe;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import ept.edu.sn.alumni_backend.auth.exception.NomOrganismeManquantException;
import ept.edu.sn.alumni_backend.enums.StatutCompte;
import ept.edu.sn.alumni_backend.organisme.RoleOrganisme;
import ept.edu.sn.alumni_backend.organisme.entity.InvitationOrganisme;
import ept.edu.sn.alumni_backend.organisme.entity.Organisme;
import ept.edu.sn.alumni_backend.organisme.exception.ConflitEquipeOrganismeException;
import ept.edu.sn.alumni_backend.organisme.exception.OrganismeIntrouvableException;
import ept.edu.sn.alumni_backend.organisme.repository.OrganismeRepository;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import ept.edu.sn.alumni_backend.utilisateur.UtilisateurRepository;
import lombok.RequiredArgsConstructor;

/**
 * Rattache un compte organisme à l'inscription (#215), sans jamais créer de doublon :
 * <ol>
 *   <li>avec une invitation : il représente l'organisme tout de suite, avec le rôle choisi par l'invitant ;</li>
 *   <li>un organisme nouveau, ou existant mais sans aucun compte et pas encore validé : il en devient l'administrateur,
 *   l'administration de l'EPT valide l'inscription comme avant ;</li>
 *   <li>sinon (organisme déjà représenté ou déjà validé) : une demande, acceptée par un administrateur de l'organisme
 *   ou par l'EPT. D'ici là le compte n'est rattaché à rien et ne voit aucune donnée de l'organisme.</li>
 * </ol>
 * Un nom saisi qui correspond à un organisme connu (même nom, accents et forme juridique mis à part) vaut choix de cet
 * organisme.
 */
@Component
@RequiredArgsConstructor
public class InscriptionOrganisme {
    private final OrganismeRepository organismeRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final EquipeOrganismeService equipeService;

    public record Choix(UUID organismeId, String nomOrganisme, String jetonInvitation) {}

    public void rattacher(Utilisateur compte, Choix choix) {
        if (choix.jetonInvitation() != null && !choix.jetonInvitation().isBlank()) {
            InvitationOrganisme invitation = equipeService.consommer(choix.jetonInvitation(), compte.getEmail());
            compte.setOrganisme(invitation.getOrganisme());
            compte.setRoleOrganisme(invitation.getRole());
            return;
        }
        Organisme organisme = choix.organismeId() != null
            ? organismeRepository.findByIdForUpdate(choix.organismeId()).orElseThrow(OrganismeIntrouvableException::new)
            : existantDuMemeNom(choix.nomOrganisme()).orElse(null);
        if (organisme == null) {
            compte.setOrganisme(nouveau(choix.nomOrganisme(), compte));
            compte.setRoleOrganisme(RoleOrganisme.ADMINISTRATEUR);
            return;
        }
        if (organisme.isEtablissementEpt()) {
            throw new IllegalArgumentException("L'École polytechnique de Thiès ne se rejoint pas par un compte organisme.");
        }
        if (organisme.getStatutValidation() == StatutCompte.SUSPENDU) {
            throw new ConflitEquipeOrganismeException(
                "Cet organisme ne peut pas être rejoint pour l'instant. Contactez l'administration de l'EPT.");
        }
        boolean libre = organisme.getStatutValidation() != StatutCompte.ACTIF
            && !utilisateurRepository.existsByOrganismeIdOrOrganismeDemandeId(organisme.getId(), organisme.getId());
        if (libre) {
            compte.setOrganisme(organisme);
            compte.setRoleOrganisme(RoleOrganisme.ADMINISTRATEUR);
        } else {
            compte.setOrganismeDemande(organisme);
        }
    }

    private Optional<Organisme> existantDuMemeNom(String nom) {
        if (nom == null || nom.isBlank()) {
            throw new NomOrganismeManquantException("Le nom de l'organisme est obligatoire");
        }
        String cle = NomsOrganismes.cle(nom);
        return organismeRepository.findByNomIgnoreCase(nom.trim())
            .or(() -> cle.isEmpty() ? Optional.empty() : organismeRepository.findAll().stream()
                .filter(organisme -> cle.equals(NomsOrganismes.cle(organisme.getNom())))
                .findFirst());
    }

    private Organisme nouveau(String nom, Utilisateur compte) {
        Organisme organisme = new Organisme();
        organisme.setNom(nom.trim());
        organisme.setEmail(compte.getEmail());
        organisme.setTelephone(compte.getTelephone());
        organisme.setStatutValidation(StatutCompte.EN_ATTENTE);
        return organismeRepository.save(organisme);
    }
}
