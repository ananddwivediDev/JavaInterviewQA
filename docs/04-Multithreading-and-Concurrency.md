# 04 · Multithreading & Concurrency

> 🟢 Basic · 🔵 Intermediate · 🟣 Senior · 🔴 Lead/Architect

---

## 🟢 Basic

### Q1. Process vs thread
A process has its own memory. Threads share the process's heap but each has its own **stack** and program counter. Threads are cheaper to create and switch, but shared memory means races.

### Q2. Ways to create a thread
```java
new Thread(() -> System.out.println("run")).start();         // Runnable lambda
Callable<Integer> task = () -> 42;                           // returns a value, can throw
try (ExecutorService pool = Executors.newFixedThreadPool(4)) { // AutoCloseable since Java 19
    Future<Integer> f = pool.submit(task);
    System.out.println(f.get());
}
```
**Say:** "In production I never create raw threads; I use an `ExecutorService` sized for the workload." (On Java 17, call `pool.shutdown()` in a `finally` block — `ExecutorService` only became `AutoCloseable` in Java 19.)

### Q3. Thread lifecycle
```mermaid
stateDiagram-v2
    [*] --> NEW
    NEW --> RUNNABLE: start()
    RUNNABLE --> BLOCKED: waiting for monitor lock
    BLOCKED --> RUNNABLE: lock acquired
    RUNNABLE --> WAITING: wait() / join() / park()
    WAITING --> RUNNABLE: notify() / unpark()
    RUNNABLE --> TIMED_WAITING: sleep(ms) / wait(ms)
    TIMED_WAITING --> RUNNABLE: timeout / notify
    RUNNABLE --> TERMINATED: run() ends
    TERMINATED --> [*]
```

### Q4. `start()` vs `run()`
`start()` creates a new thread that calls `run()`. Calling `run()` directly just runs it on the *current* thread.

### Q5. `sleep()` vs `wait()`
| | `Thread.sleep` | `Object.wait` |
|---|---|---|
| Releases lock? | ❌ No | ✅ Yes |
| Called on | Thread (static) | Monitor object, inside `synchronized` |
| Woken by | Timeout | `notify`/`notifyAll` or timeout |

### Q6. `synchronized`
Every object has a monitor. A `synchronized` method or block lets one thread at a time in, and gives a *happens-before* edge, so changes are visible to the next thread that takes the lock.
```java
class Counter {
    private int count;
    public synchronized void inc() { count++; }   // count++ is read-modify-write, not atomic
    public synchronized int get() { return count; }
}
```

---

## 🔵 Intermediate

### Q7. `volatile`
Guarantees **visibility** and ordering (no caching or reordering across it). It does **not** make `count++` atomic.
Use it for flags: `private volatile boolean running = true;`

