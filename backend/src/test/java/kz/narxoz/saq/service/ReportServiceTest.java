package kz.narxoz.saq.service;

import kz.narxoz.saq.dto.ReportDtos.ModerationRequest;
import kz.narxoz.saq.dto.ReportDtos.ReportRequest;
import kz.narxoz.saq.entity.ReportStatus;
import kz.narxoz.saq.entity.Role;
import kz.narxoz.saq.entity.ScamReport;
import kz.narxoz.saq.entity.User;
import kz.narxoz.saq.exception.ApiException;
import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.model.RiskLevel;
import kz.narxoz.saq.repository.ScamReportRepository;
import kz.narxoz.saq.repository.UserRepository;
import kz.narxoz.saq.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Модульные тесты правил доступа к жалобам (без базы и Spring, зависимости — моки). */
class ReportServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-30T10:00:00Z");

    private final ScamReportRepository reports = mock(ScamReportRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final FingerprintService fingerprints = mock(FingerprintService.class);
    private final ListingCheckService checks = mock(ListingCheckService.class);
    private final ReportService service = new ReportService(reports, users, fingerprints, checks,
            Clock.fixed(NOW, ZoneOffset.UTC));

    private final CurrentUser author = new CurrentUser(1L, "author@test.kz", Role.USER);
    private final CurrentUser stranger = new CurrentUser(2L, "other@test.kz", Role.USER);
    private final CurrentUser moderator = new CurrentUser(3L, "mod@test.kz", Role.MODERATOR);
    private final CurrentUser admin = new CurrentUser(4L, "admin@test.kz", Role.ADMIN);

    private ScamReport report;

    @BeforeEach
    void setUp() {
        User authorEntity = new User("author@test.kz", "hash", "Автор", Role.USER, NOW);
        ReflectionTestUtils.setField(authorEntity, "id", 1L);
        report = new ScamReport(authorEntity, NOW);
        ReflectionTestUtils.setField(report, "id", 10L);
        report.setTitle("Квартира");
        report.setStatus(ReportStatus.NEW);
        when(reports.findWithUsersById(10L)).thenReturn(Optional.of(report));
        when(checks.assess(any()))
                .thenReturn(new RiskScorer.Assessment(50, RiskLevel.MEDIUM, List.of()));
    }

    private static ReportRequest request() {
        return new ReportRequest("Новый заголовок", Category.RENTAL, "Алматы", BigDecimal.TEN,
                "Описание достаточной длины", null, null);
    }

    @Test
    void authorCanEditOwnNewReportAndRiskIsRecalculated() {
        var updated = service.update(10L, request(), author);

        assertThat(updated.title()).isEqualTo("Новый заголовок");
        assertThat(updated.riskScore()).isEqualTo(50);
        assertThat(updated.canEdit()).isTrue();
    }

    @Test
    void strangerCannotSeeSomeoneElsesNewReport() {
        assertThatThrownBy(() -> service.get(10L, stranger))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void strangerCannotEditConfirmedReport() {
        report.setStatus(ReportStatus.CONFIRMED);

        assertThatThrownBy(() -> service.update(10L, request(), stranger))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void authorCannotEditReportAfterModeration() {
        report.setStatus(ReportStatus.REJECTED);

        assertThatThrownBy(() -> service.update(10L, request(), author))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void authorCannotDeleteModeratedReportButAdminCan() {
        report.setStatus(ReportStatus.CONFIRMED);

        assertThatThrownBy(() -> service.delete(10L, author)).isInstanceOf(ApiException.class);
        verify(reports, never()).delete(report);

        service.delete(10L, admin);
        verify(reports).delete(report);
    }

    @Test
    void rejectionRequiresComment() {
        assertThatThrownBy(() -> service.moderate(10L, new ModerationRequest(ReportStatus.REJECTED, " "), moderator))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void moderatorConfirmsReport() {
        User modEntity = new User("mod@test.kz", "hash", "Модератор", Role.MODERATOR, NOW);
        ReflectionTestUtils.setField(modEntity, "id", 3L);
        when(users.getReferenceById(3L)).thenReturn(modEntity);

        var result = service.moderate(10L, new ModerationRequest(ReportStatus.CONFIRMED, "Подтверждено"), moderator);

        assertThat(result.status()).isEqualTo(ReportStatus.CONFIRMED);
        assertThat(result.moderator().fullName()).isEqualTo("Модератор");
        assertThat(result.canEdit()).isFalse();
    }
}
