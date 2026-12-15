package kz.narxoz.saq.service;

import kz.narxoz.saq.dto.CheckDtos.CheckSummary;
import kz.narxoz.saq.dto.PageResponse;
import kz.narxoz.saq.entity.CheckRecord;
import kz.narxoz.saq.entity.ReportStatus;
import kz.narxoz.saq.entity.User;
import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.model.ListingData;
import kz.narxoz.saq.model.RiskLevel;
import kz.narxoz.saq.model.RiskReport;
import kz.narxoz.saq.model.RiskSignal;
import kz.narxoz.saq.repository.CheckRecordRepository;
import kz.narxoz.saq.repository.ScamReportRepository;
import kz.narxoz.saq.repository.UserRepository;
import kz.narxoz.saq.rules.ListingContext;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Главный сценарий проверки: собрать контекст (рыночная цена, история телефона и фото,
 * подтверждённые жалобы) → применить правила → сохранить проверку → вернуть отчёт.
 */
@Service
public class ListingCheckService {

    private final RiskScorer scorer;
    private final MarketPriceService marketPrices;
    private final FingerprintService fingerprints;
    private final CheckRecordRepository checks;
    private final ScamReportRepository reports;
    private final UserRepository users;
    private final Clock clock;
    private final kz.narxoz.saq.ml.ListingAgent agent;

    public ListingCheckService(RiskScorer scorer, MarketPriceService marketPrices, FingerprintService fingerprints,
                               CheckRecordRepository checks, ScamReportRepository reports, UserRepository users,
                               Clock clock, kz.narxoz.saq.ml.ListingAgent agent) {
        this.scorer = scorer;
        this.marketPrices = marketPrices;
        this.fingerprints = fingerprints;
        this.checks = checks;
        this.reports = reports;
        this.users = users;
        this.clock = clock;
        this.agent = agent;
    }

    /**
     * Проверить объявление и сохранить проверку.
     *
     * @param userId кто проверял (null — без входа)
     */
    @Transactional
    public RiskReport check(ListingData listing, Long userId, List<String> visual) {
        Optional<String> phoneHash = fingerprints.phoneHash(listing.phone());
        List<String> imageHashes = fingerprints.imageHashes(listing.imageUrls());

        var recent = visual.isEmpty() ? List.<String>of()
                : checks.recentPhotos(listing.title(), org.springframework.data.domain.PageRequest.of(0, 500));
        boolean similar = visual.stream().anyMatch(hash -> recent.stream().anyMatch(history -> PhotoMatch.matches(hash, history)));
        var context = buildContext(listing, phoneHash, imageHashes);
        if (similar && context.imageOtherListings() == 0) {
            context = new ListingContext(context.marketMedianPrice(), context.phoneOtherListings(),
                    context.phoneHighRiskListings(), 1);
        }
        var evidence = new RiskReport.Evidence(phoneHash.isPresent(), context.phoneOtherListings(),
                phoneHash.map(h -> reports.countByPhoneHashAndStatus(h, ReportStatus.CONFIRMED)).orElse(0L),
                imageHashes.size(), visual.size(), similar);
        RiskScorer.Assessment assessment = scorer.assess(listing, context);
        Instant now = clock.instant();
        User user = userId == null ? null : users.getReferenceById(userId);

        CheckRecord saved = checks.save(new CheckRecord(
                user, now, listing.category(), listing.title(), truncate(listing.city(), 120), listing.price(),
                listing.sourceUrl(), phoneHash.orElse(null), String.join(" ",
                        java.util.stream.Stream.concat(imageHashes.stream(), visual.stream()).toList()),
                assessment.score(), assessment.level(),
                assessment.signals().stream().map(RiskSignal::code).collect(Collectors.joining(","))));

        return new RiskReport(saved.getId(), assessment.score(), assessment.level(), assessment.level().label(),
                assessment.signals(), recommendation(assessment.level()), now, agent.analyze(listing, assessment),
                "ASSESSED", null, evidence);
    }

    /** Оценка без сохранения, но с историей — для расчёта риска новой жалобы. */
    @Transactional(readOnly = true)
    public RiskScorer.Assessment assess(ListingData listing) {
        Optional<String> phoneHash = fingerprints.phoneHash(listing.phone());
        List<String> imageHashes = fingerprints.imageHashes(listing.imageUrls());
        return scorer.assess(listing, buildContext(listing, phoneHash, imageHashes));
    }

    /** Оценка без сохранения и без истории — для расчёта метрик на датасете. */
    @Transactional(readOnly = true)
    public RiskScorer.Assessment assessOffline(ListingData listing) {
        return scorer.assess(listing, ListingContext.withMarketPrice(marketPrices.medianFor(listing)));
    }

    @Transactional(readOnly = true)
    public PageResponse<CheckSummary> myChecks(Long userId, Pageable pageable) {
        return PageResponse.of(checks.findByUserId(userId, pageable), ListingCheckService::toSummary);
    }

    @Transactional(readOnly = true)
    public PageResponse<CheckSummary> allChecks(RiskLevel level, Category category, Pageable pageable) {
        return PageResponse.of(checks.search(level, category, pageable), ListingCheckService::toSummary);
    }

    private ListingContext buildContext(ListingData listing, Optional<String> phoneHash, List<String> imageHashes) {
        long phoneOther = phoneHash.map(h -> checks.countOtherListingsWithPhone(h, listing.title())).orElse(0L);
        long phoneHighRisk = phoneHash
                .map(h -> checks.countOtherListingsWithPhoneAndLevel(h, listing.title(), RiskLevel.HIGH)
                        + reports.countByPhoneHashAndStatus(h, ReportStatus.CONFIRMED))
                .orElse(0L);
        long imageOther = imageHashes.stream()
                .mapToLong(h -> checks.countOtherListingsWithImage(h, listing.title()))
                .max().orElse(0L);
        return new ListingContext(marketPrices.medianFor(listing), phoneOther, phoneHighRisk, imageOther);
    }

    static CheckSummary toSummary(CheckRecord r) {
        List<String> signals = r.getSignalCodes() == null || r.getSignalCodes().isBlank()
                ? List.of() : List.of(r.getSignalCodes().split(","));
        return new CheckSummary(r.getId(), r.getCreatedAt(), r.getCategory(), r.getTitle(), r.getCity(),
                r.getPrice(), r.getScore(), r.getLevel().name(), signals);
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    public static String recommendation(RiskLevel level) {
        return switch (level) {
            case HIGH -> "Высокий риск мошенничества. Не переводите деньги и не вносите предоплату. "
                    + "Встречайтесь лично и проверяйте товар или жильё до оплаты.";
            case MEDIUM -> "Есть подозрительные признаки. Не платите заранее, проверьте продавца "
                    + "и общайтесь через площадку, а не в мессенджере.";
            case LOW -> "Явных признаков мошенничества не найдено. Всё равно не переводите деньги "
                    + "до личной проверки.";
        };
    }
}
