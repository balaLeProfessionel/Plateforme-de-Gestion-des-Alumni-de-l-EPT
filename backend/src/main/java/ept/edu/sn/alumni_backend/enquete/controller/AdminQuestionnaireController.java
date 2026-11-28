package ept.edu.sn.alumni_backend.enquete.controller;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ept.edu.sn.alumni_backend.annuaire.dto.PageResponse;
import ept.edu.sn.alumni_backend.enquete.dto.QuestionnaireRequest;
import ept.edu.sn.alumni_backend.enquete.dto.QuestionnaireResponse;
import ept.edu.sn.alumni_backend.enquete.dto.ResumeQuestionnaireResponse;
import ept.edu.sn.alumni_backend.enquete.service.QuestionnaireService;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

/** Bibliothèque des questionnaires (#52) ; la permission GERER_ENQUETES est exigée par SecurityConfig. */
@RestController
@RequestMapping("/api/admin/enquetes/questionnaires")
@Validated
@RequiredArgsConstructor
public class AdminQuestionnaireController {
    private static final String BASE = "/api/admin/enquetes/questionnaires/";

    private final QuestionnaireService questionnaireService;

    @GetMapping
    public PageResponse<ResumeQuestionnaireResponse> lister(@RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(48) int taille) {
        return questionnaireService.lister(page, taille);
    }

    @GetMapping("/{id}")
    public QuestionnaireResponse obtenir(@PathVariable UUID id) {
        return questionnaireService.obtenir(id);
    }

    @PostMapping
    public ResponseEntity<QuestionnaireResponse> creer(@Valid @RequestBody QuestionnaireRequest request,
            @AuthenticationPrincipal UtilisateurPrincipal principal) {
        QuestionnaireResponse response = questionnaireService.creer(request, principal);
        return ResponseEntity.created(URI.create(BASE + response.id())).body(response);
    }

    @PutMapping("/{id}")
    public QuestionnaireResponse modifier(@PathVariable UUID id, @Valid @RequestBody QuestionnaireRequest request) {
        return questionnaireService.modifier(id, request);
    }

    @PostMapping("/{id}/dupliquer")
    public ResponseEntity<QuestionnaireResponse> dupliquer(@PathVariable UUID id,
            @AuthenticationPrincipal UtilisateurPrincipal principal) {
        QuestionnaireResponse response = questionnaireService.dupliquer(id, principal);
        return ResponseEntity.created(URI.create(BASE + response.id())).body(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimer(@PathVariable UUID id) {
        questionnaireService.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
