package ept.edu.sn.alumni_backend.statistiques.controller;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ept.edu.sn.alumni_backend.enums.TypeDiplome;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse;
import ept.edu.sn.alumni_backend.statistiques.service.StatistiquesInsertionService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

/** Statistiques d'insertion : administration et enseignants (SecurityConfig) ; le périmètre dépend du lecteur. */
@RestController
@RequestMapping("/api/statistiques")
@RequiredArgsConstructor
@Validated
public class StatistiquesController {
    private final StatistiquesInsertionService service;

    @GetMapping("/insertion")
    public ResponseEntity<StatistiquesInsertionResponse> insertion(
            @AuthenticationPrincipal UtilisateurPrincipal principal,
            @RequestParam(required = false) UUID filiere,
            @RequestParam(required = false) @Min(1950) @Max(2100) Integer promotion,
            @RequestParam(required = false) TypeDiplome diplome) {
        return ResponseEntity.ok(service.consulter(principal.getUtilisateur(), filiere, promotion, diplome));
    }
}
