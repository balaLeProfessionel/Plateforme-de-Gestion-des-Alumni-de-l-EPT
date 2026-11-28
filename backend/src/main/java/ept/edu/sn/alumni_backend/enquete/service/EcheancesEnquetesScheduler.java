package ept.edu.sn.alumni_backend.enquete.service;

import java.time.Instant;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import ept.edu.sn.alumni_backend.enquete.StatutCampagne;
import ept.edu.sn.alumni_backend.enquete.entity.CampagneEnquete;
import ept.edu.sn.alumni_backend.enquete.repository.CampagneEnqueteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Toutes les minutes : ouverture des campagnes programmées dont la date est arrivée, clôture des campagnes échues,
 * puis rappels J-7 et J-2. Chaque campagne est traitée dans sa propre transaction : une erreur n'arrête pas les autres.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EcheancesEnquetesScheduler {
    private final CampagneEnqueteRepository campagneRepository;
    private final CampagneService campagneService;
    private final RelancesEnqueteService relances;

    @Scheduled(fixedRate = 60_000, initialDelay = 60_000)
    public void actualiser() {
        actualiser(Instant.now());
    }

    public void actualiser(Instant maintenant) {
        for (CampagneEnquete campagne : campagneRepository.findByStatutAndDateOuvertureLessThanEqual(StatutCampagne.PROGRAMMEE, maintenant)) {
            executer(() -> campagneService.ouvrirSiEchue(campagne.getId(), maintenant), campagne, "l'ouverture");
        }
        for (CampagneEnquete campagne : campagneRepository.findByStatutAndDateClotureLessThanEqual(StatutCampagne.OUVERTE, maintenant)) {
            executer(() -> campagneService.cloturerSiEchue(campagne.getId(), maintenant), campagne, "la clôture");
        }
        try {
            relances.envoyerRappelsAutomatiques(maintenant);
        } catch (RuntimeException erreur) {
            log.error("Rappels d'enquête impossibles", erreur);
        }
    }

    private static void executer(Runnable action, CampagneEnquete campagne, String quoi) {
        try {
            action.run();
        } catch (RuntimeException erreur) {
            log.error("Échec de {} de la campagne {}", quoi, campagne.getId(), erreur);
        }
    }
}
