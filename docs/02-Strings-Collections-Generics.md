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

## More frequently asked questions (Q21–Q50)

### 🟢 Q21. How do you compare strings correctly?
`a.equals(b)` for content, `equalsIgnoreCase` for case-insensitive, `compareTo` for ordering. To avoid an NPE put the literal first (`"YES".equals(input)`) or use `Objects.equals(a, b)`.

### 🟢 Q22. How many objects does `new String("hi")` create?
Up to two: the `"hi"` literal in the pool (if it isn't already there) and a new object on the heap.

### 🟢 Q23. Why is `char[]` preferred over `String` for passwords?
A `String` is immutable and may stay in memory (and the pool) until GC; a `char[]` can be wiped with `Arrays.fill(pwd, '\0')` right after use. This is why `Console.readPassword()` returns `char[]`.

### 🟢 Q24. `split`, `join` and `StringJoiner`
```java
"a,b,,c".split(",");             // [a, b, , c]  (trailing empty strings removed)
String.join("-", List.of("a", "b")); // "a-b"
var j = new StringJoiner(", ", "[", "]"); j.add("x").add("y"); // "[x, y]"
```
`split` takes a **regex**, so `"a.b".split("\\.")`.

### 🟢 Q25. Array vs ArrayList
An array has a fixed size, can hold primitives, and is covariant (`Object[] o = new String[1]` compiles but fails at runtime with `ArrayStoreException`). An `ArrayList` grows automatically, holds objects only, is generic and invariant.

### 🟢 Q26. How does ArrayList grow?
When full it grows to about 1.5× (`old + old >> 1`) and copies the array. Pre-size it with `new ArrayList<>(expected)` when you know the size.

### 🟢 Q27. HashMap vs Hashtable vs ConcurrentHashMap
| | HashMap | Hashtable | ConcurrentHashMap |
|---|---|---|---|
| Thread-safe | ❌ | ✅ (one lock for all) | ✅ (fine-grained) |
| Null key/value | 1 key + values | ❌ | ❌ |
| Status | Default | Legacy | Use for concurrency |

### 🟢 Q28. HashMap vs TreeMap vs LinkedHashMap
HashMap: no order, O(1). LinkedHashMap: insertion (or access) order. TreeMap: sorted by key, O(log n), and navigation methods (`floorKey`, `headMap`, `ceilingEntry`).

### 🟢 Q29. How do you iterate a Map?
```java
for (var e : map.entrySet()) System.out.println(e.getKey() + "=" + e.getValue());
map.forEach((k, v) -> System.out.println(k + "=" + v));
```
Iterate `entrySet()` rather than `keySet()` + `get()` (that does two lookups).

### 🟢 Q30. Queue vs Deque vs Stack
`Queue` = FIFO (`offer`/`poll`). `Deque` = both ends, and also works as a stack (`push`/`pop`). `Stack` is a legacy synchronized class; use `ArrayDeque` instead.

### 🔵 Q31. What is `PriorityQueue` and how is it implemented?
A binary min-heap in an array: `offer`/`poll` are O(log n), `peek` O(1). Pass a comparator for a max-heap (`Comparator.reverseOrder()`). Iteration order is **not** sorted.

### 🔵 Q32. How do you make a collection thread-safe?
`Collections.synchronizedList(...)` (you must still lock manually when iterating), or better the concurrent classes: `ConcurrentHashMap`, `CopyOnWriteArrayList` (read-heavy), `ConcurrentLinkedQueue`, `BlockingQueue` implementations.

### 🔵 Q33. CopyOnWriteArrayList — when to use it
Every write copies the whole array; reads are lock-free over a snapshot. Good for rarely-changed listener lists, bad for write-heavy data.

### 🔵 Q34. `Arrays.asList` vs `List.of`
`Arrays.asList` is fixed-size but **writable** (`set` works), backed by the array, and allows nulls. `List.of` is fully unmodifiable and rejects nulls.

### 🔵 Q35. How do you remove duplicates from a list while keeping order?
`new ArrayList<>(new LinkedHashSet<>(list))` or `list.stream().distinct().toList()`.

### 🔵 Q36. How do you sort a Map by value?
```java
map.entrySet().stream()
   .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
   .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
```

### 🔵 Q37. What happens if a HashMap key's hashCode changes after insertion?
The entry sits in the bucket for the *old* hash, so `get` with the changed key usually misses and the entry leaks. Keys must be immutable — records, `String` or `Integer`.

### 🔵 Q38. Why must HashMap capacity be a power of two?
So `hash & (n - 1)` can replace the slower `%` to find the bucket; the spread step `h ^ (h >>> 16)` mixes high bits in so they still matter.

### 🔵 Q39. What does `Iterator.remove()` do differently from `list.remove()`?
It removes the current element safely during iteration and updates the expected `modCount`, so there is no `ConcurrentModificationException`.

### 🔵 Q40. `Collections` utility methods worth knowing
`sort`, `reverse`, `shuffle`, `frequency`, `max`/`min`, `nCopies`, `unmodifiableX`, `synchronizedX`, `emptyList`, `singletonList`, `binarySearch`.

### 🔵 Q41. `NavigableMap` example: find the price tier for an amount
```java
NavigableMap<Integer, String> tiers = new TreeMap<>(Map.of(0, "BRONZE", 1000, "SILVER", 5000, "GOLD"));
tiers.floorEntry(2500).getValue();   // "SILVER"
```

### 🔵 Q42. Generic method vs generic class
```java
class Box<T> { T value; }                                   // generic class
static <T> List<T> listOf2(T a, T b) { return List.of(a, b); } // generic method
```

### 🔵 Q43. Can you create a generic array?
Not directly (`new T[]` is illegal because of erasure). Use `List<T>`, or `(T[]) Array.newInstance(type, n)` with a `Class<T>` token.

### 🔵 Q44. Raw types — why avoid them?
A raw `List` turns off generic type checks, so `ClassCastException`s appear far from the cause. They exist only for pre-Java-5 compatibility.

### 🟣 Q45. What is `Spliterator`?
"Splittable iterator" used by streams for parallelism: `trySplit`, `tryAdvance`, and characteristics such as `SIZED`, `ORDERED`, `IMMUTABLE`. Arrays and `ArrayList` split well; `LinkedList` doesn't.

### 🟣 Q46. How does `TreeMap` handle a comparator inconsistent with `equals`?
It uses only the comparator, so two keys that compare as 0 are treated as the same key even if `equals` is false (a `BigDecimal` example: `2.0` and `2.00`). Sets and maps then disagree with `HashSet`/`HashMap`.

### 🟣 Q47. Memory overhead of boxed collections
A `List<Integer>` of 1M elements costs roughly 16 MB (object headers + references) against 4 MB for `int[]`. For big data use primitive arrays, `IntStream`, or primitive collection libraries.

### 🟣 Q48. What does `String.intern()` cost, and when would you use it?
It looks up a native hash table and can slow down if overused. Use it only for a small, highly repetitive set of strings (e.g. parsed enum-like values); G1 string deduplication is usually the better option.

### 🔴 Q49. How do you choose a cache implementation for a service?
Local (Caffeine) for per-instance hot data with a size bound and TTL. Distributed (Redis) when instances must share or data is expensive to recompute. Two-level (Caffeine + Redis) for hot keys. Always define eviction, TTL, invalidation and metrics (hit rate).

### 🔴 Q50. A team stores 50M objects in a `HashMap` and GC pauses are long. What do you suggest?
Measure first (heap dump, allocation profile). Options: pre-size the map, use primitive-keyed maps, compress or encode values, move the data off-heap (Chronicle Map) or to Redis, or use ZGC. Often the real fix is not keeping all that data in memory.

---

### Quick revision
- `String` immutable + pooled · `StringBuilder` in loops
- HashMap: hash → bucket → list → tree (≥8) · load factor 0.75 · equals/hashCode contract
- `ConcurrentHashMap`: CAS + bin locks, no nulls · `computeIfAbsent` for atomic updates
- PECS · erasure means no `new T()`
