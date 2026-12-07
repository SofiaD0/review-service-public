package reviews.adapters;

import reviews.domain.LoggerPort;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.*;

public class JsonLogger implements LoggerPort, AutoCloseable {

    private final Logger logger = Logger.getAnonymousLogger();
    private final FileHandler handler;

    public JsonLogger(
            Path path,
            ObjectMapper mapper
    ) throws IOException {

        Files.createDirectories(
                path.toAbsolutePath().getParent()
        );

        handler = new FileHandler(path.toString(), true);
        handler.setEncoding("UTF-8");

        handler.setFormatter(new Formatter() {
            @Override
            public String format(LogRecord record) {
                ObjectNode node = mapper.createObjectNode();

                node.put("time", record.getInstant().toString());
                node.put("event", record.getMessage());
                node.put(
                        "reviewId",
                        record.getParameters()[0].toString()
                );

                return node.toString() + System.lineSeparator();
            }
        });

        logger.setUseParentHandlers(false);
        logger.setLevel(Level.INFO);
        logger.addHandler(handler);
    }

    @Override
    public void log(String event, String reviewId) {
        String safeId = reviewId != null
                && reviewId.matches("[A-Za-z0-9_-]{1,64}")
                ? reviewId
                : "-";

        logger.log(Level.INFO, event, safeId);
    }

    @Override
    public void close() {
        handler.close();
        logger.removeHandler(handler);
    }
}
