package reviews.domain;

public class CriticalityRule {

    public boolean isCritical(Review review) {
        return review.rating() <= 2;
    }
}