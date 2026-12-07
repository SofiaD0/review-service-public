package reviews.adapters;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

public class JsonLines {

    public static List<JsonNode> read(
            Path path,
            ObjectMapper mapper
    ) {
        List<JsonNode> records = new ArrayList<>();

        if (Files.notExists(path)) {
            return records;
        }

        try (BufferedReader reader = Files.newBufferedReader(
                path, StandardCharsets.UTF_8)) {

            String line;

            while ((line = reader.readLine()) != null) {
                JsonNode node = mapper.readTree(line);

                if (node == null || !node.isObject()) {
                    throw new IOException("Некорректная запись");
                }

                records.add(node);
            }

            return records;

        } catch (IOException e) {
            throw new UncheckedIOException(
                    "Ошибка чтения хранилища", e
            );
        }
    }

    public static void append(
            Path path,
            JsonNode node,
            ObjectMapper mapper
    ) {
        try {
            Files.createDirectories(
                    path.toAbsolutePath().getParent()
            );

            try (BufferedWriter writer = Files.newBufferedWriter(
                    path,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND)) {

                writer.write(mapper.writeValueAsString(node));
                writer.newLine();
            }

        } catch (IOException e) {
            throw new UncheckedIOException(
                    "Ошибка записи в хранилище", e
            );
        }
    }
}
