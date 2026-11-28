package ept.edu.sn.alumni_backend.enquete.controller;

import java.net.URI;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ept.edu.sn.alumni_backend.annuaire.dto.PageResponse;
import ept.edu.sn.alumni_backend.enquete.dto.CampagneRequest;
import ept.edu.sn.alumni_backend.enquete.dto.CampagneResponse;
import ept.edu.sn.alumni_backend.enquete.dto.CiblageRequest;
import ept.edu.sn.alumni_backend.enquete.dto.ResumeCampagneResponse;
import ept.edu.sn.alumni_backend.enquete.service.CampagneService;
import ept.edu.sn.alumni_backend.enquete.service.RelancesEnqueteService;
import ept.edu.sn.alumni_backend.enquete.service.ResultatsEnqueteService;
import ept.edu.sn.alumni_backend.enquete.dto.ResultatsCampagneResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

/** Campagnes d'enquête (#51, #54) ; la permission GERER_ENQUETES est exigée par SecurityConfig. */
@RestController
@RequestMapping("/api/admin/enquetes/campagnes")
@Validated
@RequiredArgsConstructor
public class AdminCampagneController {
    private static final String BASE = "/api/admin/enquetes/campagnes/";

    private final CampagneService campagneService;
    private final RelancesEnqueteService relances;
    private final ResultatsEnqueteService resultats;

    @GetMapping
    public PageResponse<ResumeCampagneResponse> lister(@RequestParam(defaultValue = "false") boolean archivees,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(48) int taille) {
        return campagneService.lister(archivees, page, taille);
    }

    @GetMapping("/{id}")
    public CampagneResponse obtenir(@PathVariable UUID id) {
        return campagneService.obtenir(id);
    }

    /** Nombre de membres actifs correspondant à une population, pendant la saisie du ciblage. */
    @PostMapping("/population")
    public Map<String, Long> compterPopulation(@Valid @RequestBody CiblageRequest ciblage) {
        return Map.of("nombre", campagneService.compterPopulation(ciblage));
    }

    @PostMapping
    public ResponseEntity<CampagneResponse> creer(@Valid @RequestBody CampagneRequest request,
            @AuthenticationPrincipal UtilisateurPrincipal principal) {
        CampagneResponse response = campagneService.creer(request, principal);
        return ResponseEntity.created(URI.create(BASE + response.id())).body(response);
    }

    @PutMapping("/{id}")
    public CampagneResponse modifier(@PathVariable UUID id, @Valid @RequestBody CampagneRequest request) {
        return campagneService.modifier(id, request);
    }

    @PatchMapping("/{id}/programmer")
    public CampagneResponse programmer(@PathVariable UUID id) {
        return campagneService.programmer(id);
    }

    @PatchMapping("/{id}/brouillon")
    public CampagneResponse revenirAuBrouillon(@PathVariable UUID id) {
        return campagneService.revenirAuBrouillon(id);
    }

    @PatchMapping("/{id}/cloturer")
    public CampagneResponse cloturer(@PathVariable UUID id) {
        return campagneService.cloturer(id);
    }

    @PatchMapping("/{id}/archiver")
    public CampagneResponse archiver(@PathVariable UUID id) {
        return campagneService.archiver(id);
    }

    @PostMapping("/{id}/relancer")
    public Map<String, Integer> relancer(@PathVariable UUID id, @AuthenticationPrincipal UtilisateurPrincipal principal) {
        return Map.of("nombreDestinataires", relances.relancerMaintenant(id, principal));
    }

    @GetMapping("/{id}/resultats")
    public ResultatsCampagneResponse resultats(@PathVariable UUID id) {
        return resultats.resultats(id);
    }

    @GetMapping("/{id}/export")
    public ResponseEntity<byte[]> exporter(@PathVariable UUID id) {
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"enquete-" + id + ".csv\"")
            .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
            .body(resultats.exporterCsv(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimer(@PathVariable UUID id) {
        campagneService.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
