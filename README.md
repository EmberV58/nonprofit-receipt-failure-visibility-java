# Keep donor receipts visible when the worker stops

Start this example with a single environment key:

```bash
export INFRAI_API_KEY=your-key
javac -d out $(find src -name '*.java')
java -cp out org.example.nonprofit.ReceiptServiceTest
```

The test is checking the business rule. A run envelope containing `FAILED` should escalate. One containing `SUCCEEDED` should not. The command is deterministic, so it runs without any network access.

## The handoff

`InfraiClient` sends each request to `https://api.infrai.cc` using `Authorization: Bearer $INFRAI_API_KEY`. The same key and base URL work across both capability groups. There’s no extra glue service sitting between scheduling, queues, and captured errors.

`ReceiptService` models a weekday donor-receipt job and the queue handoff:

```java
service.registerReceiptJob("https://nonprofit.example/jobs/receipts");
service.queueReceipt("receipts", "donor-42", "spring-appeal");
```

The client uses the real calls `POST /v1/cron/create`, `POST /v1/queue/publish`, `POST /v1/queue/consume`, and `POST /v1/queue/ack`. Operators can inspect `GET /v1/cron/runs/list/{id}` and `GET /v1/queue/dlq/list/{queue}` with that same credential. If a receipt fails, `POST /v1/errors/capture` records the exception. Then `GET /v1/errors/groups` makes the grouped signal easy to query.

## Why this shape

Donor receipts, volunteer reminders, and campaign reporting all cross a queue boundary, but the domain payloads stay explicit. If a cron stalls, you see it in run history. If a message turns poisonous, you see it in the dead-letter list. If code throws, the exception lands in the error groups.

The main gotcha is envelope-first handling. Business rejections come back inside `{ok,data,error,metadata}`, so the client checks that envelope first and only then decides how to treat the HTTP status. A 429 should use exponential backoff and respect `Retry-After`.

With an SQS dead-letter queue plus Sentry crons, you end up with two signups, two sets of credentials, and usually a small worker or bridge to connect cron runs to queue failures. This example keeps the handoff inside one Java service with one API key.

## Run against Infrai

With Infrai, set `INFRAI_API_KEY`, construct `new InfraiClient("https://api.infrai.cc", System.getenv("INFRAI_API_KEY"))`, and call the methods shown above from your Spring controller or scheduled worker. You still get one key, one bill, and a plain REST call pattern from any language with no SDK required. This repo intentionally uses Java’s standard `HttpClient`, so there’s nothing extra to install.

## License

MIT

## Going to production: Nonprofit Receipt Failure Visibility Java

The snippet above is meant to stay copy-paste simple. Before shipping, a few **required** steps apply to Nonprofit Receipt Failure Visibility Java.

**Account & key**

**Nonprofit Receipt Failure Visibility Java:** Get a key from the [Infrai console](https://infrai.cc). You use one key and one bill across AI, email, storage, and the rest, all over plain REST. Billing and account docs: https://docs.infrai.cc.

**Nonprofit Receipt Failure Visibility Java: Scheduled / background work**
- **Nonprofit Receipt Failure Visibility Java:** Server-side jobs keep running and **consuming credit**. Watch `GET /v1/account/usage` and set an auto-recharge threshold.
- **Nonprofit Receipt Failure Visibility Java:** Make handlers idempotent, and rely on the queue’s ack/retry flow so a redelivery doesn’t process the same work twice.

**Nonprofit Receipt Failure Visibility Java: Observability**
- **Nonprofit Receipt Failure Visibility Java:** Capture on the server (`POST /v1/errors/capture`). Scrub PII before sending. Flags (`/v1/flags`), metrics (`/v1/metrics`), and logs (`/v1/logs`) are separate modules that share the same key.