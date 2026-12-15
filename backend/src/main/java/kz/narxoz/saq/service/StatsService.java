package kz.narxoz.saq.service;

import kz.narxoz.saq.dto.AdminDtos.AdminSummary;
import kz.narxoz.saq.entity.ReportStatus;
import kz.narxoz.saq.entity.Role;
import kz.narxoz.saq.repository.CheckRecordRepository;
import kz.narxoz.saq.repository.FraudPhraseRepository;
import kz.narxoz.saq.repository.MarketPriceRepository;
import kz.narxoz.saq.repository.ScamReportRepository;
import kz.narxoz.saq.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Агрегаты для публичной статистики и админ-панели. */
@Service
public class StatsService {

    private final CheckRecordRepository checks;
    private final ScamReportRepository reports;
    private final UserRepository users;
    private final FraudPhraseRepository phrases;
    private final MarketPriceRepository prices;
    private final RiskScorer scorer;

    public StatsService(CheckRecordRepository checks, ScamReportRepository reports, UserRepository users,
                        FraudPhraseRepository phrases, MarketPriceRepository prices, RiskScorer scorer) {
        this.checks = checks;
        this.reports = reports;
        this.users = users;
        this.phrases = phrases;
        this.prices = prices;
        this.scorer = scorer;
    }

    public record CategoryStats(String category, long checks, long avgScore) {
    }

    public record PublicStats(long totalChecks, Map<String, Long> byLevel, List<CategoryStats> byCategory,
                              long confirmedReports, List<String> activeRules) {
    }

    @Transactional(readOnly = true)
    public PublicStats publicStats() {
        Map<String, Long> byLevel = new LinkedHashMap<>();
        byLevel.put("LOW", 0L);
        byLevel.put("MEDIUM", 0L);
        byLevel.put("HIGH", 0L);
        for (Object[] row : checks.countByLevel()) {
            byLevel.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        List<CategoryStats> byCategory = checks.statsByCategory().stream()
                .map(row -> new CategoryStats(String.valueOf(row[0]), ((Number) row[1]).longValue(),
                        Math.round(((Number) row[2]).doubleValue())))
                .toList();
        return new PublicStats(checks.count(), byLevel, byCategory,
                reports.countByStatus(ReportStatus.CONFIRMED), scorer.ruleCodes());
    }

    @Transactional(readOnly = true)
    public AdminSummary adminSummary() {
        Map<String, Long> byRole = new LinkedHashMap<>();
        for (Role role : Role.values()) {
            byRole.put(role.name(), users.countByRole(role));
        }
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (ReportStatus status : ReportStatus.values()) {
            byStatus.put(status.name(), 0L);
        }
        for (Object[] row : reports.countGroupedByStatus()) {
            byStatus.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        return new AdminSummary(users.count(), byRole, byStatus, checks.count(), phrases.count(), prices.count());
    }
}
