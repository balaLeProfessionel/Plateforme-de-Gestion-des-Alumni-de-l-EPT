package ept.edu.sn.alumni_backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import ept.edu.sn.alumni_backend.cv.StatutImportCv;
import ept.edu.sn.alumni_backend.cv.entity.ImportCv;
import ept.edu.sn.alumni_backend.cv.extraction.ExtracteurCv;
import ept.edu.sn.alumni_backend.cv.extraction.ProfilExtrait;
import ept.edu.sn.alumni_backend.cv.extraction.ProfilExtrait.ExperienceExtraite;
import ept.edu.sn.alumni_backend.cv.extraction.ProfilExtrait.FormationExtraite;
import ept.edu.sn.alumni_backend.cv.extraction.ProfilExtrait.Identite;
import ept.edu.sn.alumni_backend.cv.extraction.ProfilExtrait.LangueExtraite;
import ept.edu.sn.alumni_backend.cv.extraction.ResultatExtraction;
import ept.edu.sn.alumni_backend.cv.repository.ImportCvRepository;
import ept.edu.sn.alumni_backend.enums.StatutCompte;
import ept.edu.sn.alumni_backend.enums.TypeRole;
import ept.edu.sn.alumni_backend.security.JwtService;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import ept.edu.sn.alumni_backend.utilisateur.UtilisateurRepository;

/** Mise à jour du profil avec un nouveau CV : aperçu des différences, puis seules les propositions acceptées sont écrites. */
@SpringBootTest
@AutoConfigureMockMvc
class MiseAJourProfilCvIntegrationTests {
    private static final String ECOLE = "Ecole fictive mise a jour cv";
    private static final String ENTREPRISE = "Entreprise fictive mise a jour cv";
    private static final String AUTRE_ECOLE = "Autre ecole fictive mise a jour cv";

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UtilisateurRepository utilisateurs;
    @Autowired private ImportCvRepository imports;
    @Autowired private JdbcTemplate jdbc;

    @MockitoBean private ExtracteurCv extracteur;

    private final List<Utilisateur> crees = new ArrayList<>();
    private Utilisateur alumni;

    @BeforeEach
    void preparer() throws Exception {
        when(extracteur.disponible()).thenReturn(true);
        when(extracteur.imagesAcceptees()).thenReturn(true);
        when(extracteur.nomFournisseur()).thenReturn("IA de test");
        alumni = membre();
        // Profil déjà rempli à la main
        envoyer(post("/api/formations"), """
            {"libelle":"Master informatique","typeFormation":"DIPLOMANTE","dateDebut":"2017-09-01","dateFin":"2019-07-01",
             "estStage":false,"nomNouvelOrganisme":"%s"}""".formatted(ECOLE));
        envoyer(post("/api/experiences"), """
            {"poste":"Data engineer","description":"Pipelines de données","typeContrat":"CDI","dateDebut":"2022-03-01",
             "estStage":false,"nomNouvelOrganisme":"%s"}""".formatted(ENTREPRISE));
        envoyer(put("/api/profil/me/competences-langues"), """
            {"competences":["Python","SQL"],"langues":[{"code":"fr","niveau":"COURANT"}]}""");
        envoyer(patch("/api/profil/me"), """
            {"nom":"MiseAJour","prenom":"Test","bio":"Ma présentation écrite à la main","villeResidence":"Dakar","posteActuel":"Data engineer"}""");
    }

    @AfterEach
    void nettoyer() {
        for (Utilisateur u : crees) {
            imports.deleteAll(imports.findByUtilisateurIdAndStatutIn(u.getId(), List.of(StatutImportCv.values())));
            for (String table : List.of("formation", "experience_professionelle", "utilisateur_competences", "utilisateur_langues")) {
                jdbc.update("delete from " + table + " where utilisateur_id = ?", u.getId());
            }
            utilisateurs.deleteById(u.getId());
        }
        jdbc.update("delete from organisme where nom in (?, ?, ?)", ECOLE, ENTREPRISE, AUTRE_ECOLE);
    }

