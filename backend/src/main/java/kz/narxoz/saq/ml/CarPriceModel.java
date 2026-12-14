package kz.narxoz.saq.ml;

import com.fasterxml.jackson.databind.ObjectMapper;
import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.model.ListingData;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.*;
import java.util.regex.Pattern;

/** Historical price comparison learned from Kolesa listings; never a fraud classifier. */
@Component
public class CarPriceModel {
    private static final Pattern YEAR = Pattern.compile("(?:^|-)((?:19|20)\\d{2})(?=-|$)");
    private final Artifact artifact;

    public CarPriceModel(ObjectMapper mapper) throws IOException {
        try (var stream = new ClassPathResource("ml/car-prices.json").getInputStream()) {
            artifact = mapper.readValue(stream, Artifact.class);
        }
        if (artifact.schemaVersion() != 1 || artifact.buckets().isEmpty()) {
            throw new IllegalStateException("Invalid historical price model");
        }
        for (var bucket : artifact.buckets().values()) {
            if (bucket.samples() < artifact.minimumSamples() || bucket.lowerKzt() <= 0
                    || bucket.medianKzt() < bucket.lowerKzt() || bucket.upperKzt() < bucket.medianKzt()) {
                throw new IllegalStateException("Invalid historical price bucket");
            }
        }
    }

    public Estimate compare(ListingData listing) {
        if (listing.category() != Category.CAR) return null;
        String key = resolveKey(listing.segment(), listing.title());
        Bucket bucket = key == null ? null : artifact.buckets().get(key);
        if (bucket == null) {
            return new Estimate("INSUFFICIENT_DATA", null, null, null, null, null, null, 0, null,
                    artifact.version(), artifact.snapshotYear(), artifact.source(),
                    "Не удалось подобрать достаточно похожих автомобилей. Укажите сегмент латиницей, например toyota-camry-2018. " + artifact.limitation());
        }
        boolean hasPrice = listing.price() != null && listing.price().signum() > 0;
        double price = hasPrice ? listing.price().doubleValue() : 0;
        String status = !hasPrice ? "PRICE_REQUIRED" : price < bucket.lowerKzt() ? "BELOW_REFERENCE"
                : price > bucket.upperKzt() ? "ABOVE_REFERENCE" : "WITHIN_REFERENCE";
        Double difference = hasPrice ? (price / bucket.medianKzt() - 1) * 100 : null;
        return new Estimate(status, bucket.brand() + " " + bucket.model(), bucket.year(), bucket.minYear(), bucket.maxYear(),
                bucket.medianKzt(), bucket.lowerKzt(), bucket.samples(), bucket.upperKzt(),
                artifact.version(), artifact.snapshotYear(), artifact.source(), artifact.limitation(), difference);
    }

    private String resolveKey(String segment, String title) {
        String explicit = slug(segment);
        var match = Pattern.compile("^(.+)-((?:19|20)\\d{2})$").matcher(explicit);
        if (match.matches()) return match.group(1) + "|" + match.group(2);
        String normalized = slug(title);
        Set<String> years = new HashSet<>();
        var yearMatcher = YEAR.matcher(normalized);
        while (yearMatcher.find()) years.add(yearMatcher.group(1));
        if (years.size() != 1) return null;
        String name = artifact.knownModels().stream()
                .filter(k -> ("-" + normalized + "-").contains("-" + k + "-"))
                .max(Comparator.comparingInt(String::length)).orElse(null);
        return name == null ? null : name + "|" + years.iterator().next();
    }

    private static String slug(String text) {
        return Objects.requireNonNullElse(text, "").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-zа-яёәғқңөұүһі0-9]+", "-").replaceAll("^-|-$", "");
    }

    public record Bucket(String brand, String model, int year, int samples, int minYear, int maxYear,
                         long medianKzt, long lowerKzt, long upperKzt) { }
    public record Artifact(int schemaVersion, String version, String algorithm, String source, int snapshotYear,
                           String datasetSha256, int inputRows, int excludedPriceRows, int trainCount, int testCount,
                           int minimumSamples, Map<String,Object> metrics, Map<String,Bucket> buckets,
                           List<String> knownModels, String limitation) { }
    public record Estimate(String status, String vehicle, Integer year, Integer minYear, Integer maxYear,
                           Long medianKzt, Long lowerKzt, int samples, Long upperKzt,
                           String modelVersion, int snapshotYear, String source, String limitation,
                           Double differencePercent) {
        public Estimate(String status, String vehicle, Integer year, Integer minYear, Integer maxYear,
                        Long medianKzt, Long lowerKzt, int samples, Long upperKzt,
                        String modelVersion, int snapshotYear, String source, String limitation) {
            this(status, vehicle, year, minYear, maxYear, medianKzt, lowerKzt, samples, upperKzt,
                    modelVersion, snapshotYear, source, limitation, null);
        }
    }
}
