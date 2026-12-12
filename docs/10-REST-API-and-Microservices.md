# 10 · REST API Design & Microservices

> 🟢 Basic · 🔵 Intermediate · 🟣 Senior · 🔴 Lead/Architect

---

## 🟢 Basic — REST

### Q1. What makes an API RESTful?
Resources identified by URIs, a uniform interface (HTTP verbs), stateless requests, cacheable responses, a layered system and, ideally, HATEOAS links.

### Q2. HTTP methods
| Method | Use | Safe | Idempotent |
|---|---|---|---|
| GET | Read | ✅ | ✅ |
| POST | Create / action | ❌ | ❌ |
| PUT | Replace the whole resource | ❌ | ✅ |
| PATCH | Partial update | ❌ | ❌ (can be designed to be) |
| DELETE | Remove | ❌ | ✅ |

### Q3. Status codes to know
`200 OK` · `201 Created` (+ `Location` header) · `204 No Content` · `400 Bad Request` · `401 Unauthorized` · `403 Forbidden` · `404 Not Found` · `409 Conflict` · `412 Precondition Failed` · `422 Unprocessable Entity` · `429 Too Many Requests` · `500` · `502 Bad Gateway` · `503 Service Unavailable` · `504 Gateway Timeout`.

### Q4. Good URL design
```
GET    /api/v1/customers/42/orders?status=OPEN&page=0&size=20&sort=createdAt,desc
POST   /api/v1/orders
GET    /api/v1/orders/1001
PATCH  /api/v1/orders/1001
POST   /api/v1/orders/1001/cancel        ← actions as sub-resources
```
Use plural nouns, no verbs, and kebab-case. Version in the path (`/v1`) or via a header.

---

## 🔵 Intermediate — API quality

### Q5. Idempotency for POST (payments, orders)
The client sends `Idempotency-Key: <uuid>`. The server stores key → response (for example in Redis or a DB table with a unique constraint) and returns the same response on a retry.
```java
@PostMapping("/payments")
ResponseEntity<PaymentDto> pay(@RequestHeader("Idempotency-Key") String key, @RequestBody PayReq req) {
    return idempotencyStore.find(key)
        .map(ResponseEntity::ok)
        .orElseGet(() -> {
            var result = service.pay(req);
            idempotencyStore.save(key, result);   // unique constraint stops a parallel duplicate
            return ResponseEntity.status(HttpStatus.CREATED).body(result);
        });
}
```

### Q6. Pagination styles
- **Offset** (`page`/`size`): simple, but slow on deep pages and skips or duplicates rows when data changes.
- **Cursor/keyset** (`?after=eyJpZCI6MTAwfQ`): stable and fast — use it for feeds and big tables.

### Q7. Optimistic concurrency over HTTP
The response carries `ETag: "v7"`. The client sends `If-Match: "v7"` on update. The server returns `412 Precondition Failed` if the version changed. This maps to JPA `@Version`.

### Q8. API documentation
springdoc-openapi (`/v3/api-docs`, Swagger UI). Either design-first (write the OpenAPI spec, generate code) or code-first. Run contract tests (Spring Cloud Contract, Pact) in CI.

### Q9. API versioning strategies
URI (`/v2`) — explicit, cache-friendly · header (`Accept: application/vnd.acme.v2+json`) · query param. **Prefer additive, backward-compatible changes** (new optional fields) so you version rarely. Deprecate with `Deprecation`/`Sunset` headers.

---

## 🔵 Microservices basics

### Q10. Monolith vs microservices
| | Monolith | Microservices |
|---|---|---|
| Deploy | One unit | Independent per service |
| Scaling | Whole app | Per service |
| Data | One DB, ACID | DB per service, eventual consistency |
| Complexity | In code | In the network and operations |
| Team fit | Small team | Many autonomous teams |

**Say:** "Start with a **modular monolith**; extract services when team or scaling needs prove it."

### Q11. Reference architecture
```mermaid
flowchart LR
    U[Web / Mobile] --> GW[API Gateway<br/>auth, rate limit, routing]
    GW --> OS[Order Service]
    GW --> PS[Payment Service]
    GW --> CS[Customer Service]
    OS --> ODB[(Orders DB)]
    PS --> PDB[(Payments DB)]
    CS --> CDB[(Customers DB)]
    OS -- events --> K[[Kafka]]
    K --> PS
    K --> NS[Notification Service]
    subgraph Platform
      CFG[Config / Secrets]
      OBS[Logs · Metrics · Traces]
      SD[Service discovery / K8s DNS]
    end
```

