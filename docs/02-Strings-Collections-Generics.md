# 02 · Strings, Collections & Generics

> 🟢 Basic · 🔵 Intermediate · 🟣 Senior · 🔴 Lead/Architect

---

## Strings

### 🟢 Q1. Why is `String` immutable?
- **String pool** sharing is only safe if strings can't change.
- **Security:** class names, file paths and URLs can't be altered after a check.
- **Thread safety** for free.
- **Cached hashCode** makes strings fast `HashMap` keys.

### 🟢 Q2. String pool: `"a"` vs `new String("a")`
```java
String s1 = "java";              // pool
String s2 = "java";              // same pooled object
String s3 = new String("java");  // new heap object
s1 == s2;            // true
s1 == s3;            // false
s1 == s3.intern();   // true
```
Since Java 7 the pool lives in the main heap, not PermGen.

### 🟢 Q3. String vs StringBuilder vs StringBuffer
| | Mutable | Thread-safe | Use |
|---|---|---|---|
| `String` | ❌ | ✅ (immutable) | Most values |
| `StringBuilder` | ✅ | ❌ | Building strings in a loop |
| `StringBuffer` | ✅ | ✅ (synchronized) | Legacy; rarely needed |

`a + b` in a single expression is fine — since Java 9 the compiler uses `invokedynamic` (`StringConcatFactory`). In a **loop**, use `StringBuilder`.

### 🔵 Q4. Useful Java 11–17 String APIs
```java
"  hi ".strip();          // Unicode-aware trim
"".isBlank();             // true
"a\nb".lines().count();   // 2
"ab".repeat(3);           // "ababab"
"Hello %s".formatted("Ana");
"text".transform(String::toUpperCase);
```

### 🟣 Q5. Compact Strings (Java 9)
Strings store `byte[]` plus a `coder` flag: Latin-1 uses 1 byte per char, otherwise UTF-16. This roughly halves memory for ASCII-heavy apps. Also **String deduplication** in G1 (`-XX:+UseStringDeduplication`).

---

## Collections

```mermaid
classDiagram
    direction TB
    Iterable <|-- Collection
    Collection <|-- List
    Collection <|-- Set
    Collection <|-- Queue
    Queue <|-- Deque
    Set <|-- SortedSet
    SortedSet <|-- NavigableSet
    List <|.. ArrayList
    List <|.. LinkedList
    Deque <|.. LinkedList
    Deque <|.. ArrayDeque
    Queue <|.. PriorityQueue
    Set <|.. HashSet
    HashSet <|-- LinkedHashSet
    NavigableSet <|.. TreeSet
    Map <|-- SortedMap
    SortedMap <|-- NavigableMap
    Map <|.. HashMap
    HashMap <|-- LinkedHashMap
    NavigableMap <|.. TreeMap
    Map <|.. ConcurrentHashMap
```

### 🟢 Q6. ArrayList vs LinkedList
| Operation | ArrayList | LinkedList |
|---|---|---|
| get(i) | O(1) | O(n) |
| add at end | O(1) amortised | O(1) |
| insert/remove in middle | O(n) shift | O(n) to find, O(1) to link |
| Memory | Compact array | 2 extra pointers per node |
| Cache-friendly | ✅ | ❌ |

**Say:** "ArrayList almost always wins. For queue/stack use `ArrayDeque`."

### 🟢 Q7. HashSet, LinkedHashSet, TreeSet
- `HashSet`: O(1), no order. Backed by a `HashMap`.
- `LinkedHashSet`: insertion order.
- `TreeSet`: sorted, O(log n), red-black tree. Needs `Comparable` or a `Comparator`.

### 🔵 Q8. How does HashMap work internally? *(asked at every level)*
```mermaid
flowchart LR
    K["put(key, value)"] --> H["hash = h ^ (h >>> 16)"]
    H --> I["index = hash & (n-1)"]
    I --> B{bucket empty?}
    B -- yes --> N[store Node]
    B -- no --> E{key equals?}
    E -- yes --> R[replace value]
    E -- no --> L["append to list<br/>(treeify to red-black tree<br/>when list ≥ 8 and table ≥ 64)"]
```
- Default capacity 16, load factor 0.75 → resize (double) when size > 12.
- Since **Java 8**, long chains become trees → worst case O(log n) instead of O(n).
- One `null` key allowed (goes in bucket 0).
- **Mutable keys are dangerous:** change a field used in `hashCode` and the entry is "lost".

