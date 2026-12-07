package reviews.domain;

import java.time.Instant;

public record ReviewState(
        String reviewId,
        String fingerprint,
        int rating,
        Instant receivedAt,
        boolean critical,
        String sentiment,
        Instant deliveredAt
) {
}
