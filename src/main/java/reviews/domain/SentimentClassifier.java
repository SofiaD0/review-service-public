package reviews.domain;

import java.util.Locale;
import java.util.Map;

public class SentimentClassifier implements ModelPort {

    private final Map<String, Double> weights;
    private final double threshold;

    public SentimentClassifier(
            Map<String, Double> weights,
            double threshold
    ) {
        this.weights = Map.copyOf(weights);
        this.threshold = threshold;
    }

    @Override
    public String classify(String text) {
        double score = 0.0;

        String normalized = text.toLowerCase(Locale.ROOT);
        String[] words = normalized.split("[^\\p{L}\\p{N}]+");

        for (String word : words) {
            score += weights.getOrDefault(word, 0.0);
        }

        return score > threshold ? "positive" : "negative";
    }
}
