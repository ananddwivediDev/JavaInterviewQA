# 14 · Coding Round in Java 17

> Every solution below is in **`src/interview/CodingProblems.java`**, which compiles on Java 17 and self-tests (22 checks).
> Run it: `javac -d out src/interview/CodingProblems.java && java -cp out interview.CodingProblems`

## How to behave in a live coding round
1. Restate the problem and confirm the input/output with an example.
2. Ask about edge cases: empty, null, duplicates, negatives, huge input.
3. Say the brute force and its complexity, then improve it.
4. Code cleanly with meaningful names; talk while you type.
5. Dry-run one example by hand; state the time and space complexity.

## Pattern cheat-sheet
| Pattern | Clue in the question | Example |
|---|---|---|
| Hash map | "find pair/count/duplicate" | Two Sum, first non-repeated char |
| Two pointers | sorted array, palindrome, in-place | Palindrome, move zeros |
| Sliding window | "longest/shortest substring/subarray" | Longest unique substring |
| Stack | matching, "next greater" | Valid brackets |
| Binary search | sorted, "minimum that satisfies" | Search, rotated array |
| Heap | "top K", "k-th largest", merge K lists | Top K frequent |
| Sort + sweep | intervals, meetings | Merge intervals |
| Fast/slow pointers | cycle, middle of list | Floyd's cycle |
| DP | "number of ways", "max/min with choices" | Climbing stairs, Kadane |
| BFS/DFS | grids, graphs, levels | Number of islands |

---

## 🟢 Basic (0–2 yrs)

| Problem | Key idea | Complexity |
|---|---|---|
| Reverse a string | Swap from both ends | O(n) |
| Palindrome (ignore case/symbols) | Two pointers, skip non-alphanumerics | O(n) |
| Anagram | `int[26]` counts | O(n) |
| First non-repeated character | `groupingBy` into a `LinkedHashMap` | O(n) |
| Missing number 0..n | XOR, or sum formula | O(n), O(1) space |
| Move zeros to the end | Write pointer | O(n) |
| Fibonacci | Memoisation / iterative | O(n) |

```java
static Optional<Character> firstNonRepeated(String s) {
    return s.chars().mapToObj(c -> (char) c)
        .collect(Collectors.groupingBy(Function.identity(), LinkedHashMap::new, Collectors.counting()))
        .entrySet().stream().filter(e -> e.getValue() == 1).map(Map.Entry::getKey).findFirst();
}
```

## 🔵 Intermediate (3–6 yrs)

| Problem | Key idea | Complexity |
|---|---|---|
| Two Sum | Map value → index | O(n) |
| Longest substring without repeats | Sliding window + last-seen map | O(n) |
| Valid brackets | `ArrayDeque` stack + switch expression | O(n) |
| Max subarray | Kadane | O(n) |
| Binary search | `(lo + hi) >>> 1` avoids overflow | O(log n) |
| Reverse linked list | prev/curr/next | O(n) |
| Detect cycle | Floyd fast/slow | O(n), O(1) |
| LRU cache | `LinkedHashMap(accessOrder=true)` + `removeEldestEntry` | O(1) |

```java
static int longestUniqueSubstring(String s) {
    Map<Character, Integer> last = new HashMap<>();
    int best = 0;
    for (int left = 0, right = 0; right < s.length(); right++) {
        char c = s.charAt(right);
        if (last.containsKey(c) && last.get(c) >= left) left = last.get(c) + 1;
        last.put(c, right);
        best = Math.max(best, right - left + 1);
    }
    return best;
}
```

## 🟣 Senior (7–10 yrs)

| Problem | Key idea | Complexity |
|---|---|---|
| Merge intervals | Sort by start, then sweep | O(n log n) |
| Top K frequent | Frequency map + min-heap of size k | O(n log k) |
| Top earner per department | `groupingBy(dept, maxBy(salary))` | O(n) |
| Odd/even printer with 2 threads | `wait`/`notifyAll` on a shared lock | — |
| Parallel fetch | `CompletableFuture.thenCombine` + `orTimeout` + own executor | — |
| Thread-safe counter / rate limiter | `AtomicLong` / token bucket (see doc 12) | — |

```java
static List<Integer> topKFrequent(int[] nums, int k) {
    Map<Integer, Long> freq = Arrays.stream(nums).boxed()
        .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
    PriorityQueue<Map.Entry<Integer, Long>> heap = new PriorityQueue<>(Map.Entry.comparingByValue());
    for (var e : freq.entrySet()) { heap.offer(e); if (heap.size() > k) heap.poll(); }
    List<Integer> res = new ArrayList<>();
    while (!heap.isEmpty()) res.add(heap.poll().getKey());
    Collections.reverse(res);
    return res;
}
```

## 🔴 Lead / Architect (10–15+ yrs)
Coding rounds at this level are usually **low-level design** (LLD) in Java. Practise designing and coding these in 45 minutes, with classes, interfaces and the key methods:

| LLD problem | What they look for |
|---|---|
| Parking lot | Entities, strategy for spot allocation, pricing strategy, concurrency on spot assignment |
| Rate limiter library | Pluggable algorithms (interface + token bucket/sliding window), thread safety, per-key buckets |
| In-memory cache with TTL + LRU | `ConcurrentHashMap` + `ScheduledExecutorService` / lazy expiry, eviction policy interface |
| Elevator system | State pattern, scheduling strategy, sealed events |
| Splitwise / expense sharing | Domain model, balance simplification, immutability |
| Job scheduler | Priority queue, worker pool, retries, idempotency |
| Logger framework | Chain of responsibility, appenders, async logging with a bounded queue |

**Template for any LLD answer**
```mermaid
flowchart LR
    R[Clarify use cases] --> E[Identify entities<br/>records / enums]
    E --> I[Define interfaces<br/>strategies, repositories]
    I --> C[Core service with<br/>clear responsibilities]
    C --> T[Thread safety +<br/>extensibility points]
    T --> X[Walk through one scenario<br/>+ unit test outline]
```

---

### Practice plan
- **Week 1–2:** the Basic + Intermediate tables, 2 problems a day, timed at 20 minutes.
- **Week 3:** Senior problems, plus explaining the complexity out loud.
- **Week 4:** 3 LLD problems, then mock interviews.
