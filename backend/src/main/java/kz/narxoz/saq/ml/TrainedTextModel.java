package kz.narxoz.saq.ml;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.*;
import java.util.regex.Pattern;

/** Inference only: coefficients are learned by ml/train.py, never hand-written. */
@Component
public class TrainedTextModel {
    private static final Pattern TOKEN = Pattern.compile("[a-zа-яёәғқңөұүһі0-9]+");
    private final Artifact model;
    private final Subwords subwords;
    private record Subwords(int n, double threshold, Map<String, Double> weights, String datasetSha256) {}

    public TrainedTextModel(ObjectMapper mapper) throws IOException {
        try (var input = new ClassPathResource("ml/model.json").getInputStream()) {
            model = mapper.readValue(input, Artifact.class);
        }
        if (model.schemaVersion() != 2 || model.idf().isEmpty()
                || !model.idf().keySet().equals(model.weights().keySet())
                || !Double.isFinite(model.bias())
                || model.idf().values().stream().anyMatch(v -> !Double.isFinite(v) || v <= 0)
                || model.weights().values().stream().anyMatch(v -> !Double.isFinite(v))) {
            throw new IllegalStateException("Invalid trained model; run python ml/train.py");
        }
        try (var input = new ClassPathResource("ml/subwords.json").getInputStream()) {
            subwords = mapper.readValue(input, Subwords.class);
        }
        if (!model.datasetSha256().equals(subwords.datasetSha256()) || subwords.n() < 3
                || subwords.weights().isEmpty() || !Double.isFinite(subwords.threshold())) {
            throw new IllegalStateException("Regenerate ml/subwords.json with python ml/subwords.py");
        }
    }

    public String datasetDescription() { return model.datasetDescription(); }

    public ModelInfo info() {
        return new ModelInfo(model.version(), model.scope(), model.datasetDescription(), model.trainCount(),
                model.testCount(), model.datasetSha256(), model.metrics());
    }

    private static List<String> tokenize(String text) {
        String scrubbed = Objects.requireNonNullElse(text, "")
                .replaceAll("(?i)https?://\\S+|www\\.\\S+", " [url] ")
                .replaceAll("(?iU)\\b[\\w.+-]+@[\\w.-]+\\.[a-z]{2,}\\b", " [email] ")
                .replaceAll("(?U)(?<!\\w)\\+?\\d[\\d ()-]{8,}\\d(?!\\w)", " [number] ");
        var matcher = TOKEN.matcher(scrubbed.toLowerCase(Locale.ROOT).replace('ё', 'е'));
        List<String> words = new ArrayList<>();
        while (matcher.find()) words.add(matcher.group());
        return words;
    }

    public boolean similarToScam(String text) {
        var words = tokenize(text);
        if (new HashSet<>(words).size() < 3) return false;
        Map<String,Integer> counts = new HashMap<>();
        for (String word : words) {
            String padded = "^" + word + "$";
            for (int i = 0; i + subwords.n() <= padded.length(); i++)
                counts.merge(padded.substring(i, i + subwords.n()), 1, Integer::sum);
        }
        int known = 0;
        double norm = 0, dot = 0;
        for (var entry : counts.entrySet()) {
            double x = entry.getValue();
            norm += x*x;
            Double weight = subwords.weights().get(entry.getKey());
            if (weight != null) {
                known++;
                dot += x * weight;
            }
        }
        return known >= 6 && known * 4 >= counts.size() && dot / Math.sqrt(norm) >= subwords.threshold();
    }

    public Prediction predict(String text) {
        var words = tokenize(text);
        Set<String> unique = new HashSet<>(words);
        long known = unique.stream().filter(model.idf()::containsKey).count();
        double coverage = unique.isEmpty() ? 0 : (double) known / unique.size();
        List<String> terms = new ArrayList<>(words);
        for (int i = 1; i < words.size(); i++) terms.add(words.get(i - 1) + " " + words.get(i));
        Map<String, Integer> counts = new TreeMap<>();
        terms.stream().filter(model.idf()::containsKey).forEach(t -> counts.merge(t, 1, Integer::sum));
        Map<String, Double> values = new TreeMap<>();
        counts.forEach((term, count) -> values.put(term, (1 + Math.log(count)) * model.idf().get(term)));
        double norm = Math.sqrt(values.values().stream().mapToDouble(v -> v * v).sum());
        if (known < 3 || coverage < 0.2 || norm == 0) {
            return new Prediction("INSUFFICIENT_DATA", null, coverage, List.of(), model.version(),
                    model.trainCount(), model.testCount());
        }
        List<Contribution> contributions = values.entrySet().stream()
                .map(e -> new Contribution(e.getKey(), e.getValue() / norm * model.weights().get(e.getKey())))
                .sorted(Comparator.comparingDouble((Contribution c) -> Math.abs(c.value())).reversed())
                .toList();
        double logit = model.bias() + contributions.stream().mapToDouble(Contribution::value).sum();
        double score = 100 / (1 + Math.exp(-Math.max(-40, Math.min(40, logit))));
        return new Prediction("EXPERIMENTAL", score, coverage, contributions.stream().limit(6).toList(),
                model.version(), model.trainCount(), model.testCount());
    }

    public record Contribution(String term, double value) { }
    public record ModelInfo(String version, String scope, String datasetDescription, int trainCount,
                            int testCount, String datasetSha256, Map<String, Object> metrics) { }
    public record Prediction(String status, Double score, double vocabularyCoverage,
                             List<Contribution> contributions, String modelVersion, int trainCount, int testCount) { }
    public record Artifact(int schemaVersion, String version, String algorithm, String datasetSha256,
                           String trainingCodeSha256, String scope, String datasetDescription,
                           List<String> sources, boolean experimental, int trainCount, int testCount,
                           double threshold, double bias, Map<String, Double> idf, Map<String, Double> weights,
                           Map<String, Object> metrics) { }
}
