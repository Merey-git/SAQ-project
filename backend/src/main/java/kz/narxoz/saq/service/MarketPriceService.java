package kz.narxoz.saq.service;

import kz.narxoz.saq.dto.AdminDtos.MarketPriceRequest;
import kz.narxoz.saq.dto.AdminDtos.MarketPriceResponse;
import kz.narxoz.saq.dto.PageResponse;
import kz.narxoz.saq.entity.MarketPrice;
import kz.narxoz.saq.exception.ApiException;
import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.model.ListingData;
import kz.narxoz.saq.repository.MarketPriceRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Locale;
import java.util.Optional;

/**
 * Справочник рыночных цен (таблица market_price): поиск медианы для правила PRICE_BELOW_MARKET
 * и CRUD для администратора. Сначала ищется цена для города, затем для «любого города» (*).
 */
@Service
public class MarketPriceService {

    private final MarketPriceRepository repository;
    private final Clock clock;

    public MarketPriceService(MarketPriceRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Optional<BigDecimal> medianFor(ListingData listing) {
        if (listing.segment() == null || listing.segment().isBlank()) {
            return Optional.empty();
        }
        String segment = listing.segment().trim();
        Optional<MarketPrice> found = Optional.empty();
        if (listing.city() != null && !listing.city().isBlank()) {
            found = repository.find(listing.category(), listing.city().trim(), segment);
        }
        if (found.isEmpty()) {
            found = repository.find(listing.category(), MarketPrice.ANY_CITY, segment);
        }
        return found.map(MarketPrice::getMedianPrice);
    }

    @Transactional(readOnly = true)
    public PageResponse<MarketPriceResponse> list(Category category, String q, Pageable pageable) {
        String query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return PageResponse.of(repository.search(category, query, pageable), MarketPriceService::toResponse);
    }

    @Transactional(readOnly = true)
    public MarketPriceResponse get(Long id) {
        return toResponse(load(id));
    }

    @Transactional
    public MarketPriceResponse create(MarketPriceRequest request) {
        ensureUnique(request, null);
        MarketPrice saved = repository.save(new MarketPrice(request.category(), city(request), segment(request),
                request.medianPrice(), clock.instant()));
        return toResponse(saved);
    }

    @Transactional
    public MarketPriceResponse update(Long id, MarketPriceRequest request) {
        MarketPrice price = load(id);
        ensureUnique(request, id);
        price.update(request.category(), city(request), segment(request), request.medianPrice(), clock.instant());
        return toResponse(price);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(load(id));
    }

    private void ensureUnique(MarketPriceRequest request, Long currentId) {
        repository.find(request.category(), city(request), segment(request))
                .filter(existing -> !existing.getId().equals(currentId))
                .ifPresent(existing -> {
                    throw ApiException.conflict("Цена для этой категории, города и сегмента уже есть");
                });
    }

    private MarketPrice load(Long id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Рыночная цена"));
    }

    private static String city(MarketPriceRequest r) {
        return r.city().trim();
    }

    private static String segment(MarketPriceRequest r) {
        return r.segment().trim().toLowerCase(Locale.ROOT);
    }

    static MarketPriceResponse toResponse(MarketPrice m) {
        return new MarketPriceResponse(m.getId(), m.getCategory(), m.getCity(), m.getSegment(), m.getMedianPrice(),
                m.getUpdatedAt());
    }
}
