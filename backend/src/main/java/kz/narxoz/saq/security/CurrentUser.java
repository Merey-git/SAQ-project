package kz.narxoz.saq.security;

import kz.narxoz.saq.entity.Role;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Кто выполняет запрос — извлекается из проверенного JWT.
 *
 * @param id    идентификатор пользователя (claim sub)
 * @param email почта
 * @param role  роль
 */
public record CurrentUser(Long id, String email, Role role) {

    public static CurrentUser from(Jwt jwt) {
        return new CurrentUser(Long.valueOf(jwt.getSubject()), jwt.getClaimAsString("email"),
                Role.valueOf(jwt.getClaimAsString("role")));
    }

    /** null-безопасный вариант для публичных эндпоинтов, где вход необязателен. */
    public static CurrentUser fromNullable(Jwt jwt) {
        return jwt == null ? null : from(jwt);
    }

    public boolean isStaff() {
        return role == Role.MODERATOR || role == Role.ADMIN;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
