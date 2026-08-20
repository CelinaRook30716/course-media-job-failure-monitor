package learning.media.jobs;

import learning.media.infrai.ErrorCaptureGateway;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ScheduledMediaJobMonitor {
    private final ErrorCaptureGateway errors;

    public ScheduledMediaJobMonitor(ErrorCaptureGateway errors) {
        this.errors = errors;
    }

    public MonitoringResult observe(MediaJobRun run) {
        if (run.status() == MediaJobRun.Status.SUCCEEDED) {
            return new MonitoringResult(false, "Job completed; no failure event was captured");
        }

        String stage = run.stage().name().toLowerCase();
        List<String> fingerprint = List.of("scheduled-media", run.courseId(), run.assetId(), stage);
        String idempotencyKey = UUID.nameUUIDFromBytes((
                run.courseId() + ":" + run.assetId() + ":" + stage + ":" + run.scheduledAt())
                .getBytes(StandardCharsets.UTF_8)).toString();

        errors.capture(
                "Scheduled " + stage + " failed",
                run.failureMessage(),
                "error",
                fingerprint,
                run.failureType() + ": " + run.failureMessage(),
                Map.of(
                        "course_id", run.courseId(),
                        "asset_id", run.assetId(),
                        "stage", stage,
                        "scheduled_at", run.scheduledAt().toString(),
                        "audience", "course-creator"),
                idempotencyKey);
        return new MonitoringResult(true, "Failure captured for creator delivery review");
    }

    public record MonitoringResult(boolean captured, String summary) {
    }
}
