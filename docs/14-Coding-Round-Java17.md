# 14 · Coding Round in Java 17 — 50 Most-Asked Problems

> All 50 solutions are runnable and self-tested on Java 17:
> **Q1–Q22** → `src/interview/CodingProblems.java` · **Q23–Q50** → `src/interview/MoreCodingProblems.java`
> Run: `javac -d out src/interview/*.java && java -cp out interview.CodingProblems && java -cp out interview.MoreCodingProblems`

## How to behave in a live coding round
1. Restate the problem and confirm the input/output with an example.
2. Ask about edge cases: empty, null, duplicates, negatives, huge input.
3. Say the brute force and its complexity, then improve it.
4. Code cleanly with meaningful names; talk while you type.
5. Dry-run one example by hand; state the time and space complexity.

## Pattern cheat-sheet
| Pattern | Clue in the question | Problems below |
|---|---|---|
| Hash map / counting | "find pair / count / duplicate / group" | Q3, Q4, Q7, Q13, Q32 |
| Two pointers | sorted array, palindrome, in-place | Q2, Q10, Q24, Q25 |
| Sliding window | "longest/shortest substring/subarray" | Q5 |
| Stack / deque | matching, "next greater", undo | Q6 |
| Binary search | sorted, rotated, "minimum that satisfies" | Q11, Q30, Q46 |
| Heap | "top K", "k-th largest", merge K lists | Q13, Q31 |
| Sort + sweep | intervals, meetings | Q12 |
| Fast/slow pointers | cycle, middle, n-th from end | Q15, Q29, Q38, Q39 |
| Tree recursion / BFS | depth, validate, levels, LCA | Q40–Q43 |
| Graph DFS/BFS | grids, islands, connectivity | Q44 |
| Dynamic programming | "number of ways", "min/max with choices" | Q8, Q16, Q17, Q45, Q46 |
| Concurrency | threads, ordering, producer–consumer | Q20, Q21, Q49, Q50 |

---

## 🟢 Basic (0–2 yrs)

### 🟢 Q1. Reverse a string without `StringBuilder.reverse()`
Swap characters from both ends of a `char[]`. O(n) time.

### 🟢 Q2. Check a palindrome, ignoring case and symbols
Two pointers, skipping non-alphanumeric characters, comparing lower-cased. O(n), O(1) space.

### 🟢 Q3. Check whether two strings are anagrams
`int[26]` counts: increment for one string, decrement for the other, then check all zeros. O(n).

### 🟢 Q4. First non-repeated character
```java
s.chars().mapToObj(c -> (char) c)
 .collect(Collectors.groupingBy(Function.identity(), LinkedHashMap::new, Collectors.counting()))
 .entrySet().stream().filter(e -> e.getValue() == 1).map(Map.Entry::getKey).findFirst();
```

### 🟢 Q5. Longest substring without repeating characters
Sliding window with a last-seen index map; move `left` past the previous occurrence. O(n).

### 🟢 Q6. Valid parentheses
Push openers onto an `ArrayDeque`; on a closer, pop and compare. The string is valid if the stack ends empty. O(n).

### 🟢 Q7. Two Sum
A map from value to index; for each number look up `target - x`. O(n).

### 🟢 Q8. Maximum subarray sum (Kadane)
`cur = max(x, cur + x)`; `best = max(best, cur)`. O(n).

### 🟢 Q9. Missing number in 0..n
XOR all indices and values (or `n(n+1)/2 − sum`). O(n), O(1) space.

### 🟢 Q10. Move zeros to the end keeping order
A write pointer copies the non-zeros forward, then fill the rest with zeros. O(n).

### 🟢 Q11. Binary search
`mid = (lo + hi) >>> 1` to avoid overflow; adjust `lo`/`hi`. O(log n).

## 🔵🟣 Classic follow-ups (also in CodingProblems.java)

### 🔵 Q12. Merge overlapping intervals
Sort by start; extend the last merged interval or start a new one. O(n log n).

### 🔵 Q13. Top K frequent elements
A frequency map + a min-heap of size k. O(n log k).

### 🔵 Q14. Reverse a linked list
Iterative prev/curr/next pointer swap. O(n), O(1).

### 🔵 Q15. Detect a cycle in a linked list
Floyd: slow moves 1 step, fast moves 2; if they meet there's a cycle. O(n), O(1).

### 🔵 Q16. Fibonacci with memoisation
Cache results in a map, or iterate with two variables. O(n).

### 🔵 Q17. Climbing stairs (1 or 2 steps)
The same recurrence as Fibonacci with O(1) space.

### 🔵 Q18. Highest-paid employee per department (streams)
`groupingBy(Employee::dept, TreeMap::new, maxBy(comparingDouble(Employee::salary)))`.

### 🔵 Q19. Second-highest salary (streams)
`map(salary).distinct().sorted(reverseOrder()).skip(1).findFirst()`.

### 🟣 Q20. Print odd and even numbers alternately with two threads
A shared lock + counter; each thread waits until it's its turn, prints, increments and calls `notifyAll()`. Use `while` around `wait()`.

### 🟣 Q21. Fetch two things in parallel and combine them
`supplyAsync(..., ioPool)` twice, `thenCombine`, `orTimeout`, `join`, and shut down the pool in `finally`.

### 🟣 Q22. Implement an LRU cache
`LinkedHashMap(capacity, 0.75f, true)` + override `removeEldestEntry`. For thread safety, wrap it or use Caffeine.

