package kz.narxoz.saq.dto;

import java.time.Instant;
import java.util.List;

/**
 * Единый формат ошибки для всех эндпоинтов.
 *
 * @param timestamp   время ошибки
 * @param status      HTTP-код
 * @param error       краткое название ошибки (Bad Request, Not Found…)
 * @param message     понятное пользователю сообщение без внутренних деталей
 * @param path        адрес запроса
 * @param requestId   идентификатор запроса из заголовка X-Request-Id — по нему ищут запись в логах
 * @param fieldErrors ошибки валидации по полям (только для 400)
 */
public record ApiError(Instant timestamp, int status, String error, String message, String path,
                       String requestId, List<FieldErrorItem> fieldErrors) {

    public record FieldErrorItem(String field, String message) {
    }
}
