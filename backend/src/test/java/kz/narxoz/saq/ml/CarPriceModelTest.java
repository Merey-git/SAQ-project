package kz.narxoz.saq.ml;

import com.fasterxml.jackson.databind.ObjectMapper;
import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.model.ListingData;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class CarPriceModelTest {
    private final CarPriceModel model = new CarPriceModel(new ObjectMapper());
    CarPriceModelTest() throws Exception { }

    private ListingData listing(Category category, String segment, String title, long price) {
        return new ListingData(category, segment, title, "", BigDecimal.valueOf(price), "Алматы",
                null, null, null, List.of(), null);
    }

    @Test
    void comparesPriceWithoutCallingItFraud() {
        var result = model.compare(listing(Category.CAR, "toyota-camry-2018", "Toyota Camry", 6_000_000));
        assertEquals("BELOW_REFERENCE", result.status());
        assertTrue(result.samples() >= 8);
        assertTrue(result.medianKzt() > 6_000_000);
        assertTrue(result.limitation().contains("не доказывает мошенничество"));
    }

    @Test
    void abstainsForOtherCategoriesOrMissingComparables() {
        assertNull(model.compare(listing(Category.RENTAL, "1-room", "Квартира", 200_000)));
        assertEquals("INSUFFICIENT_DATA", model.compare(listing(Category.CAR, "unknown-2020", "Авто", 10_000_000)).status());
        assertEquals("INSUFFICIENT_DATA", model.compare(listing(Category.CAR, "", "Toyota Camry 2018 2020", 10_000_000)).status());
    }

    @Test
    void absentPriceIsNotAZeroPriceAnomaly() {
        var result = model.compare(listing(Category.CAR, "toyota-camry-2018", "Авто", 0));
        assertEquals("PRICE_REQUIRED", result.status());
        assertNull(result.differencePercent());
    }
}
