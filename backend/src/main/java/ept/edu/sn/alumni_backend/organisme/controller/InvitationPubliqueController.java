package ept.edu.sn.alumni_backend.organisme.controller;

import java.util.List;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ept.edu.sn.alumni_backend.organisme.dto.ApercuInvitationResponse;
import ept.edu.sn.alumni_backend.organisme.dto.OrganismeRechercheResponse;
import ept.edu.sn.alumni_backend.organisme.equipe.EquipeOrganismeService;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/**
 * Ce que l'inscription d'un compte organisme lit avant toute connexion (#215) : l'aperçu d'une invitation et les
 * organismes existants à rejoindre (nom seulement).
 */
@RestController
@Validated
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class InvitationPubliqueController {
    private final EquipeOrganismeService equipeService;

    @GetMapping("/invitations-organisme/{jeton}")
    public ApercuInvitationResponse apercu(@PathVariable String jeton) {
        return equipeService.apercu(jeton);
    }

    @GetMapping("/organismes")
    public List<OrganismeRechercheResponse> organismesARejoindre(@RequestParam(defaultValue = "") @Size(max = 100) String q) {
        return equipeService.organismesARejoindre(q);
    }
}
