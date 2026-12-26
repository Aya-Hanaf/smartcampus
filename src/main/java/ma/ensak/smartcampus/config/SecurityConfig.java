package ma.ensak.smartcampus.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import ma.ensak.smartcampus.dto.ErrorResponse;
import ma.ensak.smartcampus.repository.UserRepository;
import ma.ensak.smartcampus.service.TokenRevocationService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity   // SC-32 : permet @PreAuthorize("hasRole('TEACHER')") sur les méthodes
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtService jwtService,
                                                   UserDetailsService userDetailsService,
                                                   TokenRevocationService tokenRevocationService,
                                                   UserRepository userRepository,
                                                   ObjectMapper objectMapper) throws Exception {
        PathPatternRequestMatcher.Builder path = PathPatternRequestMatcher.withDefaults();

        http
                // API sans session : pas de cookie, donc pas de CSRF
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                // la console H2 (dev) s'affiche dans une iframe
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                path.matcher("/api/health"),                 // utilisé par Jenkins, Docker, K8s
                                path.matcher("/actuator/health/**"),         // SC-68
                                path.matcher("/actuator/prometheus"),        // SC-68 : lu par Prometheus
                                path.matcher("/api/auth/login"),
                                path.matcher("/api/auth/register"),          // SC-30
                                path.matcher("/api/auth/forgot-password"),   // SC-31
                                path.matcher("/api/auth/reset-password"),    // SC-31
                                path.matcher("/api/auth/verify-email"),        // SC-30
                                path.matcher("/api/auth/verify"),              // SC-55
                                path.matcher("/api/auth/resend-confirmation"), // SC-30
                                path.matcher("/v3/api-docs/**"),               // documentation (profil dev uniquement)
                                path.matcher("/swagger-ui/**"),
                                path.matcher("/error"),
                                path.matcher("/h2-console/**")
                        ).permitAll()
                        // SC-32 : toute l'administration est réservée au rôle ADMIN
                        .requestMatchers(path.matcher("/api/admin/**")).hasRole("ADMIN")
                        // tout le reste, dont /api/auth/logout (SC-10), exige un jeton valide
                        .anyRequest().authenticated())
                // SC-33 : réponses JSON claires au lieu des pages d'erreur par défaut
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, e) -> writeError(response, objectMapper,
                                HttpStatus.UNAUTHORIZED, "Vous devez être connecté pour accéder à cette ressource."))
                        .accessDeniedHandler((request, response, e) -> writeError(response, objectMapper,
                                HttpStatus.FORBIDDEN, "Vous n'avez pas les droits nécessaires pour cette action.")))
                // SC-33 + SC-10 : vérification du jeton JWT (et de sa révocation) sur chaque requête
                .addFilterBefore(new JwtAuthenticationFilter(jwtService, userDetailsService,
                                tokenRevocationService, userRepository),
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    private static void writeError(HttpServletResponse response, ObjectMapper objectMapper,
                                   HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), new ErrorResponse(status.value(), message));
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Charge un utilisateur par son e-mail, avec son rôle (ROLE_STUDENT, ROLE_TEACHER, ROLE_ADMIN). */
    @Bean
    public UserDetailsService userDetailsService(UserRepository userRepository) {
        return email -> userRepository.findByEmailIgnoreCase(email)
                .map(user -> org.springframework.security.core.userdetails.User
                        .withUsername(user.getEmail())
                        .password(user.getPasswordHash())
                        .roles(user.getRole().name())
                        .disabled(!user.isActive() || !user.isEmailVerified())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException(email));
    }
}