# 13 · Testing: JUnit 5, Mockito, Spring Boot Test & Testcontainers

> 🟢 Basic · 🔵 Intermediate · 🟣 Senior · 🔴 Lead/Architect

---

## 🟢 Basic

### Q1. The test pyramid
```mermaid
flowchart TB
    E2E["E2E / UI<br/>few, slow, brittle"] --- I["Integration<br/>DB, HTTP, Kafka with Testcontainers"] --- U["Unit<br/>many, fast, isolated"]
    style U fill:#c8f7c5
    style I fill:#fff3b0
    style E2E fill:#f7c5c5
```

### Q2. JUnit 5 basics
```java
class PriceCalculatorTest {
    private final PriceCalculator calc = new PriceCalculator();

    @Test
    @DisplayName("applies 10% discount above 100")
    void discountAbove100() {
        assertEquals(new BigDecimal("180.00"), calc.price(new BigDecimal("200.00")));
    }

    @ParameterizedTest
    @CsvSource({ "50, 50.00", "100, 100.00", "200, 180.00" })
    void prices(BigDecimal in, BigDecimal expected) {
        assertEquals(expected, calc.price(in));
    }

    @Test
    void rejectsNegative() {
        var ex = assertThrows(IllegalArgumentException.class, () -> calc.price(new BigDecimal("-1")));
        assertTrue(ex.getMessage().contains("negative"));
    }
}
```
Lifecycle annotations: `@BeforeAll` (static), `@BeforeEach`, `@AfterEach`, `@AfterAll`. Also `@Nested`, `@Disabled`, `@Tag`, `@Timeout`.

### Q3. JUnit 4 vs 5
JUnit 5 = Platform + Jupiter + Vintage. `@Before` → `@BeforeEach`, `@RunWith` → `@ExtendWith`, `assertThrows` replaces `expected=`. Parameterized tests are built in. Test classes and methods can be package-private.

---

## 🔵 Intermediate

### Q4. Mockito essentials
```java
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {
    @Mock OrderRepository repo;
    @Mock PaymentClient payment;
    @InjectMocks OrderService service;
    @Captor ArgumentCaptor<Order> orderCaptor;

    @Test
    void placesOrderAndCharges() {
        when(payment.charge(any(), eq(new BigDecimal("50")))).thenReturn(PaymentResult.ok("tx-1"));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.place(new PlaceOrder("c-1", new BigDecimal("50")));

        verify(repo).save(orderCaptor.capture());
        assertEquals(Status.PAID, orderCaptor.getValue().status());
        verify(payment, times(1)).charge(any(), any());
        verifyNoMoreInteractions(payment);
    }
}
```

### Q5. Mock vs stub vs spy vs fake
- **Stub:** returns canned data.
- **Mock:** a stub plus verification of interactions.
- **Spy:** a real object with some methods stubbed (`spy()`, and use `doReturn().when()`).
- **Fake:** a working lightweight implementation (an in-memory repository).

Prefer fakes and real objects for your own code; mock at boundaries (HTTP, external services).

### Q6. AssertJ — readable assertions
```java
assertThat(orders).hasSize(2)
    .extracting(Order::status)
    .containsExactlyInAnyOrder(Status.PAID, Status.NEW);
assertThatThrownBy(() -> svc.get(99)).isInstanceOf(OrderNotFoundException.class).hasMessageContaining("99");
```

### Q7. Spring Boot test slices
| Annotation | Loads | Use |
|---|---|---|
| `@SpringBootTest` | Whole context | Integration / end-to-end inside the app |
| `@WebMvcTest(OrderController.class)` | MVC layer only | Controllers, validation, JSON, security |
| `@DataJpaTest` | JPA + DB | Repositories, queries |
| `@JsonTest` | Jackson | Serialization |
| `@RestClientTest` | REST client | Outbound HTTP clients |

```java
@WebMvcTest(OrderController.class)
class OrderControllerTest {
    @Autowired MockMvc mvc;
    @MockBean OrderService service;   // Boot 3.4+: @MockitoBean

    @Test
    void returns404() throws Exception {
        when(service.get(1L)).thenThrow(new OrderNotFoundException(1L));
        mvc.perform(get("/api/v1/orders/1"))
           .andExpect(status().isNotFound())
           .andExpect(jsonPath("$.title").value("Order not found"));
    }
}
```

### Q8. Testing secured endpoints
```java
@Test @WithMockUser(roles = "ADMIN")
void adminCanDelete() throws Exception { mvc.perform(delete("/api/v1/orders/1").with(csrf())).andExpect(status().isNoContent()); }

mvc.perform(get("/api/v1/orders").with(jwt().authorities(new SimpleGrantedAuthority("SCOPE_orders:read"))));
```

---

## 🟣 Senior

### Q9. Testcontainers — real DB and Kafka in tests
```java
@SpringBootTest
@Testcontainers
class OrderRepositoryIT {
    @Container
    @ServiceConnection                     // Boot 3.1+: auto-wires the datasource URL
    static PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired OrderRepository repo;

    @Test void findsOpenOrders() { /* real SQL, real constraints, real Flyway migrations */ }
}
```
**Why not H2?** Different SQL dialect, constraints and locking behaviour mean false confidence.

