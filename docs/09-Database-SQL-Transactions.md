# 09 · Databases, SQL, Indexing & Transactions

> 🟢 Basic · 🔵 Intermediate · 🟣 Senior · 🔴 Lead/Architect
> Examples use PostgreSQL syntax unless stated; most also work in MySQL 8.

Sample schema used below:
```mermaid
erDiagram
    DEPARTMENT ||--o{ EMPLOYEE : has
    EMPLOYEE ||--o{ EMPLOYEE : manages
    CUSTOMER ||--o{ ORDERS : places
    ORDERS ||--|{ ORDER_LINE : contains
    PRODUCT ||--o{ ORDER_LINE : "sold in"
    EMPLOYEE { int id PK
               string name
               int dept_id FK
               int manager_id FK
               numeric salary
               date hired_on }
    DEPARTMENT { int id PK
                 string name }
    ORDERS { bigint id PK
             int customer_id FK
             timestamp created_at
             string status }
    ORDER_LINE { bigint order_id FK
                 int product_id FK
                 int qty
                 numeric price }
```

---

## 🟢 Basic

### Q1. SQL command types
DDL (`CREATE`, `ALTER`, `DROP`, `TRUNCATE`) · DML (`INSERT`, `UPDATE`, `DELETE`, `MERGE`) · DQL (`SELECT`) · DCL (`GRANT`, `REVOKE`) · TCL (`COMMIT`, `ROLLBACK`, `SAVEPOINT`).

### Q2. `DELETE` vs `TRUNCATE` vs `DROP`
| | DELETE | TRUNCATE | DROP |
|---|---|---|---|
| WHERE clause | ✅ | ❌ | ❌ |
| Fires triggers | ✅ | ❌ | ❌ |
| Speed | Slow (row by row, logged) | Fast (deallocates) | Fast |
| Rollback | ✅ | ✅ in Postgres, ❌ in MySQL (implicit commit) | Postgres ✅ / MySQL ❌ |
| Keeps table | ✅ | ✅ | ❌ |

### Q3. Joins
```mermaid
flowchart LR
    I["INNER JOIN<br/>only matching rows"]
    L["LEFT JOIN<br/>all left + matches (NULLs)"]
    R["RIGHT JOIN<br/>all right + matches"]
    F["FULL OUTER JOIN<br/>everything"]
    C["CROSS JOIN<br/>cartesian product"]
    S["SELF JOIN<br/>table joined to itself"]
```
```sql
-- employees with their manager's name (self join)
SELECT e.name AS employee, m.name AS manager
FROM employee e LEFT JOIN employee m ON e.manager_id = m.id;
```

### Q4. `WHERE` vs `HAVING`
`WHERE` filters rows **before** grouping; `HAVING` filters groups **after** aggregation.
```sql
SELECT dept_id, AVG(salary) AS avg_sal
FROM employee
WHERE hired_on >= DATE '2020-01-01'
GROUP BY dept_id
HAVING AVG(salary) > 80000;
```
Logical order: `FROM → JOIN → WHERE → GROUP BY → HAVING → SELECT → DISTINCT → ORDER BY → LIMIT`.

### Q5. Primary key, unique key, foreign key
- PK: unique and not null, one per table.
- UNIQUE: allows NULL (one in MySQL, several in Postgres), many per table.
- FK: referential integrity, with `ON DELETE CASCADE / SET NULL / RESTRICT`.

### Q6. Normalisation
- **1NF:** atomic values, no repeating groups.
- **2NF:** 1NF, and no partial dependency on part of a composite key.
- **3NF:** 2NF, and no transitive dependency (non-key → non-key).
- **BCNF:** every determinant is a candidate key.

**Denormalise** deliberately for read performance (reporting tables, cached counts), and document the reason.

---

## 🔵 Intermediate — classic SQL questions

### Q7. Nth highest salary
```sql
-- 2nd highest (handles ties)
SELECT DISTINCT salary FROM employee ORDER BY salary DESC OFFSET 1 LIMIT 1;

-- Nth highest per department with window functions
SELECT * FROM (
  SELECT e.*, DENSE_RANK() OVER (PARTITION BY dept_id ORDER BY salary DESC) AS rnk
  FROM employee e
) t WHERE rnk = 2;
```
`ROW_NUMBER` = 1,2,3,4 · `RANK` = 1,2,2,4 · `DENSE_RANK` = 1,2,2,3.

