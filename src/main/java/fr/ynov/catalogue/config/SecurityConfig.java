package fr.ynov.catalogue.config;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    static final String USER = "USER";
    static final String ADMIN = "ADMIN";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // API sans etat authentifiee par en-tete : pas de cookie de session, donc pas de CSRF
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(Customizer.withDefaults())
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/error").permitAll()
                        // Documentation OpenAPI : publique
                        .requestMatchers(HttpMethod.GET, "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml",
                                "/swagger-ui.html", "/swagger-ui/**").permitAll()
                        // Statistiques : administrateur (avant la regle de lecture publique, qui la couvrirait)
                        .requestMatchers(HttpMethod.GET, "/api/v1/produits/statistiques").hasRole(ADMIN)
                        // Lecture du catalogue : publique
                        .requestMatchers(HttpMethod.GET, "/api/v1/produits", "/api/v1/produits/*").permitAll()
                        // Sortie de stock : utilisateur authentifie
                        .requestMatchers(HttpMethod.POST, "/api/v1/produits/*/sorties-stock").hasAnyRole(USER, ADMIN)
                        // Ecriture du catalogue : administrateur
                        .requestMatchers(HttpMethod.POST, "/api/v1/produits").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/produits/*").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/produits/*").hasRole(ADMIN)
                        // Tout le reste est refuse par defaut
                        .anyRequest().denyAll()
                );
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService utilisateurs(PasswordEncoder encoder,
                                    @Value("${app.security.user.password}") String motDePasseUser,
                                    @Value("${app.security.admin.password}") String motDePasseAdmin) {
        return new InMemoryUserDetailsManager(
                User.withUsername("user").password(encoder.encode(motDePasseUser)).roles(USER).build(),
                User.withUsername("admin").password(encoder.encode(motDePasseAdmin)).roles(ADMIN).build()
        );
    }
}
