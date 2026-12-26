package ma.ensak.smartcampus.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Documentation de l'API générée par springdoc-openapi : /swagger-ui, en profil dev uniquement.
 *
 * <p>Les routes et leurs réponses de succès sont lues dans les contrôleurs. Les erreurs renvoyées par
 * GlobalExceptionHandler et SecurityConfig sont ajoutées ici, pour ne pas alourdir les contrôleurs.</p>
 */
@Configuration
@Profile("dev")
public class OpenApiConfig {

    private static final String JWT_SCHEME = "jwt";

    /** Routes utilisables sans jeton (voir SecurityConfig). */
    static final Set<String> PUBLIC_PATHS = Set.of(
            "/api/health", "/api/auth/login", "/api/auth/register", "/api/auth/forgot-password",
            "/api/auth/reset-password", "/api/auth/verify-email", "/api/auth/verify", "/api/auth/resend-confirmation");

    private static final Map<Integer, String> DESCRIPTIONS = Map.of(
            400, "Données invalides ou règle de gestion non respectée",
            401, "Non connecté : jeton absent, expiré ou révoqué",
            403, "Action interdite pour cet utilisateur",
            404, "Ressource introuvable",
            409, "Conflit : créneau déjà réservé ou e-mail déjà inscrit",
            423, "Compte verrouillé après 3 échecs",
            429, "Trop de tentatives de connexion");

    /** Erreurs propres à chaque route, en plus du 401 des routes protégées et du 403 de l'administration. */
    static final Map<String, List<Integer>> ERRORS = Map.ofEntries(
            Map.entry("GET /api/health", List.of()),
            Map.entry("POST /api/auth/login", List.of(400, 401, 403, 423, 429)),
            Map.entry("POST /api/auth/register", List.of(400, 409)),
            Map.entry("POST /api/auth/verify-email", List.of(400)),
            Map.entry("GET /api/auth/verify", List.of(400)),
            Map.entry("POST /api/auth/resend-confirmation", List.of(400)),
            Map.entry("POST /api/auth/forgot-password", List.of(400)),
            Map.entry("POST /api/auth/reset-password", List.of(400)),
            Map.entry("PUT /api/auth/password", List.of(400)),
            Map.entry("GET /api/auth/me", List.of()),
            Map.entry("POST /api/auth/logout", List.of()),
            Map.entry("GET /api/users/me", List.of()),
            Map.entry("PUT /api/users/me", List.of(400)),
            Map.entry("GET /api/users/me/preferences", List.of()),
            Map.entry("PUT /api/users/me/preferences", List.of(400)),
            Map.entry("GET /api/rooms", List.of(400)),
            Map.entry("GET /api/rooms/{id}", List.of(404)),
            Map.entry("GET /api/rooms/{id}/schedule", List.of(400, 404)),
            Map.entry("POST /api/bookings", List.of(400, 403, 404, 409)),
            Map.entry("GET /api/bookings/me", List.of()),
            Map.entry("GET /api/bookings/me.ics", List.of()),
            Map.entry("PUT /api/bookings/{id}", List.of(400, 403, 404, 409)),
            Map.entry("DELETE /api/bookings/{id}", List.of(400, 403, 404)),
            Map.entry("POST /api/bookings/{id}/check-in", List.of(400, 403, 404)),
            Map.entry("POST /api/bookings/recurring/preview", List.of(400, 403, 404)),
            Map.entry("POST /api/bookings/recurring", List.of(400, 403, 404, 409)),
            Map.entry("DELETE /api/bookings/series/{seriesId}", List.of(404)),
            Map.entry("GET /api/notifications/me", List.of()),
            Map.entry("PATCH /api/notifications/me", List.of(400)),
            Map.entry("PATCH /api/admin/users/{id}/role", List.of(400, 404)));

    /** Bouton « Authorize » : coller le jeton reçu de POST /api/auth/login. */
    @Bean
    public OpenAPI smartCampusOpenApi() {
        return new OpenAPI()
                .info(new Info().title("API SmartCampus").version("v1")
                        .description("Pour les routes protégées : appeler POST /api/auth/login, copier « token », "
                                + "puis le coller dans « Authorize »."))
                .components(new Components().addSecuritySchemes(JWT_SCHEME, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }

    @Bean
    public OpenApiCustomizer errorResponsesAndSecurity() {
        return openApi -> openApi.getPaths().forEach((path, item) -> item.readOperationsMap()
                .forEach((method, operation) -> complete(path, method, operation)));
    }

    private static void complete(String path, PathItem.HttpMethod method, Operation operation) {
        ApiResponses responses = operation.getResponses();
        if (!PUBLIC_PATHS.contains(path)) {
            operation.addSecurityItem(new SecurityRequirement().addList(JWT_SCHEME));
            addError(responses, 401);
        }
        if (path.startsWith("/api/admin/")) {
            addError(responses, 403);
        }
        ERRORS.getOrDefault(method + " " + path, List.of()).forEach(status -> addError(responses, status));
    }

    private static void addError(ApiResponses responses, int status) {
        Schema<?> error = new Schema<>().type("object")
                .addProperty("status", new Schema<Integer>().type("integer").example(status))
                .addProperty("message", new Schema<String>().type("string"))
                .addProperty("code", new Schema<String>().type("string").description("Facultatif, ex. EMAIL_NOT_VERIFIED"));
        responses.addApiResponse(String.valueOf(status), new ApiResponse()
                .description(DESCRIPTIONS.get(status))
                .content(new Content().addMediaType("application/json", new MediaType().schema(error))));
    }
}
