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

## 50 frequently asked system-design questions (short answers)

### 🔵 Q1. What is the difference between vertical and horizontal scaling?
Vertical: a bigger machine (simple, but capped and a single point of failure). Horizontal: more machines (needs stateless services, load balancing and partitioned data).

### 🔵 Q2. What does a load balancer do? L4 vs L7?
It spreads traffic, health-checks backends and terminates TLS. L4 routes by IP and port (fast). L7 routes by HTTP path, headers or cookies (smarter: canary, auth, rewrites).

### 🔵 Q3. Load-balancing algorithms
Round robin, weighted, least connections, least response time, IP/consistent hash (stickiness). Least-connections suits uneven request costs.

### 🔵 Q4. What is a CDN and what do you cache there?
Edge servers close to users: static assets, images, video, and cacheable API responses (with `Cache-Control`). It reduces latency and origin load and absorbs DDoS traffic.

### 🔵 Q5. Latency vs throughput
Latency = time per request (watch p95/p99). Throughput = requests per second. Queues raise throughput but add latency; tail latency matters most for user experience.

### 🔵 Q6. What is consistent hashing?
Keys and nodes sit on a hash ring; a key goes to the next node clockwise. Adding or removing a node moves only ~1/N of the keys. Virtual nodes even out the load. Used in Cassandra, DynamoDB and cache clusters.

### 🔵 Q7. Strong vs eventual consistency
Strong: every read sees the latest write (coordination, higher latency). Eventual: replicas converge over time (fast and available). Pick per use case: balances strong, likes eventual.

### 🔵 Q8. Cache eviction policies
LRU, LFU, FIFO, TTL-based, and W-TinyLFU (Caffeine — near-optimal hit rate). Pick by access pattern; always bound the size.

### 🔵 Q9. Cache invalidation strategies
TTL, explicit delete on write (cache-aside), write-through, event-driven invalidation (CDC → evict), versioned keys. "Delete, don't update" avoids race conditions.

### 🔵 Q10. How do you avoid a cache stampede?
Request coalescing (one loader per key), locks/single-flight, stale-while-revalidate, jittered TTLs, early probabilistic refresh, and pre-warming hot keys.

### 🔵 Q11. What is database sharding? How do you choose a shard key?
Splitting data across databases by key. A good key has high cardinality, spreads load evenly, and keeps most queries on one shard (tenant ID, user ID). Bad keys: timestamps (hot shard), low-cardinality fields.

### 🔵 Q12. Read replicas — benefits and pitfalls
They scale reads and isolate reporting. Pitfalls: replication lag (stale reads, broken read-your-writes) and failover complexity. Route reads that must be consistent to the primary.

### 🔵 Q13. What is a message queue for? Give three use cases.
Decoupling and buffering: sending email after signup, absorbing order spikes, fanning out events to many consumers, and smoothing work for slow downstream systems.

### 🔵 Q14. Push vs pull for real-time updates
Polling (simple, wasteful), long polling, Server-Sent Events (server → client streams), WebSockets (bidirectional), and mobile push notifications. SSE is enough for one-way feeds.

### 🔵 Q15. What is a reverse proxy?
A server in front of backends (Nginx, Envoy) that handles TLS, compression, caching, routing and rate limiting, and hides the backend topology.

### 🔵 Q16. How do you generate unique IDs in a distributed system?
Snowflake (timestamp + worker + sequence: sortable, 64-bit), UUIDv7/ULID (sortable, no coordination), DB sequences with block allocation. Avoid a single central counter.

### 🔵 Q17. What are idempotency and why does it matter at scale?
Repeating an operation has the same effect as doing it once. Networks retry, so payments, orders and consumers must be idempotent (idempotency keys, unique constraints, upserts).

### 🟣 Q18. Design a URL shortener
See Design 1 above: Base62 of unique IDs, a cache for hot codes, 302 redirects for analytics, a key-value store sharded by code, and async click analytics.

### 🟣 Q19. Design a rate limiter
See Design 2: a token bucket per key in Redis (atomic Lua script), enforced at the gateway, `429` + `Retry-After`, with local buckets to cut Redis calls.

