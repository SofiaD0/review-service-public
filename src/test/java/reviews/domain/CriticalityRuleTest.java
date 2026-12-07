package reviews.domain;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CriticalityRuleTest {

    private final CriticalityRule rule = new CriticalityRule();

    @ParameterizedTest
    @CsvSource({
            "1, true",
            "2, true",
            "3, false",
            "4, false",
            "5, false"
    })
    void checkCriticality(int rating, boolean expected) {
        Review review = new Review(
                "test-1",
                "Тестовый отзыв",
                rating,
                Instant.parse("2026-12-07T10:00:00Z")
        );

        boolean result = rule.isCritical(review);

        assertEquals(expected, result);
    }
}
