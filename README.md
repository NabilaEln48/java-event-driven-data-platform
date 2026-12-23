# Java Event-Driven Data Platform

[![CI](https://github.com/NabilaEln48/java-event-driven-data-platform/actions/workflows/ci.yml/badge.svg)](https://github.com/NabilaEln48/java-event-driven-data-platform/actions/workflows/ci.yml)

A small event-driven data platform API: producers publish JSON events to
topics, a versioned schema registry validates every payload on the way in,
and each event is fanned out to the topic's subscriptions as deliveries
that are attempted with exponential-backoff retries and a dead letter
queue for the ones that exhaust them.
Built with Java 21 and Spring Boot 3.4.1.

## Features

- **Topics** — unique name, description, retention days, `ACTIVE` / `PAUSED`
  status. Ingesting to a paused topic is rejected with 409. List with search,
  status filter and pagination; deleting a topic removes its schemas,
  events, subscriptions and deliveries.
- **Schema registry** — versioned schemas per topic (version auto-increments).
  A schema is a list of fields (`name`, `type`, `required`; types `STRING`,
  `NUMBER`, `INTEGER`, `BOOLEAN`, `OBJECT`, `ARRAY`). Compatibility is
  backward-compatible evolution: a new version may add optional fields (and
  drop optional ones), but removing a required field, changing a field's
  type, adding a required field, or making an optional field required is
  rejected with 409. Latest-schema and per-version lookups included.
- **Event ingestion** — POST a JSON payload (stored as text) with an optional
  event key and source. The payload is validated against the topic's latest
  schema: required fields must be present and present fields must match
  their declared type, otherwise the event is rejected with 422 and
  field-level errors. Extra fields are allowed. Topics without a schema
  accept any JSON object. Accepted events get a per-topic sequence number
  (1, 2, 3, …) and status `RECEIVED`, and record which schema version they
  were validated against.
- **Subscriptions** — a named consumer per topic with `maxRetries`
  (total attempts = 1 + maxRetries) and `ACTIVE` / `PAUSED` status. On
  ingestion, one delivery is created per active subscription.
- **Delivery processing** — deliveries are `PENDING` → `DELIVERED`,
  `FAILED` (awaiting retry), or `DEAD_LETTER`. A process endpoint attempts
  every due delivery; a failed attempt schedules the next one with
  exponential backoff (`min(3600, 10 * 2^(attempt-1))` seconds, computed —
  never slept). `{"force": true}` ignores the next-attempt time, which is
  handy for demos and tests. There is no real external consumer, so the
  outcome is simulated deterministically per subscription:
  `simulateFailure: true` makes every attempt fail, and
  `failFirstAttempts: N` makes only the first N attempts fail (a flaky
  consumer that recovers). Both default to success.
- **Dead letter queue** — list dead-letter deliveries per topic, replay one
  (attempts reset, back to `PENDING`), or replay all for a topic. Fix the
  consumer first (PATCH the subscription), then replay.
- **Event log** — list events per topic with pagination, filtered by status,
  source or event key; fetch a single event with all its deliveries.
- **Stats** — platform and per-topic stats: events ingested, deliveries by
  status, dead letters, events per source; plus a throughput summary
  bucketed by UTC hour or day from stored receive timestamps.
- Validation on every request, DTO records, and a global exception handler
  returning 400 / 404 / 409 / 422 with a consistent error body. A demo topic
  (`order-events`, schema v1, two subscriptions, three events) is seeded on
  first start so the endpoints return data immediately — those values are
  illustrative sample data.

## Architecture

```
producer ──POST event──▶ validate vs latest schema ──▶ store event (sequence #)
                                                              │
                                          fan out: one PENDING delivery
                                          per ACTIVE subscription
                                                              │
                            process ──▶ attempt ──▶ DELIVERED
                                            │
                                            └─▶ FAILED ──backoff──▶ retry …
                                                        │
                                              retries exhausted
                                                        ▼
                                                 DEAD_LETTER ──replay──▶ PENDING
```

```
controller/   REST endpoints, request validation
service/      ingestion, schema compatibility, payload validation,
              delivery retries/backoff/DLQ, stats
repository/   Spring Data JPA repositories and search queries
model/        JPA entities: Topic, SchemaVersion, EventRecord,
              Subscription, Delivery
dto/          request/response records
exception/    NotFound / Conflict / PayloadValidation + global handler
config/       demo seed data initializer
```

Requests flow controller → service → repository. Delivery is
**at-least-once**: a delivery is only marked `DELIVERED` after a successful
attempt, failures are retried, and replaying a dead letter re-attempts from
scratch, so a consumer must tolerate seeing the same event more than once.
The default profile uses an in-memory H2 database; the `postgres` profile
(used by Docker Compose) uses PostgreSQL.

## Run it

With Maven (H2, no setup needed):

```bash
mvn spring-boot:run
```

With Docker Compose (app + PostgreSQL 16):

```bash
docker compose up --build
```

The API listens on `http://localhost:8080`.

## API

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/topics` | Create a topic |
| GET | `/api/topics?search=&status=` | List topics (paginated) |
| GET | `/api/topics/{id}` | Get a topic |
| PATCH | `/api/topics/{id}` | Update description / retention / status |
| POST | `/api/topics/{id}/pause` · `/activate` | Pause / resume ingestion |
| DELETE | `/api/topics/{id}` | Delete topic and all its data |
| POST | `/api/topics/{id}/schemas` | Register next schema version (409 if incompatible) |
| GET | `/api/topics/{id}/schemas` | List schema versions |
| GET | `/api/topics/{id}/schemas/latest` | Latest schema |
| GET | `/api/topics/{id}/schemas/{version}` | Schema by version |
| POST | `/api/topics/{id}/events` | Ingest an event (422 if payload invalid) |
| GET | `/api/topics/{id}/events?status=&source=&eventKey=` | Event log (paginated) |
| GET | `/api/events/{eventId}` | One event with its deliveries |
| POST | `/api/topics/{id}/subscriptions` | Subscribe a consumer |
| GET | `/api/topics/{id}/subscriptions` | List subscriptions |
| GET / PATCH / DELETE | `/api/subscriptions/{id}` | Get / update / delete a subscription |
| POST | `/api/deliveries/process` | Attempt due deliveries (all topics) |
| POST | `/api/topics/{id}/deliveries/process` | Attempt due deliveries (one topic) |
| GET | `/api/topics/{id}/deliveries?status=` | List deliveries (paginated) |
| GET | `/api/deliveries/{id}` | Get a delivery |
| GET | `/api/topics/{id}/dead-letters` | Dead letter queue for a topic |
| POST | `/api/dead-letters/{deliveryId}/replay` | Replay one dead letter |
| POST | `/api/topics/{id}/dead-letters/replay-all` | Replay all dead letters |
| GET | `/api/stats` | Platform stats |
| GET | `/api/topics/{id}/stats` | Per-topic stats |
| GET | `/api/stats/throughput?granularity=hour\|day&topicId=` | Throughput buckets |

## Examples

Create a topic and register a schema:

```bash
curl -X POST localhost:8080/api/topics -H 'Content-Type: application/json' -d '{
  "name": "order-events", "description": "Order lifecycle events", "retentionDays": 30}'

curl -X POST localhost:8080/api/topics/1/schemas -H 'Content-Type: application/json' -d '{
  "fields": [
    {"name": "orderId", "type": "STRING", "required": true},
    {"name": "amount", "type": "NUMBER", "required": true},
    {"name": "currency", "type": "STRING", "required": false}]}'
