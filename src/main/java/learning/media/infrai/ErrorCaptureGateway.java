package learning.media.infrai;

import java.util.List;
import java.util.Map;

@FunctionalInterface
public interface ErrorCaptureGateway {
    Map<String, Object> capture(
            String title,
            String message,
            String level,
            List<String> fingerprint,
            String exception,
            Map<String, Object> context,
            String idempotencyKey);
}