### 🟣 Q20. Design a notification system
See Design 4: preference service, templates, a queue per channel and priority, provider adapters with failover, retries + DLQ, dedup keys, and delivery tracking.

### 🟣 Q21. Design a news feed (Twitter/Instagram)
Posts store + social graph. Fan-out on write into each follower's feed cache (Redis lists) for normal users; fan-out on read for celebrities; merge at read time; rank; paginate with cursors; and store media in object storage + CDN.

### 🟣 Q22. Design a chat system (WhatsApp)
See Design 6: WebSocket gateways, a message store partitioned by conversation, per-message IDs and acks, offline delivery via push, presence in Redis, end-to-end encryption, and group fan-out.

### 🟣 Q23. Design a distributed cache (like Redis Cluster)
Consistent hashing / hash slots, replicas per shard, eviction policies, async replication with failover, client-side routing, and hot-key mitigation.

### 🟣 Q24. Design a file storage / sharing service (Dropbox)
Chunked uploads (4 MB chunks, content hashes for dedup), metadata DB (files, versions, permissions), object storage for chunks, a sync service with change notifications, delta sync, conflict handling (versions), and a CDN for downloads.

### 🟣 Q25. Design a video streaming service (YouTube/Netflix)
Upload → object storage → transcoding pipeline (multiple bitrates, HLS/DASH segments) → CDN. Metadata DB, a recommendations service, a view-count pipeline (Kafka → aggregation), adaptive bitrate on the client.

### 🟣 Q26. Design a ride-hailing service (Uber)
Driver locations every few seconds to a geo-index (geohash/H3 in Redis), a matching service (nearest available drivers, ETA), a trip state machine, surge pricing from supply and demand per cell, payments, and notifications. Location writes are huge: in-memory plus streaming.

### 🟣 Q27. Design a payment system
Idempotent payment API, a ledger with double-entry bookkeeping (immutable entries), a PSP integration with retries and webhooks, reconciliation jobs, an outbox for events, strong consistency for balances, an audit trail, PCI scope reduction (tokenisation), and fraud checks.

### 🟣 Q28. Design a ticket booking system (BookMyShow)
Seat inventory with short-lived holds (a TTL reservation), concurrency control (a conditional update or `SELECT FOR UPDATE` on the seat row), a payment then confirm flow with hold expiry, a virtual queue for hot events, and idempotent booking APIs.

### 🟣 Q29. Design an e-commerce checkout
See Design 3: cart, order, payment, inventory reservation, a saga with compensation, the outbox, and idempotency.

### 🟣 Q30. Design a search autocomplete
A trie or prefix index built offline from query logs with frequency counts; top-K suggestions per prefix precomputed and cached in memory/Redis; refreshed periodically; personalisation layered on top. Latency target < 50 ms.

### 🟣 Q31. Design a web crawler
URL frontier (priority + per-host politeness queues), fetchers, robots.txt respect, dedup of URLs (Bloom filter) and content (hashes), a parser that extracts links, storage of pages, distributed workers partitioned by host, and recrawl scheduling.

### 🟣 Q32. Design a distributed job scheduler
See Design 5: jobs table + `SKIP LOCKED`, leases and heartbeats, retries, idempotency, or Temporal/Quartz.

### 🟣 Q33. Design a leaderboard
Redis sorted sets (`ZINCRBY`, `ZREVRANGE`, `ZREVRANK`) for real-time ranks; shard by game or region; periodic snapshots to a DB; approximate ranks for huge populations.

### 🟣 Q34. Design a logging/metrics platform
Agents → Kafka (buffer) → processors → storage (Elasticsearch/Loki for logs, a TSDB like Prometheus/Mimir for metrics), retention tiers (hot/warm/cold), sampling, and dashboards plus alerting.

### 🟣 Q35. Design an API gateway
Pluggable filter chain (auth, rate limit, routing, transformation), config from a control plane, horizontally scaled stateless nodes, a circuit breaker per route, observability, and a non-blocking runtime (Netty/Envoy).

