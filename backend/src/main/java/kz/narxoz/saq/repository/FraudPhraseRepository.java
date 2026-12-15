package kz.narxoz.saq.repository;

import kz.narxoz.saq.entity.FraudPhrase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FraudPhraseRepository extends JpaRepository<FraudPhrase, Long> {

    List<FraudPhrase> findByActiveTrue();

    boolean existsByRuleCodeAndPhrase(String ruleCode, String phrase);

    boolean existsByRuleCodeAndPhraseAndIdNot(String ruleCode, String phrase, Long id);

    @Query("""
            select p from FraudPhrase p
            where (:ruleCode is null or p.ruleCode = :ruleCode)
              and p.phrase like concat('%', :q, '%')""")
    Page<FraudPhrase> search(@Param("ruleCode") String ruleCode, @Param("q") String q, Pageable pageable);
}
