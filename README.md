# Keep donor receipts visible when the worker stops

Start the example with one environment key:

```bash
export INFRAI_API_KEY=your-key
javac -d out $(find src -name '*.java')
java -cp out org.example.nonprofit.ReceiptServiceTest
```

The test checks the business decision: a run envelope containing `FAILED` escalates, while `SUCCEEDED` does not. The command is deterministic and needs no network.

## The handoff

`InfraiClient` sends every request to `https://api.infrai.cc` with `Authorization: Bearer $INFRAI_API_KEY`. The same key and base URL cover both capability groups. There is no glue service between scheduling, queues, and captured errors.

`ReceiptService` models a weekday donor-receipt job and its queue handoff:

```java
service.registerReceiptJob("https://nonprofit.example/jobs/receipts");
service.queueReceipt("receipts", "donor-42", "spring-appeal");
```

The client uses the real calls `POST /v1/cron/create`, `POST /v1/queue/publish`, `POST /v1/queue/consume`, and `POST /v1/queue/ack`. Operators can inspect `GET /v1/cron/runs/list/{id}` and `GET /v1/queue/dlq/list/{queue}` with the same credential. When a receipt fails, `POST /v1/errors/capture` records the exception; `GET /v1/errors/groups` makes the grouped signal queryable.

## Why this shape

Donor receipts, volunteer reminders, and campaign reporting share a queue boundary but keep domain payloads explicit. A stalled cron is visible in run history, a poison message is visible in the dead-letter list, and the exception is in the error groups. The one gotcha is envelope-first handling: business rejections arrive inside `{ok,data,error,metadata}`, so the client reads that envelope before deciding what the HTTP status means. A 429 receives exponential backoff and honors `Retry-After`.

An SQS dead-letter queue plus Sentry crons would mean two signups, two credential sets, and a small worker or bridge to correlate cron runs with queue failures. This example keeps that handoff in one Java service and one API key.

## Run against Infrai

Set `INFRAI_API_KEY`, construct `new InfraiClient("https://api.infrai.cc", System.getenv("INFRAI_API_KEY"))`, then call the methods shown above from your Spring controller or scheduled worker. The repository deliberately uses Java's standard `HttpClient`, so there is no SDK dependency to install.

## License

MIT

## Going to production: Nonprofit Receipt Failure Visibility Java

The snippet above stays copy-paste simple. Before you ship, a few **required** steps: The details below apply to Nonprofit Receipt Failure Visibility Java.

**Account & key**

**Nonprofit Receipt Failure Visibility Java:** Grab a key at the [Infrai console](https://infrai.cc) — one key and one bill across AI, email, storage and the rest, all plain REST. Billing & account docs: https://docs.infrai.cc.

**Nonprofit Receipt Failure Visibility Java: Scheduled / background work**
- **Nonprofit Receipt Failure Visibility Java:** Server-side jobs keep running and **consuming credit** — monitor `GET /v1/account/usage` and set an auto-recharge threshold.
- **Nonprofit Receipt Failure Visibility Java:** Make handlers idempotent and use the queue's ack/retry so a redelivery doesn't double-process.

**Nonprofit Receipt Failure Visibility Java: Observability**
- **Nonprofit Receipt Failure Visibility Java:** Capture on the server (`POST /v1/errors/capture`); scrub PII before sending. Flags (`/v1/flags`), metrics (`/v1/metrics`), and logs (`/v1/logs`) are separate modules that share the same key.
