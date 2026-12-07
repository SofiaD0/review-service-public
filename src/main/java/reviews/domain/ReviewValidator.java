package reviews.domain;

public class ReviewValidator {

    public void validate(Review review) {
        if (review == null) {
            throw new IllegalArgumentException("Отзыв отсутствует");
        }

        if (review.reviewId() == null ||
                !review.reviewId().matches("[A-Za-z0-9_-]{1,64}")) {
            throw new IllegalArgumentException("Некорректный ID отзыва");
        }

        if (review.text() == null ||
                review.text().isBlank() ||
                review.text().codePointCount(0, review.text().length()) > 5000) {
            throw new IllegalArgumentException("Некорректный текст отзыва");
        }

        if (review.rating() < 1 || review.rating() > 5) {
            throw new IllegalArgumentException("Оценка должна быть от 1 до 5");
        }

        if (review.receivedAt() == null) {
            throw new IllegalArgumentException("Не указано время поступления");
        }
    }
}