package ept.edu.sn.alumni_backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import ept.edu.sn.alumni_backend.enums.StatutCompte;
import ept.edu.sn.alumni_backend.enums.TypeRole;
import ept.edu.sn.alumni_backend.organisme.entity.Organisme;
import ept.edu.sn.alumni_backend.organisme.repository.OrganismeRepository;
import ept.edu.sn.alumni_backend.parcours.entity.ExperienceProfessionelle;
import ept.edu.sn.alumni_backend.parcours.repository.ExperienceRepository;
import ept.edu.sn.alumni_backend.security.JwtService;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import ept.edu.sn.alumni_backend.statistiques.repository.SituationPostDiplomeRepository;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import ept.edu.sn.alumni_backend.utilisateur.UtilisateurRepository;

/** Encart « Où en êtes-vous ? » : quand le montrer, déclaration en un clic, report de 30 jours, réservé aux alumni. */
@SpringBootTest
@AutoConfigureMockMvc
class SituationMembreIntegrationTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private SituationPostDiplomeRepository situationRepository;
    @Autowired private ExperienceRepository experienceRepository;
    @Autowired private OrganismeRepository organismeRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private final List<Utilisateur> comptes = new ArrayList<>();
    private Organisme organisme;

    @AfterEach
    void nettoyer() {
        comptes.forEach(c -> experienceRepository.deleteAll(experienceRepository.findByUtilisateurOrderByDateDebutDesc(c)));
        comptes.forEach(c -> situationRepository.deleteByUtilisateur_Id(c.getId()));
        utilisateurRepository.deleteAll(comptes);
        if (organisme != null) organismeRepository.delete(organisme);
        comptes.clear();
    }

    @Test
    void m01_unAlumniSansSituationVoitLEncart() throws Exception {
        mockMvc.perform(authentifie(get("/api/profil/me/situation"), compte(TypeRole.ALUMNI)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.aDemander").value(true))
            .andExpect(jsonPath("$.situation").doesNotExist())
            .andExpect(jsonPath("$.posteEnCours").value(false));
    }

    @Test
    void m02_declarerEnUnClicConserveLHistoriqueEtMasqueLEncart() throws Exception {
        Utilisateur alumni = compte(TypeRole.ALUMNI);
        declarer(alumni, "EN_POSTE")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.situation").value("EN_POSTE"))
            .andExpect(jsonPath("$.aDemander").value(false))
            .andExpect(jsonPath("$.declareeLe").exists());
        // Confirmer la même situation compte comme une nouvelle déclaration.
        declarer(alumni, "EN_POSTE").andExpect(status().isOk());
        assertThat(situationRepository.findByUtilisateur_IdOrderByDeclareeLeAsc(alumni.getId())).hasSize(2);
        assertThat(utilisateurRepository.findById(alumni.getId()).orElseThrow().getSituationActuelle().name()).isEqualTo("EN_POSTE");
    }

    @Test
    void m03_uneDeclarationDePlusDUnAnRevientDemander() throws Exception {
        Utilisateur alumni = compte(TypeRole.ALUMNI);
        declarer(alumni, "EN_RECHERCHE").andExpect(status().isOk());
        jdbcTemplate.update("update situation_post_diplome set declaree_le = dateadd('MONTH', -13, current_timestamp) where utilisateur_id = ?", alumni.getId());

        mockMvc.perform(authentifie(get("/api/profil/me/situation"), alumni))
            .andExpect(jsonPath("$.situation").value("EN_RECHERCHE"))
            .andExpect(jsonPath("$.aDemander").value(true));
    }

    @Test
    void m04_plusTardMasqueLEncartTrenteJours() throws Exception {
        Utilisateur alumni = compte(TypeRole.ALUMNI);
        mockMvc.perform(authentifie(post("/api/profil/me/situation/report"), alumni))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.aDemander").value(false));
        assertThat(utilisateurRepository.findById(alumni.getId()).orElseThrow().getSituationReporteeJusquAu())
            .isAfter(LocalDate.now().plusDays(28));
    }

    @Test
    void m05_signaleUnPosteEnCoursDansLeParcours() throws Exception {
        Utilisateur alumni = compte(TypeRole.ALUMNI);
        organisme = new Organisme();
        organisme.setNom("Encart " + UUID.randomUUID().toString().substring(0, 6));
        organisme.setStatutValidation(StatutCompte.ACTIF);
        organisme = organismeRepository.saveAndFlush(organisme);
        ExperienceProfessionelle e = new ExperienceProfessionelle();
        e.setPoste("Ingénieur");
        e.setDateDebut(LocalDate.now().minusYears(1));
        e.setOrganisme(organisme);
        e.setUtilisateur(alumni);
        experienceRepository.saveAndFlush(e);

        mockMvc.perform(authentifie(get("/api/profil/me/situation"), alumni)).andExpect(jsonPath("$.posteEnCours").value(true));
    }

    @Test
    void m06_reserveAuxAlumniEtValide() throws Exception {
        Utilisateur etudiant = compte(TypeRole.ETUDIANT);
        mockMvc.perform(authentifie(get("/api/profil/me/situation"), etudiant)).andExpect(jsonPath("$.aDemander").value(false));
        declarer(etudiant, "EN_POSTE").andExpect(status().isForbidden());
        declarer(compte(TypeRole.ALUMNI), "RETRAITE").andExpect(status().isBadRequest());
    }

    private org.springframework.test.web.servlet.ResultActions declarer(Utilisateur membre, String situation) throws Exception {
        return mockMvc.perform(authentifie(put("/api/profil/me/situation"), membre)
            .contentType(MediaType.APPLICATION_JSON).content("{\"situation\":\"" + situation + "\"}"));
    }

    private Utilisateur compte(TypeRole role) {
        Utilisateur u = new Utilisateur();
        u.setEmail("encart." + UUID.randomUUID() + "@example.invalid");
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
