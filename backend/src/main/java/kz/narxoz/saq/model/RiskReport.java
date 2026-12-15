package kz.narxoz.saq.model;

import java.time.Instant;
import java.util.List;

/**
 * Результат проверки объявления.
 *
 * @param checkId        номер сохранённой проверки (null, если проверка не сохранялась)
 * @param score          оценка риска 0–100
 * @param level          уровень риска
 * @param levelLabel     уровень по-русски
 * @param signals        сработавшие признаки, самые сильные первыми
 * @param recommendation совет пользователю
 * @param checkedAt      время проверки
 */
public record RiskReport(
        Long checkId,
        Integer score,
        RiskLevel level,
        String levelLabel,
        List<RiskSignal> signals,
        String recommendation,
        Instant checkedAt,
        kz.narxoz.saq.ml.ListingAgent.Assessment ai,
        String status,
        ListingData extractedListing,
        Evidence evidence) {

    public record Evidence(boolean phoneChecked, long otherTitles, long confirmedReports,
                           int urlCount, int photosCompared, boolean similarPhoto) {}

    public RiskReport withExtraction(ListingData listing) {
        return new RiskReport(checkId, score, level, levelLabel, signals, recommendation,
                checkedAt, ai, status, listing, evidence);
    }
}
