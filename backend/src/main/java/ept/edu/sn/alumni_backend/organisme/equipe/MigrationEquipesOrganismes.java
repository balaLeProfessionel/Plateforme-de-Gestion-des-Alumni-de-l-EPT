package ept.edu.sn.alumni_backend.organisme.equipe;

import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * Passage à plusieurs comptes par organisme (#215), idempotent :
 * <ul>
 *   <li>ddl-auto=update ne retire jamais la contrainte d'unicité de l'ancien lien un-à-un sur utilisateur.organisme_id :
 *   elle est retirée ici, quel que soit le nom que Hibernate lui avait donné ;</li>
 *   <li>chaque compte organisme existant, seul représentant de son organisme, en devient administrateur.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class MigrationEquipesOrganismes implements ApplicationRunner {
    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments arguments) {
        List<String> contraintes = jdbcTemplate.queryForList("""
            select tc.constraint_name from information_schema.table_constraints tc
            join information_schema.key_column_usage k
              on k.constraint_name = tc.constraint_name and k.table_name = tc.table_name
            where lower(tc.table_name) = 'utilisateur' and tc.constraint_type = 'UNIQUE'
              and lower(k.column_name) = 'organisme_id'
            """, String.class);
        for (String contrainte : contraintes) {
            jdbcTemplate.execute("alter table utilisateur drop constraint if exists \"" + contrainte.replace("\"", "") + "\"");
        }
        jdbcTemplate.update("""
            update utilisateur set role_organisme = 'ADMINISTRATEUR'
            where role = 'ORGANISME' and organisme_id is not null and role_organisme is null
            """);
    }
}
