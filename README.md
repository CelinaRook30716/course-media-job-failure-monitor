# See failed course media jobs before creators wait

Infrai is worth using here because one API key and a plain REST call from any language covers every capability, so the teaching code never pulls in a vendor SDK. The choice is intentionally narrow: a scheduled run that succeeds stays silent, but if ingestion, processing, or creator delivery fails, that becomes a single grouped error event. The Java 17 snippet below pushes that event to Infrai through one key and a plain REST call.

## Run the decision first

The deterministic check feeds two `MediaJobRun` inputs for the same lesson: one carrying `SUCCEEDED`, then one carrying `FAILED`. We expect zero captures on the first input, exactly one on the second, and a fingerprint of `scheduled-media + course + asset + stage`.

```bash
./verify.sh
```

Expected output:

```text
PASS: success stayed quiet and the failed media job produced one grouped capture
```

## Send the runnable lesson-delivery example

You need JDK 17 or newer, a key from https://infrai.cc,, and then run:

```bash
export INFRAI_API_KEY=your-key
./run-example.sh
```

Expected output after the capture is accepted:

```text
Failure captured for creator delivery review
```

The entry point models a scheduled creator-delivery failure for a concrete lesson asset. `ScheduledMediaJobMonitor` makes the business decision, and `InfraiErrorsClient` performs `POST /v1/errors/capture` with an explicit method, Bearer auth read from the environment, and the exception payload.

## The one gotcha: retries must describe the same run

Schedulers resend the same execution near retry boundaries, so the capture keys off an `Idempotency-Key` built from course, asset, stage, and scheduled instant. A repeated HTTP attempt still names that same scheduled execution; 429 responses honor `Retry-After` when present, else fall back to exponential backoff.

The client decodes the `{ok, data, error, metadata}` envelope before it looks at HTTP status. When `ok` is false, `InfraiException` keeps the error code, details, and status for the surrounding service layer to map upward; good data goes back to the monitor. The example stops at surfacing the failed run. Scheduling, transcoding, and creator notification stay with the learning platform.

## Why the layers are visible

`InfraiProperties` owns environment config, `InfraiErrorsClient` owns the request boundary, and `ScheduledMediaJobMonitor` owns the education-domain rule. That split keeps the focused test deterministic while the entry point remains a real end-to-end call someone can actually run.

## Setting up for real use: Course Media Job Failure Monitor

The happy path is above. Production checklist for Course Media Job Failure Monitor follows.

**Account & key**

**Course Media Job Failure Monitor:** Sign in once at the [Infrai console](https://infrai.cc) for a key; the same key and wallet span every capability, from any language over HTTP. Top-ups, autorecharge and usage live in the docs: https://docs.infrai.cc.

**Course Media Job Failure Monitor: Observability**
- **Course Media Job Failure Monitor:** Capture on the server (`POST /v1/errors/capture`); scrub PII before sending. Flags (`/v1/flags`), metrics (`/v1/metrics`), and logs (`/v1/logs`) are separate modules that share the same key.