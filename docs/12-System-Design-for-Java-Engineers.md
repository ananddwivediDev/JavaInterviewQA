# 12 · System Design for Java Engineers (Senior → Architect)

> Mostly 🟣 Senior and 🔴 Lead/Architect. Mid-level candidates get the smaller versions of these questions.

---

## How to answer any system-design question (45-minute framework)

```mermaid
flowchart LR
    A["1 · Requirements<br/>functional + non-functional<br/>(5 min)"] --> B["2 · Estimates<br/>QPS, storage, bandwidth<br/>(3 min)"]
    B --> C["3 · API + data model<br/>(5 min)"]
    C --> D["4 · High-level design<br/>boxes & arrows<br/>(10 min)"]
    D --> E["5 · Deep dive<br/>2–3 hardest parts<br/>(15 min)"]
    E --> F["6 · Trade-offs, failure modes,<br/>monitoring, evolution<br/>(5 min)"]
```

**Numbers worth memorising**
| Item | Value |
|---|---|
| Seconds per day | ~86,400 ≈ 10⁵ |
| 1M requests/day | ≈ 12 QPS (peak ×2–3) |
| L1 cache / RAM / SSD read / same-DC round trip / cross-continent | 1 ns / 100 ns / 100 µs / 0.5 ms / 150 ms |
| A single Postgres node | thousands–tens of thousands of simple QPS |
| A single Redis node | ~100k ops/s |
| A Kafka partition | ~10 MB/s write |

---

## Building blocks — know when to use each

| Block | Why |
|---|---|
| Load balancer (L4/L7) | Spread load, health checks, TLS termination |
| CDN | Static/edge content, lower latency |
| Cache (Redis) | Cache-aside reads, sessions, rate limits, distributed locks |
| Message queue / log (Kafka, RabbitMQ, SQS) | Decouple, buffer spikes, async work |
| Relational DB | Transactions, relationships |
| NoSQL (Dynamo/Cassandra/Mongo) | Scale-out writes, flexible schema |
| Object storage (S3) | Files, images, backups, data lake |
| Search (Elasticsearch) | Full text, faceting |
| Consistent hashing | Even key distribution when nodes come and go |

### Caching strategies
- **Cache-aside** (most common): read the cache → on a miss read the DB → put it in the cache. On write, update the DB then **delete** the cache key.
- **Write-through / write-behind**, **refresh-ahead**.
- Problems: stampede (use locks or request coalescing, or jittered TTLs), stale data, hot keys (local L1 Caffeine + Redis L2).

---

## Design 1 · URL shortener (🔵 → 🟣)

**Requirements:** shorten a URL, redirect fast, custom alias, expiry, analytics. Reads ≫ writes (100:1).
**Estimates:** 100M new URLs/month ≈ 40 writes/s, 4,000 reads/s; 5 years ≈ 6B rows × 500 B ≈ 3 TB.

```mermaid
flowchart LR
    U[User] --> LB[Load Balancer]
    LB --> API[Shortener API<br/>Spring Boot]
    API --> C[(Redis cache)]
    API --> DB[(Key-value / Postgres<br/>code → longUrl)]
    API --> IDG[ID generator<br/>range allocator / Snowflake]
    API -. click events .-> K[[Kafka]] --> AN[Analytics consumer] --> OLAP[(ClickHouse)]
```
**Key decisions**
- Code = Base62 of a unique 64-bit ID (7 characters ≈ 3.5 trillion codes). Avoid hashing plus collision checks at scale.
- ID generation: each app instance leases a block of 10,000 IDs from the DB, or uses Snowflake (timestamp + machine + sequence).
- Redirect with `302` if you want analytics on each click (`301` gets cached by browsers).
- The cache holds hot codes; the DB is sharded by code.

---

## Design 2 · Rate limiter (🟣)

| Algorithm | Note |
|---|---|
| Fixed window | Simple; bursts at window edges |
| Sliding window log/counter | Accurate; more memory |
| **Token bucket** | Allows bursts up to capacity; the most common choice |
| Leaky bucket | Smooth output rate |

```java
// In-process token bucket (per key); for distributed use Redis + Lua or Bucket4j with Redis
final class TokenBucket {
    private final long capacity; private final double refillPerNano;
    private double tokens; private long last = System.nanoTime();
    TokenBucket(long capacity, long perSecond) { this.capacity = capacity; this.tokens = capacity; this.refillPerNano = perSecond / 1e9; }
    synchronized boolean tryAcquire() {
        long now = System.nanoTime();
        tokens = Math.min(capacity, tokens + (now - last) * refillPerNano);
        last = now;
        if (tokens >= 1) { tokens -= 1; return true; }
        return false;
    }
}
```
Where to enforce it: the API gateway (global) plus the service (per tenant). Return `429` with a `Retry-After` header.

---

## Design 3 · Order / e-commerce checkout (🔴)

```mermaid
flowchart TB
    C[Client] --> GW[API Gateway]
    GW --> CART[Cart Service<br/>Redis]
    GW --> ORD[Order Service<br/>Postgres + outbox]
    ORD -- OrderCreated --> K[[Kafka]]
    K --> PAY[Payment Service<br/>idempotency keys]
    K --> INV[Inventory Service<br/>reservations with TTL]
    PAY -- PaymentCompleted/Failed --> K
    INV -- StockReserved/Failed --> K
    K --> ORD
    K --> NOTIF[Notification]
    ORD --> RO[(Read model / search)]
```
**Deep-dive talking points**
- **Overselling:** reserve stock with a conditional update `UPDATE stock SET qty = qty - :n WHERE sku = :s AND qty >= :n`, plus a reservation TTL.
- **Payments:** idempotency key per attempt; a reconciliation job against the PSP; never retry blindly on a timeout — query the status first.
- **Saga** for order ↔ payment ↔ inventory, with compensations.
- **Flash sales:** queue requests, pre-warm caches, a virtual waiting room, per-user limits.
- **Consistency:** the order status is the source of truth; the UI shows "processing".

---

## Design 4 · Notification system (🟣)

Fan-out to email, SMS and push; user preferences; templates; retries with back-off; a DLQ; rate limits per provider; dedup by idempotency key; priority queues (OTP ≫ marketing); provider failover; tracking delivery status through webhooks.

---

## Design 5 · Distributed job scheduler (🔴)

- Jobs in a DB table with `next_run_at`.
- Workers claim jobs with `SELECT … FOR UPDATE SKIP LOCKED LIMIT 10` (Postgres) — simple and horizontally scalable.
- Leases plus heartbeats so a crashed worker's jobs are reclaimed.
- Idempotent jobs, retry policy, DLQ.
- Off-the-shelf alternatives: Quartz (clustered), ShedLock (for single-run `@Scheduled`), Temporal, Kubernetes CronJobs.

---

## Design 6 · Real-time chat / feed (🔴)

- WebSocket gateway (sticky by user) with Redis pub/sub or Kafka for cross-node delivery.
- Message store: Cassandra partitioned by `conversation_id`, clustered by time.
- Presence via heartbeats in Redis with a TTL.
- Feed: fan-out on write for normal users, fan-out on read for celebrities (hybrid).

---

## Cross-cutting questions 🔴

### How do you make a system highly available?
Redundancy in every tier, no single point of failure, multi-AZ deployment, health checks plus auto-healing, graceful degradation, timeouts and circuit breakers, backups with tested restores, and defined RTO/RPO. Multi-region only when the business case justifies the cost and complexity (active-passive first).

### How do you guarantee "exactly once"?
In general you can't, end to end. You get **at-least-once delivery + idempotent processing** (dedup table or natural idempotency) = effectively once. Kafka transactions give exactly-once only inside Kafka.

### How do you handle a hot partition or key?
Salt the key (`key#0..N`), with aggregation on read; local caching; split the hot tenant onto dedicated resources; rate-limit abusive clients.

### Architecture trade-off answer template
> "Option A gives us X but costs Y. Option B gives us Z but costs W. Given our constraints (team size, SLO, budget, timeline), I'd pick A now, and here is the signal that would make us revisit it."

---

### Quick revision
- Clarify → estimate → API/data → high-level → deep dive → trade-offs
- Cache-aside + delete on write · token bucket for rate limiting · Snowflake/range IDs
- Outbox + saga + idempotency · `SKIP LOCKED` for job queues
- Every answer ends with failure modes and monitoring