### Q12. Sync vs async communication
- **Sync** (REST/gRPC): simple and immediate, but adds temporal coupling and cascading failures.
- **Async** (Kafka/RabbitMQ): decoupled and resilient, buffers load, but brings eventual consistency, ordering and duplicate handling.

**Rule:** queries are sync; state changes that others react to are events.

### Q13. Service discovery and config
On Kubernetes: DNS-based Services plus ConfigMaps and Secrets (no Eureka needed). Without Kubernetes: Eureka/Consul plus Spring Cloud Config.

---

## 🟣 Senior — resilience & data

### Q14. Resilience patterns (Resilience4j)
| Pattern | Purpose |
|---|---|
| **Timeout** | Never wait forever |
| **Retry** (with exponential back-off + jitter) | Transient failures; idempotent calls only |
| **Circuit breaker** | Stop calling a failing dependency; fail fast |
| **Bulkhead** | Isolate thread pools / concurrency per dependency |
| **Rate limiter** | Protect yourself and others |
| **Fallback** | Degraded response (cache, default) |

```mermaid
stateDiagram-v2
    [*] --> CLOSED
    CLOSED --> OPEN: failure rate ≥ threshold
    OPEN --> HALF_OPEN: wait duration elapsed
    HALF_OPEN --> CLOSED: trial calls succeed
    HALF_OPEN --> OPEN: trial calls fail
```
```java
@CircuitBreaker(name = "inventory", fallbackMethod = "stockFallback")
@Retry(name = "inventory")
@TimeLimiter(name = "inventory")
public CompletableFuture<Stock> stock(String sku) { return CompletableFuture.supplyAsync(() -> client.stock(sku)); }
CompletableFuture<Stock> stockFallback(String sku, Throwable t) { return CompletableFuture.completedFuture(Stock.unknown(sku)); }
```

### Q15. Saga pattern
```mermaid
sequenceDiagram
    participant O as Order
    participant P as Payment
    participant I as Inventory
    O->>O: create order (PENDING)
    O-)P: OrderCreated
    P->>P: charge card
    P-)I: PaymentCompleted
    I->>I: reserve stock ❌ out of stock
    I-)P: StockFailed
    P->>P: refund (compensation)
    P-)O: PaymentRefunded
    O->>O: mark CANCELLED (compensation)
```
- **Choreography:** services react to each other's events (simple, but the flow is hard to see).
- **Orchestration:** a central coordinator (Temporal, Camunda, a state machine) — clearer for complex flows.

### Q16. Transactional outbox
```mermaid
flowchart LR
    S[Service] -- "1 local TX" --> DB[(orders + outbox tables)]
    DB -- "2 CDC (Debezium) / poller" --> K[[Kafka]]
    K --> C[Consumers<br/>idempotent]
```
This fixes the "dual write" problem (DB commit succeeds but the event publish fails, or the reverse).

### Q17. Kafka essentials for Java developers
- Topic → partitions (the unit of parallelism and ordering). Key → partition, so ordering is per key.
- Consumer group: each partition goes to one consumer in the group.
- Delivery: at-most-once / **at-least-once** (default; requires idempotent consumers) / exactly-once (idempotent producer + transactions, within Kafka).
- Retries plus a **dead-letter topic** for poison messages.
- Commit offsets *after* processing.

### Q18. Observability: the three pillars
- **Logs:** structured JSON with `traceId`/`spanId`.
- **Metrics:** Micrometer → Prometheus → Grafana. RED: Rate, Errors, Duration.
- **Traces:** OpenTelemetry/Micrometer Tracing → Tempo/Jaeger/Zipkin.

Boot 3: `management.tracing.sampling.probability=0.1`.

### Q19. API Gateway vs service mesh
- **Gateway** (Spring Cloud Gateway, Kong, Apigee): north-south traffic; auth, rate limiting, routing, aggregation.
- **Mesh** (Istio, Linkerd): east-west traffic; mTLS, retries, traffic shifting, telemetry via sidecars or ambient mode.

---

## 🔴 Lead / Architect

