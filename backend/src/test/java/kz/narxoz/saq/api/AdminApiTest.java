package kz.narxoz.saq.api;

import kz.narxoz.saq.service.DbPhraseProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Интеграционные тесты административного раздела. */
class AdminApiTest extends ApiTestSupport {

    private static final String LISTING = """
            {"category":"GOODS","title":"Ноутбук","description":"Оплата только криптой до отправки","price":200000}""";

    @Autowired
    private DbPhraseProvider phraseProvider;

    @AfterEach
    void resetCache() {
        // транзакция теста откатывается — кеш словаря тоже сбрасываем
        phraseProvider.invalidate();
    }

    @Test
    void newPhraseImmediatelyAffectsChecks() throws Exception {
        String admin = login(ADMIN);
        mvc.perform(json(post("/api/v1/checks"), LISTING))
                .andExpect(jsonPath("$.signals[*].code", not(hasItem("PREPAYMENT_REQUEST"))));

        String created = mvc.perform(json(auth(post("/api/v1/admin/phrases"), admin),
                        "{\"ruleCode\":\"PREPAYMENT_REQUEST\",\"phrase\":\"Криптой\",\"language\":\"ru\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.phrase").value("криптой"))
                .andReturn().getResponse().getContentAsString();
        long id = read(created).get("id").asLong();

        mvc.perform(json(post("/api/v1/checks"), LISTING))
                .andExpect(jsonPath("$.signals[*].code", hasItem("PREPAYMENT_REQUEST")));

        mvc.perform(json(auth(post("/api/v1/admin/phrases"), admin),
                        "{\"ruleCode\":\"PREPAYMENT_REQUEST\",\"phrase\":\"криптой\",\"language\":\"ru\"}"))
                .andExpect(status().isConflict());

        mvc.perform(json(auth(put("/api/v1/admin/phrases/" + id), admin),
                        "{\"ruleCode\":\"PREPAYMENT_REQUEST\",\"phrase\":\"криптой\",\"language\":\"ru\",\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(json(post("/api/v1/checks"), LISTING))
                .andExpect(jsonPath("$.signals[*].code", not(hasItem("PREPAYMENT_REQUEST"))));

        mvc.perform(auth(delete("/api/v1/admin/phrases/" + id), admin)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/v1/admin/phrases/" + id), admin)).andExpect(status().isNotFound());
    }

    @Test
    void phraseValidation() throws Exception {
        mvc.perform(json(auth(post("/api/v1/admin/phrases"), login(ADMIN)),
                        "{\"ruleCode\":\"UNKNOWN_RULE\",\"phrase\":\"x\",\"language\":\"de\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("phrase")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("language")));
    }

    @Test
    void marketPriceCrud() throws Exception {
        String admin = login(ADMIN);
        String body = "{\"category\":\"GOODS\",\"city\":\"*\",\"segment\":\"macbook-air-m2\",\"medianPrice\":450000}";

        String created = mvc.perform(json(auth(post("/api/v1/admin/market-prices"), admin), body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = read(created).get("id").asLong();

        mvc.perform(json(auth(post("/api/v1/admin/market-prices"), admin), body)).andExpect(status().isConflict());

        mvc.perform(json(auth(put("/api/v1/admin/market-prices/" + id), admin), body.replace("450000", "430000")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.medianPrice").value(430000));

        mvc.perform(auth(get("/api/v1/admin/market-prices?q=macbook"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mvc.perform(auth(delete("/api/v1/admin/market-prices/" + id), admin)).andExpect(status().isNoContent());

        mvc.perform(json(auth(post("/api/v1/admin/market-prices"), admin),
                        "{\"category\":\"GOODS\",\"city\":\"*\",\"segment\":\"Bad Segment\",\"medianPrice\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("segment")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("medianPrice")));
    }

    @Test
    void adminCannotChangeOwnRoleOrDeleteSelf() throws Exception {
        String admin = login(ADMIN);
        String me = mvc.perform(auth(get("/api/v1/auth/me"), admin)).andReturn().getResponse().getContentAsString();
        long id = read(me).get("id").asLong();

        mvc.perform(json(auth(patch("/api/v1/admin/users/" + id), admin), "{\"role\":\"USER\"}"))
                .andExpect(status().isConflict());
        mvc.perform(auth(delete("/api/v1/admin/users/" + id), admin)).andExpect(status().isConflict());
    }

    @Test
    void adminChangesRoleAndDeletesUser() throws Exception {
        String admin = login(ADMIN);
        String list = mvc.perform(auth(get("/api/v1/admin/users?role=USER&sort=email,asc"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andReturn().getResponse().getContentAsString();
        long userId = read(list).get("content").get(0).get("id").asLong();

        mvc.perform(json(auth(patch("/api/v1/admin/users/" + userId), admin), "{\"role\":\"MODERATOR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MODERATOR"));

        mvc.perform(auth(delete("/api/v1/admin/users/" + userId), admin)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/v1/admin/users/" + userId), admin)).andExpect(status().isNotFound());
    }

    @Test
    void summaryShowsCounts() throws Exception {
        mvc.perform(auth(get("/api/v1/admin/summary"), login(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.users").value(4))
                .andExpect(jsonPath("$.usersByRole.ADMIN").value(1))
                .andExpect(jsonPath("$.reportsByStatus.CONFIRMED").value(2))
                .andExpect(jsonPath("$.marketPrices").value(10));
    }
}
