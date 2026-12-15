package kz.narxoz.saq.repository;

import kz.narxoz.saq.entity.MarketPrice;
import kz.narxoz.saq.model.Category;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MarketPriceRepository extends JpaRepository<MarketPrice, Long> {

    @Query("""
            select m from MarketPrice m
            where m.category = :category and lower(m.city) = lower(:city) and lower(m.segment) = lower(:segment)""")
    Optional<MarketPrice> find(@Param("category") Category category,
                               @Param("city") String city,
                               @Param("segment") String segment);

    @Query("""
            select m from MarketPrice m
            where (:category is null or m.category = :category)
              and (lower(m.segment) like concat('%', :q, '%') or lower(m.city) like concat('%', :q, '%'))""")
    Page<MarketPrice> search(@Param("category") Category category, @Param("q") String q, Pageable pageable);
}
