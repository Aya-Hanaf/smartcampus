package ma.ensak.smartcampus.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ma.ensak.smartcampus.repository.UserRepository;
import ma.ensak.smartcampus.service.TokenRevocationService;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * SC-33 : lit l'en-tête "Authorization: Bearer <jeton>" de chaque requête.
 * Jeton valide, non révoqué et à jour -> l'utilisateur et son rôle sont connus de Spring Security.
 * Sinon (absent, invalide, expiré, révoqué par SC-10, ou émis avant une réinitialisation SC-31)
 * -> requête anonyme (401 si la route est protégée).
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;
    private final TokenRevocationService tokenRevocationService;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(JwtService jwtService,
                                   UserDetailsService userDetailsService,
                                   TokenRevocationService tokenRevocationService,
                                   UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.tokenRevocationService = tokenRevocationService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (header != null && header.startsWith(BEARER_PREFIX)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(BEARER_PREFIX.length()).trim();
            try {
                Claims claims = jwtService.parse(token);

                // SC-10 : un jeton déconnecté est refusé, même s'il n'a pas encore expiré
                if (!tokenRevocationService.isRevoked(claims.getId()) && isCurrentVersion(claims)) {
                    UserDetails user = userDetailsService.loadUserByUsername(claims.getSubject());

                    // un compte désactivé après la connexion ne passe plus, même avec un jeton valide
                    if (user.isEnabled()) {
                        UsernamePasswordAuthenticationToken authentication =
                                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    }
                }
            } catch (JwtException | IllegalArgumentException | UsernameNotFoundException e) {
                // jeton falsifié, expiré, mal formé, ou utilisateur supprimé : requête anonyme
                SecurityContextHolder.clearContext();
            }
        }

        chain.doFilter(request, response);
    }

    /** SC-31 : le jeton doit porter la version actuelle de l'utilisateur (sinon le mot de passe a été réinitialisé depuis). */
    private boolean isCurrentVersion(Claims claims) {
        Object claim = claims.get("ver");
        int tokenVersion = claim instanceof Number number ? number.intValue() : 0;
        return userRepository.findByEmailIgnoreCase(claims.getSubject())
                .map(user -> user.getTokenVersion() == tokenVersion)
                .orElse(false);
    }
}