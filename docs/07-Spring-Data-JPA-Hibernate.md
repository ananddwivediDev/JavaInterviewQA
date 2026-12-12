# 07 · Spring Data JPA & Hibernate 6

> 🟢 Basic · 🔵 Intermediate · 🟣 Senior · 🔴 Lead/Architect

---

## 🟢 Basic

### Q1. JPA vs Hibernate vs Spring Data JPA
- **JPA (Jakarta Persistence):** the specification (annotations plus the `EntityManager` API).
- **Hibernate:** the most common implementation.
- **Spring Data JPA:** repositories on top that generate queries from method names and remove boilerplate.

### Q2. A basic entity (Boot 3 uses `jakarta.persistence`)
```java
@Entity
@Table(name = "orders")
public class Order {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String customerId;

    @Enumerated(EnumType.STRING)          // never ORDINAL – reordering the enum breaks data
    private Status status;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderLine> lines = new ArrayList<>();

    @Version                               // optimistic locking
    private Long version;

    protected Order() {}                   // JPA needs a no-arg constructor
    public void addLine(OrderLine l) { lines.add(l); l.setOrder(this); } // keep both sides in sync
}
```

### Q3. Repository
```java
public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByCustomerIdAndStatus(String customerId, Status status);
    Optional<Order> findFirstByCustomerIdOrderByCreatedAtDesc(String customerId);

    @Query("select o from Order o where o.total > :min")
    Page<Order> bigOrders(@Param("min") BigDecimal min, Pageable pageable);
}
```
`CrudRepository` → `PagingAndSortingRepository` → `JpaRepository` (adds flush, batch delete and more).

### Q4. Entity states
```mermaid
stateDiagram-v2
    [*] --> Transient: new Order()
    Transient --> Managed: persist()
    Managed --> Detached: transaction/session ends, detach(), clear()
    Detached --> Managed: merge()
    Managed --> Removed: remove()
    Removed --> [*]: flush/commit → DELETE
```
**Managed** entities are dirty-checked: change a field inside a transaction and Hibernate issues an UPDATE at flush, with no `save()` call needed.

---

## 🔵 Intermediate

### Q5. `FetchType.LAZY` vs `EAGER`
Defaults: `@ManyToOne`/`@OneToOne` = **EAGER** ⚠️, `@OneToMany`/`@ManyToMany` = LAZY.
**Rule:** make *everything* LAZY and fetch what you need per use case.

### Q6. The N+1 problem *(top 3 interview question)*
```java
List<Order> orders = repo.findAll();           // 1 query
orders.forEach(o -> o.getLines().size());      // N more queries – one per order
```
**Fixes:**
```java
@Query("select distinct o from Order o join fetch o.lines where o.status = :s")
List<Order> findWithLines(Status s);

@EntityGraph(attributePaths = {"lines", "customer"})
List<Order> findByStatus(Status s);
```
Other options: `@BatchSize(size = 50)` / `hibernate.default_batch_fetch_size=50` (loads collections with `IN (…)`), or DTO projections.
**Detect it:** enable SQL logging in tests, Hypersistence Optimizer, or assert query counts in integration tests.

### Q7. `LazyInitializationException`
You accessed a lazy association after the session closed (often in a controller). Fix by fetching what the use case needs in the service (join fetch, entity graph, DTO). **Don't** "fix" it with `spring.jpa.open-in-view=true` — it's on by default, so **turn it off** — or with EAGER.

### Q8. Projections — return only what you need
```java
public interface OrderSummary { Long getId(); String getCustomerId(); BigDecimal getTotal(); } // interface projection

public record OrderDto(Long id, String customerId, BigDecimal total) {}
@Query("select new com.acme.OrderDto(o.id, o.customerId, o.total) from Order o where o.status = :s")
List<OrderDto> summaries(Status s);                                                              // record/DTO projection
```

### Q9. `save()` — persist or merge?
`SimpleJpaRepository.save` calls `persist` if the entity is new (null ID or version), otherwise `merge`, which may run an extra SELECT. With assigned IDs, implement `Persistable<ID>` to avoid the select.

### Q10. ID generation strategies
| Strategy | Note |
|---|---|
| `IDENTITY` | Auto-increment; **disables JDBC insert batching** |
| `SEQUENCE` | Best for Postgres/Oracle; batch-friendly with `allocationSize` |
| `TABLE` | Slow, avoid |
| `UUID` (Hibernate 6 `@UuidGenerator`) | Globally unique; prefer time-ordered UUIDv7 for index locality |

