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

## More frequently asked questions (Q21–Q50)

### 🟢 Q21. What is ORM?
Object-Relational Mapping: it maps classes to tables and objects to rows, so you work with objects and the ORM generates the SQL. It removes JDBC boilerplate but hides SQL costs.

### 🟢 Q22. `EntityManager` vs `Session`
`EntityManager` is the JPA standard API; Hibernate's `Session` extends it with extra features. Unwrap it when needed: `em.unwrap(Session.class)`.

### 🟢 Q23. `@Table`, `@Column`, `@Transient`
Map the table name, the column details (name, nullable, length, unique), and fields that must not be persisted.

### 🟢 Q24. `@OneToOne`, `@OneToMany`, `@ManyToOne`, `@ManyToMany`
The relationship types. The **owning side** holds the foreign key (`@JoinColumn`); the inverse side uses `mappedBy`. In one-to-many, the `@ManyToOne` child side owns the FK.

### 🟢 Q25. `findById` vs `getReferenceById`
`findById` hits the DB (or the L1 cache) and returns an `Optional`. `getReferenceById` returns a lazy proxy without a query — useful for setting an FK (`order.setCustomer(repo.getReferenceById(id))`). It throws `EntityNotFoundException` only when the proxy is first used.

### 🟢 Q26. What is JPQL?
A query language over **entities and fields**, not tables and columns: `select o from Order o where o.status = :s`. `nativeQuery = true` runs raw SQL.

### 🟢 Q27. What does `spring.jpa.hibernate.ddl-auto` do?
`none`/`validate`/`update`/`create`/`create-drop`. Use `validate` in production, with Flyway/Liquibase owning the schema.

### 🔵 Q28. `@Embeddable` and `@Embedded`
A value object stored in the owner's table (Address inside Customer). There's no separate identity; you can rename columns with `@AttributeOverride`.

### 🔵 Q29. Inheritance mapping strategies
`SINGLE_TABLE` (one table with a discriminator — fastest, but nullable columns), `JOINED` (normalised tables + joins), `TABLE_PER_CLASS` (union queries — avoid). Often composition beats entity inheritance.

### 🔵 Q30. Why does `@ManyToMany` with `List` cause problems?
Hibernate deletes and re-inserts the whole join table on changes (bag semantics). Use `Set`, or better, model the join table as an entity with its own fields (e.g. `Enrollment` with a date).

### 🔵 Q31. `JOIN FETCH` with pagination — what goes wrong?
Fetching a collection with `setMaxResults` makes Hibernate paginate **in memory** (warning HHH90003004) and load everything. Fix: page the parent IDs first, then fetch the children for those IDs, or use `@BatchSize`.

### 🔵 Q32. What is `MultipleBagFetchException`?
Join-fetching two `List` collections at once (a cartesian product). Use `Set`s, fetch in separate queries, or rely on batch fetching.

### 🔵 Q33. `flush()` vs `commit()`
`flush` sends pending SQL to the DB inside the transaction (still rollback-able). `commit` ends the transaction. Auto-flush happens before queries that might see the pending changes.

### 🔵 Q34. How do you write a dynamic search query?
The Criteria API or Spring Data `Specification`:
```java
static Specification<Order> hasStatus(Status s) { return (root, q, cb) -> s == null ? null : cb.equal(root.get("status"), s); }
repo.findAll(where(hasStatus(status)).and(createdAfter(from)), pageable);
```
Alternatives: Querydsl, or jOOQ for complex SQL.

### 🔵 Q35. `@Modifying` queries
Bulk `UPDATE`/`DELETE` JPQL needs `@Modifying` + `@Transactional`. It bypasses the persistence context, so add `clearAutomatically = true` to avoid stale entities, and remember bulk updates skip `@Version` and lifecycle callbacks.

### 🔵 Q36. Entity lifecycle callbacks and auditing
`@PrePersist`, `@PreUpdate`, `@PostLoad`… For audit columns use Spring Data auditing: `@EnableJpaAuditing`, `@CreatedDate`, `@LastModifiedDate`, `@CreatedBy` with an `AuditorAware` bean.

### 🔵 Q37. Soft delete
A `deleted` flag + `@SQLDelete(sql = "update orders set deleted = true where id = ?")` + `@SQLRestriction("deleted = false")` (Hibernate 6.3+; `@Where` before that). Unique constraints must include the flag (or use a partial index).

### 🔵 Q38. Why shouldn't you return entities from REST controllers?
It exposes the internal schema, causes lazy-loading surprises during serialization, creates infinite recursion with bidirectional relations, and lets clients over-post fields. Map to DTOs/records.

### 🔵 Q39. How do you map JSON or enum columns?
Hibernate 6: `@JdbcTypeCode(SqlTypes.JSON)` on a field (a `Map` or a record) maps to Postgres `jsonb`. Enums: `@Enumerated(STRING)`, or an `AttributeConverter` for custom codes.

### 🔵 Q40. What is an `AttributeConverter`?
It converts between an entity attribute type and a DB column type: `Money` ↔ `BIGINT` cents, an encrypted string, a list ↔ CSV. Declared with `@Converter(autoApply = true)`.

### 🟣 Q41. How does Hibernate decide what to UPDATE?
Dirty checking compares the current state with the snapshot taken at load time, and by default updates all columns. `@DynamicUpdate` updates only the changed columns (useful for wide tables or concurrent column-level edits).

### 🟣 Q42. What is the "open session in view" anti-pattern?
It keeps the persistence context open through view rendering or serialization, so lazy loading quietly fires queries outside the service layer, holds DB connections longer and hides N+1 problems. Disable it with `spring.jpa.open-in-view=false`.

### 🟣 Q43. How do you handle `OptimisticLockException` in an API?
Return `409 Conflict` (or `412` with ETags) so the client refreshes and retries; or retry automatically on the server for commutative operations (with Spring Retry, max 3 attempts, inside a new transaction).

### 🟣 Q44. What is the query plan cache and the `IN` clause problem?
Hibernate caches parsed queries. `IN` lists of varying size create a new plan for every size, so memory grows. Enable `hibernate.query.in_clause_parameter_padding=true`.

### 🟣 Q45. How do you stream a large result set without OOM?
A Spring Data `Stream<T>` return type (inside a transaction, with try-with-resources) plus a fetch size hint, `ScrollableResults`, or keyset-paged batches with `em.clear()` in between. For exports, plain JDBC streaming is often best.

### 🟣 Q46. How do you log and analyse SQL?
`logging.level.org.hibernate.SQL=debug` plus bind parameters (`org.hibernate.orm.jdbc.bind=trace`), or datasource-proxy / p6spy for timing. `hibernate.generate_statistics=true` in tests to assert query counts.

### 🟣 Q47. What are read-only transactions really doing?
Spring sets the JDBC connection to read-only (the DB may optimise and route to a replica via a routing data source) and sets Hibernate's flush mode to MANUAL, so no dirty checking or snapshot overhead.

### 🟣 Q48. How do you route reads to a replica?
`AbstractRoutingDataSource` with a key chosen from `TransactionSynchronizationManager.isCurrentTransactionReadOnly()`, wrapped in a `LazyConnectionDataSourceProxy`. Watch for replication lag: read-your-own-writes flows must use the primary.

### 🔴 Q49. How do you design aggregates with JPA in a DDD style?
One repository per aggregate root, children only changed through the root, references to *other* aggregates by ID (not object associations), small aggregates, consistency inside one transaction per aggregate, and domain events for the rest.

### 🔴 Q50. A JPA service is slow under load. What's your investigation checklist?
Count queries per request (N+1), look at slow-query logs and `EXPLAIN` plans (missing indexes), connection-pool wait times, transaction length, flush or dirty-checking overhead (large persistence contexts), lock waits/deadlocks, the L2 cache hit rate and GC pressure from huge result sets. Fix the biggest item, measure, repeat.

---

### Quick revision
- All associations LAZY · N+1 → join fetch / entity graph / batch size / DTO
- `open-in-view=false` · `EnumType.STRING` · `@Version` for optimistic locking
- SEQUENCE + batch_size for bulk inserts · `readOnly = true` for queries
- Flyway + expand/contract for zero-downtime migrations
