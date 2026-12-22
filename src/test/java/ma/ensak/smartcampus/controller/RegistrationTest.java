package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.model.AuditEventType;
import ma.ensak.smartcampus.model.Role;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.AuditEventRepository;
import ma.ensak.smartcampus.repository.EmailVerificationTokenRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import ma.ensak.smartcampus.service.LoginRateLimiter;
import ma.ensak.smartcampus.service.PasswordResetNotifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests de SC-30 : créer un compte avec l'e-mail de l'école, puis le confirmer par e-mail. */
@SpringBootTest
@AutoConfigureMockMvc
class RegistrationTest {

    private static final String EMAIL = "nouvel.etudiant@ensak.ma";
    private static final String PASSWORD = "MotDePasse-2026";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private EmailVerificationTokenRepository tokenRepository;
    @Autowired private LoginRateLimiter loginRateLimiter;   // SC-66

    // remplace l'envoi réel : on récupère le lien comme si on lisait l'e-mail
    @MockitoBean private PasswordResetNotifier notifier;

    @BeforeEach
    void setUp() {
        loginRateLimiter.reset();   // SC-66 : compteur par IP remis à zéro
        cleanDatabase();
    }

    // les liens référencent les utilisateurs : on les supprime pour ne pas gêner les autres classes de test
    @AfterEach
    void cleanDatabase() {
        tokenRepository.deleteAll();
        auditEventRepository.deleteAll();
        userRepository.deleteAll();
    }

    private ResultActions post(String url, String body) throws Exception {
        return mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions register(String fullName, String email, String password) throws Exception {
        return post("/api/auth/register", """
                {"fullName": "%s", "email": "%s", "password": "%s"}
                """.formatted(fullName, email, password));
    }

    private ResultActions login() throws Exception {
        return post("/api/auth/login", """
                {"email": "%s", "password": "%s"}
                """.formatted(EMAIL, PASSWORD));
    }

    private ResultActions confirm(String token) throws Exception {
        return post("/api/auth/verify-email", """
                {"token": "%s"}
                """.formatted(token));
    }

    private static String tokenFrom(String link) {
        return link.substring(link.indexOf("token=") + "token=".length());
    }

    /** Inscrit l'étudiant et renvoie le jeton du lien de confirmation « reçu par e-mail ». */
    private String registerAndGetToken() throws Exception {
        register("Nouvel Étudiant", EMAIL, PASSWORD).andExpect(status().isCreated());
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(notifier).sendAccountConfirmationLink(eq(EMAIL), anyString(), link.capture());
        return tokenFrom(link.getValue());
    }

    // Critères 3 et 4 : compte STUDENT, mot de passe haché, non confirmé, lien envoyé
    @Test
    void registrationCreatesUnverifiedStudentAndSendsConfirmationLink() throws Exception {
        register("Nouvel Étudiant", EMAIL, PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.role").value("STUDENT"));

        User user = userRepository.findByEmailIgnoreCase(EMAIL).orElseThrow();
        assertThat(user.getRole()).isEqualTo(Role.STUDENT);
        assertThat(user.getPasswordHash()).isNotEqualTo(PASSWORD).startsWith("$2");
        assertThat(user.isEmailVerified()).isFalse();

        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(notifier).sendAccountConfirmationLink(eq(EMAIL), anyString(), link.capture());
        assertThat(link.getValue()).startsWith("http://localhost:5173/verify-email?token=");
    }

    // Critère 4 : le compte reste inactif tant que le lien n'a pas été cliqué
    @Test
    void loginBeforeConfirmationIsRefusedWithClearCode() throws Exception {
        register("Nouvel Étudiant", EMAIL, PASSWORD).andExpect(status().isCreated());

        login().andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));
    }

    @Test
    void confirmationLinkActivatesTheAccount() throws Exception {
        String token = registerAndGetToken();

        confirm(token).andExpect(status().isNoContent());

        login().andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty());
        assertThat(auditEventRepository.findByUser_EmailAndType(EMAIL, AuditEventType.EMAIL_VERIFIED)).hasSize(1);
    }

    @Test
    void confirmationLinkCanBeUsedOnlyOnce() throws Exception {
        String token = registerAndGetToken();
        confirm(token).andExpect(status().isNoContent());

        confirm(token).andExpect(status().isBadRequest());
    }

    @Test
    void unknownConfirmationTokenIsRefused() throws Exception {
        confirm("n-importe-quoi")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Ce lien de confirmation est invalide ou a expiré."));
    }

    @Test
    void resendSendsANewLinkAndInvalidatesThePreviousOne() throws Exception {
        register("Nouvel Étudiant", EMAIL, PASSWORD).andExpect(status().isCreated());
        post("/api/auth/resend-confirmation", """
                {"email": "%s"}
                """.formatted(EMAIL)).andExpect(status().isNoContent());

        ArgumentCaptor<String> links = ArgumentCaptor.forClass(String.class);
        verify(notifier, times(2)).sendAccountConfirmationLink(eq(EMAIL), anyString(), links.capture());
        List<String> all = links.getAllValues();

        confirm(tokenFrom(all.get(0))).andExpect(status().isBadRequest());
        confirm(tokenFrom(all.get(1))).andExpect(status().isNoContent());
    }

    // ne révèle pas si le compte existe : même réponse, mais rien n'est envoyé
    @Test
    void resendForUnknownEmailReturns204WithoutSendingAnything() throws Exception {
        post("/api/auth/resend-confirmation", """
                {"email": "inconnu@ensak.ma"}
                """).andExpect(status().isNoContent());

        verifyNoInteractions(notifier);
    }

    // Critère 1 : seules les adresses de l'école sont acceptées
    @Test
    void emailOutsideSchoolDomainIsRefused() throws Exception {
        register("Douaa", "douaa@gmail.com", PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("e-mail de l'école")));

        assertThat(userRepository.count()).isZero();
    }

    // Critère 2 : un e-mail déjà utilisé ne crée pas un second compte
    @Test
    void existingEmailIsRefusedEvenWithDifferentCase() throws Exception {
        register("Nouvel Étudiant", EMAIL, PASSWORD).andExpect(status().isCreated());

        register("Copie", EMAIL.toUpperCase(), PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Un compte existe déjà avec cet e-mail."));
    }

    // Critère 3 : règles du mot de passe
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
        post("/api/auth/register", """
                {"fullName": "Pirate", "email": "%s", "password": "%s", "role": "ADMIN"}
                """.formatted(EMAIL, PASSWORD))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("STUDENT"));
    }
}