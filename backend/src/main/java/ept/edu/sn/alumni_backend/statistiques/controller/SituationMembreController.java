package ept.edu.sn.alumni_backend.statistiques.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import ept.edu.sn.alumni_backend.statistiques.dto.SituationMembreRequest;
import ept.edu.sn.alumni_backend.statistiques.dto.SituationMembreResponse;
import ept.edu.sn.alumni_backend.statistiques.service.SituationMembreService;
import ept.edu.sn.alumni_backend.utilisateur.SituationActuelle;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Encart « Où en êtes-vous ? » : la situation du membre connecté, sa déclaration en un clic, son report. */
@RestController
@RequestMapping("/api/profil/me/situation")
@RequiredArgsConstructor
public class SituationMembreController {
    private final SituationMembreService service;

    @GetMapping
    public ResponseEntity<SituationMembreResponse> consulter(@AuthenticationPrincipal UtilisateurPrincipal principal) {
        return ResponseEntity.ok(service.consulter(principal.getUtilisateur()));
    }

    @PutMapping
    public ResponseEntity<SituationMembreResponse> declarer(@AuthenticationPrincipal UtilisateurPrincipal principal,
            @Valid @RequestBody SituationMembreRequest request) {
        return ResponseEntity.ok(service.declarer(principal.getUtilisateur(), SituationActuelle.valueOf(request.situation())));
    }

    @PostMapping("/report")
    public ResponseEntity<SituationMembreResponse> reporter(@AuthenticationPrincipal UtilisateurPrincipal principal) {
        return ResponseEntity.ok(service.reporter(principal.getUtilisateur()));
    }
}
