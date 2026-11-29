package ept.edu.sn.alumni_backend.organisme.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ept.edu.sn.alumni_backend.organisme.dto.DoublonOrganismesResponse;
import ept.edu.sn.alumni_backend.organisme.dto.FusionOrganismesRequest;
import ept.edu.sn.alumni_backend.organisme.dto.FusionOrganismesResponse;
import ept.edu.sn.alumni_backend.organisme.dto.OrganismeAdminResponse;
import ept.edu.sn.alumni_backend.organisme.dto.ResumeOrganismeResponse;
import ept.edu.sn.alumni_backend.organisme.fusion.FusionOrganismesService;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** Organismes vus par l'administration (#215) : recherche, comptes représentants, doublons et fusion. Droit Gérer les comptes. */
@RestController
@Validated
@RequestMapping("/api/admin/organismes")
@RequiredArgsConstructor
public class AdminOrganismeController {
    private final FusionOrganismesService fusionService;

    @GetMapping
    public List<ResumeOrganismeResponse> rechercher(@RequestParam(defaultValue = "") @Size(max = 100) String q) {
        return fusionService.rechercher(q);
    }

    @GetMapping("/doublons")
    public List<DoublonOrganismesResponse> doublons() {
        return fusionService.doublons();
    }

    @GetMapping("/{id}")
    public OrganismeAdminResponse fiche(@PathVariable UUID id) {
        return fusionService.fiche(id);
    }

    @PostMapping("/fusion")
    public FusionOrganismesResponse fusionner(@AuthenticationPrincipal UtilisateurPrincipal principal,
                                              @Valid @RequestBody FusionOrganismesRequest requete) {
        return fusionService.fusionner(requete.gardeId(), requete.doublonId(), principal);
    }
}
