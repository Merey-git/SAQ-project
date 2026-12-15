package kz.narxoz.saq.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import kz.narxoz.saq.model.Category;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Медианная рыночная цена для сегмента («1-room», «toyota-camry-2018») в городе.
 * Город «*» означает «любой город». С ней сравнивает цену правило PRICE_BELOW_MARKET.
 */
@Entity
@Table(name = "market_price")
public class MarketPrice {

    public static final String ANY_CITY = "*";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Category category;

    @Column(nullable = false, length = 60)
    private String city;

    @Column(nullable = false, length = 60)
    private String segment;

    @Column(name = "median_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal medianPrice;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MarketPrice() {
    }

    public MarketPrice(Category category, String city, String segment, BigDecimal medianPrice, Instant updatedAt) {
        this.category = category;
        this.city = city;
        this.segment = segment;
        this.medianPrice = medianPrice;
        this.updatedAt = updatedAt;
    }

    public Long getId() { return id; }
    public Category getCategory() { return category; }
    public String getCity() { return city; }
    public String getSegment() { return segment; }
    public BigDecimal getMedianPrice() { return medianPrice; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void update(Category category, String city, String segment, BigDecimal medianPrice, Instant updatedAt) {
        this.category = category;
        this.city = city;
        this.segment = segment;
        this.medianPrice = medianPrice;
        this.updatedAt = updatedAt;
    }
}
