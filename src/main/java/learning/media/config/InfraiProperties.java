package learning.media.config;

import java.net.URI;

public record InfraiProperties(URI baseUri, String apiKey) {
    public static InfraiProperties fromEnvironment() {
        String apiKey = System.getenv("INFRAI_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("Set INFRAI_API_KEY before running the delivery example");
        }
        return new InfraiProperties(URI.create("https://api.infrai.cc"), apiKey);
    }
}
