package reviews.domain;

import java.util.List;
import java.util.Optional;

public interface ReviewRepository {

    Optional<ReviewState> findById(String reviewId);

    void save(ReviewState state);

    List<ReviewState> findPending();
}
