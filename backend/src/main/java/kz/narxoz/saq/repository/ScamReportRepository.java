package kz.narxoz.saq.repository;

import kz.narxoz.saq.entity.ReportStatus;
import kz.narxoz.saq.entity.ScamReport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ScamReportRepository extends JpaRepository<ScamReport, Long>, JpaSpecificationExecutor<ScamReport> {

    /** Жалоба вместе с автором и модератором — чтобы не ловить LazyInitializationException. */
    @EntityGraph(attributePaths = {"author", "moderator"})
    @Query("select r from ScamReport r where r.id = :id")
    Optional<ScamReport> findWithUsersById(@Param("id") Long id);

    /** Список с фильтрами; автор и модератор загружаются тем же запросом. */
    @Override
    @EntityGraph(attributePaths = {"author", "moderator"})
    Page<ScamReport> findAll(Specification<ScamReport> spec, Pageable pageable);

    /** Сколько подтверждённых жалоб с этим телефоном — сильный признак для проверки объявлений. */
    long countByPhoneHashAndStatus(String phoneHash, ReportStatus status);

    long countByStatus(ReportStatus status);

    @Query("select r.status, count(r) from ScamReport r group by r.status")
    List<Object[]> countGroupedByStatus();
}
