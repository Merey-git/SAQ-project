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
 * Сохранённая проверка объявления. Пользователь необязателен: проверять можно без входа.
 * Телефон хранится только в виде солёного хеша.
 */
@Entity
@Table(name = "check_record")
public class CheckRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Category category;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(length = 120)
    private String city;

    @Column(precision = 14, scale = 2)
    private BigDecimal price;

    @Column(name = "source_url", length = 2000)
    private String sourceUrl;

    @Column(name = "phone_hash", length = 64)
    private String phoneHash;

    /** Хеши фотографий через пробел. */
    @Column(name = "image_hashes", length = 4000)
    private String imageHashes;

    @Column(nullable = false)
    private int score;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private RiskLevel level;

    /** Коды сработавших правил через запятую. */
    @Column(name = "signal_codes", length = 1000)
    private String signalCodes;

    protected CheckRecord() {
    }

    public CheckRecord(User user, Instant createdAt, Category category, String title, String city, BigDecimal price,
                       String sourceUrl, String phoneHash, String imageHashes, int score, RiskLevel level,
                       String signalCodes) {
        this.user = user;
        this.createdAt = createdAt;
        this.category = category;
        this.title = title;
        this.city = city;
        this.price = price;
        this.sourceUrl = sourceUrl;
        this.phoneHash = phoneHash;
        this.imageHashes = imageHashes;
        this.score = score;
        this.level = level;
        this.signalCodes = signalCodes;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public Instant getCreatedAt() { return createdAt; }
    public Category getCategory() { return category; }
    public String getTitle() { return title; }
    public String getCity() { return city; }
    public BigDecimal getPrice() { return price; }
    public String getSourceUrl() { return sourceUrl; }
    public String getPhoneHash() { return phoneHash; }
    public String getImageHashes() { return imageHashes; }
    public int getScore() { return score; }
    public RiskLevel getLevel() { return level; }
    public String getSignalCodes() { return signalCodes; }
}