### 🟣 Q36. Design a key-value store (Dynamo)
Consistent hashing with virtual nodes, replication factor N, quorum reads and writes (R + W > N), vector clocks or last-write-wins, hinted handoff, Merkle-tree anti-entropy, gossip membership.

### 🟣 Q37. Design a metrics counter (likes/views at scale)
Don't update one DB row per event. Buffer increments (Kafka), aggregate in streams or Redis counters, flush in batches, use sharded counters for hot items, and show approximate counts.

### 🟣 Q38. Design a content moderation pipeline
Async pipeline: submit → queue → ML classifiers + rules → confidence thresholds → auto-action or human review queue → audit log; feedback loop for retraining.

### 🔴 Q39. How do you design for multi-region?
Start active-passive (async replication, DNS failover, a tested runbook). Move to active-active only if needed: region-local writes per user (data residency), conflict resolution, global IDs, and idempotent cross-region events. Quantify RPO/RTO and cost first.

### 🔴 Q40. How do you design for 99.99 % availability?
That's ~52 minutes of downtime a year: redundancy across AZs, no single points of failure, automated failover, zero-downtime deploys (canary + fast rollback), dependency isolation (bulkheads, fallbacks), capacity headroom, chaos testing, and an error budget that governs releases.

### 🔴 Q41. How do you handle back-pressure in a pipeline?
Bounded queues, consumer-paced pulls (Kafka consumers, Reactive Streams), producer throttling or `429`s, autoscaling consumers on lag, shedding low-priority work, and DLQs for failures.

### 🔴 Q42. Microservices data: how do you query across services?
API composition (aggregate in a BFF), CQRS read models fed by events (a denormalised search index), or a data platform (CDC → warehouse) for analytics. Avoid shared databases.

### 🔴 Q43. How do you choose between Kafka, a database table, and Redis as a queue?
Kafka: high throughput, replay, many consumers, ordering per key. A DB table: transactional with your data, small to medium volume, simple ops (`SKIP LOCKED`). Redis Streams: lightweight and fast, with weaker durability guarantees. Choose by durability, ordering, volume and the ops cost you can carry.

### 🔴 Q44. What is the "thundering herd", and how do you prevent it?
Many clients wake or retry at once (after an outage, or a cache expiry). Prevent it with jittered retries and TTLs, request coalescing, gradual traffic ramp-up after recovery, and queue-based admission.

### 🔴 Q45. How do you migrate a database with zero downtime?
Dual writes or CDC replication to the new store, backfill, verification (shadow reads, checksums), gradual read cut-over behind a flag, then write cut-over, keeping the old store in sync for rollback until you're confident.

### 🔴 Q46. How do you estimate capacity for a new system?
Users × actions per day → average QPS → peak (2–5×) → per-instance throughput from a load test → instance count with N+1 or N+2 headroom. Storage: records per day × size × retention × replication factor. Revisit with real traffic.

### 🔴 Q47. What would you monitor for a new service?
The golden signals: latency (p50/p95/p99), traffic, errors and saturation (CPU, memory, pool usage, queue depth); business KPIs (orders/min); dependency health; SLO burn-rate alerts. Alert on symptoms users feel, not every cause.

### 🔴 Q48. How do you secure a system design end to end?
TLS everywhere, an IdP with OAuth2/OIDC, least privilege (IAM), network segmentation, secrets management, encryption at rest, input validation, WAF and rate limits, audit logs, and threat modelling of each data flow.

### 🔴 Q49. How do you design for cost efficiency?
Right-size and autoscale, use spot instances for stateless or batch work, cache aggressively, tier storage (hot → cold → archive), reduce cross-AZ and egress traffic, use managed services where ops costs more, and track cost per transaction as a metric.

### 🔴 Q50. How do you present trade-offs in a design review?
State the requirements and constraints, give 2–3 options with pros, cons, cost and risk, recommend one with reasoning, list the assumptions and what would change your mind, and capture the decision in an ADR.

---

### Quick revision
- Clarify → estimate → API/data → high-level → deep dive → trade-offs
- Cache-aside + delete on write · token bucket for rate limiting · Snowflake/range IDs
- Outbox + saga + idempotency · `SKIP LOCKED` for job queues
- Every answer ends with failure modes and monitoring
