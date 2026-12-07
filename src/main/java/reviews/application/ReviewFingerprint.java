package reviews.application;

import reviews.domain.Review;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

public class ReviewFingerprint {

    private final SecretKeySpec key;

    public ReviewFingerprint(String secret) {
        this.key = new SecretKeySpec(
                secret.getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"
        );
    }

    public String calculate(Review review) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);

            add(mac, review.reviewId());
            add(mac, review.text());
            add(mac, String.valueOf(review.rating()));
            add(mac, review.receivedAt().toString());

            return HexFormat.of().formatHex(mac.doFinal());

        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(
                    "Ошибка вычисления отпечатка", e
            );
        }
    }

    private void add(Mac mac, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);

        mac.update(ByteBuffer.allocate(4)
                .putInt(bytes.length).array());

        mac.update(bytes);
    }
}
