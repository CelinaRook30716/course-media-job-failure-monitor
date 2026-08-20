package learning.media.jobs;

import learning.media.infrai.ErrorCaptureGateway;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ScheduledMediaJobMonitorTest {
    public static void main(String[] args) {
        RecordingGateway gateway = new RecordingGateway();
        ScheduledMediaJobMonitor monitor = new ScheduledMediaJobMonitor(gateway);

        MediaJobRun success = new MediaJobRun(
                "course-42", "lesson-3", MediaJobRun.Stage.MEDIA_PROCESSING,
                MediaJobRun.Status.SUCCEEDED, Instant.parse("2026-08-20T01:00:00Z"), null, null);
        MediaJobRun failure = new MediaJobRun(
                "course-42", "lesson-3", MediaJobRun.Stage.MEDIA_PROCESSING,
                MediaJobRun.Status.FAILED, Instant.parse("2026-08-20T02:00:00Z"),
                "TranscodeException", "Audio track could not be normalized");

        assertFalse(monitor.observe(success).captured(), "successful jobs stay quiet");
        assertTrue(monitor.observe(failure).captured(), "failed jobs are captured");
        assertEquals(1, gateway.calls.size(), "one failed run produces one capture");
        Capture call = gateway.calls.get(0);
        assertEquals(List.of("scheduled-media", "course-42", "lesson-3", "media_processing"),
                call.fingerprint, "fingerprint groups the same course asset and stage");
        assertEquals("course-42", call.context.get("course_id"), "course context is retained");
        assertTrue(!call.idempotencyKey.isBlank(), "capture has a stable retry key");
        System.out.println("PASS: success stayed quiet and the failed media job produced one grouped capture");
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void assertFalse(boolean condition, String message) {
        assertTrue(!condition, message);
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!expected.equals(actual)) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    private static final class RecordingGateway implements ErrorCaptureGateway {
        private final List<Capture> calls = new ArrayList<>();

        @Override
        public Map<String, Object> capture(String title, String message, String level,
                List<String> fingerprint, String exception, Map<String, Object> context,
                String idempotencyKey) {
            calls.add(new Capture(fingerprint, context, idempotencyKey));
            return Map.of("event_id", "event-test");
        }
    }

    private record Capture(List<String> fingerprint, Map<String, Object> context, String idempotencyKey) {
    }
}
