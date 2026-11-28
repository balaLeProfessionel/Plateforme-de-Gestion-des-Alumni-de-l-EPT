package ept.edu.sn.alumni_backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import ept.edu.sn.alumni_backend.enums.StatutCompte;
import ept.edu.sn.alumni_backend.enums.TypeDiplome;
import ept.edu.sn.alumni_backend.enums.TypeRole;
import ept.edu.sn.alumni_backend.filiere.entity.Filiere;
import ept.edu.sn.alumni_backend.filiere.repository.FiliereRepository;
import ept.edu.sn.alumni_backend.security.JwtService;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import ept.edu.sn.alumni_backend.utilisateur.SituationActuelle;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import ept.edu.sn.alumni_backend.utilisateur.UtilisateurRepository;

/** Export des statistiques (ALU-49) : classeur Excel et rapport PDF, réservés à l'administration. */
@SpringBootTest
@AutoConfigureMockMvc
class ExportStatistiquesIntegrationTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private FiliereRepository filiereRepository;

    private final List<Utilisateur> comptes = new ArrayList<>();

    @AfterEach
    void nettoyer() {
        utilisateurRepository.deleteAll(comptes);
        comptes.clear();
    }

    @Test
    void x01_lExcelReprendLesChiffresDuGenieFiltre() throws Exception {
        Filiere filiere = FilieresDeTest.filiere(filiereRepository, "Export " + UUID.randomUUID().toString().substring(0, 6));
        IntStream.range(0, 3).forEach(i -> alumni(filiere, SituationActuelle.EN_POSTE));
        alumni(filiere, SituationActuelle.EN_RECHERCHE);

        byte[] contenu = mockMvc.perform(authentifie(get("/api/statistiques/insertion/export.xlsx")
                    .param("filiere", filiere.getId().toString()).param("diplome", "INGENIEUR"), compte(TypeRole.ADMIN)))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, org.hamcrest.Matchers.containsString("ingenieur")))
            .andReturn().getResponse().getContentAsByteArray();

        try (XSSFWorkbook classeur = new XSSFWorkbook(new ByteArrayInputStream(contenu))) {
            List<String> onglets = IntStream.range(0, classeur.getNumberOfSheets()).mapToObj(classeur::getSheetName).toList();
            assertThat(onglets).contains("Synthèse", "Par promotion", "Par génie", "Parité", "Contrats par secteur", "Premiers employeurs");
            Sheet synthese = classeur.getSheet("Synthèse");
            assertThat(synthese.getRow(0).getCell(0).getStringCellValue()).contains(filiere.getNom()).contains("Ingénieur");
            assertThat(synthese.getRow(4).getCell(1).getNumericCellValue()).isEqualTo(4);     // Diplômés
            assertThat(synthese.getRow(12).getCell(1).getNumericCellValue()).isEqualTo(0.75); // Taux d'insertion
        }
    }

    @Test
    void x02_lePdfAssembleLesChiffresEtLesGraphiques() throws Exception {
        String png = pngEnBase64();
        String corps = "{\"graphiques\":[{\"titre\":\"Parité femmes – hommes\",\"image\":\"" + png + "\"},"
            + "{\"titre\":\"Délai\",\"image\":\"" + png + "\"},{\"titre\":\"Secteurs\",\"image\":\"" + png + "\"},"
            + "{\"titre\":\"Image cassée\",\"image\":\"pas-une-image\"}]}";

        byte[] contenu = mockMvc.perform(authentifie(post("/api/statistiques/insertion/export.pdf"), compte(TypeRole.ADMIN))
                .contentType(MediaType.APPLICATION_JSON).content(corps))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE))
            .andReturn().getResponse().getContentAsByteArray();

        try (PDDocument document = Loader.loadPDF(contenu)) {
            String texte = new PDFTextStripper().getText(document);
            assertThat(texte).contains("Statistiques d'insertion des diplômés", "Toute l'école", "Taux d'insertion", "Parité femmes");
            assertThat(texte).doesNotContain("Image cassée");
            assertThat(document.getNumberOfPages()).isGreaterThanOrEqualTo(2);
        }
    }

    @Test
    void x03_lExportEstReserveALAdministration() throws Exception {
        Utilisateur enseignant = compte(TypeRole.PERSONNEL);
        mockMvc.perform(authentifie(get("/api/statistiques/insertion/export.xlsx"), enseignant)).andExpect(status().isForbidden());
        mockMvc.perform(authentifie(post("/api/statistiques/insertion/export.pdf"), enseignant)
                .contentType(MediaType.APPLICATION_JSON).content("{\"graphiques\":[]}"))
            .andExpect(status().isForbidden());
        mockMvc.perform(authentifie(get("/api/statistiques/insertion/export.xlsx"), compte(TypeRole.ALUMNI))).andExpect(status().isForbidden());
    }

    private static String pngEnBase64() throws Exception {
        BufferedImage image = new BufferedImage(600, 300, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        ImageIO.write(image, "png", sortie);
        return Base64.getEncoder().encodeToString(sortie.toByteArray());
    }

    private void alumni(Filiere filiere, SituationActuelle situation) {
        Utilisateur u = compte(TypeRole.ALUMNI);
        u.setFiliere(filiere);
        u.setDiplome(TypeDiplome.INGENIEUR);
        u.setAnneeSortie(2021);
        u.setSituationActuelle(situation);
        utilisateurRepository.saveAndFlush(u);
    }

    private Utilisateur compte(TypeRole role) {
        Utilisateur u = new Utilisateur();
        u.setEmail("export." + UUID.randomUUID() + "@example.invalid");
        u.setPassword("hash-de-test");
        u.setPrenom("Test");
        u.setNom(role.name());
        u.setRole(role);
        u.setStatutCompte(StatutCompte.ACTIF);
        u.setEmailVerifie(true);
        Utilisateur enregistre = utilisateurRepository.saveAndFlush(u);
        comptes.add(enregistre);
        return enregistre;
    }

    private MockHttpServletRequestBuilder authentifie(MockHttpServletRequestBuilder requete, Utilisateur utilisateur) {
        return requete.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.genererToken(new UtilisateurPrincipal(utilisateur)));
    }
}
