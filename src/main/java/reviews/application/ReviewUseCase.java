package reviews.application;

import reviews.domain.*;

import java.util.Optional;

public class ReviewUseCase {

    private final ReviewValidator validator;
    private final CriticalityRule criticalityRule;
    private final ModelPort model;
    private final ReviewRepository repository;
    private final LoggerPort logger;
    private final ReviewFingerprint fingerprint;

    public ReviewUseCase(
            ReviewValidator validator,
            CriticalityRule criticalityRule,
            ModelPort model,
            ReviewRepository repository,
            LoggerPort logger,
            ReviewFingerprint fingerprint
    ) {
        this.validator = validator;
        this.criticalityRule = criticalityRule;
        this.model = model;
        this.repository = repository;
        this.logger = logger;
        this.fingerprint = fingerprint;
    }

    public ReviewState process(Review review) {
        validator.validate(review);

        String hash = fingerprint.calculate(review);

        synchronized (repository) {
            ReviewState state = repository
                    .findById(review.reviewId())
                    .orElse(null);

            if (state != null) {
                if (!state.fingerprint().equals(hash)) {
                    throw new ConflictException();
                }

                if (state.sentiment() != null) {
                    logger.log("DUPLICATE", review.reviewId());
                    return state;
                }
            } else {
                state = new ReviewState(
                        review.reviewId(),
                        hash,
                        review.rating(),
                        review.receivedAt(),
                        criticalityRule.isCritical(review),
                        null,
                        null
                );

                repository.save(state);
            }

            String sentiment = model.classify(review.text());

            ReviewState result = new ReviewState(
                    state.reviewId(),
                    state.fingerprint(),
                    state.rating(),
                    state.receivedAt(),
                    state.critical(),
                    sentiment,
                    state.deliveredAt()
            );

            repository.save(result);
            logger.log("CLASSIFIED", review.reviewId());

            return result;
        }
    }

    public Optional<ReviewState> getResult(String reviewId) {
        synchronized (repository) {
            return repository.findById(reviewId);
        }
    }

    public static class ConflictException
            extends RuntimeException {
    }
}
