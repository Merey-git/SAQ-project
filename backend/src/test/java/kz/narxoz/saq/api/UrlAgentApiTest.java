package kz.narxoz.saq.api;

import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.parser.ListingPageParser;
import kz.narxoz.saq.parser.UrlListingFetcher;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.mock.mockito.MockBean;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@org.springframework.test.context.TestPropertySource(properties =
        "spring.datasource.url=jdbc:h2:mem:urlagent;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1")
class UrlAgentApiTest extends ApiTestSupport {
    @MockBean UrlListingFetcher fetcher;

    @org.springframework.beans.factory.annotation.Autowired
    kz.narxoz.saq.repository.CheckRecordRepository records;

    @Test
    void missingDescriptionReturnsExtractionWithoutScoreOrHistory() throws Exception {
        String url = "https://example.kz/listing/empty";
        var listing = ListingPageParser.parse(Jsoup.parse("<h1>Объявление</h1>"),
                url, Category.RENTAL, null, null);
        when(fetcher.fetch(url, Category.RENTAL, null, null)).thenReturn(listing);
        long before = records.count();
        mvc.perform(json(post("/api/v1/checks/by-url"),
                        "{\"url\":\"" + url + "\",\"category\":\"RENTAL\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INSUFFICIENT_CONTENT"))
                .andExpect(jsonPath("$.score").doesNotExist())
                .andExpect(jsonPath("$.level").doesNotExist())
                .andExpect(jsonPath("$.ai").doesNotExist())
                .andExpect(jsonPath("$.checkId").doesNotExist())
                .andExpect(jsonPath("$.extractedListing.title").value("Объявление"));
        org.junit.jupiter.api.Assertions.assertEquals(before, records.count());
    }

    @Test
    void fetchedListingReachesTrainedAgent() throws Exception {
        String url = "https://example.kz/listing/1";
        var listing = ListingPageParser.parse(Jsoup.parse("""
                <h1>Квартира в Алматы</h1>
                <div class="a-text">Нахожусь в другом городе, ключи отправлю после предоплаты. Пишите в WhatsApp</div>
                <div class="price">120 000 ₸</div>
                """), url, Category.RENTAL, null, null);
        when(fetcher.fetch(url, Category.RENTAL, null, null)).thenReturn(listing);
        var byUrl = mvc.perform(json(post("/api/v1/checks/by-url"),
                        "{\"url\":\"" + url + "\",\"category\":\"RENTAL\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSESSED"))
                .andExpect(jsonPath("$.extractedListing.sourceUrl").value(url))
                .andExpect(jsonPath("$.extractedListing.description").value(listing.description()))
                .andExpect(jsonPath("$.ai.model.score").isNumber())
                .andExpect(jsonPath("$.ai.nextSteps").isArray())
                .andReturn().getResponse().getContentAsString();
        var direct = mvc.perform(json(post("/api/v1/checks"), objectMapper.writeValueAsString(listing)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertEquals(read(direct).at("/ai/model"), read(byUrl).at("/ai/model"));
        verify(fetcher).fetch(url, Category.RENTAL, null, null);
    }
}
