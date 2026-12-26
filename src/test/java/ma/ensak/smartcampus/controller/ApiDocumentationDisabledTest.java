package ma.ensak.smartcampus.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Hors du profil dev, la documentation de l'API n'existe pas. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:docs-disabled;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=update",
        "app.jwt.secret=test-secret-test-secret-test-secret-test-secret"
})
@ActiveProfiles("autre")
@AutoConfigureMockMvc
class ApiDocumentationDisabledTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void documentationIsNotAvailable() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isNotFound());
    }
}
