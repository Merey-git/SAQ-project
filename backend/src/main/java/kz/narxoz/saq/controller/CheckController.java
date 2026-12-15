package kz.narxoz.saq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kz.narxoz.saq.config.OpenApiConfig;
import kz.narxoz.saq.dto.CheckDtos.CheckByUrlRequest;
import kz.narxoz.saq.dto.CheckDtos.CheckSummary;
import kz.narxoz.saq.dto.PageResponse;
import kz.narxoz.saq.evaluation.EvaluationService;
import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.model.ListingData;
import kz.narxoz.saq.model.RiskLevel;
import kz.narxoz.saq.model.RiskReport;
import kz.narxoz.saq.parser.UrlListingFetcher;
import kz.narxoz.saq.security.CurrentUser;
import kz.narxoz.saq.service.ListingCheckService;
import kz.narxoz.saq.service.StatsService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Проверка объявлений", description = "Оценка риска, история проверок, статистика")
public class CheckController {

    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "score");

    private final ListingCheckService checkService;
    private final UrlListingFetcher fetcher;
    private final EvaluationService evaluationService;
    private final StatsService statsService;

    public CheckController(ListingCheckService checkService, UrlListingFetcher fetcher,
                           EvaluationService evaluationService, StatsService statsService) {
        this.checkService = checkService;
        this.fetcher = fetcher;
        this.evaluationService = evaluationService;
        this.statsService = statsService;
    }

    @PostMapping("/checks")
    @Operation(summary = "Проверить объявление по введённым данным (вход необязателен)")
    public RiskReport check(@Valid @RequestBody ListingData listing,
                            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        CurrentUser user = CurrentUser.fromNullable(jwt);
        return checkService.check(listing, user == null ? null : user.id(), photos(listing));
    }

    @PostMapping("/checks/by-url")
    @Operation(summary = "Проверить объявление по ссылке: страница скачивается и разбирается (только публичные адреса)")
    public RiskReport checkByUrl(@Valid @RequestBody CheckByUrlRequest request,
                                 @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        ListingData listing = fetcher.fetch(request.url(), request.category(), request.segment(), request.city());
        // A downloaded HTML page is not necessarily an extracted listing.
        if (!kz.narxoz.saq.parser.ListingPageParser.hasEnoughContent(listing)) {
            return new RiskReport(null, null, null, "Недостаточно данных", java.util.List.of(),
                    "Не удалось извлечь достаточно текста объявления. Оценка риска не рассчитана. "
                            + "Дополните извлечённые данные вручную.",
                    java.time.Instant.now(), null, "INSUFFICIENT_CONTENT", listing, null);
        }
        CurrentUser user = CurrentUser.fromNullable(jwt);
        return checkService.check(listing, user == null ? null : user.id(), photos(listing)).withExtraction(listing);
    }

    private static java.util.List<String> photos(ListingData listing) {
        return listing.imageUrls().stream().distinct().limit(2)
                .map(kz.narxoz.saq.service.PhotoMatch::download).flatMap(java.util.Optional::stream).distinct().toList();
    }

    @GetMapping("/checks/my")
    @SecurityRequirement(name = OpenApiConfig.BEARER)
    @Operation(summary = "Мои проверки (с пагинацией)")
    public PageResponse<CheckSummary> myChecks(@RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "10") int size,
                                               @RequestParam(required = false) String sort,
                                               @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return checkService.myChecks(CurrentUser.from(jwt).id(),
                PageRequests.of(page, size, sort, SORT_FIELDS, "createdAt,desc"));
    }

    @GetMapping("/checks")
    @SecurityRequirement(name = OpenApiConfig.BEARER)
    @Operation(summary = "Все проверки (MODERATOR, ADMIN) с фильтром по уровню риска и категории")
    public PageResponse<CheckSummary> allChecks(@RequestParam(required = false) RiskLevel level,
                                                @RequestParam(required = false) Category category,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "10") int size,
                                                @RequestParam(required = false) String sort) {
        return checkService.allChecks(level, category,
                PageRequests.of(page, size, sort, SORT_FIELDS, "createdAt,desc"));
    }

    @GetMapping("/stats")
    @Operation(summary = "Общая статистика проверок")
    public StatsService.PublicStats stats() {
        return statsService.publicStats();
    }

    @GetMapping("/evaluation")
    @Operation(summary = "Качество правил на размеченном датасете: Precision, Recall, F1")
    public EvaluationService.EvaluationResult evaluation() {
        return evaluationService.evaluate(EvaluationService.SAMPLE_DATASET);
    }
}
