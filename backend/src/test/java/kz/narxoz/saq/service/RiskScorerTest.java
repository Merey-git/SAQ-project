package kz.narxoz.saq.service;

import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.model.ListingData;
import kz.narxoz.saq.model.RiskLevel;
import kz.narxoz.saq.model.RiskSignal;
import kz.narxoz.saq.rules.ListingContext;
import kz.narxoz.saq.rules.PriceBelowMarketRule;
import kz.narxoz.saq.rules.ReuseRules;
import kz.narxoz.saq.rules.SellerRules;
import kz.narxoz.saq.rules.TextRules;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class RiskScorerTest {

    private static final SeedPhrases PHRASES = new SeedPhrases();

    private final RiskScorer scorer = new RiskScorer(List.of(
            new PriceBelowMarketRule(),
            new SellerRules.NewSellerRule(),
            new SellerRules.ListingBurstRule(),
            new TextRules.PrepaymentRule(PHRASES),
            new TextRules.MessengerRedirectRule(PHRASES),
            new TextRules.UrgencyRule(PHRASES),
            new TextRules.RemoteSellerRule(PHRASES),
            new TextRules.TooGoodToBeTrueRule(PHRASES),
            new ReuseRules.RepeatedPhoneRule(),
            new ReuseRules.RepeatedImageRule()));

    private static ListingData rental(String description, long price, Integer ageDays, Integer listings) {
        return new ListingData(Category.RENTAL, "1-room", "1-комнатная квартира", description,
                BigDecimal.valueOf(price), "Алматы", ageDays, listings, null, List.of(), null);
    }

    private static ListingContext market(long median) {
        return ListingContext.withMarketPrice(Optional.of(BigDecimal.valueOf(median)));
    }

    @Test
    void typicalRentalScamIsHighRisk() {
        var listing = rental("Нахожусь в другом городе, ключи отправлю после предоплаты. Пишите в WhatsApp",
                120_000, 2, 6);

        var result = scorer.assess(listing, market(280_000));

        assertThat(result.level()).isEqualTo(RiskLevel.HIGH);
        // 1 − 0,55 × 0,65 × 0,70 × 0,70 × 0,75 × 0,80 ≈ 0,895
        assertThat(result.score()).isEqualTo(89);
        assertThat(result.signals()).extracting(RiskSignal::code)
                .contains("PRICE_BELOW_MARKET", "NEW_SELLER", "PREPAYMENT_REQUEST",
                        "REMOTE_SELLER", "MESSENGER_REDIRECT", "LISTING_BURST");
        // самый сильный признак — первым
        assertThat(result.signals().getFirst().code()).isEqualTo("PRICE_BELOW_MARKET");
    }

    @Test
    void normalRentalIsLowRiskWithoutSignals() {
        var listing = rental("Сдаю на длительный срок, просмотр в любое время, договор", 270_000, 900, 1);

        var result = scorer.assess(listing, market(280_000));

        assertThat(result.score()).isZero();
        assertThat(result.level()).isEqualTo(RiskLevel.LOW);
        assertThat(result.signals()).isEmpty();
    }

    @Test
    void singleWeakSignalDoesNotMakeListingDangerous() {
        var listing = rental("Срочно сдаю, переезжаю", 260_000, 500, 1);

        var result = scorer.assess(listing, market(280_000));

        assertThat(result.score()).isEqualTo(15);
        assertThat(result.level()).isEqualTo(RiskLevel.LOW);
    }

    @Test
    void scoreCombinesSignalsAsNoisyOrAndNeverExceeds100() {
        // предоплата 35 и мессенджер 20: 1 − 0,65 × 0,80 = 0,48
        var listing = rental("Нужна предоплата, пишите в телеграм", 0, null, null);

        var result = scorer.assess(listing, ListingContext.withMarketPrice(Optional.empty()));

        assertThat(result.score()).isEqualTo(48);
        assertThat(result.level()).isEqualTo(RiskLevel.MEDIUM);
    }

    @Test
    void kazakhPhrasesAreDetected() {
        var listing = rental("Пәтер таза, алдын ала төлем қажет. WhatsApp арқылы жазыңыз", 0, null, null);

        var result = scorer.assess(listing, ListingContext.withMarketPrice(Optional.empty()));

        assertThat(result.signals()).extracting(RiskSignal::code)
                .contains("PREPAYMENT_REQUEST", "MESSENGER_REDIRECT");
    }

    @Test
    void phoneSeenInHighRiskListingRaisesRisk() {
        var listing = rental("Обычная квартира", 270_000, 900, 1);
        var context = new ListingContext(Optional.of(BigDecimal.valueOf(280_000)), 3, 1, 0);

        var result = scorer.assess(listing, context);

        assertThat(result.signals()).extracting(RiskSignal::code).containsExactly("REPEATED_PHONE");
        assertThat(result.score()).isEqualTo(40);
    }

    @Test
    void phraseDictionaryControlsTextRules() {
        // правило видит только фразы из словаря: пустой словарь — нет сигнала, новая фраза — есть
        var listing = rental("Оплата через кассу криптой", 0, null, null);
        var empty = new TextRules.PrepaymentRule(code -> List.of());
        var withPhrase = new TextRules.PrepaymentRule(code -> List.of("криптой"));

        assertThat(empty.evaluate(listing, ListingContext.withMarketPrice(Optional.empty()))).isEmpty();
        assertThat(withPhrase.evaluate(listing, ListingContext.withMarketPrice(Optional.empty())))
                .hasValueSatisfying(s -> assertThat(s.reason()).contains("криптой"));
    }

    @Test
    void seedDictionaryContainsAllTextRules() {
        assertThat(TextRules.CODES).allSatisfy(code -> assertThat(PHRASES.phrasesFor(code)).isNotEmpty());
    }
}
