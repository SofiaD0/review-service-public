package reviews.domain;

import java.time.Instant;

public interface QualityPort {

    void send(
            String reviewId,
            int rating,
            Instant receivedAt
    );
}
