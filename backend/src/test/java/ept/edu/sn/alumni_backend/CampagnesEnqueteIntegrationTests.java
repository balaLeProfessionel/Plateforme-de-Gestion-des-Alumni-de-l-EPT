package ept.edu.sn.alumni_backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import ept.edu.sn.alumni_backend.admin.PermissionAdmin;
import ept.edu.sn.alumni_backend.enquete.TypeRelance;
import ept.edu.sn.alumni_backend.enquete.repository.CampagneEnqueteRepository;
import ept.edu.sn.alumni_backend.enquete.repository.InvitationEnqueteRepository;
import ept.edu.sn.alumni_backend.enquete.repository.QuestionnaireRepository;
import ept.edu.sn.alumni_backend.enquete.repository.RelanceEnqueteRepository;
import ept.edu.sn.alumni_backend.enquete.repository.ReponseEnqueteRepository;
import ept.edu.sn.alumni_backend.enquete.service.EcheancesEnquetesScheduler;
import ept.edu.sn.alumni_backend.enquete.service.RelancesEnqueteService;
import ept.edu.sn.alumni_backend.enums.Classe;
import ept.edu.sn.alumni_backend.enums.StatutCompte;
import ept.edu.sn.alumni_backend.enums.TypeRole;
import ept.edu.sn.alumni_backend.notification.NotificationRepository;
import ept.edu.sn.alumni_backend.notification.TypeNotification;
import ept.edu.sn.alumni_backend.security.JwtService;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import ept.edu.sn.alumni_backend.utilisateur.UtilisateurRepository;

/** Campagnes (#51), réponses (#53), rappels (#54) et résultats (#55) des enquêtes. */
@SpringBootTest
@AutoConfigureMockMvc
class CampagnesEnqueteIntegrationTests {
    private static final String QUESTIONNAIRES = "/api/admin/enquetes/questionnaires";
    private static final String CAMPAGNES = "/api/admin/enquetes/campagnes";
    /** Promotion propre à ces tests : la population ciblée ne contient que les comptes créés ici. */
    private static final int PROMOTION = 2091;

    private static final String QUESTIONNAIRE = """
        {"titre": "Insertion test", "sections": [
          {"titre": "Situation", "questions": [
            {"libelle": "Situation actuelle", "type": "CHOIX_UNIQUE", "obligatoire": true,
             "options": [{"libelle": "En emploi"}, {"libelle": "En recherche"}]},
            {"libelle": "Satisfaction", "type": "ECHELLE", "obligatoire": false, "options": []},
            {"libelle": "Commentaire", "type": "TEXTE_LONG", "obligatoire": false, "options": []}
          ]}]}
        """;

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private QuestionnaireRepository questionnaireRepository;
    @Autowired private CampagneEnqueteRepository campagneRepository;
    @Autowired private InvitationEnqueteRepository invitationRepository;
    @Autowired private ReponseEnqueteRepository reponseRepository;
    @Autowired private RelanceEnqueteRepository relanceRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private EcheancesEnquetesScheduler scheduler;
    @Autowired private RelancesEnqueteService relances;

    private final List<UUID> comptesCrees = new ArrayList<>();

    /** D'autres classes vident les comptes : retirer tout ce qui les référence. */
    @AfterEach
    void nettoyer() {
        reponseRepository.deleteAll();
        relanceRepository.deleteAll();
        invitationRepository.deleteAll();
        campagneRepository.deleteAll();
        questionnaireRepository.deleteAll(questionnaireRepository.findAll().stream().filter(q -> !q.isModele()).toList());
        notificationRepository.deleteAll(notificationRepository.findAll().stream()
            .filter(n -> comptesCrees.contains(n.getDestinataire().getId())).toList());
        utilisateurRepository.deleteAllById(comptesCrees);
    }