```

Subscribe a consumer and ingest a valid event:

```bash
curl -X POST localhost:8080/api/topics/1/subscriptions -H 'Content-Type: application/json' -d '{
  "consumerName": "billing-consumer", "maxRetries": 3}'

curl -X POST localhost:8080/api/topics/1/events -H 'Content-Type: application/json' -d '{
  "payload": {"orderId": "ord-1001", "amount": 59.99, "currency": "CAD"},
  "eventKey": "ord-1001", "source": "checkout-service"}'
```

An invalid event is rejected with 422 and field-level errors:

```bash
curl -X POST localhost:8080/api/topics/1/events -H 'Content-Type: application/json' -d '{
  "payload": {"amount": "lots"}, "source": "checkout-service"}'
# 422 {"fieldErrors":["orderId: required field is missing",
#                     "amount: expected NUMBER but got STRING"], ...}
```

Process deliveries, then inspect and replay the dead letter queue
(use a subscription with `"simulateFailure": true` to see failures):

```bash
curl -X POST localhost:8080/api/topics/1/deliveries/process \
  -H 'Content-Type: application/json' -d '{"force": true}'

curl localhost:8080/api/topics/1/dead-letters
curl -X POST localhost:8080/api/topics/1/dead-letters/replay-all
curl localhost:8080/api/topics/1/stats
```

## Design trade-offs

- **At-least-once, not exactly-once.** Retries and DLQ replay can deliver
  the same event twice; consumers should deduplicate on event id / key.
  Exactly-once would need transactional consumer acknowledgements, which a
  simulated consumer cannot honestly provide.
- **Simulated consumer, stated plainly.** No webhooks or brokers are called;
  `simulateFailure` / `failFirstAttempts` exist so retry, backoff and DLQ
  behaviour are deterministic and testable. A real deployment would replace
  the attempt step with an HTTP call or queue publish and keep the same
  bookkeeping.
- **Processing is pull-based.** Deliveries are attempted when the process
  endpoint is called rather than by a background scheduler, which keeps the
  behaviour observable in tests and demos; the due-delivery query is the
  same one a scheduler would run.
- **Payloads are stored as JSON text** and validated at ingestion against
  the latest schema only. That keeps the event log faithful to what the
  producer sent, at the cost of no payload-field querying.
- **Sequence numbers are per topic** and allocated transactionally from the
  topic row — simple and gap-free for accepted events, but a single hot
  topic would contend on that row at high throughput.

## Tests

```bash
mvn test
```

Unit tests cover payload validation, schema compatibility rules and the
backoff schedule; service tests cover sequence numbering, paused-topic
rejection, fan-out, retry-to-dead-letter, flaky-consumer recovery and DLQ
replay; a MockMvc integration test runs the full flow over HTTP.

Made by ELN