    @Test
    void leMemeCvNeProposeRienEtNeCreeAucunDoublon() throws Exception {
        // Le CV dit la même chose, à la précision de l'année et avec d'autres majuscules
        UUID id = importer(new ProfilExtrait(
            new Identite(null, null, null, "dakar", null, null, "Ma présentation écrite à la main", null, null),
            List.of(new FormationExtraite("MASTER INFORMATIQUE", ECOLE, "DIPLOMANTE", "2017", "2019", false, null)),
            List.of(new ExperienceExtraite("Data engineer", ENTREPRISE, "CDI", "2022-03", null, true, false, null)),
            List.of("python", "Sql"),
            List.of(new LangueExtraite("fr", null))));

        mockMvc.perform(get("/api/imports-cv/{id}/differences", id).header(HttpHeaders.AUTHORIZATION, jeton(alumni)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.importId").value(id.toString()))
            .andExpect(jsonPath("$.identite", hasSize(0)))
            .andExpect(jsonPath("$.formations", hasSize(0)))
            .andExpect(jsonPath("$.experiences", hasSize(0)))
            .andExpect(jsonPath("$.competences", hasSize(0)))
            .andExpect(jsonPath("$.langues", hasSize(0)));

        appliquer(id, "formation.0", "experience.0");
        assertThat(compter("formation")).isEqualTo(1);
        assertThat(compter("experience_professionelle")).isEqualTo(1);
        assertThat(compter("utilisateur_competences")).isEqualTo(2);
    }

    @Test
    void lesNouveautesEtLesModificationsSontProposeesSansRienEcrire() throws Exception {
        UUID id = importer(cvEnrichi());

        mockMvc.perform(get("/api/imports-cv/{id}/differences", id).header(HttpHeaders.AUTHORIZATION, jeton(alumni)))
            .andExpect(status().isOk())
            // Bio différente et téléphone ; la ville identique n'est pas proposée
            .andExpect(jsonPath("$.identite[*].champ", containsInAnyOrder("bio", "telephone")))
            .andExpect(jsonPath("$.identite[?(@.champ == 'bio')].actuel").value("Ma présentation écrite à la main"))
            // Formation existante (même période) renommée, et une nouvelle formation
            .andExpect(jsonPath("$.formations", hasSize(2)))
            .andExpect(jsonPath("$.formations[0].cle").value("formation.0"))
            .andExpect(jsonPath("$.formations[0].nature").value("MODIFIE"))
            .andExpect(jsonPath("$.formations[0].organismeActuel").value(ECOLE))
            .andExpect(jsonPath("$.formations[0].changements[*].champ", containsInAnyOrder("libelle")))
            .andExpect(jsonPath("$.formations[1].nature").value("NOUVEAU"))
            // Le poste est terminé et la description a changé ; « 2022-03 » ne contredit pas le début
            .andExpect(jsonPath("$.experiences[0].nature").value("MODIFIE"))
            .andExpect(jsonPath("$.experiences[0].changements[*].champ", containsInAnyOrder("dateFin", "description")))
            .andExpect(jsonPath("$.experiences[0].changements[?(@.champ == 'dateFin')].actuel").value(org.hamcrest.Matchers.contains((Object) null)))
            .andExpect(jsonPath("$.experiences[0].changements[?(@.champ == 'dateFin')].propose").value("2024-06"))
            .andExpect(jsonPath("$.competences[*].libelle", containsInAnyOrder("Spark")))
            .andExpect(jsonPath("$.langues[*].code", containsInAnyOrder("fr", "en")))
            .andExpect(jsonPath("$.langues[?(@.code == 'fr')].nature").value("MODIFIE"))
            .andExpect(jsonPath("$.langues[?(@.code == 'en')].niveauPropose").value("INTERMEDIAIRE"));

        // Le simple aperçu n'a rien changé
        assertThat(compter("formation")).isEqualTo(1);
        assertThat(utilisateurs.findById(alumni.getId()).orElseThrow().getBio()).isEqualTo("Ma présentation écrite à la main");
    }

    @Test
    void seulesLesPropositionsAccepteesSontEcrites() throws Exception {
        UUID id = importer(cvEnrichi());

        appliquer(id, "formation.1", "experience.0", "competence.spark", "langue.en", "identite.telephone")
            .andExpect(jsonPath("$.statut").value("VALIDE"))
            .andExpect(jsonPath("$.profil").doesNotExist());

        Utilisateur relu = utilisateurs.findById(alumni.getId()).orElseThrow();
        assertThat(relu.getBio()).as("bio écartée : gardée").isEqualTo("Ma présentation écrite à la main");
        assertThat(relu.getTelephone()).isEqualTo("+221 77 000 00 00");
        UUID uid = alumni.getId();
        assertThat(compter("formation")).as("nouvelle formation ajoutée").isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from formation where utilisateur_id = ? and libelle = 'Master informatique'",
            Integer.class, uid)).as("renommage écarté").isEqualTo(1);
        assertThat(jdbc.queryForObject("select date_fin from experience_professionelle where utilisateur_id = ?",
            java.sql.Date.class, uid)).hasToString("2024-06-01");
        assertThat(jdbc.queryForObject("select description from experience_professionelle where utilisateur_id = ?",
            String.class, uid)).isEqualTo("Pipelines Spark et Airflow");
        assertThat(jdbc.queryForObject("select count(*) from utilisateur_competences where utilisateur_id = ?", Integer.class, uid))
            .isEqualTo(3);
        assertThat(jdbc.queryForObject("select niveau from utilisateur_langues where utilisateur_id = ? and code_langue = 'fr'",
            String.class, uid)).as("niveau écarté : gardé").isEqualTo("COURANT");
        assertThat(jdbc.queryForObject("select niveau from utilisateur_langues where utilisateur_id = ? and code_langue = 'en'",
            String.class, uid)).isEqualTo("INTERMEDIAIRE");

        ImportCv clos = imports.findById(id).orElseThrow();
        assertThat(clos.getResultat()).as("les données lues sont effacées").isNull();
        mockMvc.perform(get("/api/imports-cv/{id}/differences", id).header(HttpHeaders.AUTHORIZATION, jeton(alumni)))
            .andExpect(status().isConflict());
        appliquer(id).andExpect(status().isConflict());
    }

