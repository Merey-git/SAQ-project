package kz.narxoz.saq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kz.narxoz.saq.config.OpenApiConfig;
import kz.narxoz.saq.dto.ReportDtos.ModerationRequest;
import kz.narxoz.saq.dto.ReportDtos.ReportResponse;
import kz.narxoz.saq.security.CurrentUser;
import kz.narxoz.saq.service.ReportService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/moderation")
@SecurityRequirement(name = OpenApiConfig.BEARER)
@PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
@Tag(name = "Модерация", description = "Рассмотрение жалоб (MODERATOR, ADMIN)")
public class ModerationController {

    private final ReportService reportService;

    public ModerationController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PatchMapping("/reports/{id}")
    @Operation(summary = "Подтвердить (CONFIRMED), отклонить (REJECTED, нужен комментарий) или вернуть в NEW")
    public ReportResponse moderate(@PathVariable Long id, @Valid @RequestBody ModerationRequest request,
                                   @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return reportService.moderate(id, request, CurrentUser.from(jwt));
    }
}
