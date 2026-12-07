package reviews.infrastructure;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class ModelLoader {

    public static Map<String, Double> load(
            Path path, ObjectMapper mapper
    ) throws IOException {

        try (InputStream input = Files.newInputStream(path)) {
            JsonNode node = mapper.readTree(input);

            if (node == null || !node.isObject() || node.isEmpty()) {
                throw new IOException("Некорректная модель");
            }

            Map<String, Double> weights = new HashMap<>();

            var fields = node.fields();

            while (fields.hasNext()) {
                var field = fields.next();
                JsonNode value = field.getValue();

                if (!value.isNumber()
                        || !Double.isFinite(value.asDouble())) {
                    throw new IOException("Некорректный вес модели");
                }

                weights.put(field.getKey(), value.asDouble());
            }

            return weights;
        }
    }
}
