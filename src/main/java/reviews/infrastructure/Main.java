package reviews.infrastructure;

import reviews.domain.*;
import reviews.application.*;
import reviews.adapters.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.time.Clock;
import java.util.concurrent.*;
import java.util.logging.Logger;

public class Main {

    public static void main(String[] args) throws Exception {

        AppConfig config = AppConfig.load(
                Path.of("config/application.properties")
        );

        String secret = System.getenv("REVIEWS_HMAC_KEY");

        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException(
                    "Не задан ключ REVIEWS_HMAC_KEY"
            );
        }

        ObjectMapper mapper = new ObjectMapper();
        Clock clock = Clock.systemUTC();

        ModelPort model = new SentimentClassifier(
                ModelLoader.load(config.modelPath(), mapper),
                config.threshold()
        );

        ReviewRepository repository =
                new JsonReviewRepository(config.storagePath(), mapper);

        QualityPort quality =
                new FileQualityAdapter(config.qualityPath(), mapper);

        JsonLogger logger =
                new JsonLogger(config.logPath(), mapper);

        ReviewUseCase reviewUseCase = new ReviewUseCase(
                new ReviewValidator(),
                new CriticalityRule(),
                model,
                repository,
                logger,
                new ReviewFingerprint(secret)
        );

        DeliveryUseCase deliveryUseCase = new DeliveryUseCase(
                repository, quality, logger, clock
        );

        HttpServer server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", config.port()), 0
        );

        server.createContext("/", new ReviewController(
                reviewUseCase, mapper, logger,
                clock, config.deadlineSeconds()
        ));

        ExecutorService executor =
                Executors.newFixedThreadPool(config.threads());

        ScheduledExecutorService worker =
                Executors.newSingleThreadScheduledExecutor();

        server.setExecutor(executor);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            worker.shutdownNow();
            server.stop(1);
            executor.shutdownNow();
            logger.close();
        }));

        worker.scheduleWithFixedDelay(() -> {
            try {
                deliveryUseCase.deliverPending();
            } catch (RuntimeException e) {
                logger.log("WORKER_ERROR", "-");
            }
        }, 0, config.retrySeconds(), TimeUnit.SECONDS);

        server.start();

        Logger.getLogger(Main.class.getName()).info(
                "Server started: http://127.0.0.1:" + config.port()
        );
    }
}
