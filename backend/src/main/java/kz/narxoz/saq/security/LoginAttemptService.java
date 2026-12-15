package kz.narxoz.saq.security;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Защита от подбора пароля: после 5 неудачных попыток вход для этого email
 * блокируется на 15 минут. Хранится в памяти — для одного экземпляра сервера этого достаточно.
 */
@Service
public class LoginAttemptService {

    static final int MAX_ATTEMPTS = 5;
    static final Duration LOCK_TIME = Duration.ofMinutes(15);

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    public boolean isBlocked(String email) {
        Attempts a = attempts.get(key(email));
        if (a == null) {
            return false;
        }
        if (a.firstFailure().plus(LOCK_TIME).isBefore(clock.instant())) {
            attempts.remove(key(email));
            return false;
        }
        return a.count() >= MAX_ATTEMPTS;
    }

    public void failed(String email) {
        Instant now = clock.instant();
        attempts.merge(key(email), new Attempts(1, now),
                (old, x) -> old.firstFailure().plus(LOCK_TIME).isBefore(now)
                        ? new Attempts(1, now)
                        : new Attempts(old.count() + 1, old.firstFailure()));
    }

    public void succeeded(String email) {
        attempts.remove(key(email));
    }

    private static String key(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private record Attempts(int count, Instant firstFailure) {
    }
}
