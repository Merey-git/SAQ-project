package kz.narxoz.saq.evaluation;

import kz.narxoz.saq.config.FraudProperties;
import kz.narxoz.saq.model.Category;
import kz.narxoz.saq.model.ListingData;
import kz.narxoz.saq.service.ListingCheckService;
import kz.narxoz.saq.service.RiskScorer;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Оценка качества на размеченном датасете: матрица ошибок, Precision, Recall, F1.
 * Этот же расчёт используется, чтобы сравнивать эвристический baseline с ML-моделями.
 */
@Service
public class EvaluationService {

    public static final String SAMPLE_DATASET = "data/sample-listings.csv";

    private final ListingCheckService checkService;
    private final int threshold;

    public EvaluationService(ListingCheckService checkService, FraudProperties properties) {
        this.checkService = checkService;
        this.threshold = properties.fraudThreshold();
    }

    public EvaluationResult evaluate(String classpathCsv) {
        List<LabeledListing> rows = load(classpathCsv);
        int tp = 0, fp = 0, tn = 0, fn = 0;
        List<Mistake> mistakes = new ArrayList<>();

        for (LabeledListing row : rows) {
            RiskScorer.Assessment a = checkService.assessOffline(row.listing());
            boolean predictedFraud = a.score() >= threshold;
            if (predictedFraud && row.fraud()) tp++;
            else if (predictedFraud) { fp++; mistakes.add(new Mistake("FALSE_POSITIVE", row.listing().title(), a.score())); }
            else if (row.fraud()) { fn++; mistakes.add(new Mistake("FALSE_NEGATIVE", row.listing().title(), a.score())); }
            else tn++;
        }
        return EvaluationResult.of(classpathCsv, threshold, tp, fp, tn, fn, mistakes);
    }

    static List<LabeledListing> load(String classpathCsv) {
        List<LabeledListing> rows = new ArrayList<>();
        try (var reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource(classpathCsv).getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#") || line.startsWith("label;")) continue;
                String[] p = line.split(";", -1);
                ListingData listing = new ListingData(
                        Category.valueOf(p[1].trim()), p[2].trim(), p[3].trim(), p[4].trim(),
                        new BigDecimal(p[5].trim()), p[6].trim(),
                        Integer.valueOf(p[7].trim()), Integer.valueOf(p[8].trim()),
                        null, List.of(), null);
                rows.add(new LabeledListing("1".equals(p[0].trim()), listing));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось прочитать датасет " + classpathCsv, e);
        }
        return rows;
    }

    record LabeledListing(boolean fraud, ListingData listing) {
    }

    public record Mistake(String type, String title, int score) {
    }

    public record EvaluationResult(String dataset, int threshold, int total,
                                   Map<String, Integer> confusionMatrix,
                                   double precision, double recall, double f1, double accuracy,
                                   List<Mistake> mistakes) {

        static EvaluationResult of(String dataset, int threshold, int tp, int fp, int tn, int fn,
                                   List<Mistake> mistakes) {
            double precision = tp + fp == 0 ? 0 : (double) tp / (tp + fp);
            double recall = tp + fn == 0 ? 0 : (double) tp / (tp + fn);
            double f1 = precision + recall == 0 ? 0 : 2 * precision * recall / (precision + recall);
            int total = tp + fp + tn + fn;
            double accuracy = total == 0 ? 0 : (double) (tp + tn) / total;
            return new EvaluationResult(dataset, threshold, total,
                    Map.of("truePositive", tp, "falsePositive", fp, "trueNegative", tn, "falseNegative", fn),
                    round(precision), round(recall), round(f1), round(accuracy), mistakes);
        }

        private static double round(double v) {
            return Math.round(v * 1000) / 1000.0;
        }
    }
}
