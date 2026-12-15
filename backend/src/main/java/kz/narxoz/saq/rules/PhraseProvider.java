package kz.narxoz.saq.rules;

import java.util.List;

/**
 * Источник фраз для текстовых правил. В приложении фразы берутся из таблицы fraud_phrase
 * (их редактирует администратор), в модульных тестах — из обычного Map.
 */
@FunctionalInterface
public interface PhraseProvider {

    /** Активные фразы правила в нормализованном виде (нижний регистр, «ё» → «е»). */
    List<String> phrasesFor(String ruleCode);
}
