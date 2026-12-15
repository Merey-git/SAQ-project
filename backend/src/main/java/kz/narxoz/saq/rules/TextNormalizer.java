package kz.narxoz.saq.rules;

import java.util.Locale;

/** Приводит текст объявления к единому виду для поиска фраз (рус. и каз. язык). */
public final class TextNormalizer {

    private TextNormalizer() {
    }

    public static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.toLowerCase(Locale.ROOT)
                .replace('ё', 'е')
                .replaceAll("\\s+", " ")
                .trim();
    }
}
