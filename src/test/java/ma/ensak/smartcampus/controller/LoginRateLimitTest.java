package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.exception.TooManyLoginAttemptsException;
import ma.ensak.smartcampus.service.LoginRateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests d'accès de SC-66 : limite de 10 tentatives de connexion par minute et par IP. */
@SpringBootTest
@AutoConfigureMockMvc
class LoginRateLimitTest {

    private static final String IP = "203.0.113.10";
    private static final String OTHER_IP = "203.0.113.20";
    private static final String BODY = """
            {"email": "inconnu.sc66@ensak.ma", "password": "mauvais-mot-de-passe"}
            """;

    @Autowired private MockMvc mockMvc;
    @Autowired private LoginRateLimiter loginRateLimiter;

    @BeforeEach
    void setUp() {
        loginRateLimiter.reset();
    }

    private ResultActions loginFrom(String ip) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY));
    }

    // Critère 1 : au-delà de 10 tentatives par minute depuis la même IP -> 429 avec un message clair
    @Test
    void eleventhAttemptFromSameIpReturns429WithClearMessage() throws Exception {
        for (int i = 0; i < LoginRateLimiter.MAX_ATTEMPTS; i++) {
            loginFrom(IP).andExpect(status().isUnauthorized());
        }

        loginFrom(IP)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.message").value(TooManyLoginAttemptsException.MESSAGE))
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
    }

    @Test
    void limitIsCountedPerIpAddress() throws Exception {
        for (int i = 0; i <= LoginRateLimiter.MAX_ATTEMPTS; i++) {
            loginFrom(IP);
        }
        loginFrom(IP).andExpect(status().isTooManyRequests());

        // une autre adresse n'est pas bloquée
        loginFrom(OTHER_IP).andExpect(status().isUnauthorized());
    }
}