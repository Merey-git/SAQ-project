package kz.narxoz.saq.rules;

import kz.narxoz.saq.model.ListingData;
import kz.narxoz.saq.model.RiskSignal;

import java.util.Optional;

/**
 * Одно правило-признак риска. Каждое правило независимо и возвращает сигнал,
 * только если признак найден. Новые правила подключаются автоматически как Spring-бины.
 */
public interface RiskRule {

    String code();

    Optional<RiskSignal> evaluate(ListingData listing, ListingContext context);
}
