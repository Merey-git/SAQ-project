package kz.narxoz.saq.service;

import kz.narxoz.saq.dto.PageResponse;
import kz.narxoz.saq.dto.ReportDtos.ModerationRequest;
import kz.narxoz.saq.dto.ReportDtos.ReportRequest;
import kz.narxoz.saq.dto.ReportDtos.ReportResponse;
import kz.narxoz.saq.dto.ReportDtos.UserRef;
import kz.narxoz.saq.entity.ReportStatus;
import kz.narxoz.saq.entity.ScamReport;
import kz.narxoz.saq.entity.User;
import kz.narxoz.saq.exception.ApiException;
import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.model.ListingData;
import kz.narxoz.saq.repository.ReportSpecifications;
import kz.narxoz.saq.repository.ScamReportRepository;
import kz.narxoz.saq.repository.UserRepository;
import kz.narxoz.saq.security.CurrentUser;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;

/**
 * Жалобы на мошеннические объявления — главный CRUD-модуль.
 *
 * Правила доступа:
 *  - USER видит подтверждённые жалобы всех и все свои; изменять и удалять может только свои в статусе NEW;
 *  - MODERATOR и ADMIN видят все жалобы и меняют статус через модерацию;
 *  - ADMIN может удалить любую жалобу.
 * Чужая скрытая жалоба возвращает 404, а не 403, чтобы не раскрывать её существование.
 */
@Service
public class ReportService {

    private final ScamReportRepository reports;
    private final UserRepository users;
    private final FingerprintService fingerprints;
    private final ListingCheckService checkService;
    private final Clock clock;

    public ReportService(ScamReportRepository reports, UserRepository users, FingerprintService fingerprints,
                         ListingCheckService checkService, Clock clock) {
        this.reports = reports;
        this.users = users;
        this.fingerprints = fingerprints;
        this.checkService = checkService;
        this.clock = clock;
    }

    /** Фильтры списка жалоб. mine = только свои. */
    public record ReportFilter(String q, ReportStatus status, Category category, boolean mine) {
    }

    @Transactional(readOnly = true)
    public PageResponse<ReportResponse> list(ReportFilter filter, Pageable pageable, CurrentUser user) {
        Specification<ScamReport> spec = Specification.allOf(
                user.isStaff() ? null : ReportSpecifications.visibleToUser(user.id()),
                filter.mine() ? ReportSpecifications.authoredBy(user.id()) : null,
                ReportSpecifications.matches(filter.q()),
                ReportSpecifications.hasStatus(filter.status()),
                ReportSpecifications.hasCategory(filter.category()));
        return PageResponse.of(reports.findAll(spec, pageable), r -> toResponse(r, user));
    }

    @Transactional(readOnly = true)
    public ReportResponse get(Long id, CurrentUser user) {
        return toResponse(loadVisible(id, user), user);
    }

    @Transactional
    public ReportResponse create(ReportRequest request, CurrentUser user) {
        User author = users.findById(user.id()).orElseThrow(() -> ApiException.notFound("Пользователь"));
        ScamReport report = new ScamReport(author, clock.instant());
        apply(report, request);
        return toResponse(reports.save(report), user);
    }

    @Transactional
    public ReportResponse update(Long id, ReportRequest request, CurrentUser user) {
        ScamReport report = loadVisible(id, user);
        if (!canEdit(report, user)) {
            if (!report.isOwnedBy(user.id()) && !user.isAdmin()) {
                throw ApiException.forbidden("Изменять жалобу может только её автор");
            }
            throw ApiException.conflict("Жалобу уже рассмотрел модератор — изменить её нельзя");
        }
        apply(report, request);
        report.setUpdatedAt(clock.instant());
        return toResponse(report, user);
    }

    @Transactional
    public void delete(Long id, CurrentUser user) {
        ScamReport report = loadVisible(id, user);
        if (!canDelete(report, user)) {
            if (!report.isOwnedBy(user.id())) {
                throw ApiException.forbidden("Удалить жалобу может только её автор или администратор");
            }
            throw ApiException.conflict("Жалобу уже рассмотрел модератор — удалить её может только администратор");
        }
        reports.delete(report);
    }

    @Transactional
    public ReportResponse moderate(Long id, ModerationRequest request, CurrentUser moderator) {
        if (!moderator.isStaff()) {
            throw ApiException.forbidden("Модерация доступна модератору и администратору");
        }
        ScamReport report = reports.findWithUsersById(id).orElseThrow(() -> ApiException.notFound("Жалоба"));
        if (request.status() == ReportStatus.REJECTED && (request.comment() == null || request.comment().isBlank())) {
            throw ApiException.badRequest("Укажите причину отклонения в комментарии");
        }
        report.setStatus(request.status());
        report.setModeratorComment(blankToNull(request.comment()));
        report.setModerator(request.status() == ReportStatus.NEW ? null : users.getReferenceById(moderator.id()));
        report.setUpdatedAt(clock.instant());
        return toResponse(report, moderator);
    }

    /** Заполнить поля из запроса и пересчитать риск тем же движком, что проверяет объявления. */
    private void apply(ScamReport report, ReportRequest request) {
        report.setTitle(request.title().trim());
        report.setCategory(request.category());
        report.setCity(request.city().trim());
        report.setPrice(request.price());
        report.setDescription(request.description().trim());
        report.setSourceUrl(blankToNull(request.sourceUrl()));
        if (request.phone() != null && !request.phone().isBlank()) {
            report.setPhone(fingerprints.phoneHash(request.phone()).orElse(null),
                    fingerprints.phoneMask(request.phone()).orElse(null));
        }
        ListingData listing = new ListingData(request.category(), null, request.title(), request.description(),
                request.price() == null ? BigDecimal.ZERO : request.price(), request.city(), null, null,
                request.phone(), List.of(), request.sourceUrl());
        RiskScorer.Assessment assessment = checkService.assess(listing);
        report.setRisk(assessment.score(), assessment.level());
    }

    private ScamReport loadVisible(Long id, CurrentUser user) {
        ScamReport report = reports.findWithUsersById(id).orElseThrow(() -> ApiException.notFound("Жалоба"));
        boolean visible = user.isStaff() || report.isOwnedBy(user.id()) || report.getStatus() == ReportStatus.CONFIRMED;
        if (!visible) {
            throw ApiException.notFound("Жалоба");
        }
        return report;
    }

    static boolean canEdit(ScamReport report, CurrentUser user) {
        return (report.isOwnedBy(user.id()) || user.isAdmin()) && report.getStatus() == ReportStatus.NEW;
    }

    static boolean canDelete(ScamReport report, CurrentUser user) {
        return user.isAdmin() || (report.isOwnedBy(user.id()) && report.getStatus() == ReportStatus.NEW);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    static ReportResponse toResponse(ScamReport r, CurrentUser viewer) {
        return new ReportResponse(r.getId(), r.getTitle(), r.getCategory(), r.getCity(), r.getPrice(),
                r.getDescription(), r.getSourceUrl(), r.getPhoneMasked(), r.getStatus(), r.getRiskScore(),
                r.getRiskLevel(), r.getModeratorComment(), ref(r.getAuthor()), ref(r.getModerator()),
                r.getCreatedAt(), r.getUpdatedAt(), canEdit(r, viewer), canDelete(r, viewer));
    }

    private static UserRef ref(User u) {
        return u == null ? null : new UserRef(u.getId(), u.getFullName());
    }
}