    @Test
    void toutEcarterNeChangeRienMaisClotLImport() throws Exception {
        UUID id = importer(cvEnrichi());

        appliquer(id).andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("VALIDE"));

        assertThat(compter("formation")).isEqualTo(1);
        assertThat(compter("utilisateur_competences")).isEqualTo(2);
        assertThat(jdbc.queryForObject("select date_fin from experience_professionelle where utilisateur_id = ?",
            java.sql.Date.class, alumni.getId())).isNull();
    }

    @Test
    void unAutreMembreNeVoitNiNAppliqueLImport() throws Exception {
        UUID id = importer(cvEnrichi());
        Utilisateur autre = membre();

        mockMvc.perform(get("/api/imports-cv/{id}/differences", id).header(HttpHeaders.AUTHORIZATION, jeton(autre)))
            .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/imports-cv/{id}/appliquer-selection", id).header(HttpHeaders.AUTHORIZATION, jeton(autre))
                .contentType(MediaType.APPLICATION_JSON).content("{\"cles\":[\"formation.1\"]}"))
            .andExpect(status().isNotFound());
        assertThat(compter("formation")).isEqualTo(1);
    }

    @Test
    void uneSelectionSansListeEstRefusee() throws Exception {
        UUID id = importer(cvEnrichi());
        mockMvc.perform(patch("/api/imports-cv/{id}/appliquer-selection", id).header(HttpHeaders.AUTHORIZATION, jeton(alumni))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
    }

    // --- outils ---

    /** Même formation renommée, une formation en plus, le poste terminé, une compétence et une langue en plus. */
    private static ProfilExtrait cvEnrichi() {
        return new ProfilExtrait(
            new Identite("Autre", "Nom", "+221 77 000 00 00", "Dakar", null, null, "Ingénieure données, 5 ans d'expérience",
                null, null),
            List.of(
                new FormationExtraite("Master en informatique et réseaux", ECOLE, "DIPLOMANTE", "2017", "2019", false, null),
                new FormationExtraite("Certification cloud", AUTRE_ECOLE, "CERTIFICATION", "2023-01", "2023-03", false, null)),
            List.of(new ExperienceExtraite("Data engineer", ENTREPRISE, null, "2022-03", "2024-06", false, false,
                "Pipelines Spark et Airflow")),
            List.of("Python", "Spark"),
            List.of(new LangueExtraite("fr", "BILINGUE"), new LangueExtraite("en", null)));
    }

    private UUID importer(ProfilExtrait profil) throws Exception {
        when(extracteur.extraire(any())).thenReturn(new ResultatExtraction(profil, "test", "modele-test", 100, 100));
        String reponse = mockMvc.perform(multipart("/api/imports-cv").file(pdf()).param("consentement", "true")
                .header(HttpHeaders.AUTHORIZATION, jeton(alumni)))
            .andExpect(status().isAccepted())
            .andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(JsonPath.read(reponse, "$.id"));
        Instant limite = Instant.now().plus(Duration.ofSeconds(10));
        while (Instant.now().isBefore(limite)
                && imports.findById(id).map(ImportCv::getStatut).orElse(null) != StatutImportCv.PRET) {
            Thread.sleep(50);
        }
        assertThat(imports.findById(id).map(ImportCv::getStatut).orElse(null)).isEqualTo(StatutImportCv.PRET);
        return id;
    }

    private org.springframework.test.web.servlet.ResultActions appliquer(UUID id, String... cles) throws Exception {
        String corps = "{\"cles\":[" + String.join(",", java.util.Arrays.stream(cles).map(c -> "\"" + c + "\"").toList()) + "]}";
        return mockMvc.perform(patch("/api/imports-cv/{id}/appliquer-selection", id).header(HttpHeaders.AUTHORIZATION, jeton(alumni))
            .contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    private void envoyer(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder requete, String corps)
            throws Exception {
        mockMvc.perform(requete.header(HttpHeaders.AUTHORIZATION, jeton(alumni))
                .contentType(MediaType.APPLICATION_JSON).content(corps))
            .andExpect(status().is2xxSuccessful());
    }

    private int compter(String table) {
        return jdbc.queryForObject("select count(*) from " + table + " where utilisateur_id = ?", Integer.class, alumni.getId());
    }

    private Utilisateur membre() {
        Utilisateur u = new Utilisateur();
        u.setEmail("maj-cv." + UUID.randomUUID() + "@example.invalid");
        u.setPassword("hash-de-test");
        u.setPrenom("Test");
        u.setNom("MiseAJour");
        u.setRole(TypeRole.ALUMNI);
        u.setStatutCompte(StatutCompte.ACTIF);
        u.setEmailVerifie(true);
        Utilisateur enregistre = utilisateurs.saveAndFlush(u);
        crees.add(enregistre);
        return enregistre;
    }

    private String jeton(Utilisateur u) {
        return "Bearer " + jwtService.genererToken(new UtilisateurPrincipal(u));
    }

    private static MockMultipartFile pdf() throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream octets = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream flux = new PDPageContentStream(document, page)) {
                flux.beginText();
                flux.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 11);
                flux.newLineAtOffset(50, 700);
                for (int i = 0; i < 8; i++) {
                    flux.showText("Ingenieure donnees chez une entreprise fictive, pipelines et entrepots de donnees.");
                    flux.newLineAtOffset(0, -15);
                }
                flux.endText();
            }
            document.save(octets);
            return new MockMultipartFile("fichiers", "cv.pdf", "application/pdf", octets.toByteArray());
        }
    }
}
