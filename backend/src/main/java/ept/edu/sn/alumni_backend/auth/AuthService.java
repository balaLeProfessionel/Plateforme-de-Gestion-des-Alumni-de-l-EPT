package ept.edu.sn.alumni_backend.auth;

import ept.edu.sn.alumni_backend.filiere.service.FiliereService;
import ept.edu.sn.alumni_backend.admin.PermissionAdmin;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.EnumSet;
import java.util.Set;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ept.edu.sn.alumni_backend.auth.dto.*;
import ept.edu.sn.alumni_backend.auth.exception.EmailDejaUtiliseException;
import ept.edu.sn.alumni_backend.auth.exception.NomOrganismeManquantException;
import ept.edu.sn.alumni_backend.auth.exception.RoleNonAutoriseException;
import ept.edu.sn.alumni_backend.auth.exception.TokenInvalideException;
import ept.edu.sn.alumni_backend.enums.StatutCompte;
import ept.edu.sn.alumni_backend.enums.TypeRole;
import ept.edu.sn.alumni_backend.organisme.entity.Organisme;
import ept.edu.sn.alumni_backend.organisme.repository.OrganismeRepository;
import ept.edu.sn.alumni_backend.security.JwtService;
import ept.edu.sn.alumni_backend.security.RefreshTokenService;
import ept.edu.sn.alumni_backend.security.UtilisateurPrincipal;
import ept.edu.sn.alumni_backend.utilisateur.CodeVerification;
import ept.edu.sn.alumni_backend.utilisateur.CodeVerificationRepository;
import ept.edu.sn.alumni_backend.utilisateur.CodeReinitialisationMotDePasse;
import ept.edu.sn.alumni_backend.utilisateur.CodeReinitialisationMotDePasseRepository;
import ept.edu.sn.alumni_backend.utilisateur.Genre;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import ept.edu.sn.alumni_backend.utilisateur.UtilisateurRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Set<String> DOMAINES_OFFICIELS_EPT = Set.of("ept.edu.sn", "ept.sn");

    private static final Set<TypeRole> ROLES_INSCRIPTION_LIBRE =
            EnumSet.of(TypeRole.ALUMNI, TypeRole.PERSONNEL, TypeRole.ORGANISME, TypeRole.VISITEUR);

    private static final int DUREE_VALIDITE_MINUTES = 10;
    private static final int MAX_TENTATIVES = 5;

    private final UtilisateurRepository utilisateurRepository;
    private final OrganismeRepository organismeRepository;
    private final CodeVerificationRepository codeVerificationRepository;
    private final CodeReinitialisationMotDePasseRepository codeReinitialisationRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final EmailService emailService;
    private final RefreshTokenService refreshTokenService;
    private final FiliereService filiereService;

    // ==================== INSCRIPTION ====================

    @Transactional
    public InscriptionResponse inscrire(RegisterRequest request) {
        String email = normaliser(request.email());

        if (!ROLES_INSCRIPTION_LIBRE.contains(request.role())) {
            throw new RoleNonAutoriseException(
                "L'inscription n'est pas ouverte pour ce type de compte. "
                + "Les comptes étudiants sont créés par l'administration de l'EPT.");
        }
        utilisateurRepository.findByEmail(email).ifPresent(existant -> {
            throw new EmailDejaUtiliseException(existant.getStatutCompte() == StatutCompte.SUSPENDU
                ? "Un compte suspendu existe déjà avec cet email. Contactez l'administration de l'EPT pour le réactiver."
                : "Cet email est déjà utilisé");
        });
        if (request.role() == TypeRole.ORGANISME
                && (request.nomOrganisme() == null || request.nomOrganisme().isBlank())) {
            throw new NomOrganismeManquantException("Le nom de l'organisme est obligatoire");
        }

        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setNom(request.nom());
        utilisateur.setPrenom(request.prenom());
        utilisateur.setEmail(email);
        utilisateur.setPassword(passwordEncoder.encode(request.password()));
        utilisateur.setRole(request.role());
        utilisateur.setEmailVerifie(false);
        utilisateur.setStatutCompte(StatutCompte.EN_ATTENTE);
        utilisateur.setTelephone(request.telephone());
        utilisateur.setAnneeSortie(request.anneeSortie());
        utilisateur.setGenre(request.role() == TypeRole.ORGANISME ? null : request.genre());
        utilisateur.setFiliere(filiereService.exigerExistante(request.filiere()));

        if (request.role() == TypeRole.ORGANISME) {
            Organisme organisme = new Organisme();
            organisme.setNom(request.nomOrganisme());
            organisme.setEmail(email);
            organisme.setTelephone(request.telephone());
            organisme.setStatutValidation(StatutCompte.EN_ATTENTE);
            organisme = organismeRepository.save(organisme);
            
            utilisateur.setOrganisme(organisme);
        }

        utilisateur = utilisateurRepository.save(utilisateur);
    
        Utilisateur utilisateur = creerCompte(email, passwordEncoder.encode(request.password()), new ProfilInscription(
            request.nom(), request.prenom(), request.role(), request.telephone(),
            request.anneeSortie(), request.filiere(), request.nomOrganisme()));
        genererEtEnvoyerCode(utilisateur);

        return new InscriptionResponse(email,
            "Un code de vérification à 6 chiffres a été envoyé à votre adresse email.");
    }

    /**
     * Inscription avec Google : l'adresse vient du jeton Google, qui en prouve la propriété ; elle est donc
     * vérifiée d'emblée, sans code par e-mail. La validation par l'administration ne change pas : seuls les
     * alumni et le personnel à l'adresse officielle EPT sont actifs tout de suite.
     * Le mot de passe est aléatoire et inconnu : la personne en choisit un plus tard par « Mot de passe oublié ».
     */
    @Transactional
    public AuthResponse inscrireAvecGoogle(String emailGoogle, String googleSub, ProfilInscription profil) {
        String email = normaliser(emailGoogle);
        Utilisateur utilisateur = creerCompte(email, motDePasseInutilisable(), profil);
        utilisateur.setEmailVerifie(true);
        utilisateur.setGoogleSub(googleSub);
        utilisateur.setGoogleEmail(email);
        utilisateur.setMotDePasseDefini(false);
        utilisateur.setStatutCompte(statutApresVerification(utilisateur));
        utilisateur = utilisateurRepository.save(utilisateur);
        return construireReponse(jwtService.genererToken(new UtilisateurPrincipal(utilisateur)),
            refreshTokenService.creerRefreshToken(utilisateur), utilisateur, "Compte créé avec Google. Bienvenue !");
    }

    /**
     * Google prouve que la personne possède l'adresse d'un compte jamais vérifié. Ce compte a pu être créé
     * par quelqu'un d'autre avec cette adresse : son mot de passe est remplacé pour lui couper l'accès.
     */
    @Transactional
    public void verifierAdresseParGoogle(Utilisateur utilisateur) {
        if (utilisateur.isEmailVerifie()) return;
        utilisateur.setEmailVerifie(true);
        utilisateur.setPassword(motDePasseInutilisable());
        utilisateur.setMotDePasseDefini(false);
        if (utilisateur.getStatutCompte() == StatutCompte.EN_ATTENTE) {
            utilisateur.setStatutCompte(statutApresVerification(utilisateur));
        }
        codeVerificationRepository.deleteByUtilisateur(utilisateur);
        utilisateurRepository.save(utilisateur);
    }

    // ==================== VÉRIFICATION OTP ====================

    @Transactional(noRollbackFor = TokenInvalideException.class)
    public AuthResponse verifierOtp(VerifierOtpRequest request) {
        String email = normaliser(request.email());

        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
            .orElseThrow(() -> new TokenInvalideException("Aucun compte associé à cet email"));

        if (utilisateur.isEmailVerifie()) {
            throw new TokenInvalideException("Cet email est déjà vérifié, connectez-vous");
        }

        CodeVerification cv = codeVerificationRepository.findByUtilisateur(utilisateur)
            .orElseThrow(() -> new TokenInvalideException(
                "Aucun code en attente. Demandez un nouveau code."));

        if (cv.estExpire()) {
            codeVerificationRepository.delete(cv);
            throw new TokenInvalideException("Ce code a expiré. Demandez un nouveau code.");
        }
        if (cv.getTentatives() >= MAX_TENTATIVES) {
            codeVerificationRepository.delete(cv);
            throw new TokenInvalideException(
                "Trop de tentatives échouées. Demandez un nouveau code.");
        }
        if (!cv.getCode().equals(request.code())) {
            cv.setTentatives(cv.getTentatives() + 1);
            codeVerificationRepository.save(cv);
            throw new TokenInvalideException("Code incorrect");
        }

        // Code correct : la propriété de l'email est prouvée
        utilisateur.setEmailVerifie(true);

        // Le badge institutionnel ne se décide qu'ici, après preuve de propriété
        utilisateur.setStatutCompte(statutApresVerification(utilisateur));

        utilisateurRepository.save(utilisateur);
        codeVerificationRepository.delete(cv);

        // Le token n'est délivré qu'ici, une fois l'email vérifié
        String accesToken = this.jwtService.genererToken(new UtilisateurPrincipal(utilisateur));
        String refreshToken = this.refreshTokenService.creerRefreshToken(utilisateur);
        return construireReponse(accesToken, refreshToken, utilisateur, "Email vérifié. Bienvenue !");
    }

    @Transactional
    public InscriptionResponse renvoyerOtp(RenvoyerOtpRequest request) {
        String email = normaliser(request.email());

        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
            .orElseThrow(() -> new TokenInvalideException("Aucun compte associé à cet email"));

        if (utilisateur.isEmailVerifie()) {
            throw new TokenInvalideException("Cet email est déjà vérifié, connectez-vous");
        }

        // On efface l'ancien code s'il existe, puis on en génère un nouveau
        codeVerificationRepository.deleteByUtilisateur(utilisateur);
        genererEtEnvoyerCode(utilisateur);

        return new InscriptionResponse(email, "Un nouveau code a été envoyé.");
    }

    // ==================== CONNEXION ====================

    public AuthResponse connecter(LoginRequest request) {
        String email = normaliser(request.email());

        // authenticate() lève :
        //  - BadCredentialsException si identifiants faux
        //  - DisabledException si isEnabled() = false (email non vérifié OU suspendu)
        //  - LockedException si suspendu
        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(email, request.password()));

        Utilisateur utilisateur = utilisateurRepository.findByEmail(email).orElseThrow();
        String accesToken = this.jwtService.genererToken(new UtilisateurPrincipal(utilisateur));
        String refreshToken = this.refreshTokenService.creerRefreshToken(utilisateur);
        return construireReponse(accesToken, refreshToken, utilisateur, null);
    }

    @Transactional
    public MessageResponse demanderReinitialisation(MotDePasseOublieRequest request) {
        String email = normaliser(request.email());
        utilisateurRepository.findByEmail(email)
            .filter(Utilisateur::isEmailVerifie)
            .filter(utilisateur -> utilisateur.getStatutCompte() != StatutCompte.SUSPENDU)
            .ifPresent(utilisateur -> {
                codeReinitialisationRepository.deleteByUtilisateur(utilisateur);
                String code = genererCode();
                codeReinitialisationRepository.save(new CodeReinitialisationMotDePasse(
                    code,
                    LocalDateTime.now().plusMinutes(DUREE_VALIDITE_MINUTES),
                    utilisateur
                ));
                emailService.envoyerCodeReinitialisation(email, code);
            });

        return new MessageResponse(
            "Si un compte actif correspond à cette adresse, un code de réinitialisation a été envoyé."
        );
    }

    @Transactional(noRollbackFor = TokenInvalideException.class)
    public MessageResponse reinitialiserMotDePasse(ReinitialiserMotDePasseRequest request) {
        String email = normaliser(request.email());
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
            .orElseThrow(() -> new TokenInvalideException("Code invalide ou expiré"));
        CodeReinitialisationMotDePasse code = codeReinitialisationRepository
            .findByUtilisateur(utilisateur)
            .orElseThrow(() -> new TokenInvalideException("Code invalide ou expiré"));

        if (code.estExpire()) {
            codeReinitialisationRepository.delete(code);
            throw new TokenInvalideException("Code invalide ou expiré");
        }
        if (!code.getCode().equals(request.code())) {
            code.setTentatives(code.getTentatives() + 1);
            if (code.getTentatives() >= MAX_TENTATIVES) {
                codeReinitialisationRepository.delete(code);
                throw new TokenInvalideException(
                    "Trop de tentatives échouées. Demandez un nouveau code."
                );
            }
            codeReinitialisationRepository.save(code);
            throw new TokenInvalideException("Code incorrect");
        }

        utilisateur.setPassword(passwordEncoder.encode(request.nouveauMotDePasse()));
        utilisateur.setDoitChangerMotDePasse(false);
        utilisateur.setMotDePasseDefini(true);
        utilisateurRepository.save(utilisateur);
        codeReinitialisationRepository.delete(code);
        refreshTokenService.supprimerTousPour(utilisateur);

        return new MessageResponse("Votre mot de passe a été réinitialisé. Vous pouvez vous connecter.");
    }

    // ==================== CRÉATION PAR L'ADMIN ====================

    @Transactional
    public CompteCreeResponse creerCompteParAdmin(CreerCompteRequest request) {
        return creerCompteParAdmin(request, null);
    }

    /** L'auteur est noté comme créateur d'une filière saisie avec « Autre… » (TRA-14). */
    @Transactional
    public CompteCreeResponse creerCompteParAdmin(CreerCompteRequest request, Utilisateur auteur) {
        String email = normaliser(request.email());
        if (utilisateurRepository.existsByEmail(email)) {
            throw new EmailDejaUtiliseException("Cet email est déjà utilisé");
        }

        String motDePasseTemporaire = genererMotDePasseTemporaire();

        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setNom(request.nom().trim());
        utilisateur.setPrenom(request.prenom().trim());
        utilisateur.setEmail(email);
        utilisateur.setPassword(passwordEncoder.encode(motDePasseTemporaire));
        utilisateur.setRole(request.role());
        utilisateur.setStatutCompte(StatutCompte.ACTIF);
        utilisateur.setEmailVerifie(true);
        // Le mot de passe vient de l'administration : il est provisoire pour tous les comptes ainsi créés.
        utilisateur.setDoitChangerMotDePasse(true);
        utilisateur.setAnneeEntree(request.anneeEntree());
        utilisateur.setAnneeSortie(request.anneeSortie());
        utilisateur.setFiliere(filiereService.trouverOuCreer(request.filiere(), auteur));
        utilisateur.setClasse(request.role() == TypeRole.ETUDIANT ? request.classe() : null);
        utilisateur.setGenre(request.role() == TypeRole.ORGANISME ? null : request.genre());

        utilisateur = utilisateurRepository.save(utilisateur);

        return new CompteCreeResponse(
            utilisateur.getId(), utilisateur.getEmail(), utilisateur.getNom(),
            utilisateur.getPrenom(), utilisateur.getRole().name(), motDePasseTemporaire);
    }

    public AuthResponse rafraichir(RefreshRequest request) {
        Utilisateur utilisateur = refreshTokenService.verifierEtObtenirUtilisateur(request.refreshToken());

        // On délivre un nouvel access token, on garde le même refresh token (pas de rotation)
        String nouveauAccessToken = jwtService.genererToken(new UtilisateurPrincipal(utilisateur));

        return new AuthResponse(
            nouveauAccessToken,
            request.refreshToken(),   // on renvoie le même refresh token
            utilisateur.getId(),
            utilisateur.getEmail(),
            utilisateur.getNom(),
            utilisateur.getPrenom(),
            utilisateur.getRole().name(),
            utilisateur.getStatutCompte().name(),
            utilisateur.isDoitChangerMotDePasse(),
            utilisateur.getUrlPhoto(),
            null,
            PermissionAdmin.noms(utilisateur)
        );
    }

    @Transactional
    public AuthResponse changerMotDePasseInitial(
            Utilisateur utilisateur,
            ChangerMotDePasseInitialRequest request) {
        if (!utilisateur.isDoitChangerMotDePasse()) {
            throw new IllegalArgumentException("Aucun changement de mot de passe initial n'est requis");
        }

        Utilisateur utilisateurDuRefresh = refreshTokenService
            .verifierEtObtenirUtilisateur(request.refreshToken());
        if (!utilisateur.getId().equals(utilisateurDuRefresh.getId())) {
            throw new TokenInvalideException("Le refresh token ne correspond pas à la session active");
        }

        // Le mot de passe provisoire est connu d'un tiers (l'administration, ou l'exploitant pour le premier admin).
        if (passwordEncoder.matches(request.nouveauMotDePasse(), utilisateur.getPassword())) {
            throw new IllegalArgumentException("Choisissez un mot de passe différent du mot de passe provisoire.");
        }
        if (utilisateur.getRole() == TypeRole.ADMIN) {
            if (request.prenom() != null && !request.prenom().isBlank()) {
                utilisateur.setPrenom(request.prenom().trim());
            }
            if (request.nom() != null && !request.nom().isBlank()) {
                utilisateur.setNom(request.nom().trim());
            }
        }
        utilisateur.setPassword(passwordEncoder.encode(request.nouveauMotDePasse()));
        utilisateur.setDoitChangerMotDePasse(false);
        utilisateur.setMotDePasseDefini(true);
        utilisateur = utilisateurRepository.save(utilisateur);

        refreshTokenService.supprimerTousPour(utilisateur);
        String accessToken = jwtService.genererToken(new UtilisateurPrincipal(utilisateur));
        String refreshToken = refreshTokenService.creerRefreshToken(utilisateur);
        return construireReponse(
            accessToken, refreshToken, utilisateur, "Votre mot de passe a été défini."
        );
    }

    @Transactional
    public AuthResponse changerMotDePasse(
            Utilisateur utilisateur,
            ChangerMotDePasseRequest request) {
        Utilisateur gere = utilisateurRepository.findById(utilisateur.getId())
            .orElseThrow(() -> new IllegalStateException("Utilisateur introuvable"));
        if (!passwordEncoder.matches(request.motDePasseActuel(), gere.getPassword())) {
            throw new org.springframework.security.authentication.BadCredentialsException(
                "Mot de passe actuel incorrect"
            );
        }
        if (passwordEncoder.matches(request.nouveauMotDePasse(), gere.getPassword())) {
            throw new IllegalArgumentException("Le nouveau mot de passe doit être différent de l’ancien.");
        }

        gere.setPassword(passwordEncoder.encode(request.nouveauMotDePasse()));
        gere.setMotDePasseDefini(true);
        gere = utilisateurRepository.save(gere);
        refreshTokenService.supprimerTousPour(gere);
        String accessToken = jwtService.genererToken(new UtilisateurPrincipal(gere));
        String refreshToken = refreshTokenService.creerRefreshToken(gere);
        return construireReponse(
            accessToken, refreshToken, gere, "Mot de passe modifié. Les autres sessions ont été déconnectées."
        );
    }

    // ==================== OUTILS ====================

    /** Ce que la personne déclare à l'inscription, hors adresse et mot de passe. */
    public record ProfilInscription(String nom, String prenom, TypeRole role, String telephone,
                                    Integer anneeSortie, String filiere, String nomOrganisme, Genre genre) {}

    /** Règles communes aux deux inscriptions : rôle ouvert, adresse libre, nom d'organisme. */
    private Utilisateur creerCompte(String email, String motDePasseChiffre, ProfilInscription profil) {
        if (!ROLES_INSCRIPTION_LIBRE.contains(profil.role())) {
            throw new RoleNonAutoriseException(
                "L'inscription n'est pas ouverte pour ce type de compte. "
                + "Les comptes étudiants sont créés par l'administration de l'EPT.");
        }
        utilisateurRepository.findByEmail(email).ifPresent(existant -> {
            throw new EmailDejaUtiliseException(existant.getStatutCompte() == StatutCompte.SUSPENDU
                ? "Un compte suspendu existe déjà avec cet email. Contactez l'administration de l'EPT pour le réactiver."
                : "Cet email est déjà utilisé");
        });
        if (profil.role() == TypeRole.ORGANISME
                && (profil.nomOrganisme() == null || profil.nomOrganisme().isBlank())) {
            throw new NomOrganismeManquantException("Le nom de l'organisme est obligatoire");
        }

        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setNom(profil.nom());
        utilisateur.setPrenom(profil.prenom());
        utilisateur.setEmail(email);
        utilisateur.setPassword(motDePasseChiffre);
        utilisateur.setRole(profil.role());
        utilisateur.setEmailVerifie(false);
        utilisateur.setStatutCompte(StatutCompte.EN_ATTENTE);
        utilisateur.setTelephone(profil.telephone());
        utilisateur.setAnneeSortie(profil.anneeSortie());
        utilisateur.setGenre(profil.role() == TypeRole.ORGANISME ? null : profil.genre());
        utilisateur.setFiliere(filiereService.exigerExistante(profil.filiere()));

        if (profil.role() == TypeRole.ORGANISME) {
            Organisme organisme = new Organisme();
            organisme.setNom(profil.nomOrganisme());
            organisme.setEmail(email);
            organisme.setTelephone(profil.telephone());
            organisme.setStatutValidation(StatutCompte.EN_ATTENTE);
            organisme = organismeRepository.save(organisme);
            utilisateur.setOrganisme(organisme);
        }
        return utilisateurRepository.save(utilisateur);
    }

    /**
     * Une fois l'adresse prouvée : alumni et personnel à l'adresse officielle EPT sont actifs tout de suite ;
     * les autres restent EN_ATTENTE (accès complet, badge en attente de vérification par l'administration).
     */
    private StatutCompte statutApresVerification(Utilisateur utilisateur) {
        boolean institutionnel = (utilisateur.getRole() == TypeRole.ALUMNI || utilisateur.getRole() == TypeRole.PERSONNEL)
            && estEmailOfficielEpt(utilisateur.getEmail());
        return institutionnel ? StatutCompte.ACTIF : StatutCompte.EN_ATTENTE;
    }

    /** Mot de passe aléatoire que personne ne connaît : la colonne est obligatoire, la connexion passe par Google. */
    private String motDePasseInutilisable() {
        byte[] octets = new byte[32];
        new SecureRandom().nextBytes(octets);
        return passwordEncoder.encode(Base64.getEncoder().encodeToString(octets));
    }

    private void genererEtEnvoyerCode(Utilisateur utilisateur) {
        String code = genererCode();
        CodeVerification cv = new CodeVerification(
            code, LocalDateTime.now().plusMinutes(DUREE_VALIDITE_MINUTES), utilisateur);
        codeVerificationRepository.save(cv);
        emailService.envoyerCodeOtp(utilisateur.getEmail(), code);
    }

    private String genererCode() {
        return String.valueOf(new SecureRandom().nextInt(900000) + 100000);
    }

    private String genererMotDePasseTemporaire() {
        final String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
        return sb.toString();
    }

    private boolean estEmailOfficielEpt(String email) {
        int arobase = email.indexOf('@');
        if (arobase < 0) return false;
        return DOMAINES_OFFICIELS_EPT.contains(email.substring(arobase + 1));
    }

    private String normaliser(String email) {
        return email == null ? null : email.toLowerCase().trim();
    }

    /** Ouvre une session pour un compte déjà authentifié par un autre moyen (Google) : jetons d'accès et de rafraîchissement. */
    public AuthResponse ouvrirSession(Utilisateur utilisateur) {
        String accessToken = jwtService.genererToken(new UtilisateurPrincipal(utilisateur));
        String refreshToken = refreshTokenService.creerRefreshToken(utilisateur);
        return construireReponse(accessToken, refreshToken, utilisateur, null);
    }

    private AuthResponse construireReponse(String accessToken, String refreshToken, Utilisateur u, String message) {
        return new AuthResponse(accessToken, refreshToken, u.getId(), u.getEmail(), u.getNom(), u.getPrenom(),
                u.getRole().name(), u.getStatutCompte().name(), u.isDoitChangerMotDePasse(), u.getUrlPhoto(), message,
                PermissionAdmin.noms(u));
    }

    public void deconnecter(String refreshToken) {
        refreshTokenService.supprimerRefreshToken(refreshToken);
    }
}
