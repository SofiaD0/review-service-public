package reviews.adapters;

import reviews.application.ReviewUseCase;
import reviews.domain.*;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.time.*;

public class ReviewController implements HttpHandler {

    private static final String BASE_PATH = "/api/v1/reviews";

    private final ReviewUseCase useCase;
    private final ObjectMapper mapper;
    private final LoggerPort logger;
    private final Clock clock;
    private final long deadlineSeconds;

    public ReviewController(ReviewUseCase useCase, ObjectMapper mapper,
                            LoggerPort logger, Clock clock, long deadlineSeconds) {
        this.useCase = useCase;
        this.mapper = mapper;
        this.logger = logger;
        this.clock = clock;
        this.deadlineSeconds = deadlineSeconds;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            Response response;

            try {
                response = route(exchange);
            } catch (IllegalArgumentException e) {
                logger.log("INVALID_REQUEST", "-");
                response = error(400, "INVALID_REQUEST", "Некорректные данные");
            } catch (ReviewUseCase.ConflictException e) {
                response = error(409, "ID_CONFLICT", "ID уже занят");
            } catch (RuntimeException e) {
                logger.log("INTERNAL_ERROR", "-");
                response = error(500, "INTERNAL_ERROR", "Ошибка обработки");
            }

            byte[] body = mapper.writeValueAsBytes(response.body());
            exchange.getResponseHeaders().set(
                    "Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(response.status(), body.length);
            exchange.getResponseBody().write(body);

        } finally {
            exchange.close();
        }
    }

    private Response route(HttpExchange exchange) {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        if (path.equals(BASE_PATH)) {
            if (method.equals("POST")) {
                ReviewState state = useCase.process(parseReview(exchange));
                return new Response(200, resultJson(state));
            }
            exchange.getResponseHeaders().set("Allow", "POST");
            return error(405, "METHOD_NOT_ALLOWED", "Ожидается POST");
        }

        if (path.startsWith(BASE_PATH + "/")) {
            if (method.equals("GET")) {
                return getResult(path.substring(BASE_PATH.length() + 1));
            }
            exchange.getResponseHeaders().set("Allow", "GET");
            return error(405, "METHOD_NOT_ALLOWED", "Ожидается GET");
        }

        return error(404, "NOT_FOUND", "Эндпоинт не найден");
    }

    private Review parseReview(HttpExchange exchange) {
        try {
            byte[] body = exchange.getRequestBody().readNBytes(131073);

            if (body.length > 131072) {
                throw new IllegalArgumentException("Слишком большой запрос");
            }

            JsonNode node = mapper.reader()
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .with(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
                    .readTree(body);

            if (node == null || !node.isObject() || node.size() != 4
                    || !node.path("reviewId").isTextual()
                    || !node.path("text").isTextual()
                    || !node.path("rating").isIntegralNumber()
                    || !node.path("rating").canConvertToInt()
                    || !node.path("receivedAt").isTextual()) {
                throw new IllegalArgumentException("Некорректный JSON");
            }

            return new Review(
                    node.get("reviewId").asText(),
                    node.get("text").asText(),
                    node.get("rating").asInt(),
                    OffsetDateTime.parse(node.get("receivedAt").asText()).toInstant()
            );

        } catch (IOException | DateTimeException e) {
            throw new IllegalArgumentException("Некорректный запрос", e);
        }
    }

    private Response getResult(String reviewId) {
        if (!reviewId.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new IllegalArgumentException("Некорректный ID");
        }

        ReviewState state = useCase.getResult(reviewId).orElse(null);

        if (state == null) {
            return error(404, "NOT_FOUND", "Отзыв не найден");
        }

        return new Response(
                state.sentiment() == null ? 202 : 200,
                resultJson(state)
        );
    }

    private ObjectNode resultJson(ReviewState state) {
        ObjectNode node = mapper.createObjectNode();

        node.put("reviewId", state.reviewId());

        if (state.sentiment() != null) {
            node.put("sentiment", state.sentiment());
        }

        node.put("critical", state.critical());
        node.put("deliveryStatus", !state.critical() ? "not_required"
                : state.deliveredAt() == null ? "pending" : "delivered");
        node.put("deliveredAt", state.deliveredAt() == null
                ? null : state.deliveredAt().toString());

        Instant end = state.deliveredAt() == null
                ? clock.instant() : state.deliveredAt();

        node.put("overdue", state.critical()
                && Duration.between(state.receivedAt(), end)
                .compareTo(Duration.ofSeconds(deadlineSeconds)) > 0);

        return node;
    }

    private Response error(int status, String code, String message) {
        ObjectNode node = mapper.createObjectNode();
        node.put("code", code);
        node.put("message", message);
        return new Response(status, node);
    }

    private record Response(int status, ObjectNode body) {}
}
