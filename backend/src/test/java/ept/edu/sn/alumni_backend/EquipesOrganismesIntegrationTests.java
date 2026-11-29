package ept.edu.sn.alumni_backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import ept.edu.sn.alumni_backend.admin.PermissionAdmin;
import ept.edu.sn.alumni_backend.enums.StatutCompte;
import ept.edu.sn.alumni_backend.enums.TypeRole;
import ept.edu.sn.alumni_backend.organisme.RoleOrganisme;
import ept.edu.sn.alumni_backend.organisme.entity.Organisme;
import ept.edu.sn.alumni_backend.organisme.equipe.InvitationOrganismeCreee;
import ept.edu.sn.alumni_backend.organisme.repository.OrganismeRepository;
import ept.edu.sn.alumni_backend.security.JwtService;
import ept.edu.sn.alumni_backend.security.RefreshTokenService;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import ept.edu.sn.alumni_backend.stage.StatutOffre;
import ept.edu.sn.alumni_backend.stage.TypeStage;
import ept.edu.sn.alumni_backend.stage.entity.OffreStage;
import ept.edu.sn.alumni_backend.stage.repository.OffreStageRepository;
import ept.edu.sn.alumni_backend.utilisateur.CodeVerificationRepository;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import ept.edu.sn.alumni_backend.utilisateur.UtilisateurRepository;

/**
 * Comptes entreprises (#215) : plusieurs comptes par organisme, rattachement à l'inscription sans doublon,
 * invitations, demandes, rôles, retrait, et fusion des doublons par l'administration.
 */
@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class EquipesOrganismesIntegrationTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private OrganismeRepository organismeRepository;
    @Autowired private OffreStageRepository offreStageRepository;
    @Autowired private CodeVerificationRepository codeVerificationRepository;
    @Autowired private RefreshTokenService refreshTokenService;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ApplicationEvents evenements;

    private final String suffixe = UUID.randomUUID().toString().substring(0, 8);
    private final List<UUID> organismes = new ArrayList<>();

    /** La base est partagée : tout ce qui référence les comptes de ce test est supprimé, enfants d'abord. */
    @AfterEach
    void nettoyer() {
        List<Utilisateur> comptes = utilisateurRepository.findAll().stream()
            .filter(compte -> compte.getEmail() != null && compte.getEmail().contains(suffixe)).toList();
        for (Utilisateur compte : comptes) {
            jdbc.update("delete from notifications where destinataire_id = ?", compte.getId());
            jdbc.update("delete from actions_admin where cible_id = ? or admin_id = ?", compte.getId(), compte.getId());
            jdbc.update("delete from invitation_organisme where invitee_par_id = ?", compte.getId());
            jdbc.update("delete from offre_stage where creee_par_id = ?", compte.getId());
            codeVerificationRepository.findByUtilisateur(compte).ifPresent(codeVerificationRepository::delete);
            refreshTokenService.supprimerTousPour(compte);
        }
        utilisateurRepository.deleteAll(comptes);
        for (UUID id : organismes) {
            jdbc.update("delete from actions_admin where organisme_cible_id = ?", id);
            jdbc.update("delete from invitation_organisme where organisme_id = ?", id);
        }
        organismes.forEach(id -> organismeRepository.findById(id).ifPresent(organismeRepository::delete));
    }

    // ==================== INSCRIPTION ====================

    @Test
    void sInscrireSurUnOrganismeExistantNeCreePasDeDoublonEtDemandeAccord() throws Exception {
        Organisme organisme = organisme("Sonatel " + suffixe, StatutCompte.ACTIF);
        administrateur(organisme);
        long avant = organismeRepository.count();

        inscrire("choix", organisme.getId(), null, null);
        // Un nom saisi semblable (casse, forme juridique) retrouve l'organisme existant.
        inscrire("saisie", null, "SONATEL " + suffixe.toUpperCase() + " S.A.", null);

        assertThat(organismeRepository.count()).isEqualTo(avant);
        for (String qui : List.of("choix", "saisie")) {
            Utilisateur compte = compte(qui);
            assertThat(compte.getOrganisme()).isNull();
            assertThat(compte.getOrganismeDemande().getId()).isEqualTo(organisme.getId());
            assertThat(compte.getStatutCompte()).isEqualTo(StatutCompte.EN_ATTENTE);
        }
    }

    @Test
    void laRecherchePubliqueProposeLesOrganismesARejoindreSansLEptNiLesSuspendus() throws Exception {
        Organisme ouvert = organisme("Recherche " + suffixe, StatutCompte.ACTIF);
        organisme("Recherche " + suffixe + " fermee", StatutCompte.SUSPENDU);

        mockMvc.perform(get("/api/auth/organismes").param("q", "recherche " + suffixe))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(ouvert.getId().toString()));
        mockMvc.perform(get("/api/auth/organismes").param("q", "Ecole polytechnique"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.nom =~ /.*[Pp]olytechnique.*/)]").doesNotExist());
    }

    @Test
    void unNouvelOrganismeFaitDuPremierCompteSonAdministrateurAValiderParLEpt() throws Exception {
        inscrire("fondateur", null, "Nouvelle entreprise " + suffixe, null);

        Utilisateur fondateur = compte("fondateur");
        organismes.add(fondateur.getOrganisme().getId());
        assertThat(fondateur.getRoleOrganisme()).isEqualTo(RoleOrganisme.ADMINISTRATEUR);
        assertThat(organismeRepository.findById(fondateur.getOrganisme().getId()).orElseThrow().getStatutValidation())
            .isEqualTo(StatutCompte.EN_ATTENTE);
        assertThat(fondateur.getStatutCompte()).isEqualTo(StatutCompte.EN_ATTENTE);
    }

    @Test
    void uneDemandeEnAttenteNeDonneAccesNiAuxOffresNiALEquipe() throws Exception {
        Organisme organisme = organisme("Orange " + suffixe, StatutCompte.ACTIF);
        Utilisateur admin = administrateur(organisme);
        offre(organisme, admin);
        Utilisateur demandeur = demandeur(organisme);

        mockMvc.perform(authentifie(get("/api/organisme/me/rattachement"), demandeur))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.etat").value("DEMANDE_EN_ATTENTE"))
            .andExpect(jsonPath("$.organismeNom").value(organisme.getNom()));
        mockMvc.perform(authentifie(get("/api/stages/mes-offres"), demandeur))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(authentifie(get("/api/organisme/equipe"), demandeur)).andExpect(status().isNotFound());
    }

    // ==================== DEMANDES ====================

    @Test
    void lAdministrateurAccepteUneDemandeEtLesDeuxComptesGerentLesMemesOffres() throws Exception {
        Organisme organisme = organisme("Expresso " + suffixe, StatutCompte.ACTIF);
        Utilisateur admin = administrateur(organisme);
        OffreStage offre = offre(organisme, admin);
        Utilisateur demandeur = demandeur(organisme);

        mockMvc.perform(authentifie(get("/api/organisme/equipe"), admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.demandes[0].id").value(demandeur.getId().toString()));
        mockMvc.perform(authentifie(patch("/api/organisme/equipe/demandes/{id}/accepter", demandeur.getId()), admin))
            .andExpect(status().isNoContent());

        Utilisateur recruteur = utilisateurRepository.findById(demandeur.getId()).orElseThrow();
        assertThat(recruteur.getStatutCompte()).isEqualTo(StatutCompte.ACTIF);
        assertThat(recruteur.getRoleOrganisme()).isEqualTo(RoleOrganisme.RECRUTEUR);
        for (Utilisateur compte : List.of(admin, recruteur)) {
            mockMvc.perform(authentifie(get("/api/stages/mes-offres"), compte))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(offre.getId().toString()));
        }
        assertThat(jdbc.queryForObject("select count(*) from actions_admin where cible_id = ? and type = 'RATTACHEMENT_ORGANISME'",
            Long.class, recruteur.getId())).isEqualTo(1L);
        // Un recruteur voit l'équipe mais ne la gère pas.
        mockMvc.perform(authentifie(get("/api/organisme/equipe"), recruteur))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.monRole").value("RECRUTEUR"))
            .andExpect(jsonPath("$.membres.length()").value(2))
            .andExpect(jsonPath("$.demandes.length()").value(0));
        mockMvc.perform(authentifie(post("/api/organisme/equipe/invitations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"x." + suffixe + "@example.invalid\",\"role\":\"RECRUTEUR\"}"), recruteur))
            .andExpect(status().isForbidden());
    }

    @Test
    void refuserUneDemandeDesactiveLeCompteSansToucherALOrganisme() throws Exception {
        Organisme organisme = organisme("Free " + suffixe, StatutCompte.ACTIF);
        Utilisateur admin = administrateur(organisme);
        Utilisateur demandeur = demandeur(organisme);

        mockMvc.perform(authentifie(patch("/api/organisme/equipe/demandes/{id}/refuser", demandeur.getId()), admin))
            .andExpect(status().isNoContent());

        assertThat(utilisateurRepository.findById(demandeur.getId()).orElseThrow().getStatutCompte()).isEqualTo(StatutCompte.SUSPENDU);
        assertThat(organismeRepository.findById(organisme.getId()).orElseThrow().getStatutValidation()).isEqualTo(StatutCompte.ACTIF);
        mockMvc.perform(authentifie(patch("/api/organisme/equipe/demandes/{id}/accepter", demandeur.getId()), admin))
            .andExpect(status().isConflict());
    }

    @Test
    void lEptPeutValiderUneDemandeALaPlaceDeLOrganisme() throws Exception {
        Organisme organisme = organisme("Wave " + suffixe, StatutCompte.ACTIF);
        administrateur(organisme);
        Utilisateur demandeur = demandeur(organisme);
        Utilisateur adminEpt = adminEpt();

        mockMvc.perform(authentifie(patch("/api/admin/comptes/{id}/valider", demandeur.getId()), adminEpt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nomOrganisme").value(organisme.getNom()));

        Utilisateur rattache = utilisateurRepository.findById(demandeur.getId()).orElseThrow();
        assertThat(rattache.getOrganisme().getId()).isEqualTo(organisme.getId());
        assertThat(rattache.getRoleOrganisme()).isEqualTo(RoleOrganisme.RECRUTEUR);
    }

    // ==================== INVITATIONS ====================

    @Test
    void uneInvitationRattacheLeCollegueDirectementEtNeSertQuUneFois() throws Exception {
        Organisme organisme = organisme("Kirène " + suffixe, StatutCompte.ACTIF);
        Utilisateur admin = administrateur(organisme);
        String email = "invite." + suffixe + "@example.invalid";

        mockMvc.perform(authentifie(post("/api/organisme/equipe/invitations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email.toUpperCase() + "\",\"role\":\"ADMINISTRATEUR\"}"), admin))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.email").value(email));
        String lien = evenements.stream(InvitationOrganismeCreee.class).filter(evenement -> evenement.email().equals(email))
            .findFirst().orElseThrow().lien();
        String jeton = lien.substring(lien.indexOf("invitation=") + "invitation=".length());

        mockMvc.perform(get("/api/auth/invitations-organisme/{jeton}", jeton))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.organismeNom").value(organisme.getNom()))
            .andExpect(jsonPath("$.role").value("ADMINISTRATEUR"));

        // Seule l'adresse invitée peut utiliser le lien.
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(corpsInscription("autre." + suffixe + "@example.invalid", null, null, jeton)))
            .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(corpsInscription(email, null, null, jeton)))
            .andExpect(status().isCreated());

        Utilisateur invite = utilisateurRepository.findByEmail(email).orElseThrow();
        assertThat(invite.getOrganisme().getId()).isEqualTo(organisme.getId());
        assertThat(invite.getRoleOrganisme()).isEqualTo(RoleOrganisme.ADMINISTRATEUR);
        String code = codeVerificationRepository.findByUtilisateur(invite).orElseThrow().getCode();
        mockMvc.perform(post("/api/auth/verifier-otp").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"code\":\"" + code + "\"}"))
            .andExpect(status().isOk());
        // L'invitation d'un organisme validé vaut validation : pas de passage par l'EPT.
        assertThat(utilisateurRepository.findByEmail(email).orElseThrow().getStatutCompte()).isEqualTo(StatutCompte.ACTIF);

        mockMvc.perform(get("/api/auth/invitations-organisme/{jeton}", jeton)).andExpect(status().isNotFound());
    }

    @Test
    void uneInvitationAnnuleeNEstPlusValableEtUneAdresseDejaInscriteEstRefusee() throws Exception {
        Organisme organisme = organisme("Senelec " + suffixe, StatutCompte.ACTIF);
        Utilisateur admin = administrateur(organisme);
        String email = "annule." + suffixe + "@example.invalid";

        String reponse = mockMvc.perform(authentifie(post("/api/organisme/equipe/invitations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"role\":\"RECRUTEUR\"}"), admin))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(reponse, "$.id");
        String lien = evenements.stream(InvitationOrganismeCreee.class).filter(evenement -> evenement.email().equals(email))
            .findFirst().orElseThrow().lien();
        String jeton = lien.substring(lien.indexOf("invitation=") + "invitation=".length());

        mockMvc.perform(authentifie(delete("/api/organisme/equipe/invitations/{id}", id), admin)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/auth/invitations-organisme/{jeton}", jeton)).andExpect(status().isNotFound());

        mockMvc.perform(authentifie(post("/api/organisme/equipe/invitations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + admin.getEmail() + "\",\"role\":\"RECRUTEUR\"}"), admin))
            .andExpect(status().isConflict());
    }

    // ==================== MEMBRES ====================

    @Test
    void lOrganismeGardeToujoursUnAdministrateurEtUnRetraitDesactiveLeCompte() throws Exception {
        Organisme organisme = organisme("Total " + suffixe, StatutCompte.ACTIF);
        Utilisateur admin = administrateur(organisme);
        Utilisateur recruteur = membre("recruteur", organisme, RoleOrganisme.RECRUTEUR);
        OffreStage offre = offre(organisme, recruteur);

        mockMvc.perform(authentifie(patch("/api/organisme/equipe/membres/{id}/role", admin.getId())
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"RECRUTEUR\"}"), admin))
            .andExpect(status().isConflict());
        mockMvc.perform(authentifie(patch("/api/organisme/equipe/membres/{id}/retirer", admin.getId()), admin))
            .andExpect(status().isConflict());

        mockMvc.perform(authentifie(patch("/api/organisme/equipe/membres/{id}/retirer", recruteur.getId()), admin))
            .andExpect(status().isNoContent());
        Utilisateur retire = utilisateurRepository.findById(recruteur.getId()).orElseThrow();
        assertThat(retire.getStatutCompte()).isEqualTo(StatutCompte.SUSPENDU);
        assertThat(retire.getOrganisme()).isNull();
        // Ses offres restent à l'organisme.
        assertThat(offreStageRepository.findById(offre.getId()).orElseThrow().getOrganisme().getId()).isEqualTo(organisme.getId());

        Utilisateur second = membre("second", organisme, RoleOrganisme.RECRUTEUR);
        mockMvc.perform(authentifie(patch("/api/organisme/equipe/membres/{id}/role", second.getId())
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ADMINISTRATEUR\"}"), admin))
            .andExpect(status().isNoContent());
        mockMvc.perform(authentifie(patch("/api/organisme/equipe/membres/{id}/role", admin.getId())
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"RECRUTEUR\"}"), admin))
            .andExpect(status().isNoContent());
    }

    @Test
    void seulUnAdministrateurModifieLaFicheDeLOrganisme() throws Exception {
        Organisme organisme = organisme("Fiche " + suffixe, StatutCompte.ACTIF);
        Utilisateur admin = administrateur(organisme);
        Utilisateur recruteur = membre("recruteur", organisme, RoleOrganisme.RECRUTEUR);
        String corps = "{\"description\":\"Opérateur\",\"secteurActivite\":\"Télécoms\",\"typeOrganisme\":\"ENTREPRISE\"}";

        mockMvc.perform(authentifie(patch("/api/organisme/me").contentType(MediaType.APPLICATION_JSON).content(corps), recruteur))
            .andExpect(status().isForbidden());
        mockMvc.perform(authentifie(patch("/api/organisme/me").contentType(MediaType.APPLICATION_JSON).content(corps), admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.description").value("Opérateur"));
    }

    @Test
    void lAnnuaireMontreUneSeuleCarteParOrganisme() throws Exception {
        Organisme organisme = organisme("Annuaire " + suffixe, StatutCompte.ACTIF);
        administrateur(organisme);
        membre("deuxieme", organisme, RoleOrganisme.RECRUTEUR);
        Utilisateur lecteur = membre("lecteur", null, null);
        lecteur.setRole(TypeRole.ALUMNI);
        lecteur = utilisateurRepository.saveAndFlush(lecteur);

        mockMvc.perform(authentifie(get("/api/annuaire").param("recherche", "Annuaire " + suffixe), lecteur))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(authentifie(get("/api/organisme/{id}", organisme.getId()), lecteur))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nom").value(organisme.getNom()));
    }

    // ==================== FUSION ====================

    @Test
    void laFusionRattacheToutAuGardeEtLaTraceDansLeJournal() throws Exception {
        Organisme garde = organisme("Ciment du Sahel " + suffixe, StatutCompte.ACTIF);
        Organisme doublon = organisme("CIMENT DU SAHEL " + suffixe + " SA", StatutCompte.EN_ATTENTE);
        doublon.setSiteWeb("https://exemple.invalid");
        doublon = organismeRepository.saveAndFlush(doublon);
        administrateur(garde);
        Utilisateur deuxieme = membre("deuxieme", doublon, RoleOrganisme.ADMINISTRATEUR);
        OffreStage offre = offre(doublon, deuxieme);
        Utilisateur adminEpt = adminEpt();

        mockMvc.perform(authentifie(get("/api/admin/organismes/doublons"), adminEpt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.premier.id == '" + garde.getId() + "' || @.second.id == '" + garde.getId() + "')]").exists());
        mockMvc.perform(authentifie(post("/api/admin/organismes/fusion").contentType(MediaType.APPLICATION_JSON)
                .content("{\"gardeId\":\"" + garde.getId() + "\",\"doublonId\":\"" + doublon.getId() + "\"}"), adminEpt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.rattaches.comptes").value(1))
            .andExpect(jsonPath("$.rattaches['offres de stage']").value(1));

        assertThat(organismeRepository.findById(doublon.getId())).isEmpty();
        Utilisateur rattache = utilisateurRepository.findById(deuxieme.getId()).orElseThrow();
        assertThat(rattache.getOrganisme().getId()).isEqualTo(garde.getId());
        assertThat(rattache.getRoleOrganisme()).isEqualTo(RoleOrganisme.ADMINISTRATEUR);
        assertThat(offreStageRepository.findById(offre.getId()).orElseThrow().getOrganisme().getId()).isEqualTo(garde.getId());
        assertThat(organismeRepository.findById(garde.getId()).orElseThrow().getSiteWeb()).isEqualTo("https://exemple.invalid");
        assertThat(jdbc.queryForObject("select count(*) from actions_admin where organisme_cible_id = ? and type = 'FUSION_ORGANISMES'",
            Long.class, garde.getId())).isEqualTo(1L);
        mockMvc.perform(authentifie(get("/api/admin/organismes/{id}", garde.getId()), adminEpt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.comptes.length()").value(2));
        mockMvc.perform(authentifie(get("/api/admin/journal"), adminEpt))
            .andExpect(status().isOk());
    }

    @Test
    void seulLAdministrationFusionneEtJamaisLEptDansUnAutre() throws Exception {
        Organisme garde = organisme("Garde " + suffixe, StatutCompte.ACTIF);
        Utilisateur admin = administrateur(garde);
        Organisme ept = organismeRepository.findFirstByEtablissementEptTrue().orElseThrow();
        String corps = "{\"gardeId\":\"" + garde.getId() + "\",\"doublonId\":\"" + ept.getId() + "\"}";

        mockMvc.perform(authentifie(post("/api/admin/organismes/fusion").contentType(MediaType.APPLICATION_JSON).content(corps), admin))
            .andExpect(status().isForbidden());
        mockMvc.perform(authentifie(post("/api/admin/organismes/fusion").contentType(MediaType.APPLICATION_JSON).content(corps), adminEpt()))
            .andExpect(status().isConflict());
    }

    // ==================== OUTILS ====================

    private void inscrire(String qui, UUID organismeId, String nom, String jeton) throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(corpsInscription(qui + "." + suffixe + "@example.invalid", organismeId, nom, jeton)))
            .andExpect(status().isCreated());
    }

    private String corpsInscription(String email, UUID organismeId, String nom, String jeton) {
        return "{\"nom\":\"Ndiaye\",\"prenom\":\"Fatou\",\"email\":\"" + email + "\",\"password\":\"MotDePasse2026!\","
            + "\"role\":\"ORGANISME\""
            + (organismeId == null ? "" : ",\"organismeId\":\"" + organismeId + "\"")
            + (nom == null ? "" : ",\"nomOrganisme\":\"" + nom + "\"")
            + (jeton == null ? "" : ",\"jetonInvitation\":\"" + jeton + "\"")
            + "}";
    }

    private Utilisateur compte(String qui) {
        return utilisateurRepository.findByEmail(qui + "." + suffixe + "@example.invalid").orElseThrow();
    }

    private Organisme organisme(String nom, StatutCompte statut) {
        Organisme organisme = new Organisme();
        organisme.setNom(nom);
        organisme.setStatutValidation(statut);
        organisme = organismeRepository.saveAndFlush(organisme);
        organismes.add(organisme.getId());
        return organisme;
    }

    private Utilisateur administrateur(Organisme organisme) {
        return membre("admin", organisme, RoleOrganisme.ADMINISTRATEUR);
    }

    private Utilisateur membre(String qui, Organisme organisme, RoleOrganisme role) {
        Utilisateur compte = new Utilisateur();
        compte.setEmail(qui + "-" + UUID.randomUUID().toString().substring(0, 6) + "." + suffixe + "@example.invalid");
        compte.setPassword("hash-de-test");
        compte.setPrenom("Awa");
        compte.setNom(qui + "-" + suffixe);
        compte.setRole(TypeRole.ORGANISME);
        compte.setStatutCompte(StatutCompte.ACTIF);
        compte.setEmailVerifie(true);
        compte.setOrganisme(organisme);
        compte.setRoleOrganisme(role);
        return utilisateurRepository.saveAndFlush(compte);
    }

    private Utilisateur demandeur(Organisme organisme) {
        Utilisateur compte = membre("demandeur", null, null);
        compte.setOrganismeDemande(organisme);
        compte.setStatutCompte(StatutCompte.EN_ATTENTE);
        return utilisateurRepository.saveAndFlush(compte);
    }

    private Utilisateur adminEpt() {
        Utilisateur compte = membre("adminept", null, null);
        compte.setRole(TypeRole.ADMIN);
        compte.getPermissionsAdmin().add(PermissionAdmin.GERER_COMPTES);
        compte.getPermissionsAdmin().add(PermissionAdmin.CONSULTER_JOURNAL);
        return utilisateurRepository.saveAndFlush(compte);
    }

    private OffreStage offre(Organisme organisme, Utilisateur auteur) {
        OffreStage offre = new OffreStage();
        offre.setOrganisme(organisme);
        offre.setTitre("Stage " + suffixe);
        offre.setDescription("Description");
        offre.setCompetences("Java");
        offre.setDureeMois(3);
        offre.setTypeStage(TypeStage.values()[0]);
        offre.setDateLimiteCandidature(LocalDate.now().plusMonths(1));
        offre.setStatut(StatutOffre.PUBLIEE);
        offre.setCreeePar(auteur);
        offre.setCreeeLe(Instant.now());
        return offreStageRepository.saveAndFlush(offre);
    }

    private MockHttpServletRequestBuilder authentifie(MockHttpServletRequestBuilder requete, Utilisateur utilisateur) {
        return requete.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.genererToken(new UtilisateurPrincipal(utilisateur)));
    }
}