### 🔵 Q9. Comparable vs Comparator
```java
record Emp(String name, int age, double salary) {}
list.sort(Comparator.comparing(Emp::age)
        .thenComparing(Emp::salary, Comparator.reverseOrder())
        .thenComparing(Emp::name));
```
`Comparable` = one natural order inside the class. `Comparator` = many external orders.

### 🔵 Q10. Fail-fast vs fail-safe iterators
- **Fail-fast** (`ArrayList`, `HashMap`): throw `ConcurrentModificationException` when the collection is modified during iteration, detected via `modCount`.
- **Fail-safe / weakly consistent** (`CopyOnWriteArrayList`, `ConcurrentHashMap`): iterate over a snapshot or tolerate changes.
```java
list.removeIf(x -> x < 0);           // correct way to remove while looping
```

### 🔵 Q11. Immutable collections (Java 9+)
```java
List.of(1, 2, 3);         // no nulls, unmodifiable
Map.of("a", 1, "b", 2);   // up to 10 pairs; Map.ofEntries for more
List.copyOf(existing);    // defensive copy
stream.toList();          // Java 16: unmodifiable list
Collections.unmodifiableList(x); // a *view*: changes to x still show!
```

### 🔵 Q12. LinkedHashMap as an LRU cache
```java
class LruCache<K, V> extends LinkedHashMap<K, V> {
    private final int capacity;
    LruCache(int capacity) { super(16, 0.75f, true); this.capacity = capacity; } // accessOrder=true
    @Override protected boolean removeEldestEntry(Map.Entry<K, V> e) { return size() > capacity; }
}
```

### 🟣 Q13. ConcurrentHashMap internals (Java 8+)
- No more segments. CAS for an empty bin, `synchronized` on the bin's first node otherwise.
- Reads are lock-free (volatile reads).
- `size()` uses `LongAdder`-style counter cells.
- Atomic compound ops: `computeIfAbsent`, `merge`, `compute`.
- **No null keys or values** (ambiguity between "absent" and "null").
```java
Map<String, LongAdder> counts = new ConcurrentHashMap<>();
counts.computeIfAbsent(word, k -> new LongAdder()).increment();
```

### 🟣 Q14. IdentityHashMap, WeakHashMap, EnumMap
- `EnumMap`/`EnumSet`: array/bit-vector backed, fastest for enum keys.
- `WeakHashMap`: entries are removed when the key is only weakly reachable (caches keyed by objects).
- `IdentityHashMap`: uses `==` (graph traversal, serialization).

### 🔴 Q15. Choosing collections for a high-throughput system
- Pre-size maps (`new HashMap<>(expected * 4 / 3 + 1)`) to avoid rehash storms.
- Primitive collections (Eclipse Collections, fastutil) to avoid boxing for millions of entries.
- Avoid `LinkedList` and large `TreeMap`s in hot paths (pointer chasing, cache misses).
- For shared caches use **Caffeine** (W-TinyLFU) instead of hand-rolled maps.

---

## Generics

### 🟢 Q16. Why generics?
Compile-time type safety and no casts. `List<String>` won't accept an `Integer`.

### 🔵 Q17. Type erasure
Generic types are removed at compile time: `List<String>` and `List<Integer>` are both `List` at runtime. Consequences:
- You can't do `new T()`, `T[]`, `instanceof List<String>`.
- You can't overload `m(List<String>)` and `m(List<Integer>)`.
- Workaround: pass a `Class<T>` token (`Class<T> type`).

### 🔵 Q18. Wildcards and PECS
**P**roducer **E**xtends, **C**onsumer **S**uper.
```java
static double sum(List<? extends Number> nums) {      // read (produce) Numbers
    return nums.stream().mapToDouble(Number::doubleValue).sum();
}
static void fill(List<? super Integer> sink) {         // write (consume) Integers
    sink.add(1); sink.add(2);
}
// Collections.copy(List<? super T> dest, List<? extends T> src)
```

### 🟣 Q19. Bounded and recursive generics
```java
static <T extends Comparable<? super T>> T max(Collection<? extends T> c) { ... }
abstract class Builder<T extends Builder<T>> { abstract T self(); }   // fluent builders
```

### 🟣 Q20. Heap pollution and `@SafeVarargs`
Generic varargs create a `T[]` whose real type is `Object[]`; storing the wrong type compiles but fails later. Mark *safe* final/static/private methods with `@SafeVarargs`.

---

### Quick revision
- `String` immutable + pooled · `StringBuilder` in loops
- HashMap: hash → bucket → list → tree (≥8) · load factor 0.75 · equals/hashCode contract
- `ConcurrentHashMap`: CAS + bin locks, no nulls · `computeIfAbsent` for atomic updates
- PECS · erasure means no `new T()`
