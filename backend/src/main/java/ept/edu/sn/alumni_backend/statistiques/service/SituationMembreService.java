package ept.edu.sn.alumni_backend.statistiques.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ept.edu.sn.alumni_backend.enums.TypeRole;
import ept.edu.sn.alumni_backend.parcours.repository.ExperienceRepository;
import ept.edu.sn.alumni_backend.statistiques.SourceSituation;
import ept.edu.sn.alumni_backend.statistiques.dto.SituationMembreResponse;
import ept.edu.sn.alumni_backend.statistiques.entity.SituationPostDiplome;
import ept.edu.sn.alumni_backend.statistiques.repository.SituationPostDiplomeRepository;
import ept.edu.sn.alumni_backend.utilisateur.SituationActuelle;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import ept.edu.sn.alumni_backend.utilisateur.UtilisateurRepository;
import lombok.RequiredArgsConstructor;

/**
 * Encart « Où en êtes-vous ? » : un alumni déclare sa situation en un clic, ou la reporte de 30 jours. Une déclaration
 * passe par l'historique (comme depuis le profil) et efface le report.
 */
@Service
@RequiredArgsConstructor
public class SituationMembreService {
    static final int MOIS_AVANT_NOUVELLE_DEMANDE = 12;
    static final int JOURS_DE_REPORT = 30;
    private static final ZoneId THIES = ZoneId.of("Africa/Dakar");

    private final UtilisateurRepository utilisateurRepository;
    private final SituationPostDiplomeRepository situationRepository;
    private final ExperienceRepository experienceRepository;
    private final HistoriqueSituations historique;

    @Transactional(readOnly = true)
    public SituationMembreResponse consulter(Utilisateur membre) {
        return versReponse(recharger(membre));
    }

    @Transactional
    public SituationMembreResponse declarer(Utilisateur membre, SituationActuelle situation) {
        Utilisateur gere = exigerAlumni(membre);
        SituationActuelle avant = gere.getSituationActuelle();
        gere.setSituationActuelle(situation);
        gere.setSituationReporteeJusquAu(null);
        utilisateurRepository.save(gere);
        if (avant == situation) {
            // Confirmer la même situation compte aussi : la déclaration redevient récente.
            situationRepository.save(new SituationPostDiplome(gere, situation, SourceSituation.PROFIL));
        } else {
            historique.consigner(gere, avant, SourceSituation.PROFIL);
        }
        return versReponse(gere);
    }

    @Transactional
    public SituationMembreResponse reporter(Utilisateur membre) {
        Utilisateur gere = exigerAlumni(membre);
        gere.setSituationReporteeJusquAu(LocalDate.now(THIES).plusDays(JOURS_DE_REPORT));
        return versReponse(utilisateurRepository.save(gere));
    }

    private SituationMembreResponse versReponse(Utilisateur membre) {
        LocalDate aujourdHui = LocalDate.now(THIES);
        List<SituationPostDiplome> declarations = situationRepository.findByUtilisateur_IdOrderByDeclareeLeAsc(membre.getId());
        Instant derniere = declarations.isEmpty() ? null : declarations.getLast().getDeclareeLe();
        boolean ancienne = membre.getSituationActuelle() == null || derniere == null
            || derniere.isBefore(aujourdHui.minusMonths(MOIS_AVANT_NOUVELLE_DEMANDE).atStartOfDay(THIES).toInstant());
        boolean reportee = membre.getSituationReporteeJusquAu() != null && membre.getSituationReporteeJusquAu().isAfter(aujourdHui);
        return new SituationMembreResponse(
            membre.getSituationActuelle() == null ? null : membre.getSituationActuelle().name(),
            derniere == null ? null : derniere.truncatedTo(ChronoUnit.SECONDS),
            experienceRepository.posteEnCours(membre.getId(), aujourdHui),
            membre.getRole() == TypeRole.ALUMNI && ancienne && !reportee);
    }

    private Utilisateur recharger(Utilisateur membre) {
        return utilisateurRepository.findById(membre.getId()).orElseThrow(() -> new IllegalStateException("Utilisateur introuvable"));
    }

    private Utilisateur exigerAlumni(Utilisateur membre) {
        Utilisateur gere = recharger(membre);
        if (gere.getRole() != TypeRole.ALUMNI) {
            throw new SecurityException("Seuls les diplômés déclarent leur situation après le diplôme.");
        }
        return gere;
    }
}
