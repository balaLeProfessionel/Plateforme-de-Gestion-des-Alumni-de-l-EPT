package ept.edu.sn.alumni_backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import ept.edu.sn.alumni_backend.enquete.repository.QuestionnaireRepository;
import ept.edu.sn.alumni_backend.enquete.service.ModeleInsertionInitializer;
import ept.edu.sn.alumni_backend.enums.StatutCompte;
import ept.edu.sn.alumni_backend.enums.TypeRole;
import ept.edu.sn.alumni_backend.security.JwtService;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import ept.edu.sn.alumni_backend.utilisateur.UtilisateurRepository;

/** Bibliothèque des questionnaires d'enquête (#52, GAEPT-117). */
@SpringBootTest
@AutoConfigureMockMvc
class QuestionnairesEnqueteIntegrationTests {
    private static final String BASE = "/api/admin/enquetes/questionnaires";

    private static final String QUESTIONNAIRE = """
        {"titre": "  Satisfaction gala 2026 ", "description": "",
         "sections": [
           {"titre": "Accueil", "questions": [
             {"libelle": "Comment avez-vous connu le gala ?", "type": "CHOIX_MULTIPLE", "obligatoire": true,
              "options": [{"libelle": "E-mail"}, {"libelle": "Réseaux sociaux"}, {"libelle": "Bouche à oreille"}]},
             {"libelle": "Note globale", "aide": "1 à 5", "type": "ECHELLE", "obligatoire": false, "options": []}
           ]},
           {"titre": "Suggestions", "questions": [
             {"libelle": "Vos idées pour l'an prochain", "type": "TEXTE_LONG", "obligatoire": false, "options": []}
           ]}
         ]}
        """;

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private QuestionnaireRepository questionnaireRepository;

    /** Les questionnaires créés référencent leur auteur : les retirer avant que d'autres classes vident les comptes. */
    @AfterEach
    void nettoyer() {
        questionnaireRepository.deleteAll(questionnaireRepository.findAll().stream().filter(q -> !q.isModele()).toList());
    }

    @Test
    void unAdministrateurComposeUnQuestionnaireEnSectionsOrdonnees() throws Exception {
        envoyer(post(BASE), gestionnaire(), QUESTIONNAIRE)
            .andExpect(status().isCreated())
            .andExpect(header().string(HttpHeaders.LOCATION, startsWith(BASE + "/")))
            .andExpect(jsonPath("$.titre").value("Satisfaction gala 2026"))
            .andExpect(jsonPath("$.description").doesNotExist())
            .andExpect(jsonPath("$.verrouille").value(false))
            .andExpect(jsonPath("$.sections", hasSize(2)))
            .andExpect(jsonPath("$.sections[0].questions[0].options[1].libelle").value("Réseaux sociaux"))
            .andExpect(jsonPath("$.sections[0].questions[1].type").value("ECHELLE"))
            .andExpect(jsonPath("$.sections[1].questions[0].libelle").value("Vos idées pour l'an prochain"));
    }

    @Test
    void laPermissionEnquetesEstExigee() throws Exception {
        envoyer(get(BASE), creerCompte(TypeRole.ADMIN), null).andExpect(status().isForbidden());
        envoyer(post(BASE), creerCompte(TypeRole.ALUMNI), QUESTIONNAIRE).andExpect(status().isForbidden());
        envoyer(get(BASE), gestionnaire(), null).andExpect(status().isOk());
    }

