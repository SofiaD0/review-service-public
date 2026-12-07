package reviews.integration;

import reviews.domain.*;
import reviews.application.*;
import reviews.adapters.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.*;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class ReviewIntegrationTest {

    @TempDir
    Path tempDir;

    private HttpServer server;
    private HttpClient client;
    private JsonLogger logger;
    private DeliveryUseCase delivery;
    private String url;

    private final ObjectMapper mapper = new ObjectMapper();

    private final AtomicBoolean modelFailed = new AtomicBoolean(false);
    private final AtomicBoolean qualityFailed = new AtomicBoolean(false);

    private final Instant time =
            Instant.parse("2026-12-07T10:00:00Z");

    @BeforeEach
    void setUp() throws Exception {
        Clock clock = Clock.fixed(
                time.plusSeconds(10), ZoneOffset.UTC
        );

        ReviewRepository repository = new JsonReviewRepository(
                tempDir.resolve("results.jsonl"), mapper
        );

        FileQualityAdapter quality = new FileQualityAdapter(
                tempDir.resolve("critical-reviews.jsonl"), mapper
        );

        logger = new JsonLogger(
                tempDir.resolve("reviews.log"), mapper
        );

        SentimentClassifier classifier = new SentimentClassifier(
                Map.of("хороший", 2.0, "плохой", -2.0), 0.0
        );

        ModelPort model = text -> {
            if (modelFailed.get()) {
                throw new IllegalStateException("Model unavailable");
            }
            return classifier.classify(text);
        };

        QualityPort qualityPort = (id, rating, receivedAt) -> {
            if (qualityFailed.get()) {
                throw new IllegalStateException("Quality unavailable");
            }
            quality.send(id, rating, receivedAt);
        };

        ReviewUseCase useCase = new ReviewUseCase(
                new ReviewValidator(),
                new CriticalityRule(),
                model,
                repository,
                logger,
                new ReviewFingerprint("integration-test-key")
        );

        delivery = new DeliveryUseCase(
                repository, qualityPort, logger, clock
        );

        server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0
        );

        server.createContext("/", new ReviewController(
                useCase, mapper, logger, clock, 900
        ));

        server.start();

        url = "http://127.0.0.1:" + server.getAddress().getPort()
                + "/api/v1/reviews";

        client = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        if (server != null) server.stop(0);
        if (client != null) client.close();
        if (logger != null) logger.close();
    }

    @Test
    void criticalReviewAndDuplicate() throws Exception {
        String body = request("rev-1", "Плохой товар", 1);

        var response = post(body);
        JsonNode result = json(response);

        assertEquals(200, response.statusCode());
        assertEquals("negative", result.get("sentiment").asText());
        assertTrue(result.get("critical").asBoolean());
        assertEquals("pending", result.get("deliveryStatus").asText());

        delivery.deliverPending();

        var delivered = get("rev-1");
        assertEquals(200, delivered.statusCode());
        assertEquals("delivered",
                json(delivered).get("deliveryStatus").asText());
        assertFalse(json(delivered).get("overdue").asBoolean());

        var duplicate = post(body);
        assertEquals(200, duplicate.statusCode());
        assertEquals(json(delivered), json(duplicate));

        assertEquals(1, Files.readAllLines(
                tempDir.resolve("critical-reviews.jsonl")).size());
    }

    @Test
    void nonCriticalReview() throws Exception {
        var response = post(request("rev-2", "Хороший товар", 5));

        assertEquals(200, response.statusCode());
        assertEquals("positive", json(response).get("sentiment").asText());
        assertFalse(json(response).get("critical").asBoolean());
        assertEquals("not_required",
                json(response).get("deliveryStatus").asText());

        delivery.deliverPending();

        assertFalse(Files.exists(
                tempDir.resolve("critical-reviews.jsonl")));
    }

    @Test
    void invalidRequestThenValid() throws Exception {
        var invalid = post(request("rev-3", "Товар", 7));

        assertEquals(400, invalid.statusCode());
        assertEquals("INVALID_REQUEST", json(invalid).get("code").asText());

        assertEquals(404, get("rev-3").statusCode());

        var valid = post(request("rev-3", "Хороший товар", 5));

        assertEquals(200, valid.statusCode());
    }

    @Test
    void conflictingId() throws Exception {
        post(request("rev-4", "Плохой товар", 1));

        var response = post(request("rev-4", "Хороший товар", 5));

        assertEquals(409, response.statusCode());
        assertEquals("ID_CONFLICT", json(response).get("code").asText());
        assertEquals("negative",
                json(get("rev-4")).get("sentiment").asText());
    }

    @Test
    void unknownReview() throws Exception {
        var response = get("unknown");

        assertEquals(404, response.statusCode());
    }

    @Test
    void modelFailureAndRecovery() throws Exception {
        String body = request("rev-5", "Плохой товар", 1);

        modelFailed.set(true);

        assertEquals(500, post(body).statusCode());
        assertEquals(202, get("rev-5").statusCode());

        delivery.deliverPending();

        assertEquals("delivered",
                json(get("rev-5")).get("deliveryStatus").asText());

        modelFailed.set(false);

        assertEquals(200, post(body).statusCode());
    }

    @Test
    void deliveryRetry() throws Exception {
        post(request("rev-6", "Плохой товар", 1));

        qualityFailed.set(true);
        delivery.deliverPending();

        assertEquals("pending",
                json(get("rev-6")).get("deliveryStatus").asText());

        qualityFailed.set(false);
        delivery.deliverPending();

        assertEquals("delivered",
                json(get("rev-6")).get("deliveryStatus").asText());
    }

    @Test
    void privateTextNotStored() throws Exception {
        String text = "Плохой товар PRIVATE_MARKER";

        var response = post(request("rev-7", text, 1));
        assertEquals(200, response.statusCode());

        delivery.deliverPending();

        assertFalse(Files.readString(
                tempDir.resolve("reviews.log")).contains("PRIVATE_MARKER"));

        assertFalse(Files.readString(
                tempDir.resolve("results.jsonl")).contains("PRIVATE_MARKER"));

        assertFalse(Files.readString(
                tempDir.resolve("critical-reviews.jsonl")).contains("PRIVATE_MARKER"));
    }

    private String request(String id, String text, int rating)
            throws Exception {

        return mapper.writeValueAsString(Map.of(
                "reviewId", id,
                "text", text,
                "rating", rating,
                "receivedAt", time.toString()
        ));
    }

    private HttpResponse<String> post(String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(5))
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        return client.send(request,
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String id) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(
                URI.create(url + "/" + id))
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build();

        return client.send(request,
                HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode json(HttpResponse<String> response) throws Exception {
        return mapper.readTree(response.body());
    }
}
