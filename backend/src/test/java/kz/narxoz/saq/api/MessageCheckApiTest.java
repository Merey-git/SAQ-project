package kz.narxoz.saq.api;

import org.junit.jupiter.api.Test;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class MessageCheckApiTest extends ApiTestSupport {
    @Test
    void warningSurvivesModelAbstentionAndAppliesToListings() throws Exception {
        mvc.perform(json(post("/api/v1/messages/check"), "{\"text\":\"Введи CVV\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.model.score").doesNotExist())
                .andExpect(jsonPath("$.warning.reason", containsString("CVV")));
        mvc.perform(json(post("/api/v1/checks"),
                "{\"title\":\"Телефон\",\"category\":\"GOODS\",\"price\":0,\"description\":\"Введи CVV\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level").value("HIGH"))
                .andExpect(jsonPath("$.ai.warning.code").value("UNSAFE_PAYMENT_REQUEST"));
    }

    @Test
    void anonymousMessageCheckReturnsRealModelAndNoHistoryId() throws Exception {
        mvc.perform(json(post("/api/v1/messages/check"),
                "{\"text\":\"Ваша посылка задержана. Перейдите по ссылке для оплаты доставки.\"}")
                .header("Origin", "http://127.0.0.1:5173"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.model.modelVersion", containsString("saq-kz-messages-v2-")))
                .andExpect(jsonPath("$.model.score").isNumber())
                .andExpect(jsonPath("$.checkId").doesNotExist())
                .andExpect(jsonPath("$.nextSteps").isArray());
    }

    @Test
    void emptyAndOverlongMessagesAreRejected() throws Exception {
        mvc.perform(json(post("/api/v1/messages/check"), "{\"text\":\" \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/v1/messages/check"), "{\"text\":\"" + "a".repeat(5001) + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownLanguageDoesNotReturnFalseSafety() throws Exception {
        mvc.perform(json(post("/api/v1/messages/check"), "{\"text\":\"xyzzy qwerty foobar\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.model.status").value("INSUFFICIENT_DATA"))
                .andExpect(jsonPath("$.model.score").doesNotExist());
    }

    @Test
    void modelCardShowsCountsAndAbstentions() throws Exception {
        mvc.perform(get("/api/v1/messages/model"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("kz_messages"))
                .andExpect(jsonPath("$.trainCount", greaterThan(0)))
                .andExpect(jsonPath("$.metrics.abstained").isNumber())
                .andExpect(jsonPath("$.weights").doesNotExist());
    }
}
