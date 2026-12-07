package reviews.application;

import reviews.domain.*;

import java.time.Clock;

public class DeliveryUseCase {

    private final ReviewRepository repository;
    private final QualityPort quality;
    private final LoggerPort logger;
    private final Clock clock;

    public DeliveryUseCase(
            ReviewRepository repository,
            QualityPort quality,
            LoggerPort logger,
            Clock clock
    ) {
        this.repository = repository;
        this.quality = quality;
        this.logger = logger;
        this.clock = clock;
    }

    public void deliverPending() {
        synchronized (repository) {
            for (ReviewState state : repository.findPending()) {
                try {
                    quality.send(
                            state.reviewId(),
                            state.rating(),
                            state.receivedAt()
                    );

                    ReviewState delivered = new ReviewState(
                            state.reviewId(),
                            state.fingerprint(),
                            state.rating(),
                            state.receivedAt(),
                            state.critical(),
                            state.sentiment(),
                            clock.instant()
                    );

                    repository.save(delivered);
                    logger.log("DELIVERED", state.reviewId());

                } catch (RuntimeException e) {
                    logger.log(
                            "DELIVERY_FAILED",
                            state.reviewId()
                    );
                }
            }
        }
    }
}