### Q8. Java Memory Model — happens-before (the rules to quote)
1. Program order within a thread.
2. Unlock of a monitor → later lock of the same monitor.
3. Write to `volatile` → later read of that variable.
4. `Thread.start()` → everything the started thread does.
5. Everything in a thread → another thread's `join()` returning.
6. Final fields are visible after the constructor finishes (if `this` doesn't escape).

### Q9. Atomic classes and CAS
```java
AtomicInteger hits = new AtomicInteger();
hits.incrementAndGet();                         // lock-free compare-and-swap loop
LongAdder adder = new LongAdder(); adder.increment(); // better under heavy contention
```
**ABA problem:** a value changes A→B→A and CAS can't tell. Fix with `AtomicStampedReference`.

### Q10. `ReentrantLock` vs `synchronized`
| | `synchronized` | `ReentrantLock` |
|---|---|---|
| tryLock / timeout | ❌ | ✅ |
| Interruptible wait | ❌ | ✅ `lockInterruptibly()` |
| Fairness option | ❌ | ✅ |
| Multiple conditions | ❌ | ✅ `newCondition()` |
| Auto release | ✅ | ❌ must `unlock()` in `finally` |
```java
lock.lock();
try { /* critical section */ } finally { lock.unlock(); }
```
Also: `ReadWriteLock` (many readers / one writer) and `StampedLock` (optimistic reads).

### Q11. Executor types and thread-pool sizing
| Factory | Pool | Risk |
|---|---|---|
| `newFixedThreadPool(n)` | n threads, **unbounded** queue | OOM if tasks pile up |
| `newCachedThreadPool()` | unbounded threads | thread explosion |
| `newSingleThreadExecutor()` | 1 thread | ordering guaranteed |
| `newScheduledThreadPool(n)` | timers | — |
| `newWorkStealingPool()` | ForkJoin | CPU tasks |

**Production:** build `ThreadPoolExecutor` yourself with a **bounded queue** and a rejection policy.
```java
var pool = new ThreadPoolExecutor(
    8, 16, 60, TimeUnit.SECONDS,
    new ArrayBlockingQueue<>(1_000),
    new ThreadPoolExecutor.CallerRunsPolicy());   // back-pressure
```
Sizing: CPU-bound ≈ number of cores; I/O-bound ≈ cores × (1 + wait time / compute time).

### Q12. CompletableFuture
```java
CompletableFuture<User>  user  = CompletableFuture.supplyAsync(() -> userApi.get(id), ioPool);
CompletableFuture<List<Order>> orders = CompletableFuture.supplyAsync(() -> orderApi.list(id), ioPool);

UserView view = user.thenCombine(orders, UserView::new)
    .orTimeout(2, TimeUnit.SECONDS)
    .exceptionally(ex -> UserView.fallback(id))
    .join();

CompletableFuture.allOf(f1, f2, f3).join();   // wait for all
CompletableFuture.anyOf(f1, f2).join();       // first to finish
```
`thenApply` = map, `thenCompose` = flatMap, `thenCombine` = zip. **Always pass your own executor** for I/O work.

### Q13. Synchronisers
| Class | Purpose |
|---|---|
| `CountDownLatch` | Wait until N events happen (one-shot) |
| `CyclicBarrier` | N threads wait for each other, reusable |
| `Semaphore` | Limit concurrent access (e.g. 10 DB calls) |
| `Phaser` | Dynamic, multi-phase barrier |
| `Exchanger` | Two threads swap data |

### Q14. Producer–consumer with a BlockingQueue
```java
BlockingQueue<String> q = new ArrayBlockingQueue<>(100);
Runnable producer = () -> { for (int i = 0; i < 1000; i++) q.put("msg-" + i); }; // blocks when full
Runnable consumer = () -> { while (true) process(q.take()); };                 // blocks when empty
```
*(wrap `put`/`take` in try/catch `InterruptedException` in real code)*

---

## 🟣 Senior

### Q15. Deadlock — conditions and prevention
The four Coffman conditions: mutual exclusion, hold-and-wait, no preemption, circular wait.
```mermaid
flowchart LR
    T1((Thread 1)) -- holds --> A[Lock A]
    T1 -- waits for --> B[Lock B]
    T2((Thread 2)) -- holds --> B
    T2 -- waits for --> A
```
**Prevent:** a global lock ordering (e.g. by account ID), `tryLock` with a timeout, fewer and shorter critical sections, or immutable data.
**Detect:** `jstack <pid>` prints "Found one Java-level deadlock"; also `ThreadMXBean.findDeadlockedThreads()`.

### Q16. Livelock and starvation
- **Livelock:** threads keep reacting to each other and never make progress. Fix with random back-off.
- **Starvation:** some threads never get CPU or a lock. Fix with fair locks or bounded priorities.

### Q17. ThreadLocal — uses and leaks
Per-thread values: request context, `SimpleDateFormat` (legacy), transaction and security context in Spring.
**Leak:** in pooled threads the value lives forever. Always `remove()` in `finally`. With virtual threads, prefer **ScopedValue** (preview in 21, final in 25).

### Q18. ForkJoinPool and work stealing
Divide-and-conquer with `RecursiveTask`. Each worker has a deque; idle workers steal from the tail of others' deques. It powers parallel streams and `CompletableFuture`'s default async executor.

### Q19. Double-checked locking singleton — correct version
```java
public final class Config {
    private static volatile Config instance;          // volatile is essential
    private Config() {}
    public static Config get() {
        Config local = instance;
        if (local == null) {
            synchronized (Config.class) {
                local = instance;
                if (local == null) instance = local = new Config();
            }
        }
        return local;
    }
}
// Simpler and preferred: holder idiom or enum singleton
enum Registry { INSTANCE; }
```

### Q20. Virtual threads (Java 21) — what changes?
- Millions of lightweight threads scheduled by the JVM onto a few carrier threads.
- Blocking I/O "unmounts" the virtual thread, so you can write simple blocking code at reactive-like scale.
- **Don't pool them**; create one per task (`Executors.newVirtualThreadPerTaskExecutor()`).
- **Pinning:** `synchronized` blocks around blocking calls pin the carrier (fixed in Java 24). Use `ReentrantLock`.
- They don't speed up CPU-bound work.

---

## 🔴 Lead / Architect

### Q21. Diagnosing a production thread problem (CPU at 100% or the app hangs)
1. `top -H -p <pid>` → find the hot thread ID → convert it to hex.
2. `jcmd <pid> Thread.print` (or `jstack`) → match the `nid=0x…`.
3. Take 3 dumps 5 s apart and compare (stuck vs busy).
4. Use a Java Flight Recorder profile for a fuller picture: `jcmd <pid> JFR.start duration=60s filename=app.jfr`.
5. Common culprits: an exhausted connection pool (threads `WAITING` on HikariCP), a lock convoy, an infinite loop, a regex with catastrophic backtracking.

### Q22. Concurrency design principles you enforce on a team
- Share nothing, or share immutable data.
- Confine mutable state to one thread or actor; communicate with queues or messages.
- Bulkhead thread pools per downstream dependency so one slow service can't starve the others.
- Timeouts on everything; bounded queues; back-pressure.
- Idempotent handlers, because retries *will* happen.
- Prefer platform features (Kafka partitions, DB constraints, optimistic locking) over hand-written locks for cross-node coordination.

### Q23. Distributed vs in-JVM locking
`synchronized` only works inside one JVM. Across instances use DB row locks (`SELECT … FOR UPDATE`), optimistic versioning, Redis locks (Redisson, with a lease plus fencing token), or ZooKeeper/etcd. Better still: design so it isn't needed (single-writer partitioning).


---

## More frequently asked questions (Q24–Q50)

### 🟢 Q24. Runnable vs Callable
`Runnable.run()` returns nothing and can't throw checked exceptions. `Callable.call()` returns a value and can throw. Submit either to an `ExecutorService`.

### 🟢 Q25. What does `join()` do?
The calling thread waits until the target thread finishes (optionally with a timeout).

### 🟢 Q26. Daemon vs user threads
The JVM exits when only daemon threads remain (GC and housekeeping threads are daemons). Set it with `t.setDaemon(true)` before `start()`.

### 🟢 Q27. Can you start a thread twice?
No — the second `start()` throws `IllegalThreadStateException`.

### 🟢 Q28. What is a race condition?
The result depends on thread timing, typically a read-modify-write on shared data (`count++`, check-then-act). Fix with atomics, locks, or no shared mutable state.

### 🟢 Q29. What is thread priority? Should you rely on it?
1–10, a hint to the OS scheduler. Don't rely on it for correctness — behaviour differs per OS.

### 🔵 Q30. `wait`/`notify` — why must they be inside `synchronized`, and why in a loop?
You must own the monitor (otherwise `IllegalMonitorStateException`). Use `while (!condition) wait();` because of **spurious wake-ups**, and because another thread may have taken the condition first.

### 🔵 Q31. `notify` vs `notifyAll`
`notify` wakes one arbitrary waiter (it can wake the wrong one and stall). `notifyAll` wakes all of them to re-check their conditions — the safer default.

### 🔵 Q32. How do you stop a thread correctly?
Cooperatively: `interrupt()` it, and have the task check `Thread.currentThread().isInterrupted()` or handle `InterruptedException`. `Thread.stop()` is deprecated and unsafe. With executors: `future.cancel(true)` or `shutdownNow()`.

### 🔵 Q33. What should you do when you catch `InterruptedException`?
Either rethrow it, or restore the flag: `Thread.currentThread().interrupt();`. Never swallow it silently — callers lose the cancellation signal.

### 🔵 Q34. `shutdown()` vs `shutdownNow()` vs `awaitTermination()`
`shutdown` stops new tasks and lets queued ones finish. `shutdownNow` interrupts running tasks and returns the queued ones. `awaitTermination` blocks until done or a timeout. Graceful pattern: `shutdown` → `awaitTermination` → `shutdownNow`.

### 🔵 Q35. `submit()` vs `execute()`
`execute(Runnable)` returns nothing, and exceptions go to the uncaught handler. `submit()` returns a `Future`; an exception is stored in it and only surfaces when you call `get()` — easy to lose silently.

### 🔵 Q36. What is `Future` and its limitations?
A handle to a pending result: `get` (blocking), `cancel`, `isDone`. It can't be chained or combined, and has no callbacks — which is why `CompletableFuture` exists.

### 🔵 Q37. `thenApply` vs `thenApplyAsync`
`thenApply` runs on whichever thread completes the previous stage (or the caller). `thenApplyAsync` runs on a pool (the common pool by default, or one you pass in).

### 🔵 Q38. `ScheduledExecutorService` — `scheduleAtFixedRate` vs `scheduleWithFixedDelay`
Fixed rate: starts every N seconds regardless of how long runs take (runs may bunch up). Fixed delay: waits N seconds after each run *finishes*. Catch exceptions in the task — an uncaught one silently cancels future runs.

### 🔵 Q39. Is `HashMap` safe for reads if one thread writes?
No. Without synchronization, readers can see stale or partially resized data (and before Java 8, an infinite loop during resize). Use `ConcurrentHashMap`, or publish an immutable map safely.

### 🔵 Q40. What is "safe publication"?
Making an object visible to other threads in a fully constructed state: a `final` field, a `volatile` field, an `AtomicReference`, a concurrent collection, or setting it while holding a lock that readers also take.

### 🔵 Q41. Explain `ReadWriteLock` with a use case
Many threads can hold the read lock at once; the write lock is exclusive. Good for read-mostly config or caches. Under heavy writes, readers may starve writers unless the lock is fair.

### 🟣 Q42. What is `StampedLock`'s optimistic read?
Read without locking, then validate the stamp; if a write happened in between, retry under a real read lock. Very fast for read-heavy data, but it isn't reentrant.

### 🟣 Q43. What is false sharing?
Two threads update different variables that sit on the same CPU cache line, so the line keeps bouncing between cores. `LongAdder` avoids it with padded cells; `@Contended` exists internally in the JDK.

### 🟣 Q44. Explain `ConcurrentHashMap.compute` vs a `get` + `put` sequence
`get` then `put` is check-then-act and has a race; `compute`/`merge`/`computeIfAbsent` do the whole update atomically for that key. Keep the function short — it runs while holding the bin lock.

### 🟣 Q45. What is a `Semaphore` vs a mutex?
A semaphore has N permits (it limits concurrency), has no owner, and any thread can release it. A mutex/lock has one owner that must unlock it. Example: `new Semaphore(10)` to allow at most 10 concurrent calls to a fragile API.

### 🟣 Q46. How do parallel streams and `CompletableFuture` share the common pool, and why does it matter?
Both use `ForkJoinPool.commonPool()` (size = cores − 1). A blocking task there starves every other user in the JVM. Pass a dedicated executor for I/O work.

### 🟣 Q47. Structured concurrency (Java 21 preview, final in 25)
`StructuredTaskScope` treats related subtasks as one unit: if one fails, the siblings are cancelled, and no thread outlives the scope. It's the virtual-thread-era answer to messy `CompletableFuture` chains.

### 🟣 Q48. How would you implement a thread-safe singleton cache with lazy loading per key?
```java
private final ConcurrentHashMap<String, CompletableFuture<Config>> cache = new ConcurrentHashMap<>();
CompletableFuture<Config> get(String key) {
    return cache.computeIfAbsent(key, k -> CompletableFuture.supplyAsync(() -> load(k), ioPool));
}
```
Only one load runs per key, even under concurrent requests. Remove failed futures so they can be retried.

### 🔴 Q49. How do you size and isolate thread pools in a service that calls five downstream APIs?
A separate bounded pool (or semaphore bulkhead) per dependency, sized from target throughput × latency (Little's law: concurrency = rate × time), with timeouts below the caller's timeout and metrics on queue depth, active threads and rejections. On Java 21: virtual threads plus semaphores per dependency.

### 🔴 Q50. What's your approach to reviewing concurrent code?
Identify the shared mutable state first, and check every access is guarded by the same lock or is atomic. Look for check-then-act, publication, lock ordering, blocking under locks, unbounded queues, swallowed interrupts and missing timeouts. Ask for stress tests (jcstress for low-level code) and prefer simpler designs over clever lock-free code.

---

### Quick revision
- `volatile` = visibility, not atomicity · `synchronized`/locks = both
- Bounded pools + bounded queues + timeouts · `CompletableFuture` with your own executor
- Deadlock: lock ordering + `tryLock` · diagnose with `jstack`/`jcmd`/JFR
- Virtual threads: don't pool, avoid pinning, great for blocking I/O
