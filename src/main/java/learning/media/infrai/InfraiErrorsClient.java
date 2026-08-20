package learning.media.infrai;

import learning.media.config.InfraiProperties;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

public final class InfraiErrorsClient implements ErrorCaptureGateway {
    private static final String CAPTURE_PATH = "/v1/errors/capture";
    private static final int MAX_ATTEMPTS = 4;
    private final HttpClient http;
    private final InfraiProperties properties;

    public InfraiErrorsClient(HttpClient http, InfraiProperties properties) {
        this.http = http;
        this.properties = properties;
    }

    @Override
    public Map<String, Object> capture(String title, String message, String level,
            List<String> fingerprint, String exception, Map<String, Object> context,
            String idempotencyKey) {
        Map<String, Object> payload = Map.of(
                "title", title,
                "message", message,
                "level", level,
                "fingerprint", fingerprint,
                "exception", exception,
                "context", context);
        return postCapture(payload, idempotencyKey);
    }

    private Map<String, Object> postCapture(Map<String, Object> payload, String idempotencyKey) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            HttpRequest request = HttpRequest.newBuilder(resolve(CAPTURE_PATH))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + properties.apiKey())
                    .header("Content-Type", "application/json")
                    .header("Idempotency-Key", idempotencyKey)
                    .method("POST", HttpRequest.BodyPublishers.ofString(JsonCodec.encode(payload)))
                    .build();
            HttpResponse<String> response = send(request);
            Map<String, Object> envelope = JsonCodec.decodeObject(response.body());

            if (response.statusCode() == 429 && attempt + 1 < MAX_ATTEMPTS) {
                pause(retryDelayMillis(response, attempt));
                continue;
            }
            return readEnvelope(envelope, response.statusCode());
        }
        throw new IllegalStateException("Capture attempts exhausted");
    }

    private HttpResponse<String> send(HttpRequest request) {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException exception) {
            throw new IllegalStateException("Could not reach the error capture service", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Capture interrupted", exception);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readEnvelope(Map<String, Object> envelope, int statusCode) {
        if (!Boolean.TRUE.equals(envelope.get("ok"))) {
            Object value = envelope.get("error");
            Map<String, Object> error = value instanceof Map<?, ?>
                    ? (Map<String, Object>) value : Map.of("message", "request rejected");
            throw new InfraiException(String.valueOf(error.getOrDefault("code", "UNKNOWN")), statusCode, error);
        }
        if (statusCode >= 500) throw new IllegalStateException("Error capture service returned HTTP " + statusCode);
        Object data = envelope.get("data");
        return data instanceof Map<?, ?> ? (Map<String, Object>) data : Map.of();
    }

    private long retryDelayMillis(HttpResponse<?> response, int attempt) {
        return response.headers().firstValue("Retry-After")
                .flatMap(value -> {
                    try {
                        return java.util.Optional.of(Long.parseLong(value) * 1_000L);
                    } catch (NumberFormatException ignored) {
                        return java.util.Optional.empty();
                    }
                })
                .orElse(250L * (1L << attempt));
    }

    private void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Retry interrupted", exception);
        }
    }

    private URI resolve(String path) {
        return properties.baseUri().resolve(path);
    }
}
