package kz.narxoz.saq.service;

import kz.narxoz.saq.config.FraudProperties;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Отпечатки контактов и фото. Телефоны хранятся только как солёный SHA-256 и маска,
 * поэтому по базе нельзя восстановить номер (требование закона о персональных данных).
 *
 * Помимо сравнения ссылок, PhotoMatch проверяет визуальное сходство доступных изображений.
 */
@Service
public class FingerprintService {

    private final String salt;

    public FingerprintService(FraudProperties properties) {
        this.salt = Objects.requireNonNullElse(properties.hashSalt(), "");
    }

    /** Хеш телефона: учитываются последние 10 цифр, поэтому +7, 8 и пробелы не влияют. */
    public Optional<String> phoneHash(String phone) {
        return last10Digits(phone).map(digits -> sha256(salt + digits));
    }

    /** Маска для показа: +7 701 *** ** 67. */
    public Optional<String> phoneMask(String phone) {
        return last10Digits(phone).map(d -> "+7 " + d.substring(0, 3) + " *** ** " + d.substring(8));
    }

    private static Optional<String> last10Digits(String phone) {
        if (phone == null) {
            return Optional.empty();
        }
        String digits = phone.replaceAll("\\D", "");
        if (digits.length() < 10) {
            return Optional.empty();
        }
        return Optional.of(digits.substring(digits.length() - 10));
    }

    public List<String> imageHashes(List<String> imageUrls) {
        return imageUrls.stream()
                .map(FingerprintService::normalizeImageUrl)
                .filter(Objects::nonNull)
                .map(url -> sha256(url).substring(0, 24))
                .distinct()
                .toList();
    }

    private static String normalizeImageUrl(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        try {
            URI uri = URI.create(url.trim());
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            String path = uri.getPath() == null ? "" : uri.getPath();
            return host + path;
        } catch (IllegalArgumentException e) {
            return url.trim().toLowerCase(Locale.ROOT);
        }
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
