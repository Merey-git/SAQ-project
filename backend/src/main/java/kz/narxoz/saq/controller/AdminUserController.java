package kz.narxoz.saq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kz.narxoz.saq.config.OpenApiConfig;
import kz.narxoz.saq.dto.AdminDtos.AdminSummary;
import kz.narxoz.saq.dto.AdminDtos.UserUpdateRequest;
import kz.narxoz.saq.dto.AuthDtos.UserResponse;
import kz.narxoz.saq.dto.PageResponse;
import kz.narxoz.saq.entity.Role;
import kz.narxoz.saq.security.CurrentUser;
import kz.narxoz.saq.service.StatsService;
import kz.narxoz.saq.service.UserAdminService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

@RestController
@RequestMapping("/api/v1/admin")
@SecurityRequirement(name = OpenApiConfig.BEARER)
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Админ: пользователи", description = "Управление пользователями и сводка (ADMIN)")
public class AdminUserController {

    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "email", "fullName", "role");

    private final UserAdminService userService;
    private final StatsService statsService;

    public AdminUserController(UserAdminService userService, StatsService statsService) {
        this.userService = userService;
        this.statsService = statsService;
    }

    @GetMapping("/summary")
    @Operation(summary = "Сводка: пользователи по ролям, жалобы по статусам, объём справочников")
    public AdminSummary summary() {
        return statsService.adminSummary();
    }

    @GetMapping("/users")
    @Operation(summary = "Пользователи: поиск q по email и имени, фильтр role, пагинация")
    public PageResponse<UserResponse> list(@RequestParam(required = false) String q,
                                           @RequestParam(required = false) Role role,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "10") int size,
                                           @RequestParam(required = false) String sort) {
        return userService.list(q, role, PageRequests.of(page, size, sort, SORT_FIELDS, "createdAt,desc"));
    }

    @GetMapping("/users/{id}")
    public UserResponse get(@PathVariable Long id) {
        return userService.get(id);
    }

    @PatchMapping("/users/{id}")
    @Operation(summary = "Сменить роль и/или заблокировать. 409 — попытка изменить себя")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest request,
                               @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return userService.update(id, request, CurrentUser.from(jwt).id());
    }

    @DeleteMapping("/users/{id}")
    @Operation(summary = "Удалить пользователя вместе с его жалобами. 409 — попытка удалить себя")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        userService.delete(id, CurrentUser.from(jwt).id());
        return ResponseEntity.noContent().build();
    }
}