---

## 🔵 Intermediate (3–6 yrs)

### 🔵 Q23. Rotate an array by k
Three reversals: the whole array, the first k, the rest. O(n), O(1).

### 🔵 Q24. Container with most water
Two pointers from both ends; move the shorter side. O(n).

### 🔵 Q25. Three Sum
Sort, fix one element, two-pointer the rest, skip duplicates. O(n²).

### 🔵 Q26. Product of array except self (no division)
Prefix products left to right, then multiply by suffix products right to left. O(n).

### 🔵 Q27. Best time to buy and sell stock
Track the minimum price so far and the best profit. O(n).

### 🔵 Q28. Majority element
Boyer–Moore voting: keep a candidate and a counter. O(n), O(1).

### 🔵 Q29. Find the duplicate number without modifying the array
Treat the values as next pointers and run Floyd's cycle detection. O(n), O(1).

### 🔵 Q30. Search in a rotated sorted array
In binary search one half is always sorted; check whether the target lies in that half. O(log n).

### 🔵 Q31. K-th largest element
A min-heap of size k (O(n log k)), or quickselect (average O(n)).

### 🔵 Q32. Group anagrams
Key = sorted characters; `groupingBy(key, LinkedHashMap::new, toList())`. O(n · k log k).

### 🔵 Q33. String compression ("aabccc" → "a2b1c3")
Count runs with an inner loop and append char + count; return the original if it isn't shorter.

### 🔵 Q34. Longest common prefix
Start with the first word; shorten the prefix until every word starts with it.

### 🔵 Q35. Reverse the words in a sentence
`strip()`, `split("\\s+")`, reverse the list, `String.join(" ", …)`.

### 🔵 Q36. Roman numeral to integer
Add each value; subtract it when it's smaller than the next one (IV, IX, CM).

### 🔵 Q37. Merge two sorted linked lists
A dummy head and a tail pointer; attach the smaller node each step. O(n + m).

### 🔵 Q38. Middle of a linked list
Slow/fast pointers; when fast reaches the end, slow is in the middle.

### 🔵 Q39. Remove the n-th node from the end in one pass
Advance fast n + 1 steps from a dummy node, then move both until fast is null; unlink `slow.next`.

---

## 🟣 Senior (7–10 yrs)

### 🟣 Q40. Binary tree level-order traversal
BFS with an `ArrayDeque`, processing `queue.size()` nodes per level. O(n).

### 🟣 Q41. Maximum depth of a binary tree
`1 + max(depth(left), depth(right))`. O(n).

### 🟣 Q42. Validate a binary search tree
Recursion with (min, max) bounds as `long`, so `Integer.MIN/MAX_VALUE` values work. O(n).

### 🟣 Q43. Lowest common ancestor in a BST
Walk down: if both values are smaller go left, if both are larger go right, otherwise you've found it. O(h).

### 🟣 Q44. Number of islands
For each '1', count it and DFS-sink its connected land. O(rows × cols).

### 🟣 Q45. Coin change (fewest coins)
Bottom-up DP: `dp[a] = min(dp[a], dp[a - coin] + 1)`. O(amount × coins).

### 🟣 Q46. Longest increasing subsequence
Patience sorting: keep the smallest tail per length and binary-search the position. O(n log n).

### 🟣 Q47. All primes up to n
Sieve of Eratosthenes, starting each inner loop at i². O(n log log n).

### 🟣 Q48. Spiral order of a matrix
Shrink the top/bottom/left/right boundaries after each side. O(rows × cols).

### 🟣 Q49. Producer–consumer
An `ArrayBlockingQueue` (`put` blocks when full, `take` blocks when empty) and a poison-pill value to stop the consumer. Restore the interrupt flag on `InterruptedException`.

### 🟣 Q50. Thread-safe counter under heavy concurrency
`AtomicLong`/`LongAdder` with an `ExecutorService` and a `CountDownLatch` to wait for all tasks. Explain why `count++` on a plain `long` loses updates.

---

## 🔴 Lead / Architect — low-level design (LLD) rounds
At this level the coding round is usually designing and coding a small system in 45 minutes:

| LLD problem | What they look for |
|---|---|
| Parking lot | Entities, a strategy for spot allocation, a pricing strategy, concurrency on spot assignment |
| Rate-limiter library | Pluggable algorithms (interface + token bucket/sliding window), thread safety, per-key buckets |
| In-memory cache with TTL + LRU | `ConcurrentHashMap` + scheduled or lazy expiry, an eviction-policy interface |
| Elevator system | State pattern, a scheduling strategy, sealed events |
| Splitwise / expense sharing | Domain model, balance simplification, immutability |
| Job scheduler | Priority queue, worker pool, retries, idempotency |
| Logger framework | Chain of responsibility, appenders, async logging with a bounded queue |

```mermaid
flowchart LR
    R[Clarify use cases] --> E[Identify entities<br/>records / enums]
    E --> I[Define interfaces<br/>strategies, repositories]
    I --> C[Core service with<br/>clear responsibilities]
    C --> T[Thread safety +<br/>extensibility points]
    T --> X[Walk through one scenario<br/>+ unit test outline]
```

### Practice plan
- **Week 1:** Q1–Q22, 3 a day, 20 minutes each.
- **Week 2:** Q23–Q39, explaining the complexity out loud.
- **Week 3:** Q40–Q50 plus re-solving any you got wrong.
- **Week 4:** 3 LLD problems and mock interviews.
