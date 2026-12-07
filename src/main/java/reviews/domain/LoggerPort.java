package reviews.domain;

public interface LoggerPort {

    void log(String event, String reviewId);
}
