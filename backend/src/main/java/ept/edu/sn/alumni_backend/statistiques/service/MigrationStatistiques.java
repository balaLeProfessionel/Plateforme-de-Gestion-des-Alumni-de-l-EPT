package ept.edu.sn.alumni_backend.statistiques.service;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import ept.edu.sn.alumni_backend.organisme.SecteurActivite;
import lombok.RequiredArgsConstructor;

/**
 * Reprise au démarrage, idempotente :
 * 1. chaque organisme sans secteur du référentiel reçoit celui déduit de son texte libre ;
 * 2. chaque membre dont la situation est renseignée sans aucune ligne d'historique reçoit une première ligne, datée du
 *    démarrage (la date réelle de sa déclaration n'est pas connue).
 */
@Component
@RequiredArgsConstructor
public class MigrationStatistiques implements ApplicationRunner {
    private static final Logger LOGGER = LoggerFactory.getLogger(MigrationStatistiques.class);

    private final JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        List<Map<String, Object>> organismes = jdbcTemplate.queryForList(
            "select id, secteur_activite from organisme where secteur is null and secteur_activite is not null");
        int deduits = 0;
        for (Map<String, Object> ligne : organismes) {
            SecteurActivite secteur = SecteurActivite.depuis((String) ligne.get("secteur_activite"));
            if (secteur != null) {
                jdbcTemplate.update("update organisme set secteur = ? where id = ?", secteur.name(), ligne.get("id"));
                deduits++;
            }
        }
        int historiques = jdbcTemplate.update("""
            insert into situation_post_diplome (id, utilisateur_id, situation, declaree_le, source)
            select random_uuid(), u.id, u.situation_actuelle, current_timestamp, 'PROFIL' from utilisateur u
            where u.situation_actuelle is not null
              and not exists (select 1 from situation_post_diplome s where s.utilisateur_id = u.id)
            """.replace("random_uuid()", fonctionUuid()));
        if (deduits > 0 || historiques > 0) {
            LOGGER.info("Statistiques : {} secteur(s) d'organisme déduit(s), {} situation(s) reprise(s) dans l'historique.", deduits, historiques);
        }
    }

    /** gen_random_uuid() sous PostgreSQL, random_uuid() sous H2 (tests). */
    private String fonctionUuid() {
        String produit = jdbcTemplate.execute(
            (org.springframework.jdbc.core.ConnectionCallback<String>) c -> c.getMetaData().getDatabaseProductName());
        return produit != null && produit.toLowerCase().contains("h2") ? "random_uuid()" : "gen_random_uuid()";
    }
}
