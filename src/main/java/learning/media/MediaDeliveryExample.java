package learning.media;

import learning.media.config.InfraiProperties;
import learning.media.infrai.InfraiErrorsClient;
import learning.media.jobs.MediaJobRun;
import learning.media.jobs.ScheduledMediaJobMonitor;

import java.net.http.HttpClient;
import java.time.Instant;

public final class MediaDeliveryExample {
    private MediaDeliveryExample() {
    }

    public static void main(String[] args) {
        InfraiProperties properties = InfraiProperties.fromEnvironment();
        InfraiErrorsClient errors = new InfraiErrorsClient(HttpClient.newHttpClient(), properties);
        ScheduledMediaJobMonitor monitor = new ScheduledMediaJobMonitor(errors);

        MediaJobRun failedDelivery = new MediaJobRun(
                "course-java-streaming",
                "lesson-07-1080p",
                MediaJobRun.Stage.CREATOR_DELIVERY,
                MediaJobRun.Status.FAILED,
                Instant.parse("2026-08-20T02:00:00Z"),
                "DeliveryException",
                "Creator delivery manifest was not published");

        ScheduledMediaJobMonitor.MonitoringResult result = monitor.observe(failedDelivery);
        System.out.println(result.summary());
    }
}
