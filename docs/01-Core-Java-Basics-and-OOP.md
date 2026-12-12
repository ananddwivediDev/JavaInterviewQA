# 01 · Core Java Basics & OOP (Java 17)

> **Levels:** 🟢 Basic (0–2 yrs) · 🔵 Intermediate (3–6 yrs) · 🟣 Senior (7–10 yrs) · 🔴 Lead/Architect (10–15+ yrs)
> Every answer starts with the short line to *say* in the interview, then the detail.

---

## 🟢 Basic

### Q1. What are JDK, JRE and JVM?
**Say:** JDK = tools to *build* Java (compiler, jshell, jlink); JRE = what's needed to *run* it; JVM = the engine that executes bytecode.

```mermaid
flowchart LR
    A[Hello.java] -->|javac| B[Hello.class<br/>bytecode]
    B --> C[Class Loader]
    C --> D[Bytecode Verifier]
    D --> E[Interpreter + JIT Compiler]
    E --> F[Native machine code]
    subgraph JVM
      C
      D
      E
    end
```

- Since **Java 11** there is no separate JRE download; you use the JDK or build a slim runtime with `jlink`.
- "Write once, run anywhere": bytecode is the same on every OS; each OS has its own JVM.

### Q2. Primitive types vs wrapper classes?
| Primitive | Size | Default | Wrapper |
|---|---|---|---|
| `byte` | 8 bit | 0 | `Byte` |
| `short` | 16 bit | 0 | `Short` |
| `int` | 32 bit | 0 | `Integer` |
| `long` | 64 bit | 0L | `Long` |
| `float` | 32 bit | 0.0f | `Float` |
| `double` | 64 bit | 0.0d | `Double` |
| `char` | 16 bit (UTF-16) | `'\u0000'` | `Character` |
| `boolean` | JVM-dependent | false | `Boolean` |

**Autoboxing trap:**
```java
Integer a = 127, b = 127;
System.out.println(a == b);   // true  – cached (-128..127)
Integer c = 128, d = 128;
System.out.println(c == d);   // false – different objects
System.out.println(c.equals(d)); // true – always compare wrappers with equals()
```

### Q3. Is Java pass-by-value or pass-by-reference?
**Say:** Always pass-by-value. For objects, the *value of the reference* is copied.
```java
void change(StringBuilder sb) { sb.append(" world"); sb = new StringBuilder("new"); }
var s = new StringBuilder("hello");
change(s);
System.out.println(s); // "hello world" – mutation visible, reassignment not
```

### Q4. The four pillars of OOP
| Pillar | Meaning | Java tool |
|---|---|---|
| **Encapsulation** | Hide state, expose behaviour | `private` fields + methods, records |
| **Abstraction** | Show *what*, hide *how* | interfaces, abstract classes |
| **Inheritance** | Reuse via "is-a" | `extends`, `implements` |
| **Polymorphism** | One interface, many forms | overriding (runtime), overloading (compile-time) |

### Q5. Overloading vs overriding
| | Overloading | Overriding |
|---|---|---|
| When resolved | Compile time | Runtime (dynamic dispatch) |
| Signature | Different params | Same signature |
| Return type | Can differ | Same or covariant (subtype) |
| Access | Any | Same or wider |
| Exceptions | Any | Same, narrower, or none (checked) |
| `static` methods | Yes | No – they are *hidden*, not overridden |

### Q6. `==` vs `equals()`
`==` compares references (or primitive values). `equals()` compares logical content — *if the class overrides it*. `Object.equals` defaults to `==`.

### Q7. `final`, `finally`, `finalize`
- `final` – variable can't be reassigned, method can't be overridden, class can't be extended.
- `finally` – block that always runs after `try`/`catch` (except `System.exit` or JVM crash).
- `finalize()` – **deprecated for removal (Java 18, JEP 421)**. Use `try-with-resources` or `java.lang.ref.Cleaner`.

### Q8. `static` keyword
Belongs to the class, not instances: static fields (shared), static methods (no `this`), static blocks (run once on class init), static nested classes (no outer reference).

### Q9. Access modifiers
| Modifier | Class | Package | Subclass | World |
|---|---|---|---|---|
| `private` | ✅ | ❌ | ❌ | ❌ |
| *(default)* | ✅ | ✅ | ❌ | ❌ |
| `protected` | ✅ | ✅ | ✅ | ❌ |
| `public` | ✅ | ✅ | ✅ | ✅ |

### Q10. Abstract class vs interface (Java 17)
| | Abstract class | Interface |
|---|---|---|
| State | Instance fields | Only `public static final` constants |
| Constructors | Yes | No |
| Methods | Any | abstract, `default` (8), `static` (8), `private` (9) |
| Inheritance | Single | Multiple |
| Use when | Shared state + template | A capability / contract |

