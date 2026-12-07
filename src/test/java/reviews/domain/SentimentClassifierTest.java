package reviews.domain;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SentimentClassifierTest {

    private final SentimentClassifier classifier =
            new SentimentClassifier(
                    Map.of(
                            "хороший", 2.0,
                            "отличный", 3.0,
                            "плохой", -2.0,
                            "ужасный", -3.0
                    ),
                    0.0
            );

    @Test
    void positiveReview() {
        String result = classifier.classify("хороший товар");

        assertEquals("positive", result);
    }

    @Test
    void negativeReview() {
        String result = classifier.classify("плохой товар");

        assertEquals("negative", result);
    }

    @Test
    void zeroScore() {
        String result = classifier.classify("хороший плохой");

        assertEquals("negative", result);
    }

    @Test
    void unknownWords() {
        String result = classifier.classify("обычный товар");

        assertEquals("negative", result);
    }

    @Test
    void uppercaseAndPunctuation() {
        String result = classifier.classify("ОТЛИЧНЫЙ!");

        assertEquals("positive", result);
    }

    @Test
    void customThreshold() {
        SentimentClassifier customClassifier =
                new SentimentClassifier(
                        Map.of("хороший", 2.0), 3.0
                );

        String result = customClassifier.classify("хороший");

        assertEquals("negative", result);
    }
}
