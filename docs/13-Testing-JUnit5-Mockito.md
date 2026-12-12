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

### Quick revision
- `@ExtendWith(MockitoExtension.class)` · `@Mock` / `@InjectMocks` / `ArgumentCaptor`
- Test slices: `@WebMvcTest`, `@DataJpaTest` · `@ServiceConnection` + Testcontainers, not H2
- Awaitility for async · contract tests instead of big end-to-end suites · DORA metrics
