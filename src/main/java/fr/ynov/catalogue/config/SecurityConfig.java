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
                        // Lecture du catalogue : publique
                        .requestMatchers(HttpMethod.GET, "/api/getAllProduits", "/api/getProduitById").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/searchProduits").permitAll()
                        // Sortie de stock : utilisateur authentifie
                        .requestMatchers("/api/Produit/decrementerStock").hasAnyRole(USER, ADMIN)
                        // Ecriture du catalogue et statistiques : administrateur
                        .requestMatchers("/api/createProduit", "/api/updateProduit", "/api/deleteProduit", "/api/tout")
                        .hasRole(ADMIN)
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
