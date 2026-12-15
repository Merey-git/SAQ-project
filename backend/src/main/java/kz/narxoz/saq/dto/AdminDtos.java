package kz.narxoz.saq.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import kz.narxoz.saq.entity.Role;
import kz.narxoz.saq.model.Category;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

/** Запросы и ответы административного раздела. */
public final class AdminDtos {

    private AdminDtos() {
    }

    /** Частичное изменение пользователя: передаются только меняемые поля. */
    public record UserUpdateRequest(Role role, Boolean enabled) {
    }

    public record PhraseRequest(
            @NotBlank(message = "Выберите правило")
            @Pattern(regexp = "[A-Z_]{3,40}", message = "Некорректный код правила")
            String ruleCode,

            @NotBlank(message = "Укажите фразу")
            @Size(min = 2, max = 100, message = "Фраза должна быть от 2 до 100 символов")
            String phrase,

            @NotBlank(message = "Выберите язык")
            @Pattern(regexp = "ru|kk|en", message = "Язык: ru, kk или en")
            String language,

            Boolean active) {
    }

    public record PhraseResponse(Long id, String ruleCode, String phrase, String language, boolean active,
                                 Instant createdAt) {
    }

    public record MarketPriceRequest(
            @NotNull(message = "Выберите категорию") Category category,

            @NotBlank(message = "Укажите город или *")
            @Size(max = 60, message = "Город не длиннее 60 символов")
            String city,

            @NotBlank(message = "Укажите сегмент")
            @Pattern(regexp = "[a-z0-9-]{2,60}", message = "Сегмент: латиница в нижнем регистре, цифры и дефис")
            String segment,

            @NotNull(message = "Укажите медианную цену")
            @DecimalMin(value = "1", message = "Цена должна быть больше нуля")
            BigDecimal medianPrice) {
    }

    public record MarketPriceResponse(Long id, Category category, String city, String segment,
                                      BigDecimal medianPrice, Instant updatedAt) {
    }

    /** Сводка для главной страницы админ-панели. */
    public record AdminSummary(long users, Map<String, Long> usersByRole, Map<String, Long> reportsByStatus,
                               long checks, long phrases, long marketPrices) {
    }
}
