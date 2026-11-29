package ept.edu.sn.alumni_backend.organisme.controller;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ept.edu.sn.alumni_backend.organisme.dto.EquipeOrganismeResponse;
import ept.edu.sn.alumni_backend.organisme.dto.InvitationRequest;
import ept.edu.sn.alumni_backend.organisme.dto.RattachementResponse;
import ept.edu.sn.alumni_backend.organisme.dto.RoleOrganismeRequest;
import ept.edu.sn.alumni_backend.organisme.equipe.EquipeOrganismeService;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Équipe de l'organisme du compte connecté (#215). Les règles (administrateur, dernier administrateur) sont dans le service. */
@RestController
@Validated
@RequestMapping("/api/organisme")
@RequiredArgsConstructor
public class EquipeOrganismeController {
    private final EquipeOrganismeService equipeService;

    @GetMapping("/me/rattachement")
    public RattachementResponse monRattachement(@AuthenticationPrincipal UtilisateurPrincipal principal) {
        return equipeService.monRattachement(principal);
    }

    @GetMapping("/equipe")
    public EquipeOrganismeResponse equipe(@AuthenticationPrincipal UtilisateurPrincipal principal) {
        return equipeService.equipe(principal);
    }

    @PostMapping("/equipe/invitations")
    public ResponseEntity<EquipeOrganismeResponse.Invitation> inviter(@AuthenticationPrincipal UtilisateurPrincipal principal,
                                                                      @Valid @RequestBody InvitationRequest requete) {
        EquipeOrganismeResponse.Invitation invitation = equipeService.inviter(principal, requete.email(), requete.role());
        return ResponseEntity.created(URI.create("/api/organisme/equipe/invitations/" + invitation.id())).body(invitation);
    }

    @DeleteMapping("/equipe/invitations/{id}")
    public ResponseEntity<Void> annulerInvitation(@AuthenticationPrincipal UtilisateurPrincipal principal, @PathVariable UUID id) {
        equipeService.annulerInvitation(principal, id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/equipe/demandes/{id}/accepter")
    public ResponseEntity<Void> accepter(@AuthenticationPrincipal UtilisateurPrincipal principal, @PathVariable UUID id,
                                         @Valid @RequestBody(required = false) RoleOrganismeRequest requete) {
        equipeService.accepterDemande(principal, id, requete == null ? null : requete.role());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/equipe/demandes/{id}/refuser")
    public ResponseEntity<Void> refuser(@AuthenticationPrincipal UtilisateurPrincipal principal, @PathVariable UUID id) {
        equipeService.refuserDemande(principal, id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/equipe/membres/{id}/role")
    public ResponseEntity<Void> changerRole(@AuthenticationPrincipal UtilisateurPrincipal principal, @PathVariable UUID id,
                                            @Valid @RequestBody RoleOrganismeRequest requete) {
        equipeService.changerRole(principal, id, requete.role());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/equipe/membres/{id}/retirer")
    public ResponseEntity<Void> retirer(@AuthenticationPrincipal UtilisateurPrincipal principal, @PathVariable UUID id) {
        equipeService.retirer(principal, id);
        return ResponseEntity.noContent().build();
    }
}