### Q10. Testing async and Kafka flows
Use Awaitility instead of `Thread.sleep`:
```java
await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
    assertThat(repo.findById(id)).get().extracting(Order::status).isEqualTo(Status.PAID));
```

### Q11. Contract testing
The consumer defines expectations (Pact) or the producer publishes contracts (Spring Cloud Contract). The producer's CI verifies it hasn't broken any consumer, so you can deploy independently without brittle end-to-end suites.

### Q12. Mutation testing
PIT changes your code (flips `>` to `>=`, removes calls) and checks the tests fail. A high line coverage with a low mutation score means the tests assert nothing.

### Q13. What makes tests flaky, and how do you fix it?
Time (inject a `Clock`), randomness (seeded), ordering assumptions, shared state between tests, real network calls, `sleep`-based waits, and test-order dependence. Quarantine flaky tests, fix the root cause, and track the flake rate.

---

## 🔴 Lead / Architect

### Q14. Testing strategy for a microservices platform
- Unit tests and component tests (the service with Testcontainers) in every PR.
- Contract tests between services.
- A thin layer of end-to-end smoke tests on critical journeys in staging.
- Performance tests (Gatling/k6) nightly or before releases.
- Chaos experiments in pre-prod.
- Production checks: synthetic monitoring, canary analysis, feature flags.

**Goal:** confidence per minute of CI time.

### Q15. Metrics you track for quality
Lead time for changes, deployment frequency, change failure rate and MTTR (the **DORA four**), plus flaky-test rate, CI duration and escaped defects.


---

## More frequently asked questions (Q16–Q50)

### 🟢 Q16. Unit test vs integration test vs end-to-end test
Unit: one class in isolation, milliseconds. Integration: several components with real infrastructure (DB, HTTP). E2E: the whole system through its real interface, like a user.

### 🟢 Q17. What makes a good unit test?
**FIRST**: Fast, Independent, Repeatable, Self-validating, Timely. One behaviour per test, a clear name, and the Arrange–Act–Assert structure.

### 🟢 Q18. How do you name tests?
Describe the behaviour: `shouldRejectOrder_whenStockIsInsufficient()`, or `@DisplayName("rejects order when stock is insufficient")`.

### 🟢 Q19. What is code coverage, and is 100 % a good target?
The percentage of lines or branches executed by tests (JaCoCo). 100 % tells you code *ran*, not that it was *checked*. Aim for high coverage of business logic and use mutation testing for quality.

### 🟢 Q20. `assertEquals` vs `assertSame`
`assertEquals` uses `equals()`; `assertSame` checks it's the same reference.

### 🟢 Q21. How do you test exceptions in JUnit 5?
`assertThrows(Type.class, () -> code())` returns the exception so you can assert on its message. With AssertJ: `assertThatThrownBy(...)`.

### 🟢 Q22. What is TDD?
Red → Green → Refactor: write a failing test, the minimal code to pass, then clean up. It drives design towards testable, decoupled code.

### 🔵 Q23. `@Mock` vs `@MockBean` (`@MockitoBean`)
`@Mock` is a plain Mockito mock with no Spring involved. `@MockBean` replaces a bean in the Spring context (slower, and it can break context caching). Boot 3.4 renamed it `@MockitoBean`.

### 🔵 Q24. How do you mock static methods or `LocalDate.now()`?
`Mockito.mockStatic(...)` inside try-with-resources (mockito-inline is the default since Mockito 5). Better design: inject a `Clock` or wrap the static call behind an interface.

### 🔵 Q25. `when().thenReturn()` vs `doReturn().when()`
Use `doReturn` for spies (it doesn't call the real method while stubbing) and for void methods (`doThrow`, `doNothing`).

### 🔵 Q26. What are argument matchers and the common mistake?
`any()`, `eq()`, `argThat(...)`. If one argument uses a matcher, **all** of them must (`eq("x")` rather than a raw `"x"`), otherwise you get `InvalidUseOfMatchersException`.

### 🔵 Q27. What does `verify` check, and when shouldn't you use it?
That interactions happened (`times`, `never`, `atLeastOnce`, `inOrder`). Don't verify everything — test outcomes (state) where you can; over-verification makes tests brittle against refactoring.

### 🔵 Q28. Strict stubs — what is `UnnecessaryStubbingException`?
MockitoExtension fails on stubs that are never used (dead test code). Remove them, or use `lenient()` deliberately.

### 🔵 Q29. How do you test a REST client (outbound calls)?
`@RestClientTest` + `MockRestServiceServer`, or WireMock (a standalone HTTP stub with scenarios, faults and delays) to test timeouts and retries.

### 🔵 Q30. How do you test a JPA repository?
`@DataJpaTest` (transactional, rolls back after each test) with Testcontainers Postgres (`@AutoConfigureTestDatabase(replace = NONE)` + `@ServiceConnection`), seeded with test data, asserting both results and query count where it matters.

### 🔵 Q31. What is `TestRestTemplate` vs `MockMvc` vs `WebTestClient`?
`MockMvc` runs the MVC stack without a real server (fast). `TestRestTemplate`/`WebTestClient` call a real server started with `@SpringBootTest(webEnvironment = RANDOM_PORT)` — closer to production (filters, serialization, the real HTTP stack).

### 🔵 Q32. How do you speed up Spring integration tests?
Reuse the context (same config ⇒ Spring's cached context), avoid `@MockBean` variations and `@DirtiesContext`, use slices, singleton Testcontainers shared across classes (or `.withReuse(true)` locally), and run tests in parallel.

### 🔵 Q33. How do you test Kafka consumers and producers?
Testcontainers Kafka (or `@EmbeddedKafka`), produce a message, then assert the side effect with Awaitility. Also test deserialization failures and DLQ routing.

### 🔵 Q34. What is test data management?
Builders or Object Mothers for readable test objects, factory methods with defaults, isolated data per test (unique IDs), and no reliance on test order or shared mutable fixtures.

### 🔵 Q35. Parameterized test sources in JUnit 5
`@ValueSource`, `@CsvSource`, `@CsvFileSource`, `@EnumSource`, `@MethodSource` (a stream of `Arguments`), `@ArgumentsSource`.

### 🟣 Q36. How do you test concurrency?
Run the code under many threads with a `CountDownLatch` start gate, repeat many times, and assert invariants. Use jcstress for memory-model-level code. Inject executors so tests can control threading.

### 🟣 Q37. Property-based testing
Generate many random inputs and check properties (e.g. "decode(encode(x)) == x") with jqwik. It finds edge cases that example-based tests miss.

### 🟣 Q38. What is approval/snapshot testing?
Compare output against a stored "approved" file (JSON responses, reports). Good for large outputs; review diffs carefully so you don't approve bugs.

### 🟣 Q39. How do you test database migrations?
Run Flyway migrations in CI against Testcontainers with a production-like data snapshot; test both upgrade paths and the app's compatibility with old and new schemas (for expand/contract releases).

### 🟣 Q40. How do you test resilience (timeouts, retries, circuit breakers)?
WireMock fault injection (delays, 500s, connection resets), assert retry counts and fallback responses, and check circuit-breaker state transitions with Resilience4j's test utilities; then chaos experiments in staging.

### 🟣 Q41. What is performance testing vs load vs stress vs soak testing?
Load: expected peak traffic. Stress: beyond the limits, to find the breaking point. Soak: a long duration, to find leaks. Spike: sudden bursts. Tools: Gatling, k6, JMeter. Define pass criteria (p99 latency, error rate).

### 🟣 Q42. How do you test security rules?
`@WithMockUser` / the `jwt()` post-processor for each role; tests proving forbidden paths return 401/403; IDOR tests (user A can't read user B's data); plus automated DAST (OWASP ZAP) in the pipeline.

### 🟣 Q43. What is the difference between a stub server and a contract test?
A stub (WireMock) is what *you* assume the provider does. A contract test verifies the *provider* actually does it, so assumptions can't drift silently.

### 🟣 Q44. What are ArchUnit tests?
Unit tests for architecture rules:
```java
@AnalyzeClasses(packages = "com.acme")
class ArchitectureTest {
    @ArchTest static final ArchRule noControllerToRepo = noClasses().that().resideInAPackage("..web..")
        .should().dependOnClassesThat().resideInAPackage("..repository..");
}
```

### 🟣 Q45. How do you handle flaky tests in CI?
Detect them (rerun statistics), quarantine them with a ticket and an owner, fix the root cause (time, async waits, shared state, ordering), and track the flake rate as a team metric. Don't just add blanket retries.

### 🟣 Q46. What is testing in production?
Canary releases with automated analysis, feature flags for dark launches, synthetic monitoring, shadow traffic, and A/B tests — all backed by strong observability and fast rollback.

### 🔴 Q47. How do you set a testing strategy for a new team?
Agree on the pyramid ratios, the definition of done (tests + review + observability), coverage and mutation thresholds on the domain module, contract tests for every integration, a CI time budget (< 10 minutes per PR), and quarterly test-health reviews.

### 🔴 Q48. How do you convince management to invest in tests?
Show data: incident and rollback costs, lead time slowed by manual QA, escaped defects. Propose a scoped investment (critical flows first) with measurable goals (change failure rate down, release frequency up).

### 🔴 Q49. Testing for a legacy system with no tests
Start with characterisation tests around the areas you're changing, add seams (extract interfaces) for testability, build a few E2E smoke tests for critical journeys, and grow coverage with every change (boy-scout rule).

### 🔴 Q50. What's your view on QA engineers vs developer-owned testing?
Developers own automated tests for their code; QA and SDETs focus on test strategy, exploratory testing, tooling, performance and E2E frameworks. Quality is a team responsibility, not a phase at the end.

---

### Quick revision
- `@ExtendWith(MockitoExtension.class)` · `@Mock` / `@InjectMocks` / `ArgumentCaptor`
- Test slices: `@WebMvcTest`, `@DataJpaTest` · `@ServiceConnection` + Testcontainers, not H2
- Awaitility for async · contract tests instead of big end-to-end suites · DORA metrics
