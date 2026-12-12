# 06 · Spring Core & Spring Boot 3 (Java 17)

> 🟢 Basic · 🔵 Intermediate · 🟣 Senior · 🔴 Lead/Architect
> Spring Boot 3.x = Spring Framework 6 · Java 17 minimum · `jakarta.*` packages (not `javax.*`)

---

## 🟢 Basic

### Q1. What are IoC and Dependency Injection?
**Inversion of Control:** the framework creates and wires objects, not your code. **DI** is how: dependencies are *given* to a class instead of being constructed inside it. This gives loose coupling and easy testing with mocks.

### Q2. Types of injection — which one do you use?
```java
@Service
public class OrderService {
    private final PaymentClient payment;          // final = immutable, required
    private final OrderRepository repo;

    public OrderService(PaymentClient payment, OrderRepository repo) { // constructor injection
        this.payment = payment;                                          // @Autowired optional (single ctor)
        this.repo = repo;
    }
}
```
**Say:** "Constructor injection: required deps are explicit, fields are final, it's testable without Spring, and circular deps fail fast." Setter injection is for optional deps; avoid field injection.

### Q3. Stereotype annotations
`@Component` (generic) · `@Service` (business logic) · `@Repository` (DAO + exception translation) · `@Controller`/`@RestController` (web) · `@Configuration` (bean definitions with `@Bean`).

### Q4. What does `@SpringBootApplication` do?
`@Configuration` + `@EnableAutoConfiguration` + `@ComponentScan` (of the package and its sub-packages).

### Q5. Spring Boot vs Spring
Boot adds **auto-configuration**, **starter** dependencies, an **embedded server** (Tomcat/Jetty/Undertow), **Actuator** and externalised config, all with opinionated defaults. Spring is the underlying framework.

### Q6. Bean scopes
| Scope | Instances |
|---|---|
| `singleton` (default) | One per container |
| `prototype` | New on every injection/lookup |
| `request` | One per HTTP request |
| `session` | One per HTTP session |
| `application` | One per ServletContext |

### Q7. `application.yml` and profiles
```yaml
spring:
  application.name: order-service
  datasource:
    url: jdbc:postgresql://localhost:5432/orders
    username: ${DB_USER}
    password: ${DB_PASSWORD}
---
spring:
  config.activate.on-profile: prod
  jpa.show-sql: false
```
Activate with `--spring.profiles.active=prod` or `SPRING_PROFILES_ACTIVE=prod`.

---

## 🔵 Intermediate

### Q8. Bean lifecycle
```mermaid
flowchart TD
    A[Instantiate - constructor] --> B[Populate properties / DI]
    B --> C[Aware callbacks<br/>BeanNameAware, ApplicationContextAware]
    C --> D[BeanPostProcessor.postProcessBeforeInitialization]
    D --> E["@PostConstruct → afterPropertiesSet → init-method"]
    E --> F[BeanPostProcessor.postProcessAfterInitialization<br/>⚡ AOP proxies created here]
    F --> G[Bean ready]
    G --> H["@PreDestroy → destroy() on shutdown"]
```

### Q9. How does auto-configuration work?
- Boot 3 reads `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` from each starter (it replaced `spring.factories`).
- Each `@AutoConfiguration` class is guarded by conditions:
```java
@AutoConfiguration
@ConditionalOnClass(DataSource.class)
@ConditionalOnMissingBean(DataSource.class)        // your bean wins
@EnableConfigurationProperties(DataSourceProperties.class)
class DataSourceAutoConfiguration { ... }
```
Debug it with `--debug` (conditions report) or the `/actuator/conditions` endpoint.

### Q10. Type-safe configuration with records
```java
@ConfigurationProperties(prefix = "payment")
@Validated
public record PaymentProperties(@NotBlank String url, Duration timeout, int retries) {}

@SpringBootApplication
@ConfigurationPropertiesScan
public class App { public static void main(String[] a) { SpringApplication.run(App.class, a); } }
```

### Q11. Multiple beans of the same type
`@Primary` (default choice) · `@Qualifier("stripe")` (explicit) · inject a `List<PaymentGateway>` or `Map<String, PaymentGateway>` for strategies.

### Q12. REST controller with validation
```java
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(@Valid @RequestBody CreateOrderRequest req) {
        return service.create(req);
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable long id) { return service.get(id); }
}

public record CreateOrderRequest(@NotBlank String customerId,
                                 @NotEmpty List<@Valid Line> lines) {
    public record Line(@NotBlank String sku, @Positive int qty) {}
}
```

### Q13. Global exception handling (ProblemDetail, RFC 7807)
```java
@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(OrderNotFoundException.class)
    ProblemDetail notFound(OrderNotFoundException ex) {
        var pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("Order not found");
        return pd;
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail invalid(MethodArgumentNotValidException ex) {
        var pd = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        pd.setProperty("errors", ex.getFieldErrors().stream()
            .map(f -> f.getField() + ": " + f.getDefaultMessage()).toList());
        return pd;
    }
}
```

### Q14. Request flow through Spring MVC
```mermaid
sequenceDiagram
    participant C as Client
    participant F as Filter chain (Security)
    participant D as DispatcherServlet
    participant H as HandlerMapping
    participant I as Interceptors
    participant Ctl as Controller
    participant S as Service
    C->>F: HTTP request
    F->>D: authenticated request
    D->>H: find handler
    D->>I: preHandle
    D->>Ctl: invoke (args resolved, @Valid)
    Ctl->>S: business call
    S-->>Ctl: result
    Ctl-->>D: object → HttpMessageConverter (Jackson)
    D->>I: postHandle / afterCompletion
    D-->>C: JSON response
```

