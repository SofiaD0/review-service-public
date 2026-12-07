package reviews.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class ReviewValidatorTest {

    private final ReviewValidator validator = new ReviewValidator();

    private final Instant time =
            Instant.parse("2026-12-07T10:00:00Z");

    @Test
    void validReview() {
        Review review = new Review("rev-1", "Хороший товар", 5, time);

        assertDoesNotThrow(() -> validator.validate(review));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 6})
    void invalidRating(int rating) {
        Review review = new Review("rev-1", "Товар", rating, time);

        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(review));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void emptyText(String text) {
        Review review = new Review("rev-1", text, 3, time);

        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(review));
    }

    @Test
    void maximumTextLength() {
        Review review = new Review("rev-1", "а".repeat(5000), 3, time);

        assertDoesNotThrow(() -> validator.validate(review));
    }

    @Test
    void textTooLong() {
        Review review = new Review("rev-1", "а".repeat(5001), 3, time);

        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(review));
    }

    @Test
    void invalidId() {
        Review review = new Review("invalid id", "Товар", 3, time);

        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(review));
    }

    @Test
    void missingTime() {
        Review review = new Review("rev-1", "Товар", 3, null);

        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(review));
    }

    @Test
    void missingReview() {
        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(null));
    }
}
