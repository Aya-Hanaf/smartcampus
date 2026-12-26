package ma.ensak.smartcampus.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Documentation de l'API : complète, avec le bouton « Authorize ». */
@SpringBootTest
@AutoConfigureMockMvc
class ApiDocumentationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private RequestMappingHandlerMapping requestMappingHandlerMapping;

    @Test
    void swaggerUiIsAvailableWithoutToken() throws Exception {
        mockMvc.perform(get("/swagger-ui")).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void everyApiRouteIsDocumentedWithItsResponses() throws Exception {
        JsonNode paths = documentation().get("paths");
        List<String> missing = new ArrayList<>();
        requestMappingHandlerMapping.getHandlerMethods().keySet().forEach(mapping ->
                mapping.getPatternValues().stream().filter(path -> path.startsWith("/api/")).forEach(path ->
                        mapping.getMethodsCondition().getMethods().forEach(method -> {
                            JsonNode operation = paths.path(path).path(method.name().toLowerCase());
                            if (operation.path("responses").isEmpty()) {
                                missing.add(method + " " + path);
                            }
                        })));
        assertThat(missing).isEmpty();
    }

    @Test
    void protectedRoutesUseTheJwtAndListTheirErrors() throws Exception {
        JsonNode documentation = documentation();
        assertThat(documentation.at("/components/securitySchemes/jwt/scheme").asText()).isEqualTo("bearer");

        JsonNode booking = documentation.at("/paths/~1api~1bookings/post");
        assertThat(booking.get("security").toString()).contains("jwt");
        assertThat(booking.get("responses").fieldNames()).toIterable()
                .containsExactlyInAnyOrder("201", "400", "401", "403", "404", "409");

        assertThat(documentation.at("/paths/~1api~1auth~1login/post").has("security")).isFalse();
    }

    private JsonNode documentation() throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
    }
}
