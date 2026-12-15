package kz.narxoz.saq.api;

import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Тесты аутентификации и прав доступа: регистрация, вход, выход, роли. */
class AuthApiTest extends ApiTestSupport {

    @Test
    void registerCreatesUserWithRoleUserAndReturnsToken() throws Exception {
        String body = mvc.perform(json(post("/api/v1/auth/register"),
                        "{\"email\":\"New.User@Test.kz\",\"password\":\"Secret123\",\"fullName\":\"Новый пользователь\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value("new.user@test.kz"))
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        String token = read(body).get("token").asText();
        mvc.perform(auth(get("/api/v1/auth/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Новый пользователь"));
    }

    @Test
    void registerWithExistingEmailReturns409() throws Exception {
        mvc.perform(json(post("/api/v1/auth/register"),
                        "{\"email\":\"USER@saq.kz\",\"password\":\"Secret123\",\"fullName\":\"Дубль\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void registerValidatesFields() throws Exception {
        mvc.perform(json(post("/api/v1/auth/register"), "{\"email\":\"not-an-email\",\"password\":\"short\",\"fullName\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("email")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("password")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("fullName")));
    }

    @Test
    void loginWithWrongPasswordReturns401WithoutDetails() throws Exception {
        mvc.perform(json(post("/api/v1/auth/login"), "{\"email\":\"user@saq.kz\",\"password\":\"wrong-password1\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Неверный email или пароль"))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void tooManyFailedLoginsAreBlocked() throws Exception {
        String bad = "{\"email\":\"moderator@saq.kz\",\"password\":\"Wrong12345\"}";
        for (int i = 0; i < 5; i++) {
            mvc.perform(json(post("/api/v1/auth/login"), bad)).andExpect(status().isUnauthorized());
        }
        mvc.perform(json(post("/api/v1/auth/login"), bad)).andExpect(status().isTooManyRequests());
    }

    @Test
    void privateEndpointsRequireToken() throws Exception {
        mvc.perform(get("/api/v1/reports"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(auth(get("/api/v1/auth/me"), "not.a.valid.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminSectionIsForbiddenForUserAndModerator() throws Exception {
        mvc.perform(auth(get("/api/v1/admin/users"), login(USER))).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/v1/admin/users"), login(MODERATOR))).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/v1/admin/users"), login(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4));
    }

    @Test
    void moderationIsForbiddenForUser() throws Exception {
        mvc.perform(json(auth(patch("/api/v1/moderation/reports/1"), login(USER)), "{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutRevokesToken() throws Exception {
        String token = login(USER);
        mvc.perform(auth(get("/api/v1/auth/me"), token)).andExpect(status().isOk());

        mvc.perform(auth(post("/api/v1/auth/logout"), token)).andExpect(status().isNoContent());

        mvc.perform(auth(get("/api/v1/auth/me"), token)).andExpect(status().isUnauthorized());
    }

    @Test
    void blockedUserCannotLoginAndOldTokenStopsWorking() throws Exception {
        String userToken = login(USER2);
        String adminToken = login(ADMIN);
        String users = mvc.perform(auth(get("/api/v1/admin/users?q=user2"), adminToken))
                .andReturn().getResponse().getContentAsString();
        long id = read(users).get("content").get(0).get("id").asLong();

        mvc.perform(json(auth(patch("/api/v1/admin/users/" + id), adminToken), "{\"enabled\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        mvc.perform(auth(get("/api/v1/auth/me"), userToken)).andExpect(status().isUnauthorized());
        mvc.perform(json(post("/api/v1/auth/login"), "{\"email\":\"user2@saq.kz\",\"password\":\"User1234!\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void registrationCannotGrantAdminRole() throws Exception {
        mvc.perform(json(post("/api/v1/auth/register"),
                        "{\"email\":\"hacker@test.kz\",\"password\":\"Secret123\",\"fullName\":\"Хакер\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andExpect(jsonPath("$.user.role", not("ADMIN")));
    }
}
