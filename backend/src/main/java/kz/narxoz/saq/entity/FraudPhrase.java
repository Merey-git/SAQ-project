package kz.narxoz.saq.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Фраза-признак для текстовых правил (например «предоплат» для PREPAYMENT_REQUEST).
 * Словарь ведёт администратор, правила читают его из базы — без пересборки приложения.
 */
@Entity
@Table(name = "fraud_phrase")
public class FraudPhrase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_code", nullable = false, length = 40)
    private String ruleCode;

    @Column(nullable = false, length = 100)
    private String phrase;

    /** ru, kk или en */
    @Column(nullable = false, length = 2)
    private String language;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected FraudPhrase() {
    }

    public FraudPhrase(String ruleCode, String phrase, String language, boolean active, Instant createdAt) {
        this.ruleCode = ruleCode;
        this.phrase = phrase;
        this.language = language;
        this.active = active;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getRuleCode() { return ruleCode; }
    public String getPhrase() { return phrase; }
    public String getLanguage() { return language; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }

    public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
    public void setPhrase(String phrase) { this.phrase = phrase; }
    public void setLanguage(String language) { this.language = language; }
    public void setActive(boolean active) { this.active = active; }
}
