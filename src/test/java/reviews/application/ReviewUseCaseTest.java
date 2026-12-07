package reviews.application;

import reviews.domain.*;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ReviewUseCaseTest {

    private final Instant time =
            Instant.parse("2026-12-07T10:00:00Z");

    private final MemoryRepository repository =
            new MemoryRepository();

    private final ReviewUseCase useCase = new ReviewUseCase(
            new ReviewValidator(),
            new CriticalityRule(),
            new SentimentClassifier(
                    Map.of("плохой", -2.0, "хороший", 2.0),
                    0.0
            ),
            repository,
            (event, id) -> {},
            new ReviewFingerprint("test-key-for-unit-tests")
    );

    @Test
    void processCriticalReview() {
        Review review = new Review("rev-1", "Плохой товар", 1, time);

        ReviewState result = useCase.process(review);

        assertEquals("negative", result.sentiment());
        assertTrue(result.critical());
        assertNull(result.deliveredAt());
        assertEquals(1, repository.findPending().size());
    }

    @Test
    void processNonCriticalReview() {
        Review review = new Review("rev-2", "Хороший товар", 5, time);

        ReviewState result = useCase.process(review);

        assertEquals("positive", result.sentiment());
        assertFalse(result.critical());
        assertTrue(repository.findPending().isEmpty());
    }

    @Test
    void duplicateReview() {
        Review review = new Review("rev-1", "Плохой товар", 1, time);
        ReviewState first = useCase.process(review);

        ReviewState second = useCase.process(review);

        assertEquals(first, second);
        assertEquals(1, repository.findPending().size());
    }

    @Test
    void conflictingReviewId() {
        useCase.process(
                new Review("rev-1", "Плохой товар", 1, time)
        );

        Review changed =
                new Review("rev-1", "Хороший товар", 5, time);

        assertThrows(ReviewUseCase.ConflictException.class,
                () -> useCase.process(changed));
    }

    @Test
    void invalidReviewNotSaved() {
        Review review = new Review("rev-1", "Товар", 7, time);

        assertThrows(IllegalArgumentException.class,
                () -> useCase.process(review));

        assertTrue(repository.findById("rev-1").isEmpty());
    }

    @Test
    void unknownReviewId() {
        assertTrue(useCase.getResult("unknown").isEmpty());
    }

    private static class MemoryRepository
            implements ReviewRepository {

        private final Map<String, ReviewState> states =
                new HashMap<>();

        @Override
        public Optional<ReviewState> findById(String reviewId) {
            return Optional.ofNullable(states.get(reviewId));
        }

        @Override
        public void save(ReviewState state) {
            states.put(state.reviewId(), state);
        }

        @Override
        public List<ReviewState> findPending() {
            return states.values().stream()
                    .filter(state -> state.critical()
                            && state.deliveredAt() == null)
                    .toList();
        }
    }
}
