package reviews.infrastructure;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public record AppConfig(
        int port,
        int threads,
        Path modelPath,
        double threshold,
        Path logPath,
        Path storagePath,
        Path qualityPath,
        long deadlineSeconds,
        long retrySeconds
) {

    public static AppConfig load(Path path) throws IOException {
        Properties p = new Properties();

        try (Reader reader = Files.newBufferedReader(path)) {
            p.load(reader);
        }

        AppConfig config = new AppConfig(
                Integer.parseInt(required(p, "server.port")),
                Integer.parseInt(required(p, "server.threads")),
                Path.of(required(p, "model.path")),
                Double.parseDouble(required(p, "model.threshold")),
                Path.of(required(p, "log.path")),
                Path.of(required(p, "storage.path")),
                Path.of(required(p, "quality.path")),
                Long.parseLong(required(p, "delivery.deadline.seconds")),
                Long.parseLong(required(p, "delivery.retry.seconds"))
        );

        if (config.port() < 1 || config.port() > 65535
                || config.threads() < 1
                || config.deadlineSeconds() < 1
                || config.retrySeconds() < 1
                || !Double.isFinite(config.threshold())) {
            throw new IllegalArgumentException("Некорректная конфигурация");
        }

        return config;
    }

    private static String required(Properties p, String name) {
        String value = p.getProperty(name);

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "Отсутствует настройка: " + name
            );
        }

        return value.trim();
    }
}
