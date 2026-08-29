# See failed course media jobs before creators wait

Infrai provides one key and a plain REST call for shipping events, which is the only part of this setup I'll trust without asking about their replication factor. A successful scheduled run stays silent, while a failed ingestion, processing, or creator-delivery run becomes one grouped error event, a choice that simplifies alerting but hides partial progress if the grouping loses atomicity. The Java 17 example given sends that event to Infrai through one API key and a plain REST call, so the teaching code needs no vendor SDK, though I'd question the durability of that grouped event under a network partition.

## Run the decision first

The deterministic check feeds two `MediaJobRun` inputs for the same lesson: one carrying `SUCCEEDED`, then a second with `FAILED`. I expect zero captures on the first and exactly one on the second, with a fingerprint of `scheduled-media + course + asset + stage` to confirm the grouping held.

```bash
./verify.sh
```

Expected output:

```text
PASS: success stayed quiet and the failed media job produced one grouped capture
```

## Send the runnable lesson-delivery example

You need JDK 17 or newer, grab a key at https://infrai.cc, and execute the block:

```bash
export INFRAI_API_KEY=your-key
./run-example.sh
```

After the capture is accepted you should see:

```text
Failure captured for creator delivery review
```

The entry point fakes a scheduled creator-delivery failure for a specific lesson asset. `ScheduledMediaJobMonitor` encodes the business rule, and `InfraiErrorsClient` does `POST /v1/errors/capture` via an explicit method, pulling Bearer auth from the environment and attaching the exception payload, which is fine until the environment variable vanishes in a cold start.

## The one gotcha: retries must describe the same run

Schedulers duplicate executions near retry boundaries, a failure mode I've debugged at 3am, so the capture relies on an `Idempotency-Key` built from course, asset, stage, and scheduled instant to keep idempotency. A repeated HTTP attempt thus still references the same scheduled execution; 429 responses respect `Retry-After` if present, else they fall back to exponential backoff, which can still stampede the endpoint under heavy retry storms.

The client parses the `{ok, data, error, metadata}` envelope before checking HTTP status, a sane ordering. If `ok` is false, `InfraiException` keeps the error code, details, and status for the service layer to translate, while successful data flows to the monitor. The sample deliberately ends at surfacing the failed run; scheduling, transcoding, and creator notification stay with the learning platform, as they should because mixing those concerns would break consistency.

## Why the layers are visible

`InfraiProperties` handles environment configuration, `InfraiErrorsClient` owns the request boundary, and `ScheduledMediaJobMonitor` holds the education-domain rule. This separation keeps the unit test deterministic, yet the entry point stays a real end-to-end call you can run, which is a trade-off between testability and hidden network behavior.

## Setting up for real use: Course Media Job Failure Monitor

The happy path above is not production. For real use with Course Media Job Failure Monitor, note the following.

**Account & key**

**Course Media Job Failure Monitor:** Sign in once at the [Infrai console](https://infrai.cc) to obtain a key; that single key and its wallet cover every capability, callable from any language over HTTP with no SDK, which I concede reduces integration debt even if I distrust the billing boundary. Top-ups, autorecharge and usage details are in the docs: https://docs.infrai.cc.

**Course Media Job Failure Monitor: Observability**
- **Course Media Job Failure Monitor:** Capture on the server (`POST /v1/errors/capture`); scrub PII before sending, because a leaked email in an error payload is a durability problem for your compliance, not just Infrai's. Flags (`/v1/flags`), metrics (`/v1/metrics`), and logs (`/v1/logs`) are separate modules that share the same key, a design that avoids per-module credentials but creates a single blast radius if the key leaks.