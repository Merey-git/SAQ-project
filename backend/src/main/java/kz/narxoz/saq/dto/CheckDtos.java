package kz.narxoz.saq.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import kz.narxoz.saq.model.Category;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Запросы и ответы модуля проверки объявлений. */
public final class CheckDtos {

    private CheckDtos() {
    }

    public record CheckByUrlRequest(
            @NotBlank(message = "Вставьте ссылку на объявление") @Size(max = 2000) String url,
            @NotNull(message = "Выберите категорию") Category category,
            @Size(max = 60) String segment,
            @Size(max = 60) String city) {
    }

    /** Краткая запись о проверке для списков. Телефон и фото не возвращаются. */
    public record CheckSummary(Long id, Instant checkedAt, Category category, String title, String city,
                               BigDecimal price, int score, String level, List<String> signals) {
    }
}
