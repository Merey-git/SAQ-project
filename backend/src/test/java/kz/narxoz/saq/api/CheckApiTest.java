package kz.narxoz.saq.api;

import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Интеграционные тесты проверки объявлений (движок правил + база данных). */
class CheckApiTest extends ApiTestSupport {

    private static String listingJson(String title, String phone) {
        return """
                {"category":"RENTAL","segment":"1-room","title":"%s",
                 "description":"Нахожусь в другом городе, ключи отправлю после предоплаты. Пишите в WhatsApp",
                 "price":120000,"city":"Алматы","sellerAccountAgeDays":2,"sellerActiveListings":6,
                 "phone":"%s","imageUrls":["https://img.example.kz/flat.jpg?w=800"]}"""
                .formatted(title, phone);
    }

    @Test
    void anonymousCheckReturnsHighRiskWithReasons() throws Exception {
        mvc.perform(json(post("/api/v1/checks"), listingJson("Квартира у Есентай", "+7 701 123 45 67")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkId").isNumber())
                .andExpect(jsonPath("$.level").value("HIGH"))
                .andExpect(jsonPath("$.ai.model.status").value("EXPERIMENTAL"))
                .andExpect(jsonPath("$.ai.model.score").isNumber())
                .andExpect(jsonPath("$.ai.nextSteps").isArray())
                .andExpect(jsonPath("$.ai.limitation", containsString("казахстанских")))
                .andExpect(jsonPath("$.score", greaterThanOrEqualTo(85)))
                .andExpect(jsonPath("$.signals[*].code", hasItem("PREPAYMENT_REQUEST")))
                .andExpect(jsonPath("$.signals[*].code", hasItem("PRICE_BELOW_MARKET")))
                .andExpect(jsonPath("$.recommendation", containsString("Не переводите деньги")));
    }

    @Test
    void localNumericAddressCanSubmitChecks() throws Exception {
        mvc.perform(json(post("/api/v1/checks"), listingJson("Локальная проверка", ""))
                        .header("Origin", "http://127.0.0.1:5173"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ai.model.score").isNumber());
    }

    @Test
    void carCheckIncludesLearnedHistoricalPriceComparison() throws Exception {
        mvc.perform(json(post("/api/v1/checks"), """
                {"category":"CAR","segment":"toyota-camry-2018","title":"Toyota Camry 2018",
                 "description":"Осмотр на СТО", "price":6000000}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ai.market.status").value("BELOW_REFERENCE"))
                .andExpect(jsonPath("$.ai.market.snapshotYear").value(2025))
                .andExpect(jsonPath("$.ai.market.samples", greaterThanOrEqualTo(8)));
    }

    @Test
    void samePhoneAndPhotoInAnotherListingAreDetected() throws Exception {
        mvc.perform(json(post("/api/v1/checks"), listingJson("Первое объявление", "87011234567")))
                .andExpect(status().isOk());

        // другой формат того же номера и та же фотография с другим размером в параметрах
        mvc.perform(json(post("/api/v1/checks"), listingJson("Второе объявление", "+7 (701) 123-45-67")
                        .replace("?w=800", "?w=400")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.signals[*].code", hasItem("REPEATED_PHONE")))
                .andExpect(jsonPath("$.signals[*].code", hasItem("REPEATED_IMAGE")));
    }

    @Test
    void invalidCheckReturnsFieldErrors() throws Exception {
        mvc.perform(json(post("/api/v1/checks"), "{\"category\":\"RENTAL\",\"title\":\"\",\"price\":-5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("title")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("price")));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mvc.perform(json(post("/api/v1/checks"), "{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void checkByUrlRejectsInternalAddress() throws Exception {
        mvc.perform(json(post("/api/v1/checks/by-url"), "{\"url\":\"http://127.0.0.1:8080/actuator\",\"category\":\"GOODS\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loggedInChecksAppearInMyHistory() throws Exception {
        String token = login(USER2);
        mvc.perform(json(auth(post("/api/v1/checks"), token), listingJson("Моя проверка", "")))
                .andExpect(status().isOk());

        mvc.perform(auth(get("/api/v1/checks/my"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Моя проверка"))
                .andExpect(jsonPath("$.content[0].phoneHash").doesNotExist());
    }

    @Test
    void allChecksAreForStaffOnly() throws Exception {
        mvc.perform(auth(get("/api/v1/checks"), login(USER))).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/v1/checks?level=HIGH"), login(MODERATOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].level", hasItem("HIGH")));
    }

    @Test
    void statsArePublic() throws Exception {
        mvc.perform(get("/api/v1/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalChecks", greaterThanOrEqualTo(6)))
                .andExpect(jsonPath("$.byLevel.HIGH", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.confirmedReports").value(2));
    }

    @Test
    void evaluationOnSampleDatasetMeetsTarget() throws Exception {
        mvc.perform(get("/api/v1/evaluation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(24))
                .andExpect(jsonPath("$.f1", greaterThanOrEqualTo(0.85)));
    }
}
