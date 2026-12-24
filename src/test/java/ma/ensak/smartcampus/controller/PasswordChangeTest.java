package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.config.JwtService;
import ma.ensak.smartcampus.model.AuditEventType;
import ma.ensak.smartcampus.model.Role;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.AuditEventRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import ma.ensak.smartcampus.service.LoginRateLimiter;
import ma.ensak.smartcampus.service.PasswordChangeService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests de SC-53 : changer son mot de passe en étant connecté. */
@SpringBootTest
@AutoConfigureMockMvc
class PasswordChangeTest {

    private static final String EMAIL = "etudiant.change@ensak.ma";
    private static final String OLD_PASSWORD = "Ancien-Mdp-123";
    private static final String NEW_PASSWORD = "Nouveau-Mdp-456";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private LoginRateLimiter loginRateLimiter;

    private String session;

    @BeforeEach
    void setUp() {
        loginRateLimiter.reset();
        cleanDatabase();
        User user = userRepository.save(new User(EMAIL, passwordEncoder.encode(OLD_PASSWORD),
                "Étudiant Change", Role.STUDENT));
        session = "Bearer " + jwtService.generateToken(user);
    }

    @AfterEach
    void cleanDatabase() {
        auditEventRepository.deleteAll();
        userRepository.deleteAll();
    }

    private ResultActions changePassword(String authorization, String current, String next) throws Exception {
        return mockMvc.perform(put("/api/auth/password")
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"currentPassword": "%s", "newPassword": "%s"}
                        """.formatted(current, next)));
    }

    private ResultActions login(String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(EMAIL, password)));
    }

    // Critère 1 : ancien mot de passe faux -> 400 avec un message clair
    @Test
    void wrongCurrentPasswordReturns400WithClearMessage() throws Exception {
        changePassword(session, "pas-le-bon-1", NEW_PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(PasswordChangeService.WRONG_CURRENT_PASSWORD));

        login(OLD_PASSWORD).andExpect(status().isOk());   // rien n'a changé
    }

    // Critère 2 : au moins 8 caractères
    @Test
    void tooShortNewPasswordIsRefused() throws Exception {
        changePassword(session, OLD_PASSWORD, "abc123").andExpect(status().isBadRequest());
    }

    @Test
    void newPasswordWithoutDigitIsRefused() throws Exception {
        changePassword(session, OLD_PASSWORD, "sanschiffre").andExpect(status().isBadRequest());
    }

    @Test
    void newPasswordIdenticalToOldIsRefused() throws Exception {
        changePassword(session, OLD_PASSWORD, OLD_PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(PasswordChangeService.SAME_PASSWORD));
    }

    // Critère 2 : stocké haché (BCrypt), et seul le nouveau mot de passe fonctionne
    @Test
    void newPasswordIsStoredHashedAndReplacesTheOldOne() throws Exception {
        changePassword(session, OLD_PASSWORD, NEW_PASSWORD).andExpect(status().isNoContent());

        User user = userRepository.findByEmailIgnoreCase(EMAIL).orElseThrow();
        assertThat(user.getPasswordHash()).isNotEqualTo(NEW_PASSWORD).startsWith("$2");
        assertThat(passwordEncoder.matches(NEW_PASSWORD, user.getPasswordHash())).isTrue();

        login(NEW_PASSWORD).andExpect(status().isOk());
        login(OLD_PASSWORD).andExpect(status().isUnauthorized());
    }

    // Critère 3 : les jetons existants sont révoqués (reconnexion nécessaire)
    @Test
    void existingTokensAreRevokedAfterChange() throws Exception {
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, session))
                .andExpect(status().isOk());

        changePassword(session, OLD_PASSWORD, NEW_PASSWORD).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, session))
                .andExpect(status().isUnauthorized());
    }

    // Critère 4 : un événement est ajouté au journal de sécurité
    @Test
    void passwordChangeIsRecordedInSecurityLog() throws Exception {
        changePassword(session, OLD_PASSWORD, NEW_PASSWORD).andExpect(status().isNoContent());

        assertThat(auditEventRepository.findByUser_EmailAndType(EMAIL, AuditEventType.PASSWORD_CHANGED))
                .hasSize(1);
    }

    @Test
    void failedChangeDoesNotRecordEvent() throws Exception {
        changePassword(session, "pas-le-bon-1", NEW_PASSWORD).andExpect(status().isBadRequest());

        assertThat(auditEventRepository.findByUser_EmailAndType(EMAIL, AuditEventType.PASSWORD_CHANGED))
                .isEmpty();
    }

    // la route est réservée aux utilisateurs connectés
    @Test
    void changingPasswordRequiresAToken() throws Exception {
        mockMvc.perform(put("/api/auth/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword": "%s", "newPassword": "%s"}
                                """.formatted(OLD_PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isUnauthorized());
    }
}