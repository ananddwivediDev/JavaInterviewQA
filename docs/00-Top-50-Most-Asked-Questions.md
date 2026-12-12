# 00 · Top 50 Most-Asked Java Interview Questions

> These are the questions that come up again and again at product companies, service companies and big-tech Java interviews (Java 17 + Spring Boot 3 era). Each has a crisp answer to say out loud, plus a link to the full explanation.
> Use this file for **last-day revision**.

| Area | Questions |
|---|---|
| Core Java & OOP | Q1–Q10 |
| Collections | Q11–Q16 |
| Java 8–17 features | Q17–Q21 |
| Concurrency | Q22–Q27 |
| JVM & memory | Q28–Q31 |
| Spring Boot | Q32–Q37 |
| JPA / Hibernate | Q38–Q40 |
| Security | Q41–Q42 |
| SQL & DB | Q43–Q45 |
| Microservices & design | Q46–Q50 |

---

## Core Java & OOP

### Q1. Why is `String` immutable?
String-pool sharing, security (paths, URLs and class names can't change after a check), thread safety, and a cached `hashCode` for fast map keys. → [02 · Q1](02-Strings-Collections-Generics.md)

### Q2. `==` vs `equals()`?
`==` compares references (or primitive values); `equals()` compares content if the class overrides it. Compare wrappers and strings with `equals()`. → [01 · Q6](01-Core-Java-Basics-and-OOP.md)

### Q3. What is the `equals`/`hashCode` contract?
Equal objects must have equal hash codes; override both together or `HashMap`/`HashSet` break. Records generate both correctly. → [01 · Q11](01-Core-Java-Basics-and-OOP.md)

### Q4. Is Java pass-by-value or pass-by-reference?
Always pass-by-value; for objects the *reference* is copied, so mutations are visible but reassignment isn't. → [01 · Q3](01-Core-Java-Basics-and-OOP.md)

### Q5. Abstract class vs interface?
An abstract class has state, constructors and single inheritance. An interface is a contract with multiple inheritance, plus `default`/`static`/`private` methods but no instance state. → [01 · Q10](01-Core-Java-Basics-and-OOP.md)

### Q6. Overloading vs overriding?
Overloading = same name, different parameters, resolved at compile time. Overriding = same signature in a subclass, resolved at runtime. Static methods are hidden, not overridden. → [01 · Q5](01-Core-Java-Basics-and-OOP.md)

### Q7. How do you create an immutable class?
`final` class, `private final` fields, no setters, defensive copies of mutable inputs and outputs (`List.copyOf`) — or simply a record. → [01 · Q14](01-Core-Java-Basics-and-OOP.md)

### Q8. `final` vs `finally` vs `finalize`?
`final` blocks reassignment, overriding or extension. `finally` always runs after try/catch. `finalize` is deprecated — use try-with-resources or `Cleaner`. → [01 · Q7](01-Core-Java-Basics-and-OOP.md)

### Q9. Checked vs unchecked exceptions?
Checked exceptions must be caught or declared (recoverable: `IOException`). Unchecked ones extend `RuntimeException` (programming errors). Spring rolls back transactions only on unchecked exceptions by default. → [03 · Q1](03-Exceptions-Java8-to-17-Features.md)

### Q10. What are records and sealed classes (Java 17)?
Records: immutable data carriers with generated constructor, accessors, `equals`, `hashCode` and `toString`. Sealed classes: restrict which types may extend a type, which enables exhaustive pattern matching. → [01 · Q12–Q13](01-Core-Java-Basics-and-OOP.md)

## Collections

### Q11. How does `HashMap` work internally?
`hash(key)` → bucket index `(n-1) & hash` → a linked list that becomes a red-black tree at 8 entries (Java 8+); resizes at the 0.75 load factor; uses `equals` to match keys. → [02 · Q8](02-Strings-Collections-Generics.md)

### Q12. `HashMap` vs `ConcurrentHashMap` vs `Hashtable`?
HashMap isn't thread-safe and allows one null key. Hashtable locks everything (legacy). ConcurrentHashMap uses CAS + per-bin locks, has lock-free reads, and allows no nulls. → [02 · Q27, Q13](02-Strings-Collections-Generics.md)

### Q13. `ArrayList` vs `LinkedList`?
ArrayList: O(1) random access, cache-friendly — almost always better. LinkedList: O(1) insert at a known node but O(n) access; use `ArrayDeque` for queues. → [02 · Q6](02-Strings-Collections-Generics.md)

### Q14. Fail-fast vs fail-safe iterators?
Fail-fast (ArrayList, HashMap) throw `ConcurrentModificationException` on modification during iteration; fail-safe/weakly consistent (CopyOnWriteArrayList, ConcurrentHashMap) don't. Use `removeIf` or `Iterator.remove`. → [02 · Q10](02-Strings-Collections-Generics.md)

### Q15. `Comparable` vs `Comparator`?
`Comparable` = a single natural order inside the class (`compareTo`). `Comparator` = external, multiple orders, composable (`comparing().thenComparing()`). → [02 · Q9](02-Strings-Collections-Generics.md)

### Q16. How do you implement an LRU cache?
`LinkedHashMap` with `accessOrder = true` + override `removeEldestEntry`; for concurrency use Caffeine. → [02 · Q12](02-Strings-Collections-Generics.md)

## Java 8–17 features

### Q17. What are functional interfaces and lambdas?
An interface with one abstract method (`Function`, `Predicate`, `Supplier`, `Consumer`); a lambda is a short implementation of it. → [03 · Q7](03-Exceptions-Java8-to-17-Features.md)

### Q18. `map` vs `flatMap`?
`map` transforms 1→1; `flatMap` transforms 1→many and flattens (`List<List<T>>` → `Stream<T>`). → [03 · Q10](03-Exceptions-Java8-to-17-Features.md)

### Q19. Intermediate vs terminal operations, and lazy evaluation?
Intermediate operations (`filter`, `map`) are lazy and return streams; nothing runs until a terminal operation (`collect`, `toList`, `count`). → [03 · Q26](03-Exceptions-Java8-to-17-Features.md)

### Q20. How should `Optional` be used?
As a return type only; chain with `map`/`orElseThrow`. Don't use it for fields or parameters, and avoid calling `get()` without a check. `orElseGet` is lazy, `orElse` isn't. → [03 · Q11, Q37](03-Exceptions-Java8-to-17-Features.md)

### Q21. Java 8 → 17: what are the key new features?
`var`, `List.of`, `HttpClient`, the `String` helpers, switch expressions, text blocks, records, pattern-matching `instanceof`, sealed classes, helpful NPEs, `Stream.toList()`. → [01 · Q27](01-Core-Java-Basics-and-OOP.md)

## Concurrency

### Q22. `volatile` vs `synchronized` vs atomics?
`volatile` gives visibility only. `synchronized` gives mutual exclusion plus visibility. Atomics give lock-free atomic updates of a single variable via CAS. `count++` needs atomics or a lock. → [04 · Q6, Q7, Q9](04-Multithreading-and-Concurrency.md)

### Q23. What is a deadlock and how do you prevent it?
Threads wait on each other's locks in a cycle. Prevent it with global lock ordering, `tryLock` with a timeout, and fewer or shorter locks; detect it with `jstack`. → [04 · Q15](04-Multithreading-and-Concurrency.md)

### Q24. `Runnable` vs `Callable` vs `CompletableFuture`?
Runnable returns nothing. Callable returns a value and can throw. CompletableFuture is composable and async (`thenApply`, `thenCombine`, `exceptionally`, `orTimeout`). → [04 · Q24, Q12](04-Multithreading-and-Concurrency.md)

### Q25. How do you size a thread pool?
CPU-bound ≈ number of cores; I/O-bound ≈ cores × (1 + wait/compute). Always use bounded queues and a rejection policy, and a separate pool per dependency. → [04 · Q11](04-Multithreading-and-Concurrency.md)

### Q26. `wait()` vs `sleep()`?
`wait` releases the monitor and must be called inside `synchronized`, in a `while` loop. `sleep` keeps any locks it holds. → [04 · Q5, Q30](04-Multithreading-and-Concurrency.md)

### Q27. What are virtual threads?
JVM-managed lightweight threads (final in Java 21) for massive blocking-I/O concurrency; don't pool them; avoid pinning in `synchronized` blocks. → [04 · Q20](04-Multithreading-and-Concurrency.md)

## JVM & memory

### Q28. What are the JVM memory areas?
Heap (young/old), Metaspace, code cache — shared; stack, PC register, native stack — per thread. → [05 · Q1](05-JVM-Memory-GC-Performance.md)

### Q29. How does garbage collection work, and which GC would you choose?
It frees objects unreachable from GC roots; generational. G1 is the default and balanced; ZGC for sub-millisecond pauses on large heaps; Parallel for batch throughput. → [05 · Q4–Q6](05-JVM-Memory-GC-Performance.md)

### Q30. What causes memory leaks in Java?
Static collections, unbounded caches, `ThreadLocal` in pools, unclosed resources, unregistered listeners, mutable map keys. Diagnose with a heap dump in MAT. → [05 · Q8](05-JVM-Memory-GC-Performance.md)

### Q31. `OutOfMemoryError` vs `StackOverflowError`?
OOM: the heap/metaspace/native memory is exhausted. SOE: the thread stack is too deep (usually unbounded recursion). → [05 · Q2, Q9](05-JVM-Memory-GC-Performance.md)

## Spring Boot

### Q32. What are IoC and DI? Which injection type do you use?
The container creates and wires beans. Use constructor injection: final fields, explicit dependencies, easy tests. → [06 · Q1–Q2](06-Spring-Core-and-Spring-Boot.md)

### Q33. What does `@SpringBootApplication` do, and how does auto-configuration work?
`@Configuration` + `@EnableAutoConfiguration` + `@ComponentScan`. Auto-config classes are listed in `AutoConfiguration.imports` and guarded by `@ConditionalOn…`. → [06 · Q4, Q9](06-Spring-Core-and-Spring-Boot.md)

### Q34. What are the bean scopes and the bean lifecycle?
Scopes: singleton (default), prototype, request, session. Lifecycle: instantiate → inject → `@PostConstruct` → BeanPostProcessors (proxies) → use → `@PreDestroy`. → [06 · Q6, Q8](06-Spring-Core-and-Spring-Boot.md)

### Q35. How does `@Transactional` work, and when does it fail?
A proxy opens and commits the transaction. It fails on self-invocation, non-public/final methods, checked exceptions (no rollback by default) and swallowed exceptions. → [06 · Q16](06-Spring-Core-and-Spring-Boot.md)

### Q36. How do you handle exceptions globally?
`@RestControllerAdvice` + `@ExceptionHandler` returning `ProblemDetail` (RFC 7807). → [06 · Q13](06-Spring-Core-and-Spring-Boot.md)

### Q37. `@Component` vs `@Service` vs `@Repository` vs `@Bean`?
The stereotypes are detected by scanning (`@Repository` adds exception translation). `@Bean` methods in `@Configuration` are for third-party classes or custom creation. → [06 · Q3, Q26](06-Spring-Core-and-Spring-Boot.md)

## JPA / Hibernate

### Q38. What is the N+1 problem and how do you fix it?
1 query for parents + N for children. Fix with `JOIN FETCH`, `@EntityGraph`, batch fetching, or DTO projections. → [07 · Q6](07-Spring-Data-JPA-Hibernate.md)

### Q39. Lazy vs eager loading?
Make all associations LAZY (`@ManyToOne` is EAGER by default) and fetch per use case; disable open-in-view. → [07 · Q5, Q7](07-Spring-Data-JPA-Hibernate.md)

### Q40. Optimistic vs pessimistic locking?
Optimistic: `@Version` → conflict exception, retry (low contention). Pessimistic: `SELECT … FOR UPDATE` (hot rows, short transactions). → [07 · Q13](07-Spring-Data-JPA-Hibernate.md)

## Security

### Q41. How does Spring Security work?
A filter chain → `AuthenticationManager` → provider → `SecurityContext`; authorisation via `authorizeHttpRequests` and `@PreAuthorize`. In Security 6 you configure it with a `SecurityFilterChain` bean. → [08 · Q2, Q4](08-Spring-Security-JWT-OAuth2.md)

### Q42. How does JWT authentication work? JWT vs session?
The server signs claims (RS256); the client sends a Bearer token; the API validates signature, `exp`, `iss` and `aud` statelessly. Sessions are server-side and easy to revoke; JWTs scale easily but are hard to revoke, so keep them short-lived. → [08 · Q5–Q7](08-Spring-Security-JWT-OAuth2.md)

## SQL & database

### Q43. Find the Nth highest salary (and per department)
`DENSE_RANK() OVER (PARTITION BY dept ORDER BY salary DESC)` then filter `rnk = N`; or `ORDER BY salary DESC OFFSET N-1 LIMIT 1` over distinct salaries. → [09 · Q7](09-Database-SQL-Transactions.md)

### Q44. How do indexes work, and when aren't they used?
A B-tree gives O(log n) lookup. Composite indexes follow the left-most prefix rule. They're skipped with functions on the column, a leading `%` wildcard, type casts or low selectivity. → [09 · Q14–Q17](09-Database-SQL-Transactions.md)

### Q45. What are ACID and the isolation levels?
Atomicity, Consistency, Isolation, Durability. Levels: Read Uncommitted → Read Committed (Postgres default) → Repeatable Read (MySQL default) → Serializable, trading anomalies against concurrency. → [09 · Q20–Q21](09-Database-SQL-Transactions.md)

## Microservices & design

### Q46. Monolith vs microservices — when would you choose each?
Start with a modular monolith; move to microservices when independent scaling, deployment and team autonomy justify the operational complexity. → [10 · Q10, Q48](10-REST-API-and-Microservices.md)

### Q47. How do you handle a transaction spanning multiple services?
A saga (choreography or orchestration) with compensating actions + a transactional outbox + idempotent consumers; no 2PC. → [10 · Q15–Q16](10-REST-API-and-Microservices.md)

### Q48. What is a circuit breaker, and which resilience patterns do you use?
Closed → open after failures → half-open trial. Combine with timeouts, retries with back-off and jitter, bulkheads and fallbacks (Resilience4j). → [10 · Q14](10-REST-API-and-Microservices.md)

### Q49. Explain SOLID with examples
SRP: one reason to change. OCP: Strategy beans. LSP: don't break the base contract. ISP: small interfaces. DIP: depend on interfaces and inject implementations. → [11 · SOLID](11-Design-Patterns-and-SOLID.md)

### Q50. Design a URL shortener / rate limiter (the most common design question)
Shortener: Base62 of unique IDs, cache-aside Redis, KV store, 302 redirects, async analytics. Rate limiter: a token bucket in Redis at the gateway, returning `429` + `Retry-After`. → [12 · Design 1–2](12-System-Design-for-Java-Engineers.md)

---

### Most-asked coding problems (practise these first)
Reverse a string · palindrome · anagram · first non-repeated char · Two Sum · longest substring without repeats · valid parentheses · merge intervals · LRU cache · reverse linked list · detect cycle · top K frequent · binary search · odd/even printing with two threads · producer–consumer · second-highest salary with streams. → [14 · Coding round](14-Coding-Round-Java17.md)
