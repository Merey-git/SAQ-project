package kz.narxoz.saq.security;

import kz.narxoz.saq.repository.RevokedTokenRepository;
import kz.narxoz.saq.repository.UserRepository;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/**
 * Проверяет подпись и срок токена (делегат), а затем:
 * токен не отозван выходом (logout) и пользователь существует и не заблокирован администратором.
 * Любая ошибка здесь превращается в ответ 401.
 */
public class RevocationAwareJwtDecoder implements JwtDecoder {

    private final JwtDecoder delegate;
    private final RevokedTokenRepository revokedTokens;
    private final UserRepository users;

    public RevocationAwareJwtDecoder(JwtDecoder delegate, RevokedTokenRepository revokedTokens, UserRepository users) {
        this.delegate = delegate;
        this.revokedTokens = revokedTokens;
        this.users = users;
    }

    @Override
    public Jwt decode(String token) throws JwtException {
        Jwt jwt = delegate.decode(token);
        if (jwt.getId() == null || revokedTokens.existsById(jwt.getId())) {
            throw new BadJwtException("Токен отозван");
        }
        Long userId;
        try {
            userId = Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException e) {
            throw new BadJwtException("Некорректный токен");
        }
        boolean active = users.findById(userId).map(u -> u.isEnabled()).orElse(false);
        if (!active) {
            throw new BadJwtException("Пользователь заблокирован или удалён");
        }
        return jwt;
    }
}
