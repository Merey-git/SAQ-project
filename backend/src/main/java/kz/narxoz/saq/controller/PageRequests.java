package kz.narxoz.saq.controller;

import kz.narxoz.saq.exception.ApiException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;

/**
 * Разбор параметров page, size, sort. Сортировка разрешена только по полям из белого списка,
 * чтобы через параметр нельзя было обратиться к произвольному полю сущности.
 */
final class PageRequests {

    static final int MAX_SIZE = 50;

    private PageRequests() {
    }

    /**
     * @param sort строка вида "createdAt,desc" или "title,asc"; null — сортировка по умолчанию
     */
    static Pageable of(int page, int size, String sort, Set<String> allowed, String defaultSort) {
        if (page < 0) {
            throw ApiException.badRequest("Параметр page не может быть отрицательным");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw ApiException.badRequest("Параметр size должен быть от 1 до " + MAX_SIZE);
        }
        String value = sort == null || sort.isBlank() ? defaultSort : sort;
        String[] parts = value.split(",");
        String field = parts[0].trim();
        if (!allowed.contains(field)) {
            throw ApiException.badRequest("Сортировка по полю «" + field + "» не поддерживается. Доступно: "
                    + String.join(", ", allowed));
        }
        Sort.Direction direction = parts.length > 1 && parts[1].trim().equalsIgnoreCase("asc")
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        // вторичная сортировка по id — стабильный порядок между страницами
        return PageRequest.of(page, size, Sort.by(direction, field).and(Sort.by(Sort.Direction.DESC, "id")));
    }
}
