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

### Quick revision
- SOLID with one example each · Strategy + Spring `List<Interface>` injection
- Enum singleton · Builder for optional params · Decorator = wrapping streams
- Proxy = Spring AOP · Template = JdbcTemplate · Chain = filters
- Hexagonal: dependencies point inwards · sealed + pattern matching replace Visitor
