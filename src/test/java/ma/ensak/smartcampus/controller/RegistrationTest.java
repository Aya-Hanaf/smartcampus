package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.model.AuditEventType;
import ma.ensak.smartcampus.model.Role;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.AuditEventRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests de SC-30 : créer un compte avec l'e-mail de l'école. */
@SpringBootTest
@AutoConfigureMockMvc
class RegistrationTest {

    private static final String EMAIL = "nouvel.etudiant@ensak.ma";
    private static final String PASSWORD = "MotDePasse-2026";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private AuditEventRepository auditEventRepository;

    @BeforeEach
    void setUp() {
        auditEventRepository.deleteAll();
        userRepository.deleteAll();
    }

    private ResultActions register(String body) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions register(String fullName, String email, String password) throws Exception {
        return register("""
                {"fullName": "%s", "email": "%s", "password": "%s"}
                """.formatted(fullName, email, password));
    }

    @Test
    void validRegistrationCreatesStudentAccountWithoutToken() throws Exception {
        register("Nouvel Étudiant", EMAIL, PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.role").value("STUDENT"));

        User user = userRepository.findByEmailIgnoreCase(EMAIL).orElseThrow();
        assertThat(user.getRole()).isEqualTo(Role.STUDENT);
        assertThat(user.getPasswordHash()).isNotEqualTo(PASSWORD).startsWith("$2");
        assertThat(auditEventRepository.findByUser_EmailAndType(EMAIL, AuditEventType.ACCOUNT_CREATED)).hasSize(1);
    }

    @Test
    void newAccountCanLogIn() throws Exception {
        register("Nouvel Étudiant", EMAIL, PASSWORD).andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void emailOutsideSchoolDomainIsRefused() throws Exception {
        register("Douaa", "douaa@gmail.com", PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("e-mail de l'école")));

        assertThat(userRepository.count()).isZero();
    }

    @Test
    void existingEmailIsRefusedEvenWithDifferentCase() throws Exception {
        register("Nouvel Étudiant", EMAIL, PASSWORD).andExpect(status().isCreated());

        register("Copie", EMAIL.toUpperCase(), PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Un compte existe déjà avec cet e-mail."));
    }

    @Test
    void passwordWithoutDigitIsRefused() throws Exception {
        register("Nouvel Étudiant", EMAIL, "motdepasse")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Le mot de passe doit contenir au moins une lettre et un chiffre."));
    }

    @Test
    void tooShortPasswordOrMissingFieldsReturn400() throws Exception {
        register("Nouvel Étudiant", EMAIL, "abc1").andExpect(status().isBadRequest());
        register("", "", "").andExpect(status().isBadRequest());
    }

    // Sécurité : impossible de se donner un rôle à l'inscription
    @Test
    void roleSentInRequestIsIgnored() throws Exception {
        register("""
                {"fullName": "Pirate", "email": "%s", "password": "%s", "role": "ADMIN"}
                """.formatted(EMAIL, PASSWORD))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("STUDENT"));
    }
}