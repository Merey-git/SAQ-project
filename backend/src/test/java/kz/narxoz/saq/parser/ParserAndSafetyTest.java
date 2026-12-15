package kz.narxoz.saq.parser;

import kz.narxoz.saq.model.Category;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ParserAndSafetyTest {
    @Test
    void publicDemoLimitsEveryListingRequestBeforeDnsLookup() {
        for (String url : java.util.List.of("https://example.org/item", "http://krisha.kz/a/show/42",
                "https://olx.kz.example.org/offer", "https://user@olx.kz/offer", "https://kolesa.kz:8080/")) {
            assertThatThrownBy(() -> UrlSafety.requirePublicHttpUrl(url, true))
                    .isInstanceOf(UrlSafety.UnsafeUrlException.class).hasMessageContaining("Демоверсия");
        }
    }

    @Test
    void kolesaTechnicalParametersDoNotReplaceMissingSellerDescription() {
        var listing = ListingPageParser.parse(Jsoup.parse("""
                <h1>Kia K5 2015</h1>
                <div class="offer__parameters" itemprop="description">Город Астана, кузов седан,
                объем двигателя два литра, пробег 94000 километров, автоматическая коробка передач</div>
                <div class="offer__description"><h2>Опции и характеристики</h2>техосмотр пройден</div>
                <div class="offer__description-seller is-loading"></div>
                """), "https://kolesa.kz/a/show/1", Category.CAR, null, null);
        assertThat(listing.description()).isEmpty();
        assertThat(ListingPageParser.hasEnoughContent(listing)).isFalse();
    }

    @Test
    void challengeAndRemovedPagesAreNotListings() {
        for (String title : java.util.List.of("Just a moment...", "Объявление удалено", "Access denied")) {
            assertThatThrownBy(() -> ListingPageParser.parse(Jsoup.parse("<title>" + title + "</title>"),
                    "https://example.kz/ad", Category.GOODS, null, null))
                    .isInstanceOf(UrlListingFetcher.ListingFetchException.class);
        }
    }

    @Test
    void extractionGateRequiresDescriptionNotOnlyTitleOrNavigation() {
        var thin = ListingPageParser.parse(Jsoup.parse("<h1>Телефон в Алматы</h1><nav>Большое меню товаров магазина</nav>"),
                "https://example.kz/ad", Category.GOODS, null, null);
        assertThat(ListingPageParser.hasEnoughContent(thin)).isFalse();
        var full = ListingPageParser.parse(Jsoup.parse("""
                <h1>Телефон в Алматы</h1><div data-testid="ad-description">
                Телефон в хорошем состоянии, проверка при встрече, комплект с коробкой и зарядным устройством.</div>
                """), "https://example.kz/ad", Category.GOODS, null, null);
        assertThat(ListingPageParser.hasEnoughContent(full)).isTrue();
        assertThat(full.description()).contains("зарядным");
    }

    @Test
    void parsesOpenGraphListingPage() {
        String html = """
                <html><head>
                  <title>fallback</title>
                  <meta property="og:title" content="Toyota Camry 2018">
                  <meta property="og:description" content="Срочно, нужна предоплата">
                  <meta property="product:price:amount" content="6 000 000">
                  <meta property="og:image" content="https://img.example.kz/a.jpg">
                </head><body></body></html>""";

        var listing = ListingPageParser.parse(Jsoup.parse(html, "https://example.kz/ad/1"),
                "https://example.kz/ad/1", Category.CAR, "toyota-camry-2018", "Алматы");

        assertThat(listing.title()).isEqualTo("Toyota Camry 2018");
        assertThat(listing.description()).contains("предоплата");
        assertThat(listing.price()).isEqualByComparingTo(BigDecimal.valueOf(6_000_000));
        assertThat(listing.imageUrls()).containsExactly("https://img.example.kz/a.jpg");
    }

    @Test
    void parsesPriceFormats() {
        assertThat(ListingPageParser.parsePrice("12.500.000 ₸")).isEqualByComparingTo("12500000");
        assertThat(ListingPageParser.parsePrice("280 000 тг")).isEqualByComparingTo("280000");
        assertThat(ListingPageParser.parsePrice("договорная")).isEqualByComparingTo("0");
    }

    @Test
    void rejectsInternalAndNonHttpUrls() {
        assertThatThrownBy(() -> UrlSafety.requirePublicHttpUrl("http://127.0.0.1:8080/admin"))
                .isInstanceOf(UrlSafety.UnsafeUrlException.class);
        assertThatThrownBy(() -> UrlSafety.requirePublicHttpUrl("http://localhost/"))
                .isInstanceOf(UrlSafety.UnsafeUrlException.class);
        assertThatThrownBy(() -> UrlSafety.requirePublicHttpUrl("http://192.168.1.10/"))
                .isInstanceOf(UrlSafety.UnsafeUrlException.class);
        assertThatThrownBy(() -> UrlSafety.requirePublicHttpUrl("file:///etc/passwd"))
                .isInstanceOf(UrlSafety.UnsafeUrlException.class);
    }

    @Test
    void parsesKrishaStylePriceAndCity() {
        var doc = org.jsoup.Jsoup.parse("""
                <html><head><meta property="og:title" content="Продажа 3-комнатной квартиры, 85 м², Абая 10 — Алматы"></head>
                <body><div class="offer__price">45 000 000 〒</div>
                <div class="offer__description"><div class="text">Срочно, торг. Пишите в WhatsApp</div></div></body></html>""");

        var listing = ListingPageParser.parse(doc, "https://krisha.kz/a/show/1", kz.narxoz.saq.model.Category.RENTAL,
                null, null);

        assertThat(listing.price()).isEqualByComparingTo("45000000");
        assertThat(listing.city()).isEqualTo("Алматы");
        assertThat(listing.description()).contains("WhatsApp");
    }
}
