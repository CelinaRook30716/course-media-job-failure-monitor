package learning.media.jobs;

import java.time.Instant;
import java.util.Objects;

public record MediaJobRun(
        String courseId,
        String assetId,
        Stage stage,
        Status status,
        Instant scheduledAt,
        String failureType,
        String failureMessage) {

    public MediaJobRun {
        Objects.requireNonNull(courseId);
        Objects.requireNonNull(assetId);
        Objects.requireNonNull(stage);
        Objects.requireNonNull(status);
        Objects.requireNonNull(scheduledAt);
        if (status == Status.FAILED) {
            Objects.requireNonNull(failureType);
            Objects.requireNonNull(failureMessage);
        }
    }

    public enum Stage {
        ASSET_INGESTION,
        MEDIA_PROCESSING,
        CREATOR_DELIVERY
    }

    public enum Status {
        SUCCEEDED,
        FAILED
    }
}