    @Test
    void lesOptionsDoiventCorrespondreAuType() throws Exception {
        Utilisateur admin = gestionnaire();
        envoyer(post(BASE), admin, unChoix("CHOIX_UNIQUE", "[{\"libelle\": \"Oui\"}]"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("La question « Q » doit proposer au moins deux choix."));
        envoyer(post(BASE), admin, unChoix("CHOIX_UNIQUE", "[{\"libelle\": \"Oui\"}, {\"libelle\": \" oui \"}]"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("La question « Q » propose deux fois le même choix."));
        envoyer(post(BASE), admin, unChoix("NOMBRE", "[{\"libelle\": \"Oui\"}, {\"libelle\": \"Non\"}]"))
            .andExpect(status().isBadRequest());
        envoyer(post(BASE), admin, "{\"titre\": \"\", \"sections\": []}").andExpect(status().isBadRequest());
    }

    @Test
    void unQuestionnaireLibreSeRestructureEntierement() throws Exception {
        Utilisateur admin = gestionnaire();
        String id = idDe(envoyer(post(BASE), admin, QUESTIONNAIRE));
        envoyer(put(BASE + "/{id}", id), admin, unChoix("DATE", "[]"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.sections", hasSize(1)))
            .andExpect(jsonPath("$.sections[0].questions[0].type").value("DATE"));
    }

    @Test
    void uneVersionPerimeeEstRefusee() throws Exception {
        Utilisateur admin = gestionnaire();
        String id = idDe(envoyer(post(BASE), admin, QUESTIONNAIRE));
        envoyer(put(BASE + "/{id}", id), admin, unChoix("DATE", "[]")).andExpect(status().isOk());
        String perime = unChoix("DATE", "[]").replaceFirst("\\{", "{\"version\": 0, ");
        envoyer(put(BASE + "/{id}", id), admin, perime).andExpect(status().isConflict());
    }

    @Test
    void unQuestionnaireVerrouilleNeChangeQueSesTextes() throws Exception {
        Utilisateur admin = gestionnaire();
        UUID id = UUID.fromString(idDe(envoyer(post(BASE), admin, QUESTIONNAIRE)));
        verrouiller(id);
        String reponse = envoyer(get(BASE + "/{id}", id), admin, null).andReturn().getResponse().getContentAsString();

        // Même structure, textes corrigés : accepté.
        String corrige = reponse.replace("Note globale", "Note générale").replace("\"Accueil\"", "\"Votre arrivée\"");
        envoyer(put(BASE + "/{id}", id), admin, corrige)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.sections[0].titre").value("Votre arrivée"))
            .andExpect(jsonPath("$.sections[0].questions[1].libelle").value("Note générale"));

        // Changer un type ou retirer une question : refusé.
        String actuel = envoyer(get(BASE + "/{id}", id), admin, null).andReturn().getResponse().getContentAsString();
        envoyer(put(BASE + "/{id}", id), admin, actuel.replace("\"ECHELLE\"", "\"NOMBRE\""))
            .andExpect(status().isConflict());
        envoyer(put(BASE + "/{id}", id), admin, unChoix("DATE", "[]")).andExpect(status().isConflict());
        envoyer(delete(BASE + "/{id}", id), admin, null).andExpect(status().isConflict());
    }

    @Test
    void laDuplicationDonneUnQuestionnaireLibreIdentique() throws Exception {
        Utilisateur admin = gestionnaire();
        UUID id = UUID.fromString(idDe(envoyer(post(BASE), admin, QUESTIONNAIRE)));
        verrouiller(id);
        envoyer(post(BASE + "/{id}/dupliquer", id), admin, null)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.titre").value("Copie de Satisfaction gala 2026"))
            .andExpect(jsonPath("$.verrouille").value(false))
            .andExpect(jsonPath("$.modele").value(false))
            .andExpect(jsonPath("$.sections[0].questions[0].options", hasSize(3)));
    }

    @Test
    void leModeleInsertionEstFourniEtSeDupliqueSeulement() throws Exception {
        Utilisateur admin = gestionnaire();
        UUID modele = questionnaireRepository.findAll().stream()
            .filter(q -> ModeleInsertionInitializer.CODE.equals(q.getCode())).findFirst().orElseThrow().getId();
        envoyer(get(BASE + "/{id}", modele), admin, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.modele").value(true))
            .andExpect(jsonPath("$.sections", hasSize(3)));
        envoyer(put(BASE + "/{id}", modele), admin, QUESTIONNAIRE).andExpect(status().isConflict());
        envoyer(delete(BASE + "/{id}", modele), admin, null).andExpect(status().isConflict());
        envoyer(post(BASE + "/{id}/dupliquer", modele), admin, null).andExpect(status().isCreated());
    }

    @Test
    void unQuestionnaireLibreSeSupprime() throws Exception {
        Utilisateur admin = gestionnaire();
        String id = idDe(envoyer(post(BASE), admin, QUESTIONNAIRE));
        envoyer(delete(BASE + "/{id}", id), admin, null).andExpect(status().isNoContent());
        envoyer(get(BASE + "/{id}", id), admin, null).andExpect(status().isNotFound());
        assertThat(questionnaireRepository.findById(UUID.fromString(id))).isEmpty();
    }

    /** Le verrouillage viendra du lancement d'une campagne (tranche 2) ; on le simule ici. */
    private void verrouiller(UUID id) {
        var questionnaire = questionnaireRepository.findById(id).orElseThrow();
        questionnaire.setVerrouille(true);
        questionnaireRepository.saveAndFlush(questionnaire);
    }

    private static String unChoix(String type, String options) {
        return """
            {"titre": "Court", "sections": [{"titre": "S", "questions": [
              {"libelle": "Q", "type": "%s", "obligatoire": true, "options": %s}]}]}
            """.formatted(type, options);
    }

    private static String idDe(ResultActions resultat) throws Exception {
        return JsonPath.read(resultat.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private Utilisateur gestionnaire() {
        return creerCompte(TypeRole.ADMIN, PermissionAdmin.GERER_ENQUETES);
    }

    private Utilisateur creerCompte(TypeRole role, PermissionAdmin... permissions) {
        Utilisateur compte = new Utilisateur();
        compte.setEmail("enquetes." + UUID.randomUUID() + "@example.invalid");
        compte.setPassword("hash-de-test");
        compte.setPrenom("Test");
        compte.setNom(role.name());
        compte.setRole(role);
        compte.setStatutCompte(StatutCompte.ACTIF);
        compte.setEmailVerifie(true);
        compte.getPermissionsAdmin().addAll(Set.of(permissions));
        return utilisateurRepository.saveAndFlush(compte);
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
