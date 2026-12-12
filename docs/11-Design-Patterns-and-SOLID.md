# 11 · SOLID, Clean Code & Design Patterns (Java 17)

> 🟢 Basic · 🔵 Intermediate · 🟣 Senior · 🔴 Lead/Architect

---

## SOLID 🟢🔵

| Principle | One line | Smell when violated |
|---|---|---|
| **S**ingle Responsibility | One reason to change | God classes, 2000-line services |
| **O**pen/Closed | Extend without modifying | Growing `if/else` on type |
| **L**iskov Substitution | Subtypes must honour the base contract | `UnsupportedOperationException` overrides |
| **I**nterface Segregation | Small, focused interfaces | Implementers with empty methods |
| **D**ependency Inversion | Depend on abstractions | `new` concrete deps inside business logic |

### OCP + Strategy example (Spring)
```java
public interface DiscountPolicy { boolean supports(CustomerType t); BigDecimal apply(BigDecimal amount); }

@Component class GoldDiscount implements DiscountPolicy {
    public boolean supports(CustomerType t) { return t == CustomerType.GOLD; }
    public BigDecimal apply(BigDecimal a) { return a.multiply(new BigDecimal("0.80")); }
}
@Component class RegularDiscount implements DiscountPolicy {
    public boolean supports(CustomerType t) { return t == CustomerType.REGULAR; }
    public BigDecimal apply(BigDecimal a) { return a; }
}

@Service
class PricingService {
    private final List<DiscountPolicy> policies;          // Spring injects all implementations
    PricingService(List<DiscountPolicy> policies) { this.policies = policies; }
    BigDecimal price(CustomerType t, BigDecimal amount) {
        return policies.stream().filter(p -> p.supports(t)).findFirst()
            .orElseThrow().apply(amount);                 // new type = new class, no edits here
    }
}
```

---

## Creational patterns

### 🟢 Q1. Singleton — best ways
```java
public enum AppClock { INSTANCE; public Instant now() { return Instant.now(); } } // serialization & reflection safe

public final class Holder {                    // lazy, thread-safe via class-init guarantees
    private Holder() {}
    private static class Lazy { static final Holder INSTANCE = new Holder(); }
    public static Holder get() { return Lazy.INSTANCE; }
}
```
In Spring, beans are singletons by default, so you rarely hand-write one. Hand-written singletons are global state and hurt testability.

### 🟢 Q2. Builder
```java
public final class HttpRequestSpec {
    private final String url; private final Duration timeout; private final Map<String, String> headers;
    private HttpRequestSpec(Builder b) { url = b.url; timeout = b.timeout; headers = Map.copyOf(b.headers); }
    public static Builder builder(String url) { return new Builder(url); }
    public static final class Builder {
        private final String url; private Duration timeout = Duration.ofSeconds(5); private final Map<String, String> headers = new HashMap<>();
        private Builder(String url) { this.url = Objects.requireNonNull(url); }
        public Builder timeout(Duration t) { this.timeout = t; return this; }
        public Builder header(String k, String v) { headers.put(k, v); return this; }
        public HttpRequestSpec build() { return new HttpRequestSpec(this); }
    }
}
```
Use it for many optional parameters and immutable results. Records with few fields don't need one.

### 🔵 Q3. Factory Method vs Abstract Factory
- **Factory method:** a method decides which subclass to create (`List.of`, `Executors.newFixedThreadPool`, `Calendar.getInstance`).
- **Abstract factory:** creates *families* of related objects (UI widgets per OS, `DocumentBuilderFactory`).

### 🔵 Q4. Prototype
Copy an existing configured object instead of building from scratch: copy constructors, or Spring's `prototype` scope.

---

## Structural patterns

### 🔵 Q5. Adapter
Makes an incompatible interface fit: `Arrays.asList`, `InputStreamReader` (bytes → chars), wrapping a legacy SOAP client behind your `PaymentGateway` interface.

### 🔵 Q6. Decorator
Adds behaviour by wrapping: `BufferedInputStream(new FileInputStream(f))`, `Collections.synchronizedList`.
```java
interface Notifier { void send(String msg); }
record EmailNotifier() implements Notifier { public void send(String m) { System.out.println("email " + m); } }
record SmsDecorator(Notifier inner) implements Notifier {
    public void send(String m) { inner.send(m); System.out.println("sms " + m); }
}
new SmsDecorator(new EmailNotifier()).send("Order shipped");
```

