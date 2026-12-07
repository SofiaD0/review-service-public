package reviews.adapters;

import reviews.domain.ReviewRepository;
import reviews.domain.ReviewState;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.nio.file.Path;
import java.time.Instant;
import java.util.*;

public class JsonReviewRepository implements ReviewRepository {

    private final Path path;
    private final ObjectMapper mapper;

    private final Map<String, ReviewState> states =
            new HashMap<>();

    public JsonReviewRepository(
            Path path,
            ObjectMapper mapper
    ) {
        this.path = path;
        this.mapper = mapper;

        for (JsonNode node : JsonLines.read(path, mapper)) {
            ReviewState state = fromJson(node);
            states.put(state.reviewId(), state);
        }
    }

    @Override
    public synchronized Optional<ReviewState> findById(
            String reviewId
    ) {
        return Optional.ofNullable(states.get(reviewId));
    }

    @Override
    public synchronized void save(ReviewState state) {
        ObjectNode node = mapper.createObjectNode();

        node.put("reviewId", state.reviewId());
        node.put("fingerprint", state.fingerprint());
        node.put("rating", state.rating());
        node.put("receivedAt", state.receivedAt().toString());
        node.put("critical", state.critical());
        node.put("sentiment", state.sentiment());

        node.put(
                "deliveredAt",
                state.deliveredAt() == null
                        ? null
                        : state.deliveredAt().toString()
        );

        JsonLines.append(path, node, mapper);

        states.put(state.reviewId(), state);
    }

    @Override
    public synchronized List<ReviewState> findPending() {
        return states.values().stream()
                .filter(state -> state.critical()
                        && state.deliveredAt() == null)
                .toList();
    }

    private ReviewState fromJson(JsonNode node) {
        return new ReviewState(
                node.required("reviewId").asText(),
                node.required("fingerprint").asText(),
                node.required("rating").asInt(),
                Instant.parse(node.required("receivedAt").asText()),
                node.required("critical").asBoolean(),
                node.required("sentiment").isNull()
                        ? null
                        : node.get("sentiment").asText(),
                node.required("deliveredAt").isNull()
                        ? null
                        : Instant.parse(
                                node.get("deliveredAt").asText()
                        )
        );
    }
}
