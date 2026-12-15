package kz.narxoz.saq.rules;

import kz.narxoz.saq.model.ListingData;
import kz.narxoz.saq.model.RiskSignal;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/** Цена заметно ниже рыночной — главная приманка в мошеннических объявлениях. */
@Component
public class PriceBelowMarketRule implements RiskRule {

    @Override
    public String code() {
        return "PRICE_BELOW_MARKET";
    }

    @Override
    public Optional<RiskSignal> evaluate(ListingData listing, ListingContext context) {
        BigDecimal price = listing.price();
        if (price == null || price.signum() <= 0 || context.marketMedianPrice().isEmpty()) {
            return Optional.empty();
        }
        BigDecimal median = context.marketMedianPrice().get();
        double ratio = price.divide(median, 4, RoundingMode.HALF_UP).doubleValue();
        int percentBelow = (int) Math.round((1 - ratio) * 100);

        if (ratio < 0.5) {
            return Optional.of(new RiskSignal(code(), 45,
                    "Цена на %d%% ниже рыночной (медиана %s ₸)".formatted(percentBelow, format(median))));
        }
        if (ratio < 0.7) {
            return Optional.of(new RiskSignal(code(), 30,
                    "Цена на %d%% ниже рыночной (медиана %s ₸)".formatted(percentBelow, format(median))));
        }
        return Optional.empty();
    }

    private static String format(BigDecimal value) {
        return String.format("%,d", value.longValue()).replace(',', ' ');
    }
}
