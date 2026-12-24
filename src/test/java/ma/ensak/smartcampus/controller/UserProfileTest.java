package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.config.JwtService;
import ma.ensak.smartcampus.model.Role;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.AuditEventRepository;
import ma.ensak.smartcampus.repository.UserRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests de SC-54 : consulter et modifier son propre profil. */
@SpringBootTest
@AutoConfigureMockMvc
class UserProfileTest {

    private static final String ALICE_EMAIL = "alice.profil@ensak.ma";
    private static final String BOB_EMAIL = "bob.profil@ensak.ma";
    private static final String PASSWORD = "MotDePasse-Test-123";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private String aliceSession;
    private User bob;

    @BeforeEach
    void setUp() {
        cleanDatabase();
        User alice = userRepository.save(new User(ALICE_EMAIL, passwordEncoder.encode(PASSWORD),
                "Alice Étudiante", Role.STUDENT));
        bob = userRepository.save(new User(BOB_EMAIL, passwordEncoder.encode(PASSWORD),
                "Bob Enseignant", Role.TEACHER));
        aliceSession = "Bearer " + jwtService.generateToken(alice);
    }

    @AfterEach
    void cleanDatabase() {
        auditEventRepository.deleteAll();
        userRepository.deleteAll();
    }

    private ResultActions updateProfile(String authorization, String body) throws Exception {
        return mockMvc.perform(put("/api/users/me")
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    // Critère 1 : GET renvoie e-mail, nom complet et rôle de l'utilisateur connecté
    @Test
    void getReturnsEmailFullNameAndRoleOfConnectedUser() throws Exception {
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(ALICE_EMAIL))
                .andExpect(jsonPath("$.fullName").value("Alice Étudiante"))
                .andExpect(jsonPath("$.role").value("STUDENT"));
    }

    // Critère 2 : PUT modifie le nom complet
    @Test
    void putUpdatesFullName() throws Exception {
        updateProfile(aliceSession, """
                {"fullName": "  Alice Nouveau Nom  "}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Alice Nouveau Nom"))
                .andExpect(jsonPath("$.email").value(ALICE_EMAIL));

        User alice = userRepository.findByEmailIgnoreCase(ALICE_EMAIL).orElseThrow();
        assertThat(alice.getFullName()).isEqualTo("Alice Nouveau Nom");
    }

    // Critère 2 : l'e-mail et le rôle ne sont pas modifiables ici
    @Test
    void emailAndRoleSentInRequestAreIgnored() throws Exception {
        updateProfile(aliceSession, """
                {"fullName": "Alice", "email": "pirate@ensak.ma", "role": "ADMIN"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(ALICE_EMAIL))
                .andExpect(jsonPath("$.role").value("STUDENT"));

        User alice = userRepository.findByEmailIgnoreCase(ALICE_EMAIL).orElseThrow();
        assertThat(alice.getEmail()).isEqualTo(ALICE_EMAIL);
        assertThat(alice.getRole()).isEqualTo(Role.STUDENT);
        assertThat(userRepository.findByEmailIgnoreCase("pirate@ensak.ma")).isEmpty();
    }

    // Critère 3 : un utilisateur ne peut jamais modifier le profil d'un autre
    @Test
    void updatingOwnProfileNeverChangesAnotherUser() throws Exception {
        updateProfile(aliceSession, """
                {"fullName": "Alice Modifiée", "email": "%s"}
                """.formatted(BOB_EMAIL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(ALICE_EMAIL));

        User unchangedBob = userRepository.findByEmailIgnoreCase(BOB_EMAIL).orElseThrow();
        assertThat(unchangedBob.getFullName()).isEqualTo("Bob Enseignant");
    }

    @Test
    void noRouteAllowsTargetingAnotherUserById() throws Exception {
        updateProfile(aliceSession, "/api/users/" + bob.getId(), """
                {"fullName": "Bob Piraté"}
                """)
                .andExpect(status().is4xxClientError());

        User unchangedBob = userRepository.findByEmailIgnoreCase(BOB_EMAIL).orElseThrow();
        assertThat(unchangedBob.getFullName()).isEqualTo("Bob Enseignant");
    }

    @Test
    void blankOrTooLongFullNameIsRefused() throws Exception {
        updateProfile(aliceSession, """
                {"fullName": "   "}
                """).andExpect(status().isBadRequest());

        updateProfile(aliceSession, """
                {"fullName": "%s"}
                """.formatted("a".repeat(101))).andExpect(status().isBadRequest());

        User alice = userRepository.findByEmailIgnoreCase(ALICE_EMAIL).orElseThrow();
        assertThat(alice.getFullName()).isEqualTo("Alice Étudiante");
    }

    // les deux routes sont réservées aux utilisateurs connectés
    @Test
    void profileRoutesRequireAToken() throws Exception {
        mockMvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName": "Anonyme"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions updateProfile(String authorization, String url, String body) throws Exception {
        return mockMvc.perform(put(url)
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }
}