# 03 · Exceptions, Functional Java & Java 8 → 17 Features

> 🟢 Basic · 🔵 Intermediate · 🟣 Senior · 🔴 Lead/Architect

---

## Exceptions

```mermaid
classDiagram
    Throwable <|-- Error
    Throwable <|-- Exception
    Error <|-- OutOfMemoryError
    Error <|-- StackOverflowError
    Exception <|-- IOException
    Exception <|-- SQLException
    Exception <|-- RuntimeException
    RuntimeException <|-- NullPointerException
    RuntimeException <|-- IllegalArgumentException
    RuntimeException <|-- IllegalStateException
    RuntimeException <|-- ArithmeticException
    class Error { «unchecked – don't catch» }
    class RuntimeException { «unchecked» }
    class IOException { «checked» }
```

### 🟢 Q1. Checked vs unchecked
- **Checked** (`IOException`, `SQLException`): the compiler forces you to catch or declare. Use for recoverable, expected conditions.
- **Unchecked** (`RuntimeException` and subclasses): programming errors or unrecoverable states.
- **Error**: JVM problems. Don't catch, except at the very top level to log.

### 🟢 Q2. try-with-resources
```java
try (var in = Files.newBufferedReader(path);
     var out = Files.newBufferedWriter(target)) {
    in.transferTo(out);
}   // closed in reverse order, even on exception
```
Any `AutoCloseable` works. Exceptions thrown by `close()` are added as **suppressed** (`e.getSuppressed()`).

### 🟢 Q3. Can `finally` override a return?
Yes, and it's a bug magnet:
```java
int f() { try { return 1; } finally { return 2; } } // returns 2, swallows exceptions too
```
Never `return` or `throw` from `finally`.

### 🔵 Q4. Custom exceptions — best practice
```java
public class OrderNotFoundException extends RuntimeException {
    public OrderNotFoundException(long id) { super("Order " + id + " not found"); }
    public OrderNotFoundException(String msg, Throwable cause) { super(msg, cause); } // keep the cause!
}
```
- Extend `RuntimeException` for domain errors in Spring apps.
- Always chain the cause.
- Don't use exceptions for normal control flow (building a stack trace is costly).

### 🔵 Q5. Helpful NullPointerExceptions (Java 14+)
```
Cannot invoke "String.length()" because "user.address().city()" is null
```
It's on by default since Java 15.

### 🟣 Q6. Exception-handling strategy in a layered app
- **Repository:** translate driver exceptions → Spring `DataAccessException` (automatic with `@Repository`).
- **Service:** throw domain exceptions.
- **Controller:** one `@RestControllerAdvice` maps them to RFC 7807 `ProblemDetail` (Spring 6).
- Log **once**, at the boundary, with a correlation ID. Don't log-and-rethrow at every layer.

---

## Functional Java (Java 8+)

### 🟢 Q7. What is a functional interface?
An interface with exactly one abstract method, so it can be the target of a lambda. Mark it `@FunctionalInterface`.

| Interface | Signature | Example |
|---|---|---|
| `Supplier<T>` | `() -> T` | `() -> new ArrayList<>()` |
| `Consumer<T>` | `T -> void` | `System.out::println` |
| `Function<T,R>` | `T -> R` | `String::length` |
| `Predicate<T>` | `T -> boolean` | `s -> s.isEmpty()` |
| `BiFunction<T,U,R>` | `(T,U) -> R` | `Math::max` |
| `UnaryOperator<T>` | `T -> T` | `String::trim` |

### 🟢 Q8. Method reference kinds
`Class::staticMethod`, `obj::instanceMethod`, `Class::instanceMethod` (first arg is the receiver), `Class::new`.

### 🔵 Q9. Stream pipeline
```mermaid
flowchart LR
    S[Source<br/>list.stream] --> F[filter] --> M[map] --> So[sorted] --> T[collect / toList<br/>terminal]
    style T fill:#ffd
```
- Intermediate ops are **lazy**; nothing runs until a terminal op.
- Streams are single-use.
- Short-circuit ops: `findFirst`, `anyMatch`, `limit`.

```java
record Emp(String name, String dept, double salary) {}

Map<String, Double> avgByDept = emps.stream()
    .collect(Collectors.groupingBy(Emp::dept, Collectors.averagingDouble(Emp::salary)));

Optional<Emp> topEarner = emps.stream().max(Comparator.comparingDouble(Emp::salary));

Map<Boolean, List<String>> rich = emps.stream()
    .collect(Collectors.partitioningBy(e -> e.salary() > 100_000,
             Collectors.mapping(Emp::name, Collectors.toList())));

// 2nd highest salary
emps.stream().map(Emp::salary).distinct()
    .sorted(Comparator.reverseOrder()).skip(1).findFirst();

// Frequency of characters
Map<Character, Long> freq = "banana".chars().mapToObj(c -> (char) c)
    .collect(Collectors.groupingBy(c -> c, LinkedHashMap::new, Collectors.counting()));
```

### 🔵 Q10. `map` vs `flatMap`
`map` is 1→1. `flatMap` is 1→many, then flattens: `List<List<T>>` → `Stream<T>`.

### 🔵 Q11. Optional — do's and don'ts
```java
// ✅
return repo.findById(id).map(Mapper::toDto).orElseThrow(() -> new NotFound(id));
// ❌ don't use as a field, method parameter, or collection element
// ❌ don't call get() without checking – use orElseThrow()
```

### 🟣 Q12. Parallel streams: when are they safe and fast?
- Large data (tens of thousands of elements and up), CPU-bound, stateless, with an easily splittable source (`ArrayList`, arrays, `IntStream.range`).
- They run on the **common ForkJoinPool**, so they share threads with everything else. **Never** do blocking I/O in them (e.g. in a web app).
- `LinkedList`, `Stream.iterate` and `findFirst`/ordered ops split poorly.

### 🟣 Q13. Lambdas vs anonymous classes under the hood
Lambdas compile to `invokedynamic` + `LambdaMetafactory`, with no extra `.class` file. Non-capturing lambdas are singletons. Inside a lambda, `this` refers to the enclosing instance. Captured locals must be **effectively final**.

---

## Java 8 → 17 feature tour (know these by version)

### 🔵 Q14. Date/Time API (java.time)
```java
LocalDate.now().plusDays(7);
ZonedDateTime.now(ZoneId.of("Asia/Kolkata"));
Instant.now();                                   // machine time (UTC)
Duration.between(start, end).toMillis();
Period.between(dob, LocalDate.now()).getYears(); // age
DateTimeFormatter.ofPattern("dd-MM-yyyy").format(date);
```
These are immutable and thread-safe, unlike `Date`/`SimpleDateFormat`. **Store `Instant` or UTC in the DB.**

### 🔵 Q15. `HttpClient` (Java 11)
```java
var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
var req = HttpRequest.newBuilder(URI.create("https://api.example.com/users/1")).GET().build();
HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
client.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenApply(HttpResponse::body);
```

### 🔵 Q16. Pattern matching for `instanceof` (16)
```java
if (obj instanceof String s && !s.isBlank()) { System.out.println(s.length()); }
```

### 🔵 Q17. Collectors/streams additions
- `Stream.toList()` (16)
- `Collectors.teeing()` (12)
- `takeWhile`/`dropWhile`/`ofNullable`/`iterate(seed, hasNext, next)` (9)
- `Optional.ifPresentOrElse`, `or`, `stream` (9), `isEmpty` (11)
```java
var minMax = nums.stream().collect(Collectors.teeing(
    Collectors.minBy(Integer::compare), Collectors.maxBy(Integer::compare),
    (min, max) -> List.of(min.orElseThrow(), max.orElseThrow())));
```

### 🟣 Q18. What came *after* 17 that interviewers ask about (Java 21 LTS)?
- **Virtual threads** (JEP 444): millions of cheap threads; Spring Boot 3.2+ `spring.threads.virtual.enabled=true`.
- **Pattern matching for switch** + **record patterns**:
```java
// Java 21
String describe(Shape s) {
    return switch (s) {
        case Circle c when c.r() > 10 -> "big circle";
        case Circle c -> "circle";
        case Square(double side) -> "square " + side;
        case Rectangle r -> "rectangle";
    }; // exhaustive over the sealed type, no default needed
}
```
- **Sequenced collections** (`getFirst()`, `reversed()`), and the generational ZGC.

### 🔴 Q19. How do you decide which Java version a platform standardises on?
Stay on **LTS** releases (17 → 21 → 25). Follow framework support (Spring Boot 3 = 17+). Check vendor support windows (Temurin, Corretto, Oracle). Budget for one LTS hop every ~2 years. Run CI against the next LTS early (a "canary" pipeline) so the upgrade is a non-event.

---

### Quick revision
- Checked = recoverable; unchecked = programming error · never return from `finally`
- Streams are lazy and single-use · `flatMap` flattens · `Optional` only as a return type
- Parallel streams use the common pool, so no blocking I/O
- 17 = records + sealed + text blocks + switch expressions + pattern `instanceof`