---

## 🔵 Intermediate

### Q11. The `equals()` and `hashCode()` contract
1. Equal objects **must** have equal hash codes.
2. Unequal objects *may* share a hash code (collision).
3. If you override one, override both — or `HashMap`/`HashSet` break.

**Java 17 answer: use a record** — it generates both correctly.
```java
public record Money(String currency, long cents) {}
// equals, hashCode, toString, accessors all generated
```

### Q12. Records (Java 16+)
```java
public record Employee(String name, int age) {
    public Employee {                       // compact constructor = validation
        if (age < 18) throw new IllegalArgumentException("age < 18");
        name = name.strip();
    }
    public String initials() { return name.substring(0, 1); }
    public static Employee of(String n) { return new Employee(n, 18); }
}
```
- Fields are `private final`; the class is implicitly `final`.
- Can implement interfaces; cannot extend a class.
- Great for DTOs, value objects, map keys, and pattern matching.
- **Not** good as JPA entities (they need a no-arg constructor and mutability).

### Q13. Sealed classes (Java 17)
Restrict which classes may extend a type, so the compiler knows every subtype.
```java
public sealed interface Shape permits Circle, Square, Rectangle {}
public record Circle(double r) implements Shape {}
public record Square(double side) implements Shape {}
public non-sealed class Rectangle implements Shape { /* open for extension */ }

static double area(Shape s) {
    if (s instanceof Circle c) return Math.PI * c.r() * c.r();   // pattern matching instanceof (16)
    if (s instanceof Square q) return q.side() * q.side();
    if (s instanceof Rectangle) return 0;
    throw new IllegalStateException();
}
```
Subclasses must be `final`, `sealed`, or `non-sealed`. In Java 21 `switch` pattern matching becomes exhaustive over sealed types with no `default` needed.

### Q14. Immutable class — how to build one
1. Make the class `final` (or a record).
2. All fields `private final`.
3. No setters.
4. Defensive-copy mutable inputs **and** outputs.
```java
public final class Order {
    private final List<String> items;
    public Order(List<String> items) { this.items = List.copyOf(items); } // copy + unmodifiable
    public List<String> items() { return items; }                          // already unmodifiable
}
```
Benefits: thread-safe, safe as map keys, cacheable.

### Q15. Composition vs inheritance
**Say:** "Prefer composition." Inheritance couples you to the parent's implementation (fragile base class). Composition delegates to a field and can be swapped at runtime.
```java
// Inheritance smell: Stack extends Vector (JDK mistake) exposes add(index) etc.
class AuditedList<E> {                       // composition
    private final List<E> delegate = new ArrayList<>();
    void add(E e) { log(e); delegate.add(e); }
    private void log(E e) { System.out.println("add " + e); }
}
```

### Q16. Static vs dynamic binding
Private, static and final methods plus fields bind at compile time. Instance methods bind at runtime by the object's actual class.
```java
class A { String name = "A"; String who() { return "A"; } }
class B extends A { String name = "B"; @Override String who() { return "B"; } }
A x = new B();
x.name;  // "A" – fields are NOT polymorphic
x.who(); // "B"
```

### Q17. Inner class types
| Type | Has outer `this`? | Typical use |
|---|---|---|
| Static nested | No | Builder, Node in a list |
| Inner (non-static) | Yes (memory-leak risk) | Iterator over outer data |
| Local | Yes (effectively final captures) | One-off helper inside a method |
| Anonymous | Yes | Before lambdas; still for abstract classes |

### Q18. `var` (Java 10)
Local type inference — only for local variables, for-loops and lambda params (11). The type is still static.
```java
var map = new HashMap<String, List<Integer>>();  // good: removes noise
var x = getSomething();                          // bad: reader can't see the type
```

### Q19. Text blocks & switch expressions
```java
String json = """
    { "name": "%s", "age": %d }
    """.formatted("Ana", 30);

int days = switch (month) {
    case FEB -> leap ? 29 : 28;
    case APR, JUN, SEP, NOV -> 30;
    default -> {
        log("31-day month");
        yield 31;
    }
};
```

### Q20. Object class methods you should know
`equals`, `hashCode`, `toString`, `getClass`, `clone`, `wait`/`notify`/`notifyAll`, `finalize` (deprecated).

---

## 🟣 Senior

### Q21. Why is `clone()` considered broken? What instead?
`Cloneable` is a marker with no `clone()` method; `Object.clone` is protected, does a shallow copy, bypasses constructors, and throws a checked exception. **Use copy constructors or static factories** (`List.copyOf`, `new ArrayList<>(other)`), or records with `with`-style methods.