### Q8. Find duplicates and delete them, keeping one
```sql
SELECT email, COUNT(*) FROM customer GROUP BY email HAVING COUNT(*) > 1;

DELETE FROM customer c
USING (SELECT id, ROW_NUMBER() OVER (PARTITION BY email ORDER BY id) rn FROM customer) d
WHERE c.id = d.id AND d.rn > 1;
```

### Q9. Employees earning more than their manager
```sql
SELECT e.name FROM employee e JOIN employee m ON e.manager_id = m.id WHERE e.salary > m.salary;
```

### Q10. Department with the highest total salary
```sql
SELECT d.name, SUM(e.salary) total
FROM employee e JOIN department d ON d.id = e.dept_id
GROUP BY d.name ORDER BY total DESC LIMIT 1;
```

### Q11. Running total and month-over-month growth
```sql
SELECT month, revenue,
       SUM(revenue) OVER (ORDER BY month) AS running_total,
       revenue - LAG(revenue) OVER (ORDER BY month) AS mom_change
FROM monthly_revenue;
```

### Q12. Customers with no orders (anti-join)
```sql
SELECT c.* FROM customer c
WHERE NOT EXISTS (SELECT 1 FROM orders o WHERE o.customer_id = c.id);
-- Avoid NOT IN when the subquery can return NULL: it returns no rows at all
```

### Q13. Recursive CTE – org chart
```sql
WITH RECURSIVE chain AS (
  SELECT id, name, manager_id, 1 AS lvl FROM employee WHERE manager_id IS NULL
  UNION ALL
  SELECT e.id, e.name, e.manager_id, c.lvl + 1
  FROM employee e JOIN chain c ON e.manager_id = c.id
)
SELECT * FROM chain ORDER BY lvl;
```

---

## 🔵 Indexes

### Q14. How does a B-tree index work?
A balanced tree with sorted keys. Leaf pages point to rows (or contain them, in a clustered index). Lookup, range and ORDER BY are O(log n).
```mermaid
flowchart TB
    R["Root: 50 | 100"] --> A["10 | 30"]
    R --> B["70 | 90"]
    R --> C["120 | 150"]
    A --> L1[leaf: 1..29 → rows]
    A --> L2[leaf: 30..49 → rows]
    B --> L3[leaf: 50..89 → rows]
```

### Q15. Clustered vs non-clustered
- **Clustered:** the table *is* the index, sorted by the key. MySQL InnoDB clusters on the PK. SQL Server can choose. Postgres has heap tables (`CLUSTER` is a one-time operation).
- **Secondary / non-clustered:** a separate structure pointing to rows. In InnoDB it stores the PK, so lookups need a second step.

### Q16. Composite index and the left-most prefix rule
`INDEX (customer_id, status, created_at)` serves:
- ✅ `WHERE customer_id = ?`
- ✅ `WHERE customer_id = ? AND status = ?`
- ✅ `WHERE customer_id = ? AND status = ? ORDER BY created_at`
- ❌ `WHERE status = ?` (skips the first column)

Order the columns: **equality filters first, then range/sort**.

### Q17. When is an index *not* used?
- A function on the column (`WHERE LOWER(email) = ?` → create an expression index).
- Leading wildcard `LIKE '%abc'`.
- An implicit type cast (varchar column compared with a number).
- Low selectivity (the optimiser prefers a seq scan).
- `OR` across different columns (sometimes).
- Stale statistics → `ANALYZE`.

### Q18. Covering index
The index contains every column the query needs, so the table is never touched ("Index Only Scan"):
`CREATE INDEX idx_o ON orders (customer_id, created_at) INCLUDE (status, total);`

### Q19. Reading an execution plan
`EXPLAIN (ANALYZE, BUFFERS) SELECT …` — look for Seq Scan on big tables, a big gap between estimated and actual rows (stale stats), Nested Loop over large sets, Sort spilling to disk, and high buffer reads.

---

## 🟣 Senior — transactions & concurrency

