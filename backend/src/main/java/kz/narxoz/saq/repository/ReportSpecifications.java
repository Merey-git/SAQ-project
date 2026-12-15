package kz.narxoz.saq.repository;

import kz.narxoz.saq.entity.ReportStatus;
import kz.narxoz.saq.entity.ScamReport;
import kz.narxoz.saq.model.Category;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;

/** Условия фильтрации жалоб. Собираются в один запрос через Specification (параметризованный SQL). */
public final class ReportSpecifications {

    private ReportSpecifications() {
    }

    /** Текстовый поиск по заголовку, описанию и городу. */
    public static Specification<ScamReport> matches(String q) {
        if (q == null || q.isBlank()) {
            return null;
        }
        String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.<String>get("title")), like),
                cb.like(cb.lower(root.<String>get("description")), like),
                cb.like(cb.lower(root.<String>get("city")), like));
    }

    public static Specification<ScamReport> hasStatus(ReportStatus status) {
        return status == null ? null : (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<ScamReport> hasCategory(Category category) {
        return category == null ? null : (root, query, cb) -> cb.equal(root.get("category"), category);
    }

    public static Specification<ScamReport> authoredBy(Long userId) {
        return (root, query, cb) -> cb.equal(root.get("author").get("id"), userId);
    }

    /** Что видит обычный пользователь: подтверждённые жалобы всех и все свои. */
    public static Specification<ScamReport> visibleToUser(Long userId) {
        return (root, query, cb) -> cb.or(
                cb.equal(root.get("status"), ReportStatus.CONFIRMED),
                cb.equal(root.get("author").get("id"), userId));
    }
}
