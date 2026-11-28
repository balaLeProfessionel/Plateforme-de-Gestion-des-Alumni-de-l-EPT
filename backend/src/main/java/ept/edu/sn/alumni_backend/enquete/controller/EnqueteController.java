package ept.edu.sn.alumni_backend.enquete.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ept.edu.sn.alumni_backend.enquete.dto.EnqueteARemplirResponse;
import ept.edu.sn.alumni_backend.enquete.dto.EnqueteResponse;
import ept.edu.sn.alumni_backend.enquete.dto.ReponsesRequest;
import ept.edu.sn.alumni_backend.enquete.service.ReponseEnqueteService;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Répondre à une enquête (#53) : réservé aux personnes invitées, contrôlé par le service. */
@RestController
@RequestMapping("/api/enquetes")
@Validated
@RequiredArgsConstructor
public class EnqueteController {
    private final ReponseEnqueteService reponseService;

    @GetMapping("/a-remplir")
    public List<EnqueteARemplirResponse> aRemplir(@AuthenticationPrincipal UtilisateurPrincipal principal) {
        return reponseService.aRemplir(principal);
    }

    @GetMapping("/{campagneId}")
    public EnqueteResponse obtenir(@PathVariable UUID campagneId, @AuthenticationPrincipal UtilisateurPrincipal principal) {
        return reponseService.obtenir(campagneId, principal);
    }

    @PutMapping("/{campagneId}/brouillon")
    public EnqueteResponse enregistrerBrouillon(@PathVariable UUID campagneId, @Valid @RequestBody ReponsesRequest requete,
            @AuthenticationPrincipal UtilisateurPrincipal principal) {
        return reponseService.enregistrerBrouillon(campagneId, requete, principal);
    }

    @PostMapping("/{campagneId}/soumettre")
    public EnqueteResponse soumettre(@PathVariable UUID campagneId, @Valid @RequestBody ReponsesRequest requete,
            @AuthenticationPrincipal UtilisateurPrincipal principal) {
        return reponseService.soumettre(campagneId, requete, principal);
    }
}