### 🔵 Q7. Proxy
A stand-in that controls access: Spring AOP (`@Transactional`, `@Cacheable`), Hibernate lazy-loading proxies, remote stubs.

### 🔵 Q8. Facade
A simple front for a complex subsystem: an `OrderFacade` calling inventory, payment and shipping, or `JdbcTemplate` over raw JDBC.

### 🟣 Q9. Composite & Flyweight
- **Composite:** a tree where leaf and group share an interface (file system, UI components, org chart).
- **Flyweight:** share immutable intrinsic state (`Integer.valueOf` cache, the String pool).

---

## Behavioural patterns

### 🔵 Q10. Strategy
Interchangeable algorithms behind one interface (see the OCP example). In Java 17 a lambda is often enough: `Comparator`, `Function<Order, BigDecimal>`.

### 🔵 Q11. Observer
Publish/subscribe: Spring `ApplicationEventPublisher` + `@EventListener`, Kafka, the reactive `Flow` API (Java 9).

### 🔵 Q12. Template Method
The base class fixes the algorithm skeleton; subclasses fill in steps: `JdbcTemplate`, `AbstractController`, `HttpServlet.service()`. A modern alternative is passing lambdas (composition).

### 🔵 Q13. Chain of Responsibility
Pass a request along handlers until one handles it: servlet filters, Spring Security's filter chain, logging handlers.

### 🟣 Q14. Command, State, Visitor
- **Command:** a request as an object (`Runnable` in a queue, undo stacks, job schedulers).
- **State:** behaviour changes with state (an order state machine; Spring Statemachine). A sealed interface for states works well.
- **Visitor:** operations over a fixed type hierarchy. In Java 17+, **sealed types + pattern matching** often replace Visitor.

---

## 🟣 Enterprise & microservice patterns

| Pattern | Problem it solves |
|---|---|
| Repository | Abstract persistence (Spring Data) |
| Unit of Work | Track changes, commit once (JPA persistence context) |
| DTO / Mapper | Decouple the API from the domain (MapStruct, records) |
| Specification | Composable query criteria (`Specification<T>`) |
| CQRS | Separate write model from read model |
| Event Sourcing | Store events as the source of truth |
| Saga, Outbox | Distributed consistency |
| Circuit Breaker, Bulkhead | Resilience |
| Strangler Fig | Incremental migration |
| BFF | Per-client API layer |
| Sidecar / Ambassador | Cross-cutting concerns outside the app |

---

## 🔴 Lead / Architect

### Q15. Hexagonal (ports & adapters) / clean architecture
```mermaid
flowchart LR
    subgraph Adapters_In["Inbound adapters"]
      REST[REST Controller]
      KC[Kafka Consumer]
    end
    subgraph Core["Domain core (no framework imports)"]
      UC[Use cases / application services]
      DM[Domain model<br/>entities, value objects, rules]
      PO[(Ports: interfaces)]
    end
    subgraph Adapters_Out["Outbound adapters"]
      JPA[JPA Repository]
      HTTP[Payment HTTP client]
      PUB[Kafka Publisher]
    end
    REST --> UC
    KC --> UC
    UC --> DM
    UC --> PO
    PO -.implemented by.-> JPA
    PO -.implemented by.-> HTTP
    PO -.implemented by.-> PUB
```
Dependencies point **inwards**. The domain is testable without Spring, a DB or Kafka. Enforce it with ArchUnit.

### Q16. When patterns hurt
Over-abstraction (a factory for one class), interfaces with a single implementation "just in case", deep inheritance trees, and pattern names used as a substitute for clear code. **Say:** "I reach for a pattern when the variation actually exists, not when it might."

### Q17. Code-quality practices you drive as a lead
PR guidelines with a small batch size, pairing on tricky changes, a written definition of done, a static-analysis gate, measured test coverage on critical paths (mutation testing with PIT), a tech-debt register with time budgeted each sprint, ADRs, and blameless post-mortems that feed back into standards.


---

## More frequently asked questions (Q18–Q50)

### 🟢 Q18. What is a design pattern?
A named, reusable solution to a recurring design problem. The GoF book groups 23 patterns as creational (object creation), structural (composition) and behavioural (interaction).

