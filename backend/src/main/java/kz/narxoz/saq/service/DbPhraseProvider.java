package kz.narxoz.saq.service;

import kz.narxoz.saq.entity.FraudPhrase;
import kz.narxoz.saq.repository.FraudPhraseRepository;
import kz.narxoz.saq.rules.PhraseProvider;
import kz.narxoz.saq.rules.TextNormalizer;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Словарь фраз из базы с простым кешем в памяти: правила проверяют каждое объявление,
 * поэтому читать таблицу на каждый запрос незачем. После изменения словаря кеш сбрасывается.
 */
@Service
public class DbPhraseProvider implements PhraseProvider {

    private final FraudPhraseRepository repository;
    private volatile Map<String, List<String>> cache;

    public DbPhraseProvider(FraudPhraseRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<String> phrasesFor(String ruleCode) {
        Map<String, List<String>> current = cache;
        if (current == null) {
            current = load();
            cache = current;
        }
        return current.getOrDefault(ruleCode, List.of());
    }

    /** Вызывается после добавления, изменения или удаления фразы. */
    public void invalidate() {
        cache = null;
    }

    private Map<String, List<String>> load() {
        return repository.findByActiveTrue().stream()
                .collect(Collectors.groupingBy(FraudPhrase::getRuleCode,
                        Collectors.mapping(p -> TextNormalizer.normalize(p.getPhrase()), Collectors.toList())));
    }
}
