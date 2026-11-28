package ept.edu.sn.alumni_backend.statistiques.controller;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ept.edu.sn.alumni_backend.enums.TypeDiplome;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import ept.edu.sn.alumni_backend.statistiques.dto.ExportPdfRequest;
import ept.edu.sn.alumni_backend.statistiques.dto.StatistiquesInsertionResponse;
import ept.edu.sn.alumni_backend.statistiques.service.ExportStatistiquesService;
import ept.edu.sn.alumni_backend.statistiques.service.ExportStatistiquesService.Fichier;
import ept.edu.sn.alumni_backend.statistiques.service.StatistiquesInsertionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

/** Statistiques d'insertion : administration et enseignants (SecurityConfig) ; le périmètre dépend du lecteur. */
@RestController
@RequestMapping("/api/statistiques")
@RequiredArgsConstructor
@Validated
public class StatistiquesController {
    private static final MediaType EXCEL = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final StatistiquesInsertionService service;
    private final ExportStatistiquesService exports;

    @GetMapping("/insertion")
    public ResponseEntity<StatistiquesInsertionResponse> insertion(
            @AuthenticationPrincipal UtilisateurPrincipal principal,
            @RequestParam(required = false) UUID filiere,
            @RequestParam(required = false) @Min(1950) @Max(2100) Integer promotion,
            @RequestParam(required = false) TypeDiplome diplome) {
        return ResponseEntity.ok(service.consulter(principal.getUtilisateur(), filiere, promotion, diplome));
    }

    /** Classeur Excel des statistiques pour ces filtres (administration). */
    @GetMapping("/insertion/export.xlsx")
    public ResponseEntity<byte[]> exporterExcel(
            @AuthenticationPrincipal UtilisateurPrincipal principal,
            @RequestParam(required = false) UUID filiere,
            @RequestParam(required = false) @Min(1950) @Max(2100) Integer promotion,
            @RequestParam(required = false) TypeDiplome diplome) {
        return telecharger(exports.excel(principal.getUtilisateur(), filiere, promotion, diplome), EXCEL);
    }

    /** Rapport PDF : les chiffres du serveur et les graphiques dessinés par le navigateur (administration). */
    @PostMapping("/insertion/export.pdf")
    public ResponseEntity<byte[]> exporterPdf(@AuthenticationPrincipal UtilisateurPrincipal principal,
            @Valid @RequestBody ExportPdfRequest demande) {
        return telecharger(exports.pdf(principal.getUtilisateur(), demande), MediaType.APPLICATION_PDF);
    }

    private static ResponseEntity<byte[]> telecharger(Fichier fichier, MediaType type) {
        return ResponseEntity.ok()
            .contentType(type)
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fichier.nom(), StandardCharsets.UTF_8).build().toString())
            .body(fichier.contenu());
    }
}
