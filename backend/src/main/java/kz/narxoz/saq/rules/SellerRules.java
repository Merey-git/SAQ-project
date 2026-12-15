package kz.narxoz.saq.rules;

import kz.narxoz.saq.model.ListingData;
import kz.narxoz.saq.model.RiskSignal;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Признаки, связанные с профилем продавца. */
public final class SellerRules {

    private SellerRules() {
    }

    /** Новый аккаунт без истории. */
    @Component
    public static class NewSellerRule implements RiskRule {

        @Override
        public String code() {
            return "NEW_SELLER";
        }

        @Override
        public Optional<RiskSignal> evaluate(ListingData listing, ListingContext context) {
            Integer age = listing.sellerAccountAgeDays();
            if (age == null) {
                return Optional.empty();
            }
            if (age <= 3) {
                return Optional.of(new RiskSignal(code(), 30, "Аккаунт продавца создан %d дн. назад".formatted(age)));
            }
            if (age <= 14) {
                return Optional.of(new RiskSignal(code(), 15, "Аккаунту продавца меньше двух недель (%d дн.)".formatted(age)));
            }
            return Optional.empty();
        }
    }

    /** Новый аккаунт, который сразу публикует много объявлений. */
    @Component
    public static class ListingBurstRule implements RiskRule {

        @Override
        public String code() {
            return "LISTING_BURST";
        }

        @Override
        public Optional<RiskSignal> evaluate(ListingData listing, ListingContext context) {
            Integer age = listing.sellerAccountAgeDays();
            Integer count = listing.sellerActiveListings();
            if (age == null || count == null) {
                return Optional.empty();
            }
            if (age <= 7 && count >= 5) {
                return Optional.of(new RiskSignal(code(), 25,
                        "Новый аккаунт уже разместил %d объявлений".formatted(count)));
            }
            return Optional.empty();
        }
    }
}