### 🟢 Q19. Explain SRP with an example
A `ReportService` that queries data, formats a PDF *and* emails it has three reasons to change. Split it into `ReportQuery`, `PdfRenderer` and `ReportMailer`.

### 🟢 Q20. Explain DIP with Spring
High-level `OrderService` depends on the `PaymentGateway` interface, not on `StripeClient`. Spring injects the implementation, so tests inject a fake.

### 🟢 Q21. Explain ISP with an example
Instead of one `Worker { work(); eat(); }` that robots must implement with an empty `eat()`, split it into `Workable` and `Feedable`. In Spring Data, extend only the repository interface you need.

### 🟢 Q22. What are DRY, KISS and YAGNI?
**DRY:** one source of truth for each piece of knowledge (not "never repeat a line"). **KISS:** keep it simple. **YAGNI:** don't build features until they're needed.

### 🟢 Q23. What is coupling and cohesion?
Coupling = how much modules depend on each other (aim low). Cohesion = how related the responsibilities within a module are (aim high).

### 🟢 Q24. Which patterns are used in the JDK?
Builder (`StringBuilder`, `HttpClient.newBuilder`), Factory (`List.of`, `Executors`), Singleton (`Runtime.getRuntime`), Decorator (I/O streams), Adapter (`Arrays.asList`), Iterator, Observer (`Flow`), Strategy (`Comparator`), Template (`AbstractList`), Proxy (`java.lang.reflect.Proxy`).

### 🟢 Q25. Which patterns are used in Spring?
Singleton and Prototype (bean scopes), Factory (`BeanFactory`, `FactoryBean`), Proxy (AOP, transactions), Template (`JdbcTemplate`, `RestTemplate`, `KafkaTemplate`), Observer (events), Front Controller (`DispatcherServlet`), Strategy (`HandlerMapping`, `PasswordEncoder`), Chain of Responsibility (security filters), Adapter (`HandlerAdapter`).

### 🔵 Q26. Why is Singleton often called an anti-pattern?
Hidden global state, hard to mock, hidden dependencies, and concurrency issues. DI containers give you single instances without those problems.

### 🔵 Q27. How do you break a singleton, and how do you protect it?
Reflection (calling the private constructor), serialization (a new instance on deserialize), cloning, and multiple class loaders. Protection: the **enum singleton** handles reflection and serialization; otherwise throw in the constructor if an instance exists and implement `readResolve`.

### 🔵 Q28. Factory vs Builder vs Prototype — how do you choose?
Factory: decide *which* type to create. Builder: build *one* complex object step by step. Prototype: copy an existing configured instance.

### 🔵 Q29. Adapter vs Decorator vs Proxy
All three wrap an object. **Adapter** changes the interface, **Decorator** adds behaviour with the same interface, **Proxy** controls access with the same interface (lazy loading, security, remote calls).

### 🔵 Q30. Observer in modern Java/Spring
```java
public record OrderPlaced(long orderId) {}
@Service class OrderService { private final ApplicationEventPublisher events;
    OrderService(ApplicationEventPublisher e) { events = e; }
    void place(long id) { /* save */ events.publishEvent(new OrderPlaced(id)); } }
@Component class EmailListener { @EventListener void on(OrderPlaced e) { /* send email */ } }
```

### 🔵 Q31. Implement the State pattern with sealed types
```java
sealed interface OrderState permits New, Paid, Shipped, Cancelled {}
record New() implements OrderState {}
record Paid(String txId) implements OrderState {}
record Shipped(String tracking) implements OrderState {}
record Cancelled(String reason) implements OrderState {}

static OrderState pay(OrderState s, String tx) {
    if (s instanceof New) return new Paid(tx);
    throw new IllegalStateException("Cannot pay in state " + s);
}
```

### 🔵 Q32. What is the Null Object pattern?
Return a do-nothing implementation instead of null (`NoOpNotifier`, `Collections.emptyList()`), so callers don't need null checks. `Optional` serves a similar purpose for return values.

### 🔵 Q33. What is the Specification pattern?
Business rules as composable predicates: `isActive().and(isPremium())`. Spring Data JPA `Specification<T>` turns them into SQL criteria.

