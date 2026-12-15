package kz.narxoz.saq.parser;

import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.model.ListingData;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Разбор страницы объявления: сначала стандартная разметка (Open Graph, schema.org),
 * затем типичные блоки цены и города казахстанских площадок (krisha.kz, kolesa.kz, olx.kz).
 */
public final class ListingPageParser {

    /** Число с пробелами-разделителями перед знаком тенге: «45 000 000 〒», «120 000 ₸», «350 000 тг». */
    private static final Pattern TENGE = Pattern.compile("(\\d{1,3}(?:[\\s\\u00a0\\u202f]\\d{3})+|\\d{4,})\\s*(?:〒|₸|тг|тенге|KZT)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final String[] PRICE_SELECTORS = {
            ".offer__price", ".offer__sidebar-header .price", ".offer__header-price",
            "[data-testid=ad-price-container]", ".price", "[class*=price]"
    };

    private static final String[] CITIES = {
            "Алматы", "Астана", "Шымкент", "Караганда", "Актобе", "Тараз", "Павлодар", "Усть-Каменогорск",
            "Семей", "Атырау", "Костанай", "Кызылорда", "Уральск", "Петропавловск", "Актау", "Туркестан",
            "Талдыкорган", "Кокшетау", "Темиртау", "Экибастуз", "Жезказган", "Конаев"
    };

    private ListingPageParser() {
    }

    public static ListingData parse(Document doc, String sourceUrl, Category category, String segment, String city) {
        String heading = (doc.title() + " " + doc.select("h1").text()).toLowerCase(java.util.Locale.ROOT);
        if (heading.matches("(?s).*(captcha|access denied|just a moment|verify you are human|доступ ограничен|объявление удалено|объявление снято|страница не найдена|объявление не найдено).*")) {
            throw new UrlListingFetcher.ListingFetchException("Вместо объявления сайт вернул заглушку, проверку доступа или сообщение об удалении");
        }
        String title = meta(doc, "og:title")
                .or(() -> Optional.ofNullable(doc.selectFirst("h1")).map(Element::text).filter(s -> !s.isBlank()))
                .orElseGet(doc::title);
        String description = descriptionFromBlocks(doc)
                .or(() -> meta(doc, "og:description"))
                .or(() -> metaName(doc, "description"))
                .orElse("");

        BigDecimal price = meta(doc, "product:price:amount")
                .or(() -> itemprop(doc, "price"))
                .map(ListingPageParser::parsePrice)
                .filter(p -> p.signum() > 0)
                .or(() -> priceFromBlocks(doc))
                .or(() -> priceFromText(title + " " + description))
                .orElse(BigDecimal.ZERO);

        String resolvedCity = city != null && !city.isBlank() ? city : detectCity(title + " " + description);

        List<String> images = new ArrayList<>();
        for (Element el : doc.select("meta[property=og:image]")) {
            String src = el.absUrl("content");
            images.add(src.isBlank() ? el.attr("content") : src);
        }

        return new ListingData(category, segment, title.isBlank() ? "Без заголовка" : truncate(title.trim(), 500),
                truncate(description.trim(), 5000), price, resolvedCity, null, null, null, images, sourceUrl);
    }

    /** Extraction gate, not a claim about model confidence or truth of the listing. */
    public static boolean hasEnoughContent(ListingData listing) {
        String description = listing.description();
        return listing.title() != null && !listing.title().isBlank()
                && !listing.title().equals("Без заголовка")
                && description != null && description.strip().length() >= 40
                && description.strip().split("\\s+").length >= 6;
    }

    private static Optional<String> descriptionFromBlocks(Document doc) {
        // Selector priority matters: Kolesa marks technical parameters as itemprop=description.
        // Do not mistake those parameters or a loading seller block for the seller's text.
        for (String selector : new String[]{".offer__description .text", ".a-text",
                "[data-cy=ad_description]", "[data-testid=ad-description]",
                ".offer__description-seller", "[itemprop=description]:not(.offer__parameters)"}) {
            for (Element element : doc.select(selector)) {
                String text = element.text().strip();
                if (!text.isBlank()) return Optional.of(text);
            }
        }
        return Optional.empty();
    }

    static BigDecimal parsePrice(String raw) {
        String digits = raw.replaceAll("[^0-9.,]", "").replace(",", ".");
        if (digits.isBlank()) {
            return BigDecimal.ZERO;
        }
        int lastDot = digits.lastIndexOf('.');
        // "12.500.000" → разделители тысяч; "12500.50" → дробная часть
        if (lastDot >= 0 && digits.length() - lastDot - 1 == 3) {
            digits = digits.replace(".", "");
        }
        try {
            return new BigDecimal(digits);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private static Optional<BigDecimal> priceFromBlocks(Document doc) {
        for (String selector : PRICE_SELECTORS) {
            for (Element el : doc.select(selector)) {
                Optional<BigDecimal> price = priceFromText(el.text());
                if (price.isPresent()) {
                    return price;
                }
            }
        }
        return Optional.empty();
    }

    static Optional<BigDecimal> priceFromText(String text) {
        Matcher m = TENGE.matcher(text == null ? "" : text);
        if (m.find()) {
            BigDecimal value = new BigDecimal(m.group(1).replaceAll("\\D", ""));
            return value.signum() > 0 ? Optional.of(value) : Optional.empty();
        }
        return Optional.empty();
    }

    static String detectCity(String text) {
        for (String c : CITIES) {
            if (text.contains(c)) {
                return c;
            }
        }
        return null;
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    private static Optional<String> meta(Document doc, String property) {
        return Optional.ofNullable(doc.selectFirst("meta[property=" + property + "]"))
                .map(e -> e.attr("content")).filter(s -> !s.isBlank());
    }

    private static Optional<String> metaName(Document doc, String name) {
        return Optional.ofNullable(doc.selectFirst("meta[name=" + name + "]"))
                .map(e -> e.attr("content")).filter(s -> !s.isBlank());
    }

    private static Optional<String> itemprop(Document doc, String prop) {
        return Optional.ofNullable(doc.selectFirst("[itemprop=" + prop + "]"))
                .map(e -> e.hasAttr("content") ? e.attr("content") : e.text())
                .filter(s -> !s.isBlank());
    }
}
