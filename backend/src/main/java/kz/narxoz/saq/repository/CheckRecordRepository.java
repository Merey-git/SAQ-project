package kz.narxoz.saq.repository;

import kz.narxoz.saq.entity.CheckRecord;
import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.model.RiskLevel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CheckRecordRepository extends JpaRepository<CheckRecord, Long> {

    /** Сколько других объявлений (с другим заголовком) уже использовали этот телефон. */
    @Query("select count(distinct lower(trim(r.title))) from CheckRecord r where r.phoneHash = :hash and lower(trim(r.title)) <> lower(trim(:title))")
    long countOtherListingsWithPhone(@Param("hash") String phoneHash, @Param("title") String title);

    /** Сколько из них уже были признаны высокорисковыми. */
    @Query("""
            select count(distinct lower(trim(r.title))) from CheckRecord r
            where r.phoneHash = :hash and lower(trim(r.title)) <> lower(trim(:title)) and r.level = :level""")
    long countOtherListingsWithPhoneAndLevel(@Param("hash") String phoneHash,
                                             @Param("title") String title,
                                             @Param("level") RiskLevel level);

    /** Сколько других объявлений содержат ту же фотографию. */
    @Query("""
            select count(distinct lower(trim(r.title))) from CheckRecord r
            where r.imageHashes like concat('%', :hash, '%') and r.title <> :title""")
    long countOtherListingsWithImage(@Param("hash") String imageHash, @Param("title") String title);

    @Query("""
            select r.imageHashes from CheckRecord r where r.imageHashes like '%dh:%'
            and lower(trim(r.title)) <> lower(trim(:title)) order by r.id desc""")
    List<String> recentPhotos(@Param("title") String title, Pageable pageable);

    Page<CheckRecord> findByUserId(Long userId, Pageable pageable);

    /** Все проверки для модератора с необязательными фильтрами. */
    @Query("""
            select r from CheckRecord r
            where (:level is null or r.level = :level)
              and (:category is null or r.category = :category)""")
    Page<CheckRecord> search(@Param("level") RiskLevel level, @Param("category") Category category, Pageable pageable);

    @Query("select r.level, count(r) from CheckRecord r group by r.level")
    List<Object[]> countByLevel();

    @Query("select r.category, count(r), avg(r.score) from CheckRecord r group by r.category")
    List<Object[]> statsByCategory();
}
