package kz.narxoz.saq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kz.narxoz.saq.config.OpenApiConfig;
import kz.narxoz.saq.dto.PageResponse;
import kz.narxoz.saq.dto.ReportDtos.ReportRequest;
import kz.narxoz.saq.dto.ReportDtos.ReportResponse;
import kz.narxoz.saq.entity.ReportStatus;
import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.security.CurrentUser;
import kz.narxoz.saq.service.ReportService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/reports")
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Жалобы", description = "CRUD жалоб на мошеннические объявления")
public class ReportController {

    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "updatedAt", "title", "riskScore", "status");

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping
    @Operation(summary = "Список жалоб: поиск q, фильтры status и category, mine=true — только мои, "
            + "пагинация page/size, сортировка sort=поле,asc|desc")
    public PageResponse<ReportResponse> list(@RequestParam(required = false) String q,
                                             @RequestParam(required = false) ReportStatus status,
                                             @RequestParam(required = false) Category category,
                                             @RequestParam(defaultValue = "false") boolean mine,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "10") int size,
                                             @RequestParam(required = false) String sort,
                                             @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return reportService.list(new ReportService.ReportFilter(q, status, category, mine),
                PageRequests.of(page, size, sort, SORT_FIELDS, "createdAt,desc"), CurrentUser.from(jwt));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Жалоба по id. 404 — нет или недоступна")
    public ReportResponse get(@PathVariable Long id, @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return reportService.get(id, CurrentUser.from(jwt));
    }

    @PostMapping
    @Operation(summary = "Создать жалобу. 201 + заголовок Location")
    public ResponseEntity<ReportResponse> create(@Valid @RequestBody ReportRequest request,
                                                 @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        ReportResponse created = reportService.create(request, CurrentUser.from(jwt));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Изменить жалобу. 403 — не автор, 409 — уже рассмотрена")
    public ReportResponse update(@PathVariable Long id, @Valid @RequestBody ReportRequest request,
                                 @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return reportService.update(id, request, CurrentUser.from(jwt));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Удалить жалобу. 204 — удалена")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        reportService.delete(id, CurrentUser.from(jwt));
        return ResponseEntity.noContent().build();
    }
}
