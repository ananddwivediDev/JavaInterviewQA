# Java Interview Q&A — Basic to 15 Years (Java 17 · Spring Boot 3)

Interview preparation notes from fresher to architect level: **16 documents with 50 questions each (800 Q&As)**, plus **50 coding problems solved and tested on Java 17**. Every topic has 50 questions split by experience level, gives the short answer to *say* first and then the detail, and uses Java 17 code and Mermaid diagrams (these render in IntelliJ's Markdown preview, VS Code and GitHub).

| Level | Experience | Focus |
|---|---|---|
| 🟢 Basic | 0–2 yrs | Core concepts, syntax, SQL basics |
| 🔵 Intermediate | 3–6 yrs | Spring Boot, JPA, internals, clean code, testing |
| 🟣 Senior | 7–10 yrs | Concurrency, performance, security, distributed data |
| 🔴 Lead / Architect | 10–15+ yrs | System design, trade-offs, platforms, leadership |

## Documents

| # | Topic | Highlights |
|---|---|---|
| 00 | [⭐ Top 50 most-asked questions](docs/00-Top-50-Most-Asked-Questions.md) | The questions asked most often across tech companies, with crisp answers and links to the details. **Start here for last-day revision.** |
| 01 | [Core Java basics & OOP](docs/01-Core-Java-Basics-and-OOP.md) | JVM/JDK/JRE, OOP, equals/hashCode, records, sealed classes, Java 8→17 migration |
| 02 | [Strings, collections & generics](docs/02-Strings-Collections-Generics.md) | String pool, HashMap internals, ConcurrentHashMap, LRU, PECS, erasure |
| 03 | [Exceptions & Java 8→17 features](docs/03-Exceptions-Java8-to-17-Features.md) | Exception design, streams, Optional, java.time, HttpClient, Java 21 preview |
| 04 | [Multithreading & concurrency](docs/04-Multithreading-and-Concurrency.md) | JMM, volatile, locks, executors, CompletableFuture, deadlocks, virtual threads |
| 05 | [JVM, memory, GC & performance](docs/05-JVM-Memory-GC-Performance.md) | Memory areas, G1/ZGC, leaks, JIT, jcmd/JFR/MAT, containers |
| 06 | [Spring Core & Spring Boot 3](docs/06-Spring-Core-and-Spring-Boot.md) | DI, bean lifecycle, auto-config, @Transactional pitfalls, AOP, Boot 3 migration |
| 07 | [Spring Data JPA & Hibernate 6](docs/07-Spring-Data-JPA-Hibernate.md) | Entity states, N+1, fetch strategies, locking, caching, batching |
| 08 | [Spring Security 6, JWT & OAuth2](docs/08-Spring-Security-JWT-OAuth2.md) | Filter chain, SecurityFilterChain, JWT, OAuth2/OIDC flows, OWASP |
| 09 | [Databases, SQL & transactions](docs/09-Database-SQL-Transactions.md) | Joins, window functions, classic queries, indexes, isolation, scaling |
| 10 | [REST API & microservices](docs/10-REST-API-and-Microservices.md) | API design, idempotency, resilience, saga, outbox, Kafka, strangler fig |
| 11 | [Design patterns & SOLID](docs/11-Design-Patterns-and-SOLID.md) | GoF patterns in Java 17, Spring examples, hexagonal architecture |
| 12 | [System design](docs/12-System-Design-for-Java-Engineers.md) | Framework, URL shortener, rate limiter, checkout, scheduler, chat |
| 13 | [Testing](docs/13-Testing-JUnit5-Mockito.md) | JUnit 5, Mockito, test slices, Testcontainers, contract tests |
| 14 | [Coding round](docs/14-Coding-Round-Java17.md) | 50 most-asked problems, all solved and self-tested ([1–22](src/interview/CodingProblems.java), [23–50](src/interview/MoreCodingProblems.java)) |
| 15 | [Senior/lead/architect & behavioural](docs/15-Senior-Lead-Architect-and-Behavioral.md) | STAR stories, leadership scenarios, questions to ask |

## Study plans

| Your experience | Read first | Then |
|---|---|---|
| 0–2 yrs | 00, then 01, 02, 03, 09 (🟢), 14 (🟢) | 06 (🟢🔵), 13 (🟢) |
| 3–6 yrs | 01–03 (🔵), 06, 07, 09, 13, 14 | 04, 08, 10 |
| 7–10 yrs | 04, 05, 07 (🟣), 08, 10, 12 | 11, 14 (🟣), 15 |
| 10–15+ yrs | 12, 10 (🔴), 15, 11 (🔴) | The 🔴 section of every doc, plus 05 and 09 (🔴) |

## Run the coding solutions
```bash
javac -d out src/interview/*.java
java -cp out interview.CodingProblems       # problems 1–22  → 22 OK checks
java -cp out interview.MoreCodingProblems   # problems 23–50 → 28 OK checks
```
In IntelliJ: open either file and run `main`. Requires JDK 17+.