    @Test
    void programmerUneCampagneEchueLOuvreEtFigeSaPopulation() throws Exception {
        Utilisateur admin = gestionnaire();
        Utilisateur alumni1 = alumni(), alumni2 = alumni();
        Utilisateur autrePromo = creerCompte(TypeRole.ALUMNI);
        autrePromo.setAnneeSortie(2090);
        utilisateurRepository.saveAndFlush(autrePromo);
        Utilisateur inactif = alumni();
        inactif.setStatutCompte(StatutCompte.SUSPENDU);
        utilisateurRepository.saveAndFlush(inactif);
        String questionnaire = creerQuestionnaire(admin);

        envoyer(post(CAMPAGNES + "/population"), admin, ciblage()).andExpect(jsonPath("$.nombre").value(2));
        String id = creerCampagne(admin, questionnaire, Instant.now().minus(Duration.ofHours(1)), false);
        envoyer(get(CAMPAGNES + "/{id}", id), admin, null).andExpect(jsonPath("$.statut").value("BROUILLON"));

        envoyer(patch(CAMPAGNES + "/{id}/programmer", id), admin, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.statut").value("OUVERTE"))
            .andExpect(jsonPath("$.nombreInvites").value(2))
            .andExpect(jsonPath("$.envois[0].type").value("OUVERTURE"))
            .andExpect(jsonPath("$.envois[0].nombreDestinataires").value(2));
        assertThat(questionnaireRepository.findById(UUID.fromString(questionnaire)).orElseThrow().isVerrouille()).isTrue();
        assertThat(notificationRepository.findAll()).filteredOn(n -> n.getType() == TypeNotification.ENQUETE)
            .extracting(n -> n.getDestinataire().getId()).containsExactlyInAnyOrder(alumni1.getId(), alumni2.getId());

        // Ouverte : la population et le questionnaire ne changent plus, la clôture se repousse.
        String actuelle = corpsDe(envoyer(get(CAMPAGNES + "/{id}", id), admin, null));
        long version = ((Number) JsonPath.read(actuelle, "$.version")).longValue();
        envoyer(put(CAMPAGNES + "/{id}", id), admin, campagne(questionnaire, Instant.now().minus(Duration.ofHours(1)),
            Instant.now().plus(Duration.ofDays(10)), false, "[\"ALUMNI\", \"ETUDIANT\"]", version)).andExpect(status().isConflict());
        Instant repoussee = Instant.now().plus(Duration.ofDays(20));
        envoyer(put(CAMPAGNES + "/{id}", id), admin, campagne(questionnaire, Instant.parse(JsonPath.read(actuelle, "$.dateOuverture")),
            repoussee, false, "[\"ALUMNI\"]", version))
            .andExpect(status().isOk());
        envoyer(delete(CAMPAGNES + "/{id}", id), admin, null).andExpect(status().isConflict());
        envoyer(delete(QUESTIONNAIRES + "/{id}", questionnaire), admin, null).andExpect(status().isConflict());

        envoyer(patch(CAMPAGNES + "/{id}/cloturer", id), admin, null).andExpect(jsonPath("$.statut").value("CLOTUREE"));
        envoyer(patch(CAMPAGNES + "/{id}/archiver", id), admin, null).andExpect(jsonPath("$.statut").value("ARCHIVEE"));
        envoyer(get(CAMPAGNES + "?archivees=true"), admin, null).andExpect(jsonPath("$.contenu[?(@.id == '" + id + "')]", hasSize(1)));
        envoyer(get(CAMPAGNES), admin, null).andExpect(jsonPath("$.contenu[?(@.id == '" + id + "')]", hasSize(0)));
    }

    @Test
    void uneCampagneProgrammeeSOuvrePuisSeClotureALHeure() throws Exception {
        Utilisateur admin = gestionnaire();
        alumni();
        String questionnaire = creerQuestionnaire(admin);
        Instant ouverture = Instant.now().plus(Duration.ofDays(1));
        String id = creerCampagne(admin, questionnaire, ouverture, false);
        envoyer(patch(CAMPAGNES + "/{id}/programmer", id), admin, null).andExpect(jsonPath("$.statut").value("PROGRAMMEE"));

        scheduler.actualiser(Instant.now());
        envoyer(get(CAMPAGNES + "/{id}", id), admin, null).andExpect(jsonPath("$.statut").value("PROGRAMMEE"));
        scheduler.actualiser(ouverture.plusSeconds(1));
        envoyer(get(CAMPAGNES + "/{id}", id), admin, null)
            .andExpect(jsonPath("$.statut").value("OUVERTE")).andExpect(jsonPath("$.nombreInvites").value(1));
        scheduler.actualiser(ouverture.plus(Duration.ofDays(40)));
        envoyer(get(CAMPAGNES + "/{id}", id), admin, null).andExpect(jsonPath("$.statut").value("CLOTUREE"));
    }

    @Test
    void uneCampagneProgrammeeRevientAuBrouillonEtSeSupprime() throws Exception {
        Utilisateur admin = gestionnaire();
        alumni();
        String questionnaire = creerQuestionnaire(admin);
        String id = creerCampagne(admin, questionnaire, Instant.now().plus(Duration.ofDays(2)), false);
        envoyer(patch(CAMPAGNES + "/{id}/programmer", id), admin, null).andExpect(status().isOk());
        envoyer(patch(CAMPAGNES + "/{id}/programmer", id), admin, null).andExpect(status().isConflict());
        envoyer(patch(CAMPAGNES + "/{id}/brouillon", id), admin, null).andExpect(jsonPath("$.statut").value("BROUILLON"));
        assertThat(questionnaireRepository.findById(UUID.fromString(questionnaire)).orElseThrow().isVerrouille()).isFalse();
        envoyer(delete(QUESTIONNAIRES + "/{id}", questionnaire), admin, null).andExpect(status().isConflict());
        envoyer(delete(CAMPAGNES + "/{id}", id), admin, null).andExpect(status().isNoContent());
        envoyer(get(CAMPAGNES + "/{id}", id), admin, null).andExpect(status().isNotFound());
        envoyer(delete(QUESTIONNAIRES + "/{id}", questionnaire), admin, null).andExpect(status().isNoContent());
    }

    @Test
    void uneCampagneSansPopulationNiQuestionNeSeProgrammePas() throws Exception {
        Utilisateur admin = gestionnaire();
        String questionnaire = creerQuestionnaire(admin);
        String id = creerCampagne(admin, questionnaire, Instant.now().plus(Duration.ofDays(2)), false);
        envoyer(patch(CAMPAGNES + "/{id}/programmer", id), admin, null)
            .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Aucun membre")));
        envoyer(post(CAMPAGNES), admin, campagne(questionnaire, Instant.now().plus(Duration.ofDays(3)),
            Instant.now().plus(Duration.ofDays(2)), false, "[\"ALUMNI\"]", null)).andExpect(status().isBadRequest());
        envoyer(post(CAMPAGNES), admin, campagne(questionnaire, Instant.now(), Instant.now().plus(Duration.ofDays(2)), false,
            "[\"ADMIN\"]", null)).andExpect(status().isBadRequest());
    }

    @Test
    void lesDroitsDesCampagnesSuiventLaPermissionEnquetes() throws Exception {
        envoyer(get(CAMPAGNES), creerCompte(TypeRole.ADMIN), null).andExpect(status().isForbidden());
        envoyer(get(CAMPAGNES), alumni(), null).andExpect(status().isForbidden());
        envoyer(get(CAMPAGNES), gestionnaire(), null).andExpect(status().isOk());
    }

    @Test
    void uneInviteeEnregistreSonBrouillonPuisSoumetUneFois() throws Exception {
        Utilisateur admin = gestionnaire();
        Utilisateur invitee = alumni();
        Utilisateur etranger = creerCompte(TypeRole.ETUDIANT);
        etranger.setClasse(Classe.TC1);
        utilisateurRepository.saveAndFlush(etranger);
        String questionnaire = creerQuestionnaire(admin);
        String id = creerCampagne(admin, questionnaire, Instant.now().minusSeconds(60), false);
        envoyer(patch(CAMPAGNES + "/{id}/programmer", id), admin, null).andExpect(status().isOk());

        envoyer(get("/api/enquetes/{id}", id), etranger, null).andExpect(status().isNotFound());
        envoyer(get("/api/enquetes/a-remplir"), invitee, null)
            .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].commencee").value(false));

        String enquete = corpsDe(envoyer(get("/api/enquetes/{id}", id), invitee, null));
        String situation = JsonPath.read(enquete, "$.sections[0].questions[0].id");
        String enEmploi = JsonPath.read(enquete, "$.sections[0].questions[0].options[0].id");
        String recherche = JsonPath.read(enquete, "$.sections[0].questions[0].options[1].id");
        String satisfaction = JsonPath.read(enquete, "$.sections[0].questions[1].id");
        String commentaire = JsonPath.read(enquete, "$.sections[0].questions[2].id");

        String brouillon = "{\"reponses\": [{\"questionId\": \"" + commentaire + "\", \"texte\": \"  Très bien  \"}]}";
        envoyer(put("/api/enquetes/{id}/brouillon", id), invitee, brouillon)
            .andExpect(status().isOk()).andExpect(jsonPath("$.statutReponse").value("EN_COURS"))
            .andExpect(jsonPath("$.reponses[0].texte").value("Très bien"));
        envoyer(put("/api/enquetes/{id}/brouillon", id), invitee, brouillon).andExpect(status().isOk());
        envoyer(get("/api/enquetes/a-remplir"), invitee, null).andExpect(jsonPath("$[0].commencee").value(true));

        // Obligatoire manquante, deux choix pour un choix unique, note hors échelle : refusés.
        envoyer(post("/api/enquetes/{id}/soumettre", id), invitee, brouillon).andExpect(status().isBadRequest());
        envoyer(post("/api/enquetes/{id}/soumettre", id), invitee, "{\"reponses\": [{\"questionId\": \"" + situation
            + "\", \"optionIds\": [\"" + enEmploi + "\", \"" + recherche + "\"]}]}").andExpect(status().isBadRequest());
        envoyer(post("/api/enquetes/{id}/soumettre", id), invitee, "{\"reponses\": [{\"questionId\": \"" + situation
            + "\", \"optionIds\": [\"" + enEmploi + "\"]}, {\"questionId\": \"" + satisfaction + "\", \"nombre\": 6}]}")
            .andExpect(status().isBadRequest());

        String complete = "{\"reponses\": [{\"questionId\": \"" + situation + "\", \"optionIds\": [\"" + enEmploi + "\"]},"
            + "{\"questionId\": \"" + satisfaction + "\", \"nombre\": 4},"
            + "{\"questionId\": \"" + commentaire + "\", \"texte\": \"=HYPERLINK(1)\"}]}";
        envoyer(post("/api/enquetes/{id}/soumettre", id), invitee, complete)
            .andExpect(status().isOk()).andExpect(jsonPath("$.statutReponse").value("SOUMISE"));
        envoyer(post("/api/enquetes/{id}/soumettre", id), invitee, complete).andExpect(status().isConflict());
        envoyer(put("/api/enquetes/{id}/brouillon", id), invitee, brouillon).andExpect(status().isConflict());
        envoyer(get("/api/enquetes/a-remplir"), invitee, null).andExpect(jsonPath("$", hasSize(0)));

        envoyer(get(CAMPAGNES + "/{id}/resultats", id), admin, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nombreSoumises").value(1))
            .andExpect(jsonPath("$.sections[0].questions[0].repartition[0].nombre").value(1))
            .andExpect(jsonPath("$.sections[0].questions[0].repartition[1].nombre").value(0))
            .andExpect(jsonPath("$.sections[0].questions[1].moyenne").value(4.0))
            .andExpect(jsonPath("$.sections[0].questions[1].repartition[3].nombre").value(1))
            .andExpect(jsonPath("$.sections[0].questions[2].textes[0]").value("=HYPERLINK(1)"));

        String csv = new String(envoyer(get(CAMPAGNES + "/{id}/export", id), admin, null)
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(csv).startsWith("﻿Prénom;Nom;E-mail").contains(invitee.getEmail()).contains("En emploi")
            .contains("'=HYPERLINK(1)");

        scheduler.actualiser(Instant.now().plus(Duration.ofDays(40)));
        envoyer(post("/api/enquetes/{id}/soumettre", id), invitee, complete).andExpect(status().isConflict());
    }

    @Test
    void lExportDUneCampagneAnonymeNeContientAucuneIdentite() throws Exception {
        Utilisateur admin = gestionnaire();
        Utilisateur invitee = alumni();
        String questionnaire = creerQuestionnaire(admin);
        String id = creerCampagne(admin, questionnaire, Instant.now().minusSeconds(60), true);
        envoyer(patch(CAMPAGNES + "/{id}/programmer", id), admin, null).andExpect(status().isOk());
        String enquete = corpsDe(envoyer(get("/api/enquetes/{id}", id), invitee, null));
        envoyer(post("/api/enquetes/{id}/soumettre", id), invitee, "{\"reponses\": [{\"questionId\": \""
            + JsonPath.read(enquete, "$.sections[0].questions[0].id") + "\", \"optionIds\": [\""
            + JsonPath.read(enquete, "$.sections[0].questions[0].options[1].id") + "\"]}]}").andExpect(status().isOk());

        String csv = new String(envoyer(get(CAMPAGNES + "/{id}/export", id), admin, null).andReturn().getResponse()
            .getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(csv).startsWith("﻿Situation actuelle;Satisfaction;Commentaire").contains("En recherche")
            .doesNotContain(invitee.getEmail()).doesNotContain("Soumise le");
    }

    @Test
    void lesRappelsPartentAJMoins7EtJMoins2AuxSeulsNonRepondants() throws Exception {
        Utilisateur admin = gestionnaire();
        Utilisateur repondant = alumni();
        alumni();
        String questionnaire = creerQuestionnaire(admin);
        Instant cloture = Instant.now().plus(Duration.ofDays(10));
        String id = envoyerCampagne(admin, campagne(questionnaire, Instant.now().minusSeconds(60), cloture, false, "[\"ALUMNI\"]", null));
        envoyer(patch(CAMPAGNES + "/{id}/programmer", id), admin, null).andExpect(status().isOk());
        String enquete = corpsDe(envoyer(get("/api/enquetes/{id}", id), repondant, null));
        envoyer(post("/api/enquetes/{id}/soumettre", id), repondant, "{\"reponses\": [{\"questionId\": \""
            + JsonPath.read(enquete, "$.sections[0].questions[0].id") + "\", \"optionIds\": [\""
            + JsonPath.read(enquete, "$.sections[0].questions[0].options[0].id") + "\"]}]}").andExpect(status().isOk());

        UUID campagneId = UUID.fromString(id);
        relances.envoyerRappelsAutomatiques(Instant.now());
        assertThat(relanceRepository.existsByCampagneIdAndType(campagneId, TypeRelance.J_MOINS_7)).isFalse();
        relances.envoyerRappelsAutomatiques(cloture.minus(Duration.ofDays(6)));
        relances.envoyerRappelsAutomatiques(cloture.minus(Duration.ofDays(5)));
        relances.envoyerRappelsAutomatiques(cloture.minus(Duration.ofDays(1)));
        assertThat(relanceRepository.findByCampagneIdOrderByEnvoyeeLeDesc(campagneId))
            .extracting(r -> r.getType() + ":" + r.getNombreDestinataires())
            .containsExactlyInAnyOrder("OUVERTURE:2", "J_MOINS_7:1", "J_MOINS_2:1");

        envoyer(post(CAMPAGNES + "/{id}/relancer", id), admin, null)
            .andExpect(status().isOk()).andExpect(jsonPath("$.nombreDestinataires").value(1));
        envoyer(post(CAMPAGNES + "/{id}/relancer", id), admin, null)
            .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("24 heures")));
    }

    private String ciblage() {
        return "{\"roles\": [\"ALUMNI\"], \"promotions\": [" + PROMOTION + "]}";
    }

    private static String campagne(String questionnaire, Instant ouverture, Instant cloture, boolean anonyme, String roles,
                                   Long version) {
        return """
            {"titre": "Campagne test", "description": "Merci de répondre", "questionnaireId": "%s",
             "dateOuverture": "%s", "dateCloture": "%s", "anonyme": %s,
             "ciblage": {"roles": %s, "promotions": [%d]}, "version": %s}
            """.formatted(questionnaire, ouverture, cloture, anonyme, roles, PROMOTION, version);
    }

    private String creerCampagne(Utilisateur admin, String questionnaire, Instant ouverture, boolean anonyme) throws Exception {
        return envoyerCampagne(admin, campagne(questionnaire, ouverture, ouverture.plus(Duration.ofDays(30)), anonyme,
            "[\"ALUMNI\"]", null));
    }

    private String envoyerCampagne(Utilisateur admin, String corps) throws Exception {
        return JsonPath.read(corpsDe(envoyer(post(CAMPAGNES), admin, corps).andExpect(status().isCreated())), "$.id");
    }

    private String creerQuestionnaire(Utilisateur admin) throws Exception {
        return JsonPath.read(corpsDe(envoyer(post(QUESTIONNAIRES), admin, QUESTIONNAIRE).andExpect(status().isCreated())), "$.id");
    }

    private static String corpsDe(ResultActions resultat) throws Exception {
        return resultat.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private Utilisateur gestionnaire() {
        return creerCompte(TypeRole.ADMIN, PermissionAdmin.GERER_ENQUETES);
    }

    private Utilisateur alumni() {
        Utilisateur compte = creerCompte(TypeRole.ALUMNI);
        compte.setAnneeSortie(PROMOTION);
        return utilisateurRepository.saveAndFlush(compte);
    }

    private Utilisateur creerCompte(TypeRole role, PermissionAdmin... permissions) {
        Utilisateur compte = new Utilisateur();
        compte.setEmail("campagnes." + UUID.randomUUID() + "@example.invalid");
        compte.setPassword("hash-de-test");
        compte.setPrenom("Test");
        compte.setNom(role.name());
        compte.setRole(role);
        compte.setStatutCompte(StatutCompte.ACTIF);
        compte.setEmailVerifie(true);
        compte.getPermissionsAdmin().addAll(Set.of(permissions));
        Utilisateur enregistre = utilisateurRepository.saveAndFlush(compte);
        comptesCrees.add(enregistre.getId());
        return enregistre;
    }

    private ResultActions envoyer(AbstractMockHttpServletRequestBuilder<?> requete, Utilisateur auteur, String corps)
            throws Exception {
        requete.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.genererToken(new UtilisateurPrincipal(auteur)));
        if (corps != null) {
            requete.contentType(MediaType.APPLICATION_JSON).content(corps);
        }
        return mockMvc.perform(requete);
    }
}
