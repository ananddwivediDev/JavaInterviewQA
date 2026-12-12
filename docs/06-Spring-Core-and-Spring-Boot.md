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

## More frequently asked questions (Q26–Q50)

### 🟢 Q26. `@Component` vs `@Bean`
`@Component` goes on your own class and is found by component scanning. `@Bean` goes on a method in a `@Configuration` class — use it for third-party classes or when creation needs logic.

### 🟢 Q27. `@Controller` vs `@RestController`
`@RestController` = `@Controller` + `@ResponseBody`: return values are written as JSON instead of being resolved as view names.

### 🟢 Q28. `@RequestParam` vs `@PathVariable` vs `@RequestBody`
`/orders/{id}` → `@PathVariable`. `?status=OPEN` → `@RequestParam`. JSON payload → `@RequestBody`. Headers → `@RequestHeader`.

### 🟢 Q29. What are Spring Boot starters?
Curated dependency bundles, e.g. `spring-boot-starter-web` (Spring MVC + Tomcat + Jackson), `-data-jpa`, `-security`, `-actuator`, `-test`. Versions are managed by the Boot parent/BOM.

### 🟢 Q30. How do you change the embedded server port or the server itself?
`server.port=8081` (or `0` for random). To switch to Jetty or Undertow, exclude `spring-boot-starter-tomcat` and add the other starter.

### 🟢 Q31. `@Value` vs `@ConfigurationProperties`
`@Value("${x}")` injects a single value. `@ConfigurationProperties` binds a whole group into a typed, validated object — preferred for anything beyond one or two values.

### 🟢 Q32. Property-source precedence (highest first, simplified)
Command-line args → `SPRING_APPLICATION_JSON` → OS environment variables → profile-specific `application-{profile}.yml` → `application.yml` → `@PropertySource` → defaults. Environment variables use relaxed binding: `SPRING_DATASOURCE_URL`.

### 🟢 Q33. What is `CommandLineRunner` / `ApplicationRunner`?
Beans whose `run` method executes once after the context starts — for seeding data or warm-up. `ApplicationRunner` receives parsed `ApplicationArguments`.

### 🔵 Q34. `BeanFactory` vs `ApplicationContext`
`BeanFactory` is the basic container (lazy). `ApplicationContext` adds eager singletons, events, i18n, AOP integration and environment/profiles — it's what you always use.

### 🔵 Q35. Injecting a prototype bean into a singleton — what's the problem?
The prototype is injected once, so the singleton keeps the same instance. Fix with `ObjectProvider<MyProto>` (`provider.getObject()`), `@Lookup` methods, or a scoped proxy.

### 🔵 Q36. What is `@Conditional` and its common variants?
Register a bean only if a condition holds: `@ConditionalOnProperty`, `@ConditionalOnClass`, `@ConditionalOnMissingBean`, `@ConditionalOnBean`, `@Profile`. This is the backbone of auto-configuration.

### 🔵 Q37. `@Profile` use cases
Different beans per environment: a mock payment client in `dev`, the real one in `prod`; `@Profile("!prod")` for test data loaders. Don't use profiles for per-customer features — use config or feature flags.

### 🔵 Q38. How does Jackson serialization work in Spring Boot, and how do you customise it?
`MappingJackson2HttpMessageConverter` uses an auto-configured `ObjectMapper`. Customise it with `spring.jackson.*` properties, a `Jackson2ObjectMapperBuilderCustomizer` bean, or annotations (`@JsonProperty`, `@JsonIgnore`, `@JsonFormat`). Records are supported out of the box.

### 🔵 Q39. Filter vs Interceptor vs AOP
| | Filter | HandlerInterceptor | AOP |
|---|---|---|---|
| Level | Servlet (before Spring MVC) | Spring MVC handler | Any Spring bean method |
| Sees | Raw request/response | Handler + ModelAndView | Method args/return |
| Use | Security, CORS, logging, compression | Auth checks per handler, locale | Transactions, metrics, auditing |

### 🔵 Q40. How do you call code asynchronously in Spring?
`@EnableAsync` + `@Async` on a public method of another bean (self-invocation won't work), with a configured `ThreadPoolTaskExecutor` (the default one is not suitable for production). Return a `CompletableFuture` to get results.

### 🔵 Q41. How does `@Scheduled` work and what's the cluster problem?
`@EnableScheduling` + `@Scheduled(cron = "0 0 * * * *")`. Every instance runs the job, so in a cluster use ShedLock (a DB lock), a leader election, or an external scheduler.

### 🔵 Q42. How does `@Cacheable` work?
A proxy checks the cache (key = method arguments) before calling the method. Configure a provider (Caffeine, Redis). `@CacheEvict` and `@CachePut` keep it fresh. The same self-invocation and proxy pitfalls as `@Transactional` apply.

### 🔵 Q43. How do you validate a request?
Add `spring-boot-starter-validation`, annotate DTO fields (`@NotBlank`, `@Email`, `@Size`, `@Pattern`), put `@Valid` on the parameter, and handle `MethodArgumentNotValidException`. For service-level validation use `@Validated` on the class. Custom rules are a `ConstraintValidator`.

### 🔵 Q44. What is Spring Boot DevTools?
Automatic restart on classpath changes and LiveReload for development. It's disabled automatically in packaged jars.

### 🟣 Q45. How does Spring create proxies — JDK vs CGLIB?
JDK dynamic proxies need an interface. CGLIB subclasses the class (no `final` classes or methods). Spring Boot defaults to CGLIB (`proxyTargetClass=true`) so injection by class type works.

### 🟣 Q46. How do you write your own Spring Boot starter?
Two modules: `xyz-autoconfigure` (an `@AutoConfiguration` class + conditions + `@ConfigurationProperties` + an `AutoConfiguration.imports` file) and `xyz-starter` (a pom that depends on it plus the libraries). Add configuration metadata for IDE hints, and test with `ApplicationContextRunner`.

### 🟣 Q47. How does graceful shutdown work?
`server.shutdown=graceful` + `spring.lifecycle.timeout-per-shutdown-phase=30s`. On SIGTERM the server stops accepting new requests and finishes in-flight ones. In Kubernetes, the readiness probe fails first, and a `preStop` sleep gives the load balancer time to drain.

### 🟣 Q48. Liveness vs readiness probes in Boot
`/actuator/health/liveness`: is the app broken and in need of a restart? Keep it simple — no DB check. `/actuator/health/readiness`: can it take traffic now (dependencies, warm-up)? Putting a DB check in liveness causes restart storms during a DB outage.

### 🔴 Q49. How do you reduce Spring Boot startup time and memory for many small services?
Measure with the `/actuator/startup` endpoint; trim unused starters; lazy initialisation where it's safe; AppCDS (`-XX:SharedArchiveFile`); Spring AOT plus a GraalVM native image for scale-to-zero; avoid classpath-scanning-heavy libraries; on Java 21 use virtual threads instead of large thread pools.

### 🔴 Q50. How do you keep 100 Spring Boot services up to date safely?
A shared parent BOM/platform starter, Renovate/Dependabot PRs with automated tests, a canary release per service, a support policy (stay within N minor versions of the latest Boot release), migration guides with OpenRewrite recipes (e.g. Boot 2 → 3 automated), and dashboards showing version drift across the estate.

---

### Quick revision
- Constructor injection · singleton default · `@SpringBootApplication` = 3 annotations
- Auto-config = conditions + `AutoConfiguration.imports`
- `@Transactional` is a proxy: self-invocation and checked exceptions are the traps
- Boot 3 = Java 17 + Jakarta + Security 6 + ProblemDetail + RestClient