### Q11. Cascade types and orphanRemoval
`PERSIST`, `MERGE`, `REMOVE`, `REFRESH`, `DETACH`, `ALL`. Use cascade only from aggregate root → children. `orphanRemoval = true` deletes a child when it's removed from the collection. Never cascade REMOVE on `@ManyToMany`.

### Q12. Pagination
```java
Page<Order> page = repo.findAll(PageRequest.of(0, 20, Sort.by("createdAt").descending()));
```
`Page` runs an extra COUNT query. Use `Slice` when you don't need totals. For deep pages use **keyset (seek) pagination**: `where id < :lastId order by id desc limit 20`.

---

## 🟣 Senior

### Q13. Optimistic vs pessimistic locking
```java
@Version private Long version;   // optimistic: UPDATE … WHERE id=? AND version=? → OptimisticLockException

@Lock(LockModeType.PESSIMISTIC_WRITE)            // SELECT … FOR UPDATE
@Query("select a from Account a where a.id = :id")
Optional<Account> lockById(Long id);
```
Optimistic suits low contention and web apps (retry on conflict). Pessimistic suits high contention on hot rows, with short transactions and a lock timeout.

### Q14. First-level vs second-level cache
- **L1:** the persistence context, per transaction, always on. The same ID returns the same instance.
- **L2:** shared across sessions (Ehcache, Infinispan, Hazelcast), opt-in per entity (`@Cacheable`), for read-mostly reference data. Beware stale data across microservices — often a Spring `@Cacheable` plus Redis at the service layer is clearer.

### Q15. Batch inserts done right
```yaml
spring.jpa.properties.hibernate:
  jdbc.batch_size: 50
  order_inserts: true
  order_updates: true
```
Use the SEQUENCE ID strategy, `flush()` + `clear()` every N entities. For millions of rows use JDBC `batchUpdate` or the database's COPY/LOAD.

### Q16. Hibernate dirty checking cost
At flush, Hibernate compares each managed entity against its snapshot. Thousands of managed entities make flush slow. Use `@Transactional(readOnly = true)` for reads (Spring sets FlushMode MANUAL, and Hibernate skips snapshots for read-only sessions), use projections, and clear the context in long loops.

### Q17. Equals/hashCode for entities
Don't use all fields, and don't use a generated ID that's null before persist. Use a **natural business key**, or this pattern:
```java
@Override public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof Order other)) return false;
    return id != null && id.equals(other.id);
}
@Override public int hashCode() { return getClass().hashCode(); }  // constant: stable across persist
```
Never use Lombok `@Data` on entities: its equals/hashCode/toString walk lazy relations, causing N+1 or a StackOverflowError.

---

## 🔴 Lead / Architect

### Q18. JPA or not? How do you decide per service?
- **JPA/Hibernate:** rich domain aggregates, CRUD-heavy, moderate scale.
- **jOOQ / JdbcClient (Spring 6.1) / MyBatis:** reporting, complex SQL, bulk operations, performance-critical paths.
- Mixing is fine: JPA for writes on aggregates, SQL for read models (CQRS-lite).

### Q19. Schema migration governance
Flyway/Liquibase for every change, versioned in the same repo. Use **expand → migrate → contract** for zero-downtime: add a nullable column → deploy code that writes both → backfill → switch reads → drop the old column in a later release. Never let `ddl-auto=update` near production (use `validate`).

### Q20. Multi-tenancy options with Hibernate
| Model | Isolation | Cost | Hibernate support |
|---|---|---|---|
| Database per tenant | Strongest | Highest | `MultiTenantConnectionProvider` |
| Schema per tenant | Good | Medium | Same, switch the schema |
| Shared tables + `tenant_id` | Weakest | Lowest | `@TenantId` (Hibernate 6) / filters + row-level security in Postgres |

---

### Quick revision
- All associations LAZY · N+1 → join fetch / entity graph / batch size / DTO
- `open-in-view=false` · `EnumType.STRING` · `@Version` for optimistic locking
- SEQUENCE + batch_size for bulk inserts · `readOnly = true` for queries
- Flyway + expand/contract for zero-downtime migrations
