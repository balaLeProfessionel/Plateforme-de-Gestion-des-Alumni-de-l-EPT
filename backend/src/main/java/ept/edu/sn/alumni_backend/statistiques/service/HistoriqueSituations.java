package ept.edu.sn.alumni_backend.statistiques.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import ept.edu.sn.alumni_backend.statistiques.SourceSituation;
import ept.edu.sn.alumni_backend.statistiques.entity.SituationPostDiplome;
import ept.edu.sn.alumni_backend.statistiques.repository.SituationPostDiplomeRepository;
import ept.edu.sn.alumni_backend.utilisateur.SituationActuelle;
import ept.edu.sn.alumni_backend.utilisateur.Utilisateur;
import lombok.RequiredArgsConstructor;

/** Ajoute une ligne à l'historique quand la situation d'un membre change ; un effacement n'est pas une déclaration. */
@Component
@RequiredArgsConstructor
public class HistoriqueSituations {
    private final SituationPostDiplomeRepository repository;

    @Transactional
    public void consigner(Utilisateur utilisateur, SituationActuelle avant, SourceSituation source) {
        SituationActuelle apres = utilisateur.getSituationActuelle();
        if (apres != null && apres != avant) {
            repository.save(new SituationPostDiplome(utilisateur, apres, source));
        }
    }
}
