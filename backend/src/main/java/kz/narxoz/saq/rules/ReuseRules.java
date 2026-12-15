package kz.narxoz.saq.rules;

import kz.narxoz.saq.model.ListingData;
import kz.narxoz.saq.model.RiskSignal;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Повторное использование контактов и фото в разных объявлениях. */
public final class ReuseRules {

    private ReuseRules() {
    }

    /** Один телефон у многих «разных» продавцов или у уже пойманного мошенника. */
    @Component
    public static class RepeatedPhoneRule implements RiskRule {

        @Override
        public String code() {
            return "REPEATED_PHONE";
        }

        @Override
        public Optional<RiskSignal> evaluate(ListingData listing, ListingContext context) {
            if (context.phoneHighRiskListings() >= 1) {
                return Optional.of(new RiskSignal(code(), 40,
                        "Для этого телефона найдены проверки высокого риска или подтверждённые жалобы. Всего совпадений — %d"
                                .formatted(context.phoneHighRiskListings())));
            }
            if (context.phoneOtherListings() >= 5) {
                return Optional.of(new RiskSignal(code(), 20,
                        "Этот телефон указан ещё в %d объявлениях".formatted(context.phoneOtherListings())));
            }
            return Optional.empty();
        }
    }

    /** Фото уже встречались в другом объявлении — мошенники копируют чужие снимки. */
    @Component
    public static class RepeatedImageRule implements RiskRule {

        @Override
        public String code() {
            return "REPEATED_IMAGE";
        }

        @Override
        public Optional<RiskSignal> evaluate(ListingData listing, ListingContext context) {
            if (context.imageOtherListings() >= 1) {
                return Optional.of(new RiskSignal(code(), 30,
                        "Совпала ссылка на фото или найдено визуально похожее изображение в другой проверке. Уточните происхождение фото.")); 
            }
            return Optional.empty();
        }
    }
}
