package reviews.adapters;

import reviews.domain.QualityPort;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.nio.file.Path;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

public class FileQualityAdapter implements QualityPort {

    private final Path path;
    private final ObjectMapper mapper;

    private final Set<String> deliveredIds = new HashSet<>();

    public FileQualityAdapter(
            Path path,
            ObjectMapper mapper
    ) {
        this.path = path;
        this.mapper = mapper;

        for (JsonNode node : JsonLines.read(path, mapper)) {
            deliveredIds.add(
                    node.required("reviewId").asText()
            );
        }
    }

    @Override
    public synchronized void send(
            String reviewId,
            int rating,
            Instant receivedAt
    ) {
        if (deliveredIds.contains(reviewId)) {
            return;
        }

        ObjectNode node = mapper.createObjectNode();

        node.put("reviewId", reviewId);
        node.put("rating", rating);
        node.put("receivedAt", receivedAt.toString());

        JsonLines.append(path, node, mapper);

        deliveredIds.add(reviewId);
    }
}