### Q20. How do you decide service boundaries?
Use Domain-Driven Design: **bounded contexts**, found through event storming. Look for high cohesion and low coupling, and one team per service (Conway's law). Data ownership is the clearest signal. Avoid "entity services" (a CustomerService that everyone calls synchronously) and the **distributed monolith** (services that must deploy together).

### Q21. Migrating a monolith — the strangler fig
```mermaid
flowchart LR
    C[Clients] --> P[Proxy / Gateway]
    P -- "/orders/** (new)" --> N[New Order Service]
    P -- "everything else" --> M[Legacy Monolith]
    N -. "sync data via CDC / events" .- M
```
Pick a seam with clear value and low coupling, route it through the gateway, sync data, switch traffic gradually (canary), decommission the old code, and repeat.

### Q22. Deployment strategies
Rolling (the Kubernetes default) · **blue-green** (instant switch, double the cost) · **canary** (small % of traffic + automated analysis with Argo Rollouts/Flagger) · feature flags to decouple deploy from release. All of these need **backward-compatible APIs and schemas**.

### Q23. What does "production-grade microservice platform" mean to you?
CI/CD with automated tests and security scans · IaC (Terraform) · Kubernetes with resource limits, HPA and PodDisruptionBudgets · GitOps (Argo CD) · centralised observability and SLO alerting · secrets management · service templates · contract testing · runbooks plus on-call · chaos testing · cost visibility (FinOps).


---

## More frequently asked questions (Q24–Q50)

### 🟢 Q24. What does "stateless" mean in REST?
Each request carries everything the server needs (a token, parameters); the server keeps no client session between requests. That makes horizontal scaling easy.

### 🟢 Q25. PUT vs PATCH vs POST for updates
PUT replaces the whole resource (missing fields become null or default). PATCH changes only the fields sent (JSON Merge Patch or JSON Patch). POST is for creation or non-idempotent actions.

### 🟢 Q26. Path parameter vs query parameter
A path parameter identifies a resource (`/orders/42`). Query parameters filter, sort and page a collection (`/orders?status=OPEN`).

### 🟢 Q27. What is content negotiation?
The client asks for a format with `Accept: application/json` and the server replies with `Content-Type`. Spring picks an `HttpMessageConverter` to match.

### 🟢 Q28. What is HATEOAS?
Responses include links to related actions (`"_links": {"cancel": {"href": "/orders/42/cancel"}}`), so clients follow links instead of hard-coding URLs. Spring HATEOAS supports it, but it's rarely required in practice.

### 🔵 Q29. How do you design error responses?
A consistent RFC 7807 `ProblemDetail`: `type`, `title`, `status`, `detail`, `instance`, plus a machine-readable `code` and field errors. Never leak stack traces or SQL.

### 🔵 Q30. How do you handle a long-running operation in REST?
Return `202 Accepted` with a `Location: /jobs/{id}` header; the client polls the job status (or you use a webhook or SSE). The job result links to the created resource.

### 🔵 Q31. How do you make an API backward compatible?
Only add optional fields, never remove or rename without a new version, be tolerant when reading (ignore unknown fields — `FAIL_ON_UNKNOWN_PROPERTIES=false`), keep defaults stable, and use consumer contract tests.

### 🔵 Q32. REST vs GraphQL vs gRPC
| | REST | GraphQL | gRPC |
|---|---|---|---|
| Transport | HTTP/JSON | HTTP/JSON (one endpoint) | HTTP/2 + Protobuf |
| Strength | Simple, cacheable, universal | Client picks fields; aggregates many sources | Fast, typed contracts, streaming |
| Weakness | Over/under-fetching | Caching, N+1 on the server, complexity | Browser support, harder debugging |
| Typical use | Public APIs | BFF for rich UIs | Internal service-to-service |

### 🔵 Q33. How do you rate-limit an API and tell clients about it?
A token bucket per API key or user at the gateway. Return `429` with `Retry-After`, and headers like `RateLimit-Limit`/`RateLimit-Remaining`. Use different tiers per plan.

### 🔵 Q34. How does an API gateway help?
A single entry point: routing, authentication, rate limiting, TLS, request/response transformation, aggregation, caching and observability. Risk: it becomes a bottleneck or holds business logic — keep it thin.

### 🔵 Q35. What is service discovery, client-side vs server-side?
Client-side: the client asks a registry (Eureka) and load-balances itself (Spring Cloud LoadBalancer). Server-side: the client calls a stable name and the platform routes it (Kubernetes Service, AWS ALB). On Kubernetes, server-side is the norm.

### 🔵 Q36. What is centralised configuration?
Config held outside the build artefact so it can change per environment without a rebuild: Kubernetes ConfigMaps/Secrets, Spring Cloud Config, Consul. Refresh at runtime with care (`@RefreshScope`) or roll the pods.

### 🔵 Q37. How do you implement distributed tracing?
Propagate the W3C `traceparent` header across HTTP and Kafka; Micrometer Tracing/OpenTelemetry creates spans automatically for web, client, JDBC and messaging calls; export to Jaeger/Tempo; and put trace IDs in logs to jump from a log line to its trace.

### 🔵 Q38. What is a correlation ID?
An ID attached to a request (often the trace ID), passed to every downstream call and logged everywhere (via MDC), so you can follow one user action across services.

### 🔵 Q39. Kafka vs RabbitMQ
| | Kafka | RabbitMQ |
|---|---|---|
| Model | Distributed log; consumers track offsets | Broker pushes messages from queues |
| Retention | Replayable for days or forever | Removed once acked |
| Ordering | Per partition | Per queue (single consumer) |
| Throughput | Very high | High |
| Strength | Event streaming, replay, CDC, analytics | Flexible routing, task queues, priorities |

### 🔵 Q40. How do you handle a poison message?
Retry a limited number of times with back-off (retry topics), then send it to a dead-letter topic/queue with the error metadata; alert on DLQ growth; and have tooling to inspect, fix and replay. Never block the whole partition forever.

### 🟣 Q41. Event-driven: event notification vs event-carried state transfer vs event sourcing
Notification: "OrderPlaced {id}" — consumers call back for details (coupling plus load). State transfer: the event carries the data consumers need (no callbacks, but bigger events and versioning). Event sourcing: events *are* the system of record and state is rebuilt from them.

### 🟣 Q42. How do you version events and schemas?
A schema registry (Avro/Protobuf/JSON Schema) with compatibility rules (backward/forward), additive changes only, a new event type for breaking changes, and consumers that ignore unknown fields.

### 🟣 Q43. CQRS — when is it worth it?
Separate write models (normalised, transactional) from read models (denormalised, query-optimised), synchronised by events. It's worth it when reads and writes differ greatly in shape or scale (search, dashboards). It adds eventual consistency and moving parts, so don't apply it everywhere.

### 🟣 Q44. How do you prevent cascading failures?
Timeouts lower than the caller's, circuit breakers, bulkheads, limited retries with jitter (a retry budget), load shedding (`503` early), back-pressure, caching or fallbacks, and async decoupling for non-critical paths.

### 🟣 Q45. What is the "retry storm" and how do you avoid it?
Every layer retries 3 times, so one failure becomes 27 calls and floods the struggling service. Retry at one layer only, use exponential back-off with jitter, set retry budgets and circuit breakers, and never retry non-idempotent calls without idempotency keys.

### 🟣 Q46. How do you test microservices end to end without a fragile staging environment?
Component tests per service (Testcontainers + WireMock), consumer-driven contracts, a few E2E smoke tests, ephemeral environments per PR for critical flows, plus production canaries and synthetic monitoring.

### 🟣 Q47. Kubernetes basics every Java developer should know
Pod, Deployment, Service, Ingress, ConfigMap/Secret, HPA (autoscaling), resource requests and limits, liveness/readiness/startup probes, rolling updates, PodDisruptionBudget. JVM memory must fit inside the container limit.

### 🔴 Q48. When would you *not* use microservices?
Small team or early product (domain boundaries are still unknown), low scale, no platform or DevOps maturity, or strong transactional consistency needs across the domain. A modular monolith delivers faster and can be split later.

### 🔴 Q49. How do you handle cross-cutting concerns across 100 services?
Platform capabilities instead of copy-paste: a shared starter (logging, tracing, security, error format), a service mesh for mTLS and retries, the gateway for edge concerns, golden-path templates, central observability, and paved-road CI/CD. Keep shared *libraries* thin to avoid coupling.

### 🔴 Q50. How do you measure whether a microservices architecture is working?
DORA metrics per team (deployment frequency, lead time, change failure rate, MTTR), how much teams can deploy independently (how often coordinated releases happen), SLO attainment, the cost per transaction, incident patterns (are failures contained?) and developer satisfaction surveys.

---

### Quick revision
- PUT/DELETE idempotent, POST not → idempotency keys
- Timeouts + retry with jitter + circuit breaker + bulkhead
- Saga + outbox + idempotent consumers instead of 2PC
- Modular monolith first · DDD bounded contexts · strangler fig for migration