### Q20. ACID
**A**tomicity (all or nothing, via undo log) · **C**onsistency (constraints hold) · **I**solation (concurrent transactions don't interfere) · **D**urability (committed = on disk, via WAL/redo log).

### Q21. Isolation levels and anomalies
| Level | Dirty read | Non-repeatable read | Phantom | Notes |
|---|---|---|---|---|
| Read Uncommitted | ✅ | ✅ | ✅ | Postgres treats it as RC |
| **Read Committed** | ❌ | ✅ | ✅ | Postgres/Oracle default |
| **Repeatable Read** | ❌ | ❌ | ✅ (std) | MySQL default; gap locks stop most phantoms; Postgres RR = snapshot isolation |
| Serializable | ❌ | ❌ | ❌ | Postgres SSI may abort → retry |

Also: **lost update** and **write skew** (two doctors both go off call). Prevent them with `SELECT … FOR UPDATE`, optimistic versions, or SERIALIZABLE.

### Q22. MVCC
Readers see a snapshot, so **readers don't block writers and writers don't block readers**. Postgres keeps old row versions in the table (needs VACUUM). MySQL/Oracle keep them in undo logs.

### Q23. Deadlocks in the database
Two transactions lock rows in opposite order. The DB detects it and kills one (`40P01` in Postgres, `1213` in MySQL). **Prevent:** consistent lock order, short transactions, index the FK columns (avoids wide locks), and retry on deadlock errors.

### Q24. Connection pooling (HikariCP)
Pool size isn't "bigger is better". A starting point is `connections ≈ (cores × 2) + effective spindles` **per DB**, shared across *all* app instances. 20 pods × 50 connections = 1000 → the DB falls over. Set `maximumPoolSize`, `connectionTimeout` (fail fast) and `maxLifetime` (below the DB/firewall idle timeout). Use PgBouncer for many small services.

---

## 🔴 Lead / Architect

### Q25. SQL vs NoSQL — how to decide
| Need | Choose |
|---|---|
| Relationships, transactions, ad-hoc queries | PostgreSQL / MySQL |
| Flexible documents, per-aggregate reads | MongoDB |
| Huge write throughput, known access patterns, multi-region | Cassandra / DynamoDB |
| Cache, sessions, rate limits, leaderboards | Redis |
| Full-text search, logs | Elasticsearch / OpenSearch |
| Relationship traversal | Neo4j |
| Time series | TimescaleDB / InfluxDB |

**Say:** "Default to Postgres; add a specialised store when a measured need appears (polyglot persistence)."

### Q26. CAP and PACELC
During a **P**artition you choose **C**onsistency or **A**vailability. **E**lse (normal operation) you trade **L**atency against **C**onsistency. Example: DynamoDB/Cassandra are tunable AP/EL; Spanner/CockroachDB are CP/EC.

### Q27. Scaling a relational database
1. Fix queries and indexes first (most wins come from here).
2. Caching (Redis) for hot reads.
3. **Read replicas** (watch replication lag; read-your-writes problems).
4. Vertical scaling.
5. **Partitioning** (by range/date within one DB).
6. **Sharding** (by tenant/customer key) — high complexity: cross-shard queries, rebalancing, global IDs. Consider Citus or Vitess.

### Q28. Data consistency across microservices
No distributed 2PC. Use:
- **Saga** (choreography with events, or orchestration with Temporal/Camunda) plus compensating actions.
- **Transactional outbox:** write the event to an `outbox` table in the same local transaction → CDC with Debezium → Kafka.
- **Idempotent consumers** (store processed message IDs).
- Accept **eventual consistency** and design the UX for it.

### Q29. Zero-downtime schema change on a 500M-row table
Online tooling (gh-ost/pt-osc for MySQL; in Postgres `ADD COLUMN` without a volatile default is instant) · `CREATE INDEX CONCURRENTLY` · backfill in batches with throttling · expand/contract across releases · feature flags · a rehearsed rollback · monitoring of replication lag and lock waits.

---

### Quick revision
- WHERE before GROUP BY, HAVING after · window functions for top-N per group
- Composite index: equality first, then range · avoid functions on indexed columns
- RC (Postgres) vs RR (MySQL) defaults · MVCC · lost update → lock or version
- Microservices: outbox + saga + idempotency, not 2PC
