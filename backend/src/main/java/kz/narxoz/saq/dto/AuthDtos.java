package kz.narxoz.saq.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import kz.narxoz.saq.entity.Role;

import java.time.Instant;

/** Запросы и ответы модуля аутентификации. */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank(message = "Укажите email")
            @Email(message = "Некорректный email")
            @Size(max = 120, message = "Email не длиннее 120 символов")
            String email,

            @NotBlank(message = "Укажите пароль")
            @Size(min = 8, max = 64, message = "Пароль должен быть от 8 до 64 символов")
            @Pattern(regexp = "^(?=.*\\p{L})(?=.*\\d).+$", message = "Пароль должен содержать буквы и цифры")
            String password,

            @NotBlank(message = "Укажите имя")
            @Size(min = 2, max = 80, message = "Имя должно быть от 2 до 80 символов")
            String fullName) {
    }

    public record LoginRequest(
            @NotBlank(message = "Укажите email") @Email(message = "Некорректный email") String email,
            @NotBlank(message = "Укажите пароль") String password) {
    }

    /** Ответ на вход и регистрацию: токен передаётся в заголовке Authorization: Bearer &lt;token&gt;. */
    public record AuthResponse(String token, String tokenType, Instant expiresAt, UserResponse user) {
    }

    public record UserResponse(Long id, String email, String fullName, Role role, boolean enabled, Instant createdAt) {
    }
}
