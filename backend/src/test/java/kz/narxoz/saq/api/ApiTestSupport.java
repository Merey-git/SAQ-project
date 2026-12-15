package kz.narxoz.saq.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.narxoz.saq.security.LoginAttemptService;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Основа интеграционных тестов API: поднимается всё приложение с базой H2 (режим PostgreSQL),
 * Liquibase применяет те же миграции и seed, что и в продакшене. Каждый тест выполняется
 * в транзакции, которая откатывается после теста, — тесты не влияют друг на друга.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public abstract class ApiTestSupport {

    protected static final String ADMIN = "admin@saq.kz";
    protected static final String MODERATOR = "moderator@saq.kz";
    protected static final String USER = "user@saq.kz";
    protected static final String USER2 = "user2@saq.kz";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    private LoginAttemptService loginAttempts;

    @BeforeEach
    void resetLoginAttempts() {
        // In-memory lockouts are not rolled back with the test's database transaction.
        for (String email : java.util.List.of(ADMIN, MODERATOR, USER, USER2)) {
            loginAttempts.succeeded(email);
        }
    }

    /** Пароль тестовой учётной записи из seed-миграции. */
    protected static String passwordOf(String email) {
        return switch (email) {
            case ADMIN -> "Admin123!";
            case MODERATOR -> "Moder123!";
            default -> "User1234!";
        };
    }

    protected String login(String email) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, passwordOf(email))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("token").asText();
    }

    protected static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    protected static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    protected JsonNode read(String body) throws Exception {
        return objectMapper.readTree(body);
    }
}
