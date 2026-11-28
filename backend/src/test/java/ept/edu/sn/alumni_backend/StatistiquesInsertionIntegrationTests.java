package ept.edu.sn.alumni_backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import ept.edu.sn.alumni_backend.enums.StatutCompte;
import ept.edu.sn.alumni_backend.enums.TypeContrat;
import ept.edu.sn.alumni_backend.enums.TypeDiplome;
import ept.edu.sn.alumni_backend.enums.TypeOrganisme;
import ept.edu.sn.alumni_backend.enums.TypeRole;
import ept.edu.sn.alumni_backend.filiere.entity.ChefDepartement;
import ept.edu.sn.alumni_backend.filiere.entity.Filiere;
import ept.edu.sn.alumni_backend.filiere.repository.ChefDepartementRepository;
import ept.edu.sn.alumni_backend.filiere.repository.FiliereRepository;
import ept.edu.sn.alumni_backend.organisme.SecteurActivite;
import ept.edu.sn.alumni_backend.organisme.entity.Organisme;
import ept.edu.sn.alumni_backend.organisme.repository.OrganismeRepository;
import ept.edu.sn.alumni_backend.parcours.entity.ExperienceProfessionelle;
import ept.edu.sn.alumni_backend.parcours.repository.ExperienceRepository;
import ept.edu.sn.alumni_backend.security.JwtService;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import ept.edu.sn.alumni_backend.statistiques.repository.SituationPostDiplomeRepository;
import ept.edu.sn.alumni_backend.utilisateur.Genre;
import ept.edu.sn.alumni_backend.utilisateur.SituationActuelle;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import ept.edu.sn.alumni_backend.utilisateur.UtilisateurRepository;

/** Statistiques d'insertion (épic A9) : calculs, effectifs exacts même petits, périmètre selon le rôle, historique. */
@SpringBootTest
@AutoConfigureMockMvc
class StatistiquesInsertionIntegrationTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private OrganismeRepository organismeRepository;
    @Autowired private ExperienceRepository experienceRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private ChefDepartementRepository chefRepository;
    @Autowired private SituationPostDiplomeRepository situationRepository;

    private final List<Utilisateur> comptes = new ArrayList<>();
    private final List<ExperienceProfessionelle> experiences = new ArrayList<>();
    private Filiere filiere;
    private Filiere autreFiliere;
    private Organisme organisme;
    private Utilisateur admin;

    @BeforeEach
    void preparer() {
        String suffixe = UUID.randomUUID().toString().substring(0, 6);
        filiere = FilieresDeTest.filiere(filiereRepository, "Statistiques " + suffixe);
        autreFiliere = FilieresDeTest.filiere(filiereRepository, "Autre statistiques " + suffixe);
        organisme = new Organisme();
        organisme.setNom("Bâtisseurs " + suffixe);
        organisme.setSecteurActivite("Bâtiment et travaux publics");
        organisme.setPays("Sénégal");
        organisme.setStatutValidation(StatutCompte.ACTIF);
        organisme.setTypeOrganisme(TypeOrganisme.ENTREPRISE);
        organisme = organismeRepository.saveAndFlush(organisme);
        admin = compte(TypeRole.ADMIN, null, null);
    }

    @AfterEach
    void nettoyer() {
        chefRepository.deleteAll(chefRepository.findAll().stream()
            .filter(c -> c.getFiliereId().equals(filiere.getId()) || c.getFiliereId().equals(autreFiliere.getId())).toList());
        experienceRepository.deleteAll(experiences);
        comptes.forEach(c -> situationRepository.deleteByUtilisateur_Id(c.getId()));
        utilisateurRepository.deleteAll(comptes);
        organismeRepository.delete(organisme);
        comptes.clear();
        experiences.clear();
    }

    /**
     * 14 diplômés de la promotion 2020 : 5 en poste déclarés + 1 entrepreneur, 1 sans déclaration mais en poste dans son
     * parcours (déduit), 5 en recherche, 2 en études. Premiers emplois : 3 avant le diplôme, 3 à 7 mois, 1 à 17 mois.
     */
    @Test
    void s01_lAdministrateurVoitLesIndicateursDeLaFiliere() throws Exception {
        peuplerFiliere();

        mockMvc.perform(authentifie(get("/api/statistiques/insertion").param("filiere", filiere.getId().toString()), admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.perimetre.employeursVisibles").value(true))
            .andExpect(jsonPath("$.perimetre.exportAutorise").value(true))
            .andExpect(jsonPath("$.synthese.diplomes").value(14))
            .andExpect(jsonPath("$.synthese.declares").value(13))
            .andExpect(jsonPath("$.synthese.deduits").value(1))
            .andExpect(jsonPath("$.synthese.enPoste").value(7))
            .andExpect(jsonPath("$.synthese.enRecherche").value(5))
            .andExpect(jsonPath("$.synthese.enEtudes").value(2))
            .andExpect(jsonPath("$.synthese.tauxInsertion").value(0.583))
            .andExpect(jsonPath("$.synthese.tauxReponse").value(1.0))
            .andExpect(jsonPath("$.parPromotion.length()").value(1))
            .andExpect(jsonPath("$.parPromotion[0].cle").value("2020"))
            .andExpect(jsonPath("$.parPromotion[0].total").value(14))
            .andExpect(jsonPath("$.parNiveau[0].cle").value("INGENIEUR"))
            .andExpect(jsonPath("$.delai.base").value(7))
            .andExpect(jsonPath("$.delai.medianeMois").value(7.0))
            .andExpect(jsonPath("$.delai.partAvantDiplome").value(0.429))
            .andExpect(jsonPath("$.delai.tranches[0].cle").value("AVANT_DIPLOME"))
            .andExpect(jsonPath("$.delai.tranches[0].nombre").value(3))
            .andExpect(jsonPath("$.secteurs[0].cle").value("BTP"))
            .andExpect(jsonPath("$.secteurs[0].nombre").value(7))
            .andExpect(jsonPath("$.pays[0].cle").value("SN"))
            .andExpect(jsonPath("$.zones.senegal").value(7))
            .andExpect(jsonPath("$.zones.horsAfrique").value(0))
            .andExpect(jsonPath("$.employeurs[0].libelle").value(organisme.getNom()))
            .andExpect(jsonPath("$.employeurs[0].nombre").value(7));
    }

    @Test
    void s02_laComparaisonDesGeniesIgnoreLeFiltreDeGenie() throws Exception {
        peuplerFiliere();
        compte(TypeRole.ALUMNI, autreFiliere, SituationActuelle.EN_RECHERCHE);

        mockMvc.perform(authentifie(get("/api/statistiques/insertion").param("filiere", filiere.getId().toString()), admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.parFiliere[?(@.cle == '" + filiere.getId() + "')].total").value(14))
            .andExpect(jsonPath("$.parFiliere[?(@.cle == '" + autreFiliere.getId() + "')]").exists());
    }

    @Test
    void s03_leChefDeDepartementVoitTousLesGeniesEtLesEmployeursSansExport() throws Exception {
        peuplerFiliere();
        compte(TypeRole.ALUMNI, autreFiliere, SituationActuelle.EN_RECHERCHE);
        Utilisateur chef = compte(TypeRole.PERSONNEL, null, null);
        chefRepository.saveAndFlush(new ChefDepartement(filiere, chef, admin));

        mockMvc.perform(authentifie(get("/api/statistiques/insertion").param("filiere", filiere.getId().toString()), chef))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.perimetre.filieresDirigees[0]").value(filiere.getId().toString()))
            .andExpect(jsonPath("$.perimetre.employeursVisibles").value(true))
            .andExpect(jsonPath("$.perimetre.exportAutorise").value(false))
            .andExpect(jsonPath("$.synthese.diplomes").value(14))
            .andExpect(jsonPath("$.parFiliere[?(@.cle == '" + autreFiliere.getId() + "')]").exists())
            .andExpect(jsonPath("$.employeurs[0].nombre").value(7));
        mockMvc.perform(authentifie(get("/api/statistiques/insertion").param("filiere", autreFiliere.getId().toString()), chef))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.synthese.enRecherche").value(1));
    }

    @Test
    void s04_unEnseignantVoitToutLEcoleEnLectureSeule() throws Exception {
        mockMvc.perform(authentifie(get("/api/statistiques/insertion"), compte(TypeRole.PERSONNEL, null, null)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.perimetre.filieresDirigees.length()").value(0))
            .andExpect(jsonPath("$.perimetre.employeursVisibles").value(false))
            .andExpect(jsonPath("$.employeurs.length()").value(0));
    }

    @Test
    void s05_lesAutresRolesNOntPasAcces() throws Exception {
        for (TypeRole role : List.of(TypeRole.ETUDIANT, TypeRole.ALUMNI, TypeRole.ORGANISME)) {
            mockMvc.perform(authentifie(get("/api/statistiques/insertion"), compte(role, null, null)))
                .andExpect(status().isForbidden());
        }
    }

    @Test
    void s06_lesPetitsEffectifsSontExacts() throws Exception {
        for (int i = 0; i < 3; i++) {
            compte(TypeRole.ALUMNI, filiere, SituationActuelle.EN_POSTE);
        }
        mockMvc.perform(authentifie(get("/api/statistiques/insertion").param("filiere", filiere.getId().toString()), admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.synthese.diplomes").value(3))
            .andExpect(jsonPath("$.synthese.enRecherche").value(0))
            .andExpect(jsonPath("$.synthese.tauxInsertion").value(1.0))
            .andExpect(jsonPath("$.delai.medianeMois").value(Matchers.nullValue()));
    }

    @Test
    void s07_chaqueChangementDeSituationEstConserve() throws Exception {
        Utilisateur alumni = compte(TypeRole.ALUMNI, filiere, null);
        for (String situation : List.of("EN_RECHERCHE", "EN_RECHERCHE", "EN_POSTE")) {
            mockMvc.perform(authentifie(patch("/api/profil/me"), alumni)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"nom\":\"Test\",\"prenom\":\"Test\",\"situationActuelle\":\"" + situation + "\"}"))
                .andExpect(status().isOk());
        }
        assertThat(situationRepository.findByUtilisateur_IdOrderByDeclareeLeAsc(alumni.getId()))
            .extracting(s -> s.getSituation())
            .containsExactly(SituationActuelle.EN_RECHERCHE, SituationActuelle.EN_POSTE);
    }

    @Test
    void s08_leSecteurEstDeduitDuTexteLibre() {
        assertThat(organisme.getSecteur()).isEqualTo(SecteurActivite.BTP);
        assertThat(SecteurActivite.depuis("Paiement mobile")).isEqualTo(SecteurActivite.BANQUE_FINANCE);
        assertThat(SecteurActivite.depuis("Maintenance aéronautique")).isEqualTo(SecteurActivite.AERONAUTIQUE);
        assertThat(SecteurActivite.depuis("Accès à l’eau potable")).isEqualTo(SecteurActivite.EAU_ENVIRONNEMENT);
        assertThat(SecteurActivite.depuis("Brasserie")).isEqualTo(SecteurActivite.AUTRE);
        assertThat(SecteurActivite.depuis("  ")).isNull();
    }

    @Test
    void s09_pariteContratsEtTypesDOrganisme() throws Exception {
        peuplerFiliere();
        List<Utilisateur> alumni = comptes.stream().filter(c -> c.getRole() == TypeRole.ALUMNI).toList();
        for (int i = 0; i < alumni.size(); i++) {
            alumni.get(i).setGenre(i < 6 ? Genre.FEMME : i < 12 ? Genre.HOMME : null);
        }
        utilisateurRepository.saveAllAndFlush(alumni);

        mockMvc.perform(authentifie(get("/api/statistiques/insertion").param("filiere", filiere.getId().toString()), admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pariteParPromotion[0].femmes").value(6))
            .andExpect(jsonPath("$.pariteParPromotion[0].partFemmes").value(0.5))
            .andExpect(jsonPath("$.pariteParPromotion[0].cle").value("2020"))
            .andExpect(jsonPath("$.pariteParPromotion[0].hommes").value(6))
            .andExpect(jsonPath("$.pariteParPromotion[0].nonRenseigne").value(2))
            .andExpect(jsonPath("$.contrats[0].cle").value("CDI"))
            .andExpect(jsonPath("$.contrats[0].nombre").value(6))
            .andExpect(jsonPath("$.contrats[?(@.cle == 'ENTREPRENEUR')].nombre").value(Matchers.contains(1)))
            .andExpect(jsonPath("$.typesOrganisme[0].cle").value("ENTREPRISE"))
            .andExpect(jsonPath("$.typesOrganisme[0].nombre").value(7))
            .andExpect(jsonPath("$.contratsParSecteur[0].cle").value("BTP"))
            .andExpect(jsonPath("$.contratsParSecteur[0].total").value(7))
            .andExpect(jsonPath("$.contratsParSecteur[0].contrats[0].cle").value("CDI"))
            .andExpect(jsonPath("$.contratsParSecteur[0].contrats[0].nombre").value(6))
            .andExpect(jsonPath("$.contratsParSecteur[0].contrats[1].cle").value("ENTREPRENEUR"));
    }

    @Test
    void s10_leGenreSeDeclareSurLeProfilEtResteSurLeProfilPrive() throws Exception {
        Utilisateur alumni = compte(TypeRole.ALUMNI, filiere, null);
        mockMvc.perform(authentifie(patch("/api/profil/me"), alumni)
                .contentType(MediaType.APPLICATION_JSON).content("{\"nom\":\"Test\",\"prenom\":\"Test\",\"genre\":\"FEMME\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.genre").value("FEMME"));
        mockMvc.perform(authentifie(patch("/api/profil/me"), alumni)
                .contentType(MediaType.APPLICATION_JSON).content("{\"nom\":\"Test\",\"prenom\":\"Test\",\"genre\":\"AUTRE\"}"))
            .andExpect(status().isBadRequest());
        mockMvc.perform(authentifie(get("/api/profil/" + alumni.getId()), admin))
            .andExpect(jsonPath("$.genre").doesNotExist());
        assertThat(Genre.lire(" f ")).isEqualTo(Genre.FEMME);
        assertThat(Genre.lire("Masculin")).isEqualTo(Genre.HOMME);
        assertThat(Genre.lire("")).isNull();
    }

    private void peuplerFiliere() {
        for (int i = 0; i < 6; i++) {
            Utilisateur u = compte(TypeRole.ALUMNI, filiere, i == 0 ? SituationActuelle.ENTREPRENEUR : SituationActuelle.EN_POSTE);
            emploi(u, i < 3 ? LocalDate.of(2020, 6, 1) : LocalDate.of(2021, 3, 1));
        }
        emploi(compte(TypeRole.ALUMNI, filiere, null), LocalDate.of(2022, 1, 1));
        for (int i = 0; i < 5; i++) {
            compte(TypeRole.ALUMNI, filiere, SituationActuelle.EN_RECHERCHE);
        }
        for (int i = 0; i < 2; i++) {
            compte(TypeRole.ALUMNI, filiere, SituationActuelle.EN_ETUDES);
        }
    }

    private void emploi(Utilisateur u, LocalDate debut) {
        ExperienceProfessionelle e = new ExperienceProfessionelle();
        e.setPoste("Ingénieur");
        e.setDateDebut(debut);
        e.setOrganisme(organisme);
        e.setUtilisateur(u);
        e.setEstValide(true);
        e.setTypeContrat(TypeContrat.CDI);
        experiences.add(experienceRepository.saveAndFlush(e));
    }

    private Utilisateur compte(TypeRole role, Filiere filiereCompte, SituationActuelle situation) {
        Utilisateur u = new Utilisateur();
        u.setEmail("statistiques." + UUID.randomUUID() + "@example.invalid");
        u.setPassword("hash-de-test");
        u.setPrenom("Test");
        u.setNom(role.name());
        u.setRole(role);
        u.setStatutCompte(StatutCompte.ACTIF);
        u.setEmailVerifie(true);
        if (role == TypeRole.ALUMNI) {
            u.setFiliere(filiereCompte);
            u.setAnneeSortie(2020);
            u.setDiplome(TypeDiplome.INGENIEUR);
            u.setSituationActuelle(situation);
        }
        Utilisateur enregistre = utilisateurRepository.saveAndFlush(u);
        comptes.add(enregistre);
        return enregistre;
    }

    private MockHttpServletRequestBuilder authentifie(MockHttpServletRequestBuilder requete, Utilisateur utilisateur) {
        return requete.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.genererToken(new UtilisateurPrincipal(utilisateur)));
    }
}
