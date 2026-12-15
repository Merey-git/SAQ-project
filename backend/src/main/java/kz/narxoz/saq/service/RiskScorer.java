package kz.narxoz.saq.service;

import kz.narxoz.saq.model.ListingData;
import kz.narxoz.saq.model.RiskLevel;
import kz.narxoz.saq.model.RiskSignal;
import kz.narxoz.saq.rules.ListingContext;
import kz.narxoz.saq.rules.RiskRule;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Объединяет сработавшие признаки в одну оценку 0–100 по схеме "noisy-OR":
 * каждый признак независимо "голосует" за мошенничество с силой weight/100,
 * итоговый риск = 1 − Π(1 − weight/100).
 *
 * Свойства: оценка никогда не превышает 100, один слабый признак не делает объявление опасным,
 * а несколько независимых признаков усиливают друг друга. На этапе ML эта схема станет
 * базовой моделью (baseline), с которой сравниваются обученные модели.
 */
@Component
public class RiskScorer {

    private final List<RiskRule> rules;

    public RiskScorer(List<RiskRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public Assessment assess(ListingData listing, ListingContext context) {
        List<RiskSignal> signals = rules.stream()
                .map(rule -> rule.evaluate(listing, context))
                .flatMap(Optional::stream)
                .sorted(Comparator.comparingInt(RiskSignal::weight).reversed())
                .toList();

        double probabilityLegit = 1.0;
        for (RiskSignal signal : signals) {
            probabilityLegit *= 1.0 - signal.weight() / 100.0;
        }
        int score = (int) Math.round((1.0 - probabilityLegit) * 100);
        return new Assessment(score, RiskLevel.fromScore(score), signals);
    }

    public List<String> ruleCodes() {
        return rules.stream().map(RiskRule::code).toList();
    }

    public record Assessment(int score, RiskLevel level, List<RiskSignal> signals) {
    }
}
