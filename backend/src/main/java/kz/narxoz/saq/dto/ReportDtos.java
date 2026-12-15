package kz.narxoz.saq.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import kz.narxoz.saq.entity.ReportStatus;
import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.model.RiskLevel;
import kz.narxoz.saq.validation.KzPhone;

import java.math.BigDecimal;
import java.time.Instant;

/** Запросы и ответы модуля жалоб. */
public final class ReportDtos {

    private ReportDtos() {
    }

    /**
     * Создание и изменение жалобы. Телефон необязателен; при изменении пустой телефон
     * означает «оставить прежний» (сам номер не хранится, вернуть его в форму нельзя).
     */
    public record ReportRequest(
            @NotBlank(message = "Укажите заголовок объявления")
            @Size(min = 3, max = 150, message = "Заголовок должен быть от 3 до 150 символов")
            String title,

            @NotNull(message = "Выберите категорию")
            Category category,

            @NotBlank(message = "Укажите город")
            @Size(max = 60, message = "Город не длиннее 60 символов")
            String city,

            @PositiveOrZero(message = "Цена не может быть отрицательной")
            @DecimalMax(value = "999999999999", message = "Слишком большая цена")
            BigDecimal price,

            @NotBlank(message = "Опишите, что произошло")
            @Size(min = 10, max = 2000, message = "Описание должно быть от 10 до 2000 символов")
            String description,

            @Size(max = 500, message = "Ссылка не длиннее 500 символов")
            @Pattern(regexp = "^$|^https?://\\S+$", message = "Ссылка должна начинаться с http:// или https://")
            String sourceUrl,

            @KzPhone
            String phone) {
    }

    public record ModerationRequest(
            @NotNull(message = "Укажите статус") ReportStatus status,
            @Size(max = 500, message = "Комментарий не длиннее 500 символов") String comment) {
    }

    public record UserRef(Long id, String fullName) {
    }

    /**
     * @param canEdit   текущий пользователь может изменить жалобу
     * @param canDelete текущий пользователь может удалить жалобу
     */
    public record ReportResponse(Long id, String title, Category category, String city, BigDecimal price,
                                 String description, String sourceUrl, String phoneMasked, ReportStatus status,
                                 Integer riskScore, RiskLevel riskLevel, String moderatorComment,
                                 UserRef author, UserRef moderator, Instant createdAt, Instant updatedAt,
                                 boolean canEdit, boolean canDelete) {
    }
}