### 🔵 Q34. What is the Repository pattern vs DAO?
A DAO is table-oriented CRUD. A Repository is a collection-like abstraction of domain aggregates (`orders.findOverdue()`) in domain language. Spring Data blends both.

### 🔵 Q35. What is dependency injection vs service locator?
DI pushes dependencies in (visible in the constructor). A service locator lets code pull them from a registry (hidden dependencies, harder tests). Prefer DI.

### 🟣 Q36. What is the Mediator pattern? Where would you use it?
Objects communicate through a mediator instead of with each other, which reduces many-to-many coupling. Examples: a chat room, UI form coordination, command/query buses in CQRS (an in-process mediator).

### 🟣 Q37. What is the Memento pattern?
Capture and restore an object's state without exposing internals — undo/redo, editor snapshots, saga checkpoints. Records make good mementos.

### 🟣 Q38. Template Method vs Strategy
Template uses inheritance (fixed skeleton, overridden steps). Strategy uses composition (the whole algorithm is swappable). Prefer Strategy plus lambdas in modern Java.

### 🟣 Q39. What is the Anti-Corruption Layer?
A translation layer (adapters plus mappers) between your domain and a legacy or external model, so their concepts don't leak into your code. Essential in strangler-fig migrations.

### 🟣 Q40. Explain Value Object vs Entity (DDD)
An entity has an identity that persists through changes (`Customer#42`). A value object is defined only by its values, immutable and replaceable (`Money`, `Address`) — a record in Java.

### 🟣 Q41. What is an Aggregate and an Aggregate Root?
A consistency boundary: a cluster of entities and value objects changed together in one transaction, accessed only through the root (`Order` → `OrderLine`). Other aggregates reference it by ID.

### 🟣 Q42. What are Domain Events?
Facts that happened in the domain (`OrderPlaced`), raised by aggregates and handled in-process or published (through an outbox) to other services. They decouple side effects from the core logic.

### 🟣 Q43. Layered vs hexagonal vs clean architecture
Layered: controller → service → repository (simple, but the domain often depends on persistence). Hexagonal/clean: the domain in the centre, depending on ports (interfaces), with infrastructure plugged in through adapters — more testable, more structure.

### 🟣 Q44. What are code smells you refactor first?
Long methods, large classes, duplicated logic, feature envy, primitive obsession (`String email` everywhere — use a value object), shotgun surgery, long parameter lists, flag arguments and deep nesting.

### 🟣 Q45. How do you refactor safely in a legacy codebase?
Characterisation tests first (capture current behaviour), small steps with the IDE's automated refactorings, the strangler approach inside the code (branch by abstraction), feature flags, and continuous merging. Never mix refactoring with behaviour changes in one PR.

### 🟣 Q46. What is "Tell, Don't Ask"?
Ask the object to do the work rather than pulling its data and deciding outside: `account.withdraw(amount)` instead of `if (account.getBalance() >= amount) account.setBalance(...)`. It keeps rules inside the object.

### 🟣 Q47. What is the Law of Demeter?
Talk only to immediate collaborators: avoid `order.getCustomer().getAddress().getCity()` chains, which couple you to the whole structure. Add an intention method like `order.shippingCity()`.

### 🔴 Q48. How do you introduce architecture standards without slowing teams?
Few, clear principles; reference implementations; ArchUnit rules in CI; ADR templates; design reviews only for significant changes; office hours instead of gates; and measuring outcomes (incidents, lead time) rather than compliance.

### 🔴 Q49. What is a modular monolith and how do you enforce modules?
One deployable split into modules by bounded context, each with a public API and private internals. Enforce it with separate build modules or Spring Modulith (which verifies module dependencies and supports module events), and with ArchUnit. Modules can be extracted into services later.

### 🔴 Q50. How do you decide between event-driven and request/response for a new integration?
Request/response when the caller needs an immediate answer and strong consistency (pricing, auth). Events when the producer shouldn't care who reacts, the work can be async, consumers may multiply, or you need decoupling and replay. Many flows combine both: a command via API, then notifications via events.

---

### Quick revision
- SOLID with one example each · Strategy + Spring `List<Interface>` injection
- Enum singleton · Builder for optional params · Decorator = wrapping streams
- Proxy = Spring AOP · Template = JdbcTemplate · Chain = filters
- Hexagonal: dependencies point inwards · sealed + pattern matching replace Visitor
