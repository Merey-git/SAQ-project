package kz.narxoz.saq.service;

import kz.narxoz.saq.dto.AuthDtos.AuthResponse;
import kz.narxoz.saq.dto.AuthDtos.LoginRequest;
import kz.narxoz.saq.dto.AuthDtos.RegisterRequest;
import kz.narxoz.saq.dto.AuthDtos.UserResponse;
import kz.narxoz.saq.entity.RevokedToken;
import kz.narxoz.saq.entity.Role;
import kz.narxoz.saq.entity.User;
import kz.narxoz.saq.exception.ApiException;
import kz.narxoz.saq.repository.RevokedTokenRepository;
import kz.narxoz.saq.repository.UserRepository;
import kz.narxoz.saq.security.JwtService;
import kz.narxoz.saq.security.LoginAttemptService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;

/** Регистрация, вход и выход. Новые пользователи всегда получают роль USER. */
@Service
public class AuthService {

    private static final String BAD_CREDENTIALS = "Неверный email или пароль";

    private final UserRepository users;
    private final RevokedTokenRepository revokedTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginAttemptService loginAttempts;
    private final Clock clock;

    public AuthService(UserRepository users, RevokedTokenRepository revokedTokens, PasswordEncoder passwordEncoder,
                       JwtService jwtService, LoginAttemptService loginAttempts, Clock clock) {
        this.users = users;
        this.revokedTokens = revokedTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.loginAttempts = loginAttempts;
        this.clock = clock;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("Пользователь с таким email уже зарегистрирован");
        }
        User user = users.save(new User(email, passwordEncoder.encode(request.password()),
                request.fullName().trim(), Role.USER, clock.instant()));
        return issue(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        if (loginAttempts.isBlocked(email)) {
            throw ApiException.tooManyRequests("Слишком много неудачных попыток. Попробуйте через 15 минут");
        }
        User user = users.findByEmailIgnoreCase(email)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElse(null);
        if (user == null) {
            loginAttempts.failed(email);
            // одинаковый ответ для «нет такого email» и «неверный пароль» — нельзя перебором узнать почты
            throw ApiException.unauthorized(BAD_CREDENTIALS);
        }
        if (!user.isEnabled()) {
            throw ApiException.forbidden("Учётная запись заблокирована администратором");
        }
        loginAttempts.succeeded(email);
        return issue(user);
    }

    /** Выход: токен заносится в список отозванных до окончания срока действия. */
    @Transactional
    public void logout(Jwt jwt) {
        Instant expiresAt = jwt.getExpiresAt() == null ? clock.instant() : jwt.getExpiresAt();
        if (jwt.getId() != null && !revokedTokens.existsById(jwt.getId())) {
            revokedTokens.save(new RevokedToken(jwt.getId(), expiresAt));
        }
    }

    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        return users.findById(userId).map(AuthService::toResponse)
                .orElseThrow(() -> ApiException.notFound("Пользователь"));
    }

    private AuthResponse issue(User user) {
        JwtService.IssuedToken token = jwtService.issue(user);
        return new AuthResponse(token.value(), "Bearer", token.expiresAt(), toResponse(user));
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public static UserResponse toResponse(User u) {
        return new UserResponse(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), u.isEnabled(), u.getCreatedAt());
    }
}
