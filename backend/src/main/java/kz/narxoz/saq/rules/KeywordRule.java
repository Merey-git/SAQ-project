package kz.narxoz.saq.rules;

import kz.narxoz.saq.model.ListingData;
import kz.narxoz.saq.model.RiskSignal;

import java.util.Optional;

/**
 * Базовое правило поиска фраз в тексте. Вес и объяснение задаются в коде правила,
 * а сами фразы — в словаре (PhraseProvider), который администратор пополняет без пересборки.
 * В объяснение попадает первая найденная фраза, чтобы пользователь видел, что именно насторожило.
 */
public abstract class KeywordRule implements RiskRule {

    private final String code;
    private final int weight;
    private final String reasonTemplate;
    private final PhraseProvider phrases;

    protected KeywordRule(String code, int weight, String reasonTemplate, PhraseProvider phrases) {
        this.code = code;
        this.weight = weight;
        this.reasonTemplate = reasonTemplate;
        this.phrases = phrases;
    }

    @Override
    public String code() {
        return code;
    }

    @Override
    public Optional<RiskSignal> evaluate(ListingData listing, ListingContext context) {
        String text = TextNormalizer.normalize(listing.fullText());
        return phrases.phrasesFor(code).stream()
                .map(TextNormalizer::normalize)
                .filter(p -> !p.isEmpty() && text.contains(p))
                .findFirst()
                .map(found -> new RiskSignal(code, weight, reasonTemplate.formatted(found)));
    }
}
