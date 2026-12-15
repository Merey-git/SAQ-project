package kz.narxoz.saq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kz.narxoz.saq.config.OpenApiConfig;
import kz.narxoz.saq.dto.AdminDtos.MarketPriceRequest;
import kz.narxoz.saq.dto.AdminDtos.MarketPriceResponse;
import kz.narxoz.saq.dto.PageResponse;
import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.service.MarketPriceService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.Set;

@RestController
@RequestMapping("/api/v1/admin/market-prices")
@SecurityRequirement(name = OpenApiConfig.BEARER)
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Админ: рыночные цены", description = "Медианные цены для правила PRICE_BELOW_MARKET (ADMIN)")
public class AdminMarketPriceController {

    private static final Set<String> SORT_FIELDS = Set.of("category", "city", "segment", "medianPrice", "updatedAt");

    private final MarketPriceService priceService;

    public AdminMarketPriceController(MarketPriceService priceService) {
        this.priceService = priceService;
    }

    @GetMapping
    public PageResponse<MarketPriceResponse> list(@RequestParam(required = false) Category category,
                                                  @RequestParam(required = false) String q,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size,
                                                  @RequestParam(required = false) String sort) {
        return priceService.list(category, q, PageRequests.of(page, size, sort, SORT_FIELDS, "category,asc"));
    }

    @GetMapping("/{id}")
    public MarketPriceResponse get(@PathVariable Long id) {
        return priceService.get(id);
    }

    @PostMapping
    @Operation(summary = "Добавить цену. 409 — для этой категории, города и сегмента уже есть")
    public ResponseEntity<MarketPriceResponse> create(@Valid @RequestBody MarketPriceRequest request) {
        MarketPriceResponse created = priceService.create(request);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri()).body(created);
    }

    @PutMapping("/{id}")
    public MarketPriceResponse update(@PathVariable Long id, @Valid @RequestBody MarketPriceRequest request) {
        return priceService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        priceService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