### Q22. Liskov Substitution violation example
```java
class Rectangle { void setWidth(int w){} void setHeight(int h){} }
class Square extends Rectangle { /* setWidth also sets height */ }
// Code that sets width=2, height=3 and expects area 6 breaks with Square.
```
**Fix:** don't model Square as a mutable Rectangle subtype; use an immutable `Shape` hierarchy (sealed + records).

### Q23. How does the JVM resolve a virtual call? (vtable)
Each class has a method table. `invokevirtual` looks up the slot at runtime. The JIT turns most calls into direct calls through **inline caching**: monomorphic sites (one type seen) get inlined, bimorphic sites get two checks, and megamorphic sites fall back to the vtable. This is why "interface-heavy" code is usually not slow.

### Q24. Class loading and initialisation order
```mermaid
flowchart TD
    L[Loading] --> V[Verification] --> P[Preparation<br/>static fields = defaults] --> R[Resolution] --> I[Initialization<br/>static blocks in order]
```
Order for `new Child()`: parent static blocks → child static blocks (first use only) → parent instance initialisers + constructor → child instance initialisers + constructor.

Class loader hierarchy: **Bootstrap** (java.base) → **Platform** → **Application/System** → custom. Parent-first delegation stops apps replacing `java.lang.String`.

### Q25. Java Platform Module System (Java 9)
```java
// module-info.java
module com.acme.billing {
    requires java.sql;
    requires transitive com.acme.common;
    exports com.acme.billing.api;          // only this package is visible
    opens com.acme.billing.model to com.fasterxml.jackson.databind; // reflection
    uses com.acme.billing.spi.TaxProvider;
}
```
Strong encapsulation: since **Java 17 (JEP 403)** internal JDK APIs such as `sun.misc.*` are locked down (`--add-opens` needed).

### Q26. Reflection costs and alternatives
Reflection is slow-ish (now implemented with method handles since Java 18), breaks encapsulation, and is invisible to refactoring tools. Alternatives: `MethodHandles`, code generation (annotation processors, MapStruct), or records with explicit accessors.

### Q27. What changed between Java 8 and 17 that matters day-to-day?
| Version | Feature |
|---|---|
| 9 | Modules, `List.of`, JShell, private interface methods |
| 10 | `var` |
| 11 (LTS) | `HttpClient`, `String.isBlank/strip/lines/repeat`, `Files.readString` |
| 14 | Switch expressions, helpful NullPointerExceptions |
| 15 | Text blocks, ZGC/Shenandoah production-ready |
| 16 | Records, pattern matching `instanceof`, `Stream.toList()` |
| 17 (LTS) | Sealed classes, strong encapsulation of JDK internals, new macOS rendering, `RandomGenerator` |

---

## 🔴 Lead / Architect

### Q28. How do you enforce OOP/design quality across a 50-developer codebase?
- **Architecture tests** with ArchUnit (e.g. "controllers must not call repositories").
- Modular boundaries: Gradle/Maven modules or JPMS; package-private by default.
- Static analysis in CI: SonarQube quality gate, Error Prone, SpotBugs, Checkstyle.
- ADRs (Architecture Decision Records) for why, not only what.
- Golden paths: shared templates for services so the right thing is the easy thing.

### Q29. Migrating a large codebase from Java 8 → 17
1. Upgrade build tools and plugins first (Maven Compiler 3.8+, Surefire 3).
2. Run `jdeps --jdk-internals` to find internal API usage.
3. Fix removed modules: JAXB, JAX-WS and CORBA were removed in Java 11 → add Jakarta dependencies.
4. Replace `--illegal-access` hacks with targeted `--add-opens`.
5. Upgrade frameworks: Spring Boot 3 needs Java 17 **and** moves `javax.*` → `jakarta.*`.
6. Run on 17 first while still compiling to 8, then raise `--release 17`.
7. Re-baseline GC: G1 is the default; consider ZGC for low latency.

### Q30. When would you **not** use inheritance or deep abstraction?
When requirements are unstable (premature abstraction is costlier than duplication: the "rule of three"), when the team is junior, or when performance-critical code needs monomorphic call sites. Favour data-oriented design (records + sealed types + pure functions) for domain models with many variants.

---

### Quick revision
- Pass-by-value always · records for value objects · sealed for closed hierarchies
- Override `equals` + `hashCode` together · prefer composition · immutable by default
- Java 17 = LTS with records, sealed, pattern-matching `instanceof`, text blocks, switch expressions
