package kz.narxoz.saq.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import kz.narxoz.saq.validation.KzPhone;

import java.math.BigDecimal;
import java.util.List;

/**
 * Данные объявления, которые проверяет система.
 *
 * @param category             категория объявления
 * @param segment              уточнение для сравнения цены: "1-room", "toyota-camry-2018", "iphone-15-128"
 * @param title                заголовок
 * @param description          текст объявления
 * @param price                цена в тенге (0 = "договорная" или не указана)
 * @param city                 город
 * @param sellerAccountAgeDays сколько дней аккаунту продавца (null, если неизвестно)
 * @param sellerActiveListings сколько активных объявлений у продавца (null, если неизвестно)
 * @param phone                контактный телефон (хранится только в виде хеша)
 * @param imageUrls            ссылки на фотографии
 * @param sourceUrl            ссылка на исходное объявление
 */
public record ListingData(
        @NotNull(message = "Выберите категорию") Category category,
        @Size(max = 60, message = "Сегмент не длиннее 60 символов") String segment,
        @NotBlank(message = "Укажите заголовок") @Size(max = 500, message = "Заголовок не длиннее 500 символов")
        String title,
        @Size(max = 5000, message = "Описание не длиннее 5000 символов") String description,
        @NotNull(message = "Укажите цену (0 — договорная)") @PositiveOrZero(message = "Цена не может быть отрицательной")
        BigDecimal price,
        @Size(max = 120, message = "Город не длиннее 120 символов") String city,
        @PositiveOrZero(message = "Возраст аккаунта не может быть отрицательным") Integer sellerAccountAgeDays,
        @PositiveOrZero(message = "Число объявлений не может быть отрицательным") Integer sellerActiveListings,
        @KzPhone String phone,
        @Size(max = 20, message = "Не больше 20 фотографий") List<String> imageUrls,
        @Size(max = 2000) String sourceUrl) {

    public ListingData {
        imageUrls = imageUrls == null ? List.of() : List.copyOf(imageUrls);
    }

    /** Заголовок и описание одной строкой — для текстовых правил. */
    public String fullText() {
        return title + " " + (description == null ? "" : description);
    }
}
