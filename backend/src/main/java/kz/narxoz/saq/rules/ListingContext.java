package kz.narxoz.saq.rules;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Данные, которых нет в самом объявлении, но которые нужны правилам:
 * рыночная цена и история использования контактов и фото.
 *
 * @param marketMedianPrice      медианная цена похожих объявлений (если известна)
 * @param phoneOtherListings     сколько других объявлений с этим телефоном уже проверялось
 * @param phoneHighRiskListings  сколько из них признаны высокорисковыми
 *                               (плюс подтверждённые модератором жалобы с этим телефоном)
 * @param imageOtherListings     сколько других объявлений содержат хотя бы одно из этих фото
 */
public record ListingContext(
        Optional<BigDecimal> marketMedianPrice,
        long phoneOtherListings,
        long phoneHighRiskListings,
        long imageOtherListings) {

    public static ListingContext withMarketPrice(Optional<BigDecimal> median) {
        return new ListingContext(median, 0, 0, 0);
    }
}
