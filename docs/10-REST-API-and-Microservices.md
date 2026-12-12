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

### Quick revision
- PUT/DELETE idempotent, POST not → idempotency keys
- Timeouts + retry with jitter + circuit breaker + bulkhead
- Saga + outbox + idempotent consumers instead of 2PC
- Modular monolith first · DDD bounded contexts · strangler fig for migration
