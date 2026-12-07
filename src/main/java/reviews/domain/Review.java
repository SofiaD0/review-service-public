package reviews.domain;

import java.time.Instant;

public record Review(
        String reviewId,
        String text,
        int rating,
        Instant receivedAt
) {
}