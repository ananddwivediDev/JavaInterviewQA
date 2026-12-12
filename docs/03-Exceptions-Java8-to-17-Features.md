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

## More frequently asked questions (Q20–Q50)

### 🟢 Q20. `throw` vs `throws`
`throw` actually throws an exception object inside a method. `throws` in a method signature declares which checked exceptions callers must handle.

### 🟢 Q21. Can we have `try` without `catch`?
Yes: `try`–`finally`, or try-with-resources with no catch.

### 🟢 Q22. Multi-catch
```java
try { ... } catch (IOException | SQLException e) { log.error("io/db", e); }
```
The variable is implicitly final, and the types can't be subclasses of each other.

### 🟢 Q23. Order of catch blocks
Most specific first. Catching `Exception` before `IOException` is a compile error (unreachable code).

### 🟢 Q24. What happens if an exception isn't caught?
It propagates up the stack; if nothing catches it, the thread dies and the default handler prints the stack trace. In thread pools it's stored in the `Future` (or lost with `execute()` unless you set an `UncaughtExceptionHandler`).

### 🟢 Q25. What is a lambda expression?
An anonymous function: `(params) -> expression` or `-> { statements }`. It implements a functional interface and makes code shorter than anonymous classes.

### 🟢 Q26. Intermediate vs terminal stream operations
Intermediate (lazy, return a Stream): `filter`, `map`, `flatMap`, `sorted`, `distinct`, `limit`, `peek`. Terminal (trigger execution): `collect`, `toList`, `forEach`, `reduce`, `count`, `findFirst`, `anyMatch`.

### 🟢 Q27. `Collection` vs `Stream`
A collection stores data and can be iterated many times. A stream is a one-time pipeline over a source that stores nothing.

### 🟢 Q28. `findFirst` vs `findAny`
`findFirst` respects encounter order. `findAny` may return any element and is faster in parallel streams.

### 🔵 Q29. `reduce` example
```java
int sum = nums.stream().reduce(0, Integer::sum);
Optional<String> longest = words.stream().reduce((a, b) -> a.length() >= b.length() ? a : b);
```

### 🔵 Q30. `Collectors.toMap` duplicate-key trap
`toMap(k, v)` throws `IllegalStateException` on a duplicate key. Pass a merge function: `toMap(Emp::dept, Emp::salary, Double::sum)`.

### 🔵 Q31. `peek` — what's it for?
Debugging only. It may not run at all (for example when `count()` can be computed from the source size), so never put business logic in it.

### 🔵 Q32. Primitive streams
`IntStream`, `LongStream`, `DoubleStream` avoid boxing and add `sum`, `average`, `summaryStatistics`, `range`. Convert with `mapToInt`, and back with `boxed()`.

### 🔵 Q33. `Stream.iterate` and `generate`
```java
Stream.iterate(1, n -> n <= 100, n -> n * 2).toList();  // 1, 2, 4 … 64 (Java 9 form)
Stream.generate(UUID::randomUUID).limit(3).toList();
```

### 🔵 Q34. Group and count words, sorted by frequency
```java
Map<String, Long> counts = Arrays.stream(text.toLowerCase().split("\\W+"))
    .filter(w -> !w.isBlank())
    .collect(Collectors.groupingBy(w -> w, Collectors.counting()));
counts.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(3).toList();
```

### 🔵 Q35. `Function.andThen` vs `compose`
`f.andThen(g)` = g(f(x)). `f.compose(g)` = f(g(x)). Predicates combine with `and`, `or`, `negate`, and `Predicate.not(String::isBlank)` (Java 11).

### 🔵 Q36. `Optional.map` vs `flatMap`
`map` wraps the result (`Optional<Optional<T>>` if the function itself returns an Optional); `flatMap` avoids that nesting.

### 🔵 Q37. `orElse` vs `orElseGet`
`orElse(x)` **always evaluates** x, even when a value is present. `orElseGet(() -> x)` is lazy — use it when the default is expensive (a DB call).

### 🔵 Q38. `LocalDateTime` vs `ZonedDateTime` vs `Instant`
`LocalDateTime` has no zone (a "wall clock" value, e.g. a meeting time as entered). `ZonedDateTime` adds a zone and handles DST. `Instant` is a UTC point on the timeline — use it for timestamps and DB storage.

### 🔵 Q39. How do you make time-dependent code testable?
Inject a `java.time.Clock` and call `LocalDate.now(clock)`; tests use `Clock.fixed(...)`.

### 🔵 Q40. New `Files` APIs you'd use
`Files.readString`/`writeString` (11), `Files.lines(path)` (a lazy stream — close it with try-with-resources), `Files.walk`, `Files.mismatch` (12), `Path.of` (11).

### 🔵 Q41. What does `switch` support in Java 17?
Arrow labels, multiple constants per case, the expression form with `yield`, and strings and enums. Pattern matching in `switch` is a preview in 17 and final in Java 21.

### 🔵 Q42. Records with streams — a typical interview task
```java
record Txn(String account, BigDecimal amount) {}
Map<String, BigDecimal> totals = txns.stream()
    .collect(Collectors.groupingBy(Txn::account, TreeMap::new,
             Collectors.reducing(BigDecimal.ZERO, Txn::amount, BigDecimal::add)));
```

### 🟣 Q43. Checked exceptions in lambdas — how do you deal with them?
Standard functional interfaces can't throw checked exceptions. Wrap and rethrow as `UncheckedIOException`, write your own `ThrowingFunction` interface with a wrapper, or move the I/O out of the lambda.

### 🟣 Q44. Why are stack traces expensive, and how can you avoid the cost?
`fillInStackTrace()` walks the stack. For high-volume, expected failures (validation), use a pre-built exception or override `fillInStackTrace` (the `RuntimeException` constructor with `writableStackTrace = false`) — or return a result type instead.

### 🟣 Q45. Result types vs exceptions in Java 17
A sealed interface can model the outcome explicitly:
```java
sealed interface Result<T> permits Ok, Err {}
record Ok<T>(T value) implements Result<T> {}
record Err<T>(String reason) implements Result<T> {}
```
Use it when failure is a normal business outcome; use exceptions for unexpected failures.

### 🟣 Q46. Stream ordering and parallel `forEach`
`forEach` in a parallel stream doesn't keep order; `forEachOrdered` does (at a cost). `unordered()` can speed up `distinct` and `limit` in parallel.

### 🟣 Q47. What is a stateful lambda and why is it dangerous?
A lambda that reads or writes shared mutable state (e.g. `list.add` inside `map`). In parallel streams it causes races and wrong results; use collectors instead.

### 🟣 Q48. What are the `java.util.random` changes in Java 17?
The `RandomGenerator` interface with new algorithms (`L64X128MixRandom` etc.), selected through `RandomGeneratorFactory`. Use `ThreadLocalRandom` in concurrent code and `SecureRandom` for tokens or passwords.

### 🔴 Q49. What exception-handling standards would you set for a team?
One global handler per service returning `ProblemDetail`, a domain exception hierarchy, no swallowed exceptions, log once at the boundary with context, never log secrets or PII, map external errors at adapters, include error codes that support can search, and alert on error rates rather than individual exceptions.

### 🔴 Q50. When do you push back on "use streams everywhere"?
Hot loops where allocation matters, complex logic that becomes unreadable chains, code that needs checked exceptions or early exits, and debugging-heavy paths. Rule: use streams for clear data transformations and plain loops when they're simpler or measurably faster.

---

### Quick revision
- Checked = recoverable; unchecked = programming error · never return from `finally`
- Streams are lazy and single-use · `flatMap` flattens · `Optional` only as a return type
- Parallel streams use the common pool, so no blocking I/O
- 17 = records + sealed + text blocks + switch expressions + pattern `instanceof`