### Q15. Actuator essentials
`/actuator/health` (liveness/readiness probes for Kubernetes) · `/metrics` (Micrometer → Prometheus) · `/info` · `/env` · `/loggers` (change log level at runtime). Expose only what you need, and secure it.

---

## 🟣 Senior

### Q16. How does `@Transactional` work, and why does it sometimes not work?
Spring wraps the bean in a **proxy** (JDK dynamic proxy or CGLIB). The proxy opens and commits the transaction around the call.
```mermaid
flowchart LR
    Caller --> P[Proxy<br/>begin TX] --> T[Target bean method] --> P2[Proxy<br/>commit / rollback]
```
**Pitfalls:**
1. **Self-invocation**: `this.otherMethod()` skips the proxy, so there's no transaction.
2. Non-public methods (before Spring 6) and `final` methods (CGLIB can't override them).
3. Rollback happens only for **unchecked** exceptions by default → use `@Transactional(rollbackFor = Exception.class)`.
4. Catching the exception inside the method → nothing to roll back.
5. The bean isn't Spring-managed (`new MyService()`).

### Q17. Propagation and isolation
| Propagation | Behaviour |
|---|---|
| `REQUIRED` (default) | Join the existing transaction or create one |
| `REQUIRES_NEW` | Suspend the outer, start an independent one (e.g. audit log) |
| `NESTED` | Savepoint inside the outer |
| `SUPPORTS` / `NOT_SUPPORTED` / `MANDATORY` / `NEVER` | As named |

Isolation: `READ_COMMITTED` (Postgres/Oracle default) · `REPEATABLE_READ` (MySQL InnoDB default) · `SERIALIZABLE`. Use `readOnly = true` on query methods (enables Hibernate flush optimisations).

### Q18. Circular dependencies
Since Boot 2.6 they're **forbidden by default**. Fix the design (extract a third bean, use events), or as a last resort use `@Lazy` on one constructor parameter.

### Q19. Spring AOP
Proxy-based, method-level only, Spring beans only. Use cases: logging, metrics, security (`@PreAuthorize`), transactions, retries.
```java
@Aspect @Component
class TimingAspect {
    @Around("@annotation(com.acme.Timed)")
    Object time(ProceedingJoinPoint pjp) throws Throwable {
        long t = System.nanoTime();
        try { return pjp.proceed(); }
        finally { log.info("{} took {} ms", pjp.getSignature(), (System.nanoTime() - t) / 1_000_000); }
    }
}
```

### Q20. Events and async
```java
publisher.publishEvent(new OrderPlaced(orderId));

@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)   // only after a successful commit
@Async
void sendEmail(OrderPlaced e) { ... }
```

### Q21. Spring Boot 2 → 3 migration checklist
Java 17 · `javax.*` → `jakarta.*` · Spring Security 6 (`SecurityFilterChain`, no `WebSecurityConfigurerAdapter`) · Hibernate 6 · `spring.factories` → `AutoConfiguration.imports` · Micrometer Observation API · property renames (use `spring-boot-properties-migrator`).

### Q22. Calling other services: RestTemplate vs WebClient vs RestClient
- `RestTemplate`: maintenance mode.
- `WebClient`: reactive and non-blocking; also usable in MVC apps.
- **`RestClient` (Boot 3.2)**: fluent, synchronous, the modern default for MVC.
- **HTTP interfaces** (`@HttpExchange`) give declarative clients, like Feign.

---

## 🔴 Lead / Architect

### Q23. Building an internal "platform starter" for 100 microservices
- A custom auto-configuration module with `@ConditionalOnMissingBean` so teams can override.
- It bundles logging (JSON plus trace IDs), security defaults, observability (Micrometer + OpenTelemetry), error handling, health groups and resilience defaults.
- A BOM (bill of materials) pins versions.
- A Backstage/Spring Initializr template creates services.
- Version it semantically, keep a changelog, and use Renovate bots to roll it out.

### Q24. Spring MVC on virtual threads vs WebFlux — what do you choose?
- **MVC + virtual threads (Java 21, Boot 3.2+)**: simple blocking code and high concurrency for I/O-bound services. The default choice for most teams.
- **WebFlux**: streaming, back-pressure, very high fan-out and SSE/WebSocket gateways, or when the stack is already reactive (R2DBC, reactive Kafka).
- The deciding factor is often team skill: reactive code is harder to debug and maintain.

### Q25. Production-readiness checklist for a Spring Boot service
Health probes (liveness ≠ readiness) · graceful shutdown (`server.shutdown=graceful`) · timeouts on every client · connection-pool sizing (HikariCP) · structured logs plus correlation IDs · metrics and RED dashboards · distributed tracing · secrets from Vault or a cloud secret manager · DB migrations with Flyway/Liquibase · resilience (retry, circuit breaker, bulkhead) · security headers · OpenAPI docs · SBOM plus dependency scanning.

---

### Quick revision
- Constructor injection · singleton default · `@SpringBootApplication` = 3 annotations
- Auto-config = conditions + `AutoConfiguration.imports`
- `@Transactional` is a proxy: self-invocation and checked exceptions are the traps
- Boot 3 = Java 17 + Jakarta + Security 6 + ProblemDetail + RestClient
