package kz.narxoz.saq.service;

import kz.narxoz.saq.rules.PhraseProvider;
import kz.narxoz.saq.rules.TextNormalizer;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Словарь фраз для модульных тестов без базы: читается из той же seed-миграции,
 * которой заполняется таблица fraud_phrase, — так тесты и приложение используют один источник.
 */
public final class SeedPhrases implements PhraseProvider {

    private static final Pattern ROW = Pattern.compile("\\('([A-Z_]+)', '([^']+)', '(ru|kk|en)', TRUE");

    private final Map<String, List<String>> phrases = new HashMap<>();

    public SeedPhrases() {
        try (InputStream in = getClass().getResourceAsStream("/db/changelog/changes/002-seed.sql")) {
            if (in == null) {
                throw new IllegalStateException("seed-миграция не найдена");
            }
            Matcher m = ROW.matcher(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            while (m.find()) {
                phrases.computeIfAbsent(m.group(1), k -> new ArrayList<>()).add(TextNormalizer.normalize(m.group(2)));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public List<String> phrasesFor(String ruleCode) {
        return phrases.getOrDefault(ruleCode, List.of());
    }
}
