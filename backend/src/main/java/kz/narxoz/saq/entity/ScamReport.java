package kz.narxoz.saq.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.model.RiskLevel;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Жалоба пользователя на мошенническое объявление — главная сущность CRUD.
 * Связи: автор (User, обязателен) и модератор, который рассмотрел жалобу (User, необязателен).
 * Телефон продавца хранится только как солёный хеш и маска вида +7 701 *** ** 67.
 */
@Entity
@Table(name = "scam_report")
public class ScamReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "moderator_id")
    private User moderator;

    @Column(nullable = false, length = 150)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Category category;

    @Column(nullable = false, length = 60)
    private String city;

    @Column(precision = 14, scale = 2)
    private BigDecimal price;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(name = "source_url", length = 500)
    private String sourceUrl;

    @Column(name = "phone_hash", length = 64)
    private String phoneHash;

    @Column(name = "phone_masked", length = 20)
    private String phoneMasked;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ReportStatus status = ReportStatus.NEW;

    @Column(name = "risk_score")
    private Integer riskScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", length = 8)
    private RiskLevel riskLevel;

    @Column(name = "moderator_comment", length = 500)
    private String moderatorComment;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ScamReport() {
    }

    public ScamReport(User author, Instant createdAt) {
        this.author = author;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    public boolean isOwnedBy(Long userId) {
        return author != null && author.getId().equals(userId);
    }

    public Long getId() { return id; }
    public User getAuthor() { return author; }
    public User getModerator() { return moderator; }
    public String getTitle() { return title; }
    public Category getCategory() { return category; }
    public String getCity() { return city; }
    public BigDecimal getPrice() { return price; }
    public String getDescription() { return description; }
    public String getSourceUrl() { return sourceUrl; }
    public String getPhoneHash() { return phoneHash; }
    public String getPhoneMasked() { return phoneMasked; }
    public ReportStatus getStatus() { return status; }
    public Integer getRiskScore() { return riskScore; }
    public RiskLevel getRiskLevel() { return riskLevel; }
    public String getModeratorComment() { return moderatorComment; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setModerator(User moderator) { this.moderator = moderator; }
    public void setTitle(String title) { this.title = title; }
    public void setCategory(Category category) { this.category = category; }
    public void setCity(String city) { this.city = city; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public void setDescription(String description) { this.description = description; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public void setPhone(String phoneHash, String phoneMasked) {
        this.phoneHash = phoneHash;
        this.phoneMasked = phoneMasked;
    }
    public void setStatus(ReportStatus status) { this.status = status; }
    public void setRisk(Integer riskScore, RiskLevel riskLevel) {
        this.riskScore = riskScore;
        this.riskLevel = riskLevel;
    }
    public void setModeratorComment(String moderatorComment) { this.moderatorComment = moderatorComment; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
