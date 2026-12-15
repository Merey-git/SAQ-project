package kz.narxoz.saq.api;

import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Интеграционные тесты CRUD жалоб, фильтров, пагинации и модерации (API + база данных). */
class ReportApiTest extends ApiTestSupport {

    private static final String REPORT = """
            {"title":"Квартира на Абая за 100 000","category":"RENTAL","city":"Алматы","price":100000,
             "description":"Хозяин в другом городе, просит предоплату на карту до просмотра",
             "sourceUrl":"https://example.kz/rent/1","phone":"+7 701 555 44 33"}""";

    private long create(String token, String body) throws Exception {
        String response = mvc.perform(json(auth(post("/api/v1/reports"), token), body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return read(response).get("id").asLong();
    }

    @Test
    void fullCrudCycle() throws Exception {
        String token = login(USER);

        // Create: 201, Location, риск посчитан движком, телефон замаскирован
        String created = mvc.perform(json(auth(post("/api/v1/reports"), token), REPORT))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/reports/")))
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.riskScore").isNumber())
                .andExpect(jsonPath("$.phoneMasked").value("+7 701 *** ** 33"))
                .andExpect(jsonPath("$.phoneHash").doesNotExist())
                .andExpect(jsonPath("$.author.fullName").value("Пользователь Ержан"))
                .andExpect(jsonPath("$.canEdit").value(true))
                .andReturn().getResponse().getContentAsString();
        long id = read(created).get("id").asLong();

        // Read: по id и в списке с поиском
        mvc.perform(auth(get("/api/v1/reports/" + id), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Квартира на Абая за 100 000"));
        mvc.perform(auth(get("/api/v1/reports?q=абая&mine=true"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(id));

        // Update: изменения сохраняются, телефон остаётся прежним, если поле пустое
        mvc.perform(json(auth(put("/api/v1/reports/" + id), token),
                        REPORT.replace("за 100 000", "за 90 000").replace("+7 701 555 44 33", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Квартира на Абая за 90 000"))
                .andExpect(jsonPath("$.phoneMasked").value("+7 701 *** ** 33"));

        // Delete: 204, после чего 404
        mvc.perform(auth(delete("/api/v1/reports/" + id), token)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/v1/reports/" + id), token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void invalidReportReturnsFieldErrors() throws Exception {
        mvc.perform(json(auth(post("/api/v1/reports"), login(USER)),
                        "{\"title\":\"ab\",\"city\":\"\",\"description\":\"коротко\",\"price\":-1,"
                                + "\"sourceUrl\":\"ftp://x\",\"phone\":\"12345\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("title")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("category")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("city")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("description")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("price")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("sourceUrl")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("phone")));
    }

    @Test
    void otherUsersCannotSeeOrChangeNewReport() throws Exception {
        long id = create(login(USER), REPORT);
        String other = login(USER2);

        mvc.perform(auth(get("/api/v1/reports/" + id), other)).andExpect(status().isNotFound());
        mvc.perform(json(auth(put("/api/v1/reports/" + id), other), REPORT)).andExpect(status().isNotFound());
        mvc.perform(auth(delete("/api/v1/reports/" + id), other)).andExpect(status().isNotFound());
    }

    @Test
    void moderationFlow() throws Exception {
        String author = login(USER);
        long id = create(author, REPORT);
        String moderator = login(MODERATOR);

        // модератор видит новую жалобу в очереди
        mvc.perform(auth(get("/api/v1/reports?status=NEW&size=50"), moderator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", hasItem((int) id)));

        mvc.perform(json(auth(patch("/api/v1/moderation/reports/" + id), moderator),
                        "{\"status\":\"CONFIRMED\",\"comment\":\"Подтверждено\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.moderator.fullName").value("Модератор Айгерим"));

        // подтверждённая жалоба видна другим пользователям, но изменить её нельзя
        String other = login(USER2);
        mvc.perform(auth(get("/api/v1/reports/" + id), other))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canEdit").value(false));
        mvc.perform(json(auth(put("/api/v1/reports/" + id), other), REPORT)).andExpect(status().isForbidden());
        mvc.perform(json(auth(put("/api/v1/reports/" + id), author), REPORT)).andExpect(status().isConflict());
    }

    @Test
    void confirmedReportPhoneRaisesRiskOfNewListings() throws Exception {
        long id = create(login(USER), REPORT);
        mvc.perform(json(auth(patch("/api/v1/moderation/reports/" + id), login(MODERATOR)), "{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isOk());

        mvc.perform(json(post("/api/v1/checks"), """
                        {"category":"GOODS","title":"Велосипед","description":"Хороший велосипед","price":50000,
                         "city":"Алматы","phone":"8 701 555 44 33"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.signals[*].code", hasItem("REPEATED_PHONE")));
    }

    @Test
    void userSeesOnlyConfirmedAndOwnReports() throws Exception {
        mvc.perform(auth(get("/api/v1/reports?size=50"), login(USER2)))
                .andExpect(status().isOk())
                // seed: у user2 3 своих жалобы + 1 подтверждённая жалоба user
                .andExpect(jsonPath("$.totalElements").value(4));
        mvc.perform(auth(get("/api/v1/reports?size=50"), login(MODERATOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5));
    }

    @Test
    void filtersPaginationAndSorting() throws Exception {
        String moderator = login(MODERATOR);

        mvc.perform(auth(get("/api/v1/reports?size=2&page=0&sort=createdAt,desc"), moderator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content[0].title", startsWith("Работа на дому")));

        mvc.perform(auth(get("/api/v1/reports?status=CONFIRMED&category=CAR"), moderator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[*].category", everyItem(is("CAR"))));

        mvc.perform(auth(get("/api/v1/reports?sort=passwordHash,asc"), moderator))
                .andExpect(status().isBadRequest());
        mvc.perform(auth(get("/api/v1/reports?status=WRONG"), moderator))
                .andExpect(status().isBadRequest());
    }
}
