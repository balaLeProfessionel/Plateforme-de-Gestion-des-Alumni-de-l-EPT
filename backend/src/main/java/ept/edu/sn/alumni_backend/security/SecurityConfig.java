package ept.edu.sn.alumni_backend.security;

import ept.edu.sn.alumni_backend.admin.PermissionAdmin;
import java.util.List;

import jakarta.servlet.DispatcherType;

import org.springframework.http.HttpMethod;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import lombok.RequiredArgsConstructor;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    private final UtilisateurDetailsService utilisateurDetailsService;
    private final JwtAuthFilter jwtAuthFilter;
    private final PremiereConnexionFilter premiereConnexionFilter;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(this.utilisateurDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config)
            throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins:http://localhost:4200}") List<String> allowedOrigins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
            @Qualifier("corsConfigurationSource") CorsConfigurationSource corsSource) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsSource))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Fin d'une réponse asynchrone (flux SSE) : la requête d'origine a déjà été authentifiée.
                .dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()
                .requestMatchers(
                    "/api/auth/register",
                    "/api/auth/login",
                    "/api/auth/google",
                    "/api/auth/google/configuration",
                    "/api/auth/google/inscription",
                    "/api/auth/mot-de-passe-oublie",
                    "/api/auth/reinitialiser-mot-de-passe",
                    "/api/auth/logout",
                    "/api/auth/verifier-otp",
                    "/api/auth/renvoyer-otp",
                    "/api/auth/refresh"
                ).permitAll()
                // Aperçu d'une invitation à représenter un organisme (#215), avant la création du compte.
                .requestMatchers(HttpMethod.GET, "/api/auth/invitations-organisme/*", "/api/auth/organismes").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/public/annuaire", "/api/public/evenements", "/api/public/temoignages", "/api/public/filieres").permitAll()
                .requestMatchers("/api/photos/**").permitAll()
                .requestMatchers("/api/evenement-images/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/offre-images/**").permitAll()
                // Administration : chaque domaine exige sa permission (voir PermissionAdmin).
                .requestMatchers("/api/admin/tableau-de-bord").hasAuthority(PermissionAdmin.CONSULTER_TABLEAU_DE_BORD.name())
                .requestMatchers("/api/admin/journal/**", "/api/admin/journal").hasAuthority(PermissionAdmin.CONSULTER_JOURNAL.name())
                .requestMatchers("/api/admin/comptes/**", "/api/admin/comptes", "/api/admin/filieres/**", "/api/admin/filieres",
                        "/api/admin/organismes/**", "/api/admin/organismes")
                    .hasAuthority(PermissionAdmin.GERER_COMPTES.name())
                .requestMatchers("/api/admin/signalements/**", "/api/admin/signalements").hasAuthority(PermissionAdmin.MODERER_PUBLICATIONS.name())
                .requestMatchers("/api/admin/communautes/**", "/api/admin/communautes").hasAuthority(PermissionAdmin.GERER_COMMUNAUTES.name())
                .requestMatchers("/api/admin/stages/**").hasAuthority(PermissionAdmin.GERER_STAGES.name())
                .requestMatchers("/api/admin/mobilites/**").hasAuthority(PermissionAdmin.GERER_MOBILITES.name())
                .requestMatchers("/api/admin/partenariats/**").hasAuthority(PermissionAdmin.GERER_PARTENARIATS.name())
                .requestMatchers("/api/admin/offres-emploi/**", "/api/admin/offres-emploi").hasAuthority(PermissionAdmin.GERER_OFFRES_EMPLOI.name())
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/stages/mes-offres", "/api/stages/mes-offres/**").hasRole("ORGANISME")
                .requestMatchers("/api/mobilites/mes-offres", "/api/mobilites/mes-offres/**").hasRole("ORGANISME")
                .requestMatchers("/api/mobilites/accueils", "/api/mobilites/accueils/**", "/api/mobilites/mes-mobilites").hasRole("ORGANISME")
                .requestMatchers("/api/organisme/me").hasRole("ORGANISME")
                .requestMatchers("/api/partenaires", "/api/partenaires/**").hasAnyRole("ETUDIANT", "ALUMNI", "PERSONNEL", "ADMIN")
                .requestMatchers("/api/partenariats/conventions", "/api/partenariats/conventions/**", "/api/partenariats/accords", "/api/partenariats/accords/**", "/api/partenariats/mon-partenariat").hasRole("ORGANISME")
                // Offres d'emploi : réservées aux personnes liées à l'école (pas aux visiteurs).
                .requestMatchers("/api/offres-emploi", "/api/offres-emploi/**")
                    .hasAnyRole("ETUDIANT", "ALUMNI", "PERSONNEL", "ORGANISME", "ADMIN")
                .requestMatchers("/api/formations/**", "/api/experiences/**")
                    .hasAnyRole("ETUDIANT", "ALUMNI", "PERSONNEL", "VISITEUR")
                .anyRequest().authenticated()
            )
            .authenticationProvider(authenticationProvider())
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterAfter(premiereConnexionFilter, JwtAuthFilter.class);

        return http.build();
    }
}
