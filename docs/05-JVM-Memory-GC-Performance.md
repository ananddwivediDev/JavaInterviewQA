# 05 · JVM Internals, Memory, GC & Performance

> 🟢 Basic · 🔵 Intermediate · 🟣 Senior · 🔴 Lead/Architect

---

## 🟢 Basic

### Q1. JVM memory areas
```mermaid
flowchart TB
    subgraph Shared["Shared by all threads"]
      H["Heap<br/>Young: Eden + S0 + S1<br/>Old (Tenured)"]
      M["Metaspace (native memory)<br/>class metadata – replaced PermGen in Java 8"]
      CC["Code Cache<br/>JIT-compiled code"]
    end
    subgraph PerThread["Per thread"]
      S["Java Stack<br/>frames: locals, operand stack"]
      PC["PC Register"]
      N["Native Method Stack"]
    end
```
- **Heap:** objects and arrays. Tune with `-Xms` / `-Xmx`.
- **Stack:** method frames, local primitives and references. Too deep → `StackOverflowError`.
- **Metaspace:** class metadata, native memory. Cap with `-XX:MaxMetaspaceSize`.

### Q2. Stack vs heap
| | Stack | Heap |
|---|---|---|
| Stores | Frames, locals, references | Objects |
| Scope | Per thread | Shared |
| Lifetime | Method call | Until garbage collected |
| Error | `StackOverflowError` | `OutOfMemoryError: Java heap space` |

### Q3. What is garbage collection?
The automatic freeing of objects that are no longer **reachable** from GC roots: thread stacks, static fields, JNI references and so on. Reference counting is *not* used, so cycles are collected fine.

---

## 🔵 Intermediate

### Q4. Generational hypothesis and object flow
Most objects die young.
```mermaid
flowchart LR
    New[new Object] --> Eden
    Eden -- "minor GC: survivors" --> S0[Survivor 0]
    S0 -- "next minor GC" --> S1[Survivor 1]
    S1 -- "age > tenuring threshold" --> Old[Old Gen]
    Eden -- "huge object" --> Old
    Old -- "major / mixed GC" --> Freed((freed))
```

### Q5. Garbage collectors in Java 17
| GC | Flag | Best for | Pause |
|---|---|---|---|
| Serial | `-XX:+UseSerialGC` | Tiny heaps, containers with 1 CPU | Stop-the-world |
| Parallel | `-XX:+UseParallelGC` | Batch throughput | STW, multi-threaded |
| **G1** (default) | `-XX:+UseG1GC` | General purpose, 4–32 GB | Target `-XX:MaxGCPauseMillis=200` |
| **ZGC** | `-XX:+UseZGC` | Large heaps, low latency | < 1 ms, mostly concurrent |
| Shenandoah | `-XX:+UseShenandoahGC` | Low latency (Red Hat builds) | < 10 ms |

CMS was removed in Java 14.

### Q6. G1 in one paragraph
The heap is split into equal **regions** (1–32 MB), each Eden, Survivor, Old or Humongous. Young GCs evacuate live objects. Concurrent marking finds the regions with the most garbage, and **mixed GCs** collect those first (hence "Garbage-First"), aiming for the pause target.

### Q7. Reference types
| Type | Collected when | Use |
|---|---|---|
| Strong | Never while reachable | Normal |
| Soft | Memory is low | Memory-sensitive caches |
| Weak | Next GC | `WeakHashMap`, canonical maps |
| Phantom | After finalisation | Cleanup (`Cleaner`) |

### Q8. Common memory leaks in Java
- Static collections that only grow.
- Unclosed resources (streams, connections).
- `ThreadLocal` values in pooled threads.
- Listeners and callbacks never unregistered.
- Caches without eviction → use Caffeine with a max size or TTL.
- Inner classes holding the outer instance.
- Wrong `equals`/`hashCode` on `HashMap` keys (duplicates pile up).

### Q9. Types of OutOfMemoryError
`Java heap space` · `GC overhead limit exceeded` · `Metaspace` (class-loader leak, e.g. redeploys) · `unable to create native thread` · `Direct buffer memory` (NIO/Netty) · `Requested array size exceeds VM limit`.

---

## 🟣 Senior

### Q10. JIT compilation
- **Tiered compilation:** interpreter → C1 (fast compile, profiling) → C2 (aggressive optimisation).
- Optimisations: inlining, escape analysis (scalar replacement, so no allocation), loop unrolling, lock elision, dead-code elimination.
- **Deoptimisation** happens when an assumption breaks (a new subclass is loaded).
- That's why benchmarks need warm-up → use **JMH**, never `System.currentTimeMillis` loops.

### Q11. Escape analysis example
```java
int sum(int a, int b) {
    var p = new Point(a, b);   // never escapes the method
    return p.x() + p.y();      // JIT may remove the allocation entirely
}
```

### Q12. Tools you should name
| Need | Tool |
|---|---|
| List JVMs | `jps` |
| Swiss-army knife | `jcmd <pid> help` |
| Thread dump | `jcmd <pid> Thread.print` / `jstack` |
| Heap dump | `jcmd <pid> GC.heap_dump file.hprof` |
| Heap histogram | `jcmd <pid> GC.class_histogram` |
| GC stats | `jstat -gcutil <pid> 1s` |
| Profiling | Java Flight Recorder + JDK Mission Control, async-profiler |
| Heap analysis | Eclipse MAT (dominator tree, leak suspects) |
| GC logs | `-Xlog:gc*:file=gc.log:time,uptime,level,tags` (Java 9+ unified logging) |

### Q13. JVM in containers (Docker/Kubernetes)
- Since Java 10 the JVM reads cgroup limits.
- Use **percentages**, not fixed `-Xmx`: `-XX:MaxRAMPercentage=75`.
- Leave headroom for metaspace, thread stacks, direct buffers and the code cache.
- A small CPU limit (< 2) can make the JVM pick Serial GC. Set `-XX:+UseG1GC` explicitly or give it 2 or more CPUs.
- Add `-XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/dumps` with a mounted volume.

### Q14. Startup time options
Class Data Sharing (AppCDS, on by default for JDK classes), Spring Boot lazy init, **GraalVM native image** (Spring Boot 3 AOT; ms startup, but slower peak throughput and needs reflection config), CRaC checkpoint/restore.

---

## 🔴 Lead / Architect

### Q15. Walk me through a production memory incident
1. **Symptom:** pods OOM-killed or GC pauses rising; latency p99 up.
2. **Confirm:** GC logs show the old gen filling after each full GC → it's a leak, not just load.
3. **Capture:** a heap dump from a canary pod (or on OOM).
4. **Analyse in MAT:** the dominator tree shows `ConcurrentHashMap` in `SessionRegistry` holding 4 GB.
5. **Root cause:** a session-cleanup listener was never registered after a refactor.
6. **Fix + guardrails:** a bounded Caffeine cache, an alert on old-gen occupancy after GC, a load test in CI, a post-mortem with action items.

### Q16. How do you set performance SLOs and capacity-plan JVM services?
- Define SLOs on **p99 latency** and error rate, not averages.
- Load test with realistic data (Gatling/k6), find the knee point, and run at about 60–70 % of it.
- Right-size the heap from the live-set after a full GC × 3–4.
- Choose a GC by goal: throughput → Parallel; balanced → G1; tail latency → generational ZGC (21).
- Track allocation rate (MB/s) — reducing allocation is usually the cheapest win.

### Q17. When would you choose GraalVM native image?
For serverless and scale-to-zero, CLI tools, and fast-autoscaling edge services where startup and memory matter more than peak throughput. Avoid it when you rely on heavy reflection or dynamic class loading without tested hints, or when there are long-running, JIT-friendly workloads.


---

## More frequently asked questions (Q18–Q50)

### 🟢 Q18. Can you force garbage collection?
`System.gc()` is only a request and can be ignored (`-XX:+DisableExplicitGC`). Never rely on it in application code.

### 🟢 Q19. When is an object eligible for GC?
When no live thread can reach it from a GC root: the reference was set to null, it went out of scope, or it's only reachable from other unreachable objects (islands of isolation).

### 🟢 Q20. What are `-Xms`, `-Xmx` and `-Xss`?
Initial heap, maximum heap, and thread stack size. Setting `-Xms` = `-Xmx` avoids heap resizing in servers.

### 🟢 Q21. What causes `StackOverflowError`?
Usually infinite or very deep recursion, or very large stack frames. Fix the recursion (make it iterative); increasing `-Xss` only hides the problem.

### 🟢 Q22. What is bytecode? How do you see it?
JVM instructions in `.class` files. View them with `javap -c -p MyClass`.

### 🟢 Q23. What is a ClassNotFoundException vs NoClassDefFoundError?
`ClassNotFoundException`: loading a class by name at runtime (`Class.forName`) and it isn't on the classpath. `NoClassDefFoundError`: the class existed at compile time but is missing at runtime, or its static initialiser failed earlier.

### 🔵 Q24. What is "stop-the-world"?
All application threads pause so the GC can work safely. Young collections are always STW (short). G1 and ZGC do most old-gen work concurrently.

### 🔵 Q25. What is a safepoint?
A point where a thread's state is known, so the JVM can pause it for GC, deoptimisation or thread dumps. Long counted loops without safepoint polls can delay pauses ("time to safepoint").

### 🔵 Q26. Minor vs major vs full GC
Minor = young generation. Major = old generation. Full = the whole heap plus metaspace, usually STW and slow — a warning sign in G1 (it means concurrent collection fell behind).

### 🔵 Q27. What is the tenuring threshold?
The number of young GCs an object survives before promotion to the old gen (up to 15). Premature promotion of short-lived objects fills the old gen.

### 🔵 Q28. What are humongous objects in G1?
Objects larger than half a region, allocated directly in contiguous old regions. Many large arrays cause fragmentation; increase `-XX:G1HeapRegionSize` or reduce the allocations.

### 🔵 Q29. Metaspace vs PermGen
PermGen (≤ Java 7) was a fixed-size part of the heap for class metadata. Metaspace (Java 8+) uses native memory and grows automatically — so cap it, or a class-loader leak eats the host's memory.

### 🔵 Q30. How do you read a GC log line?
```
[12.345s][info][gc] GC(42) Pause Young (Normal) (G1 Evacuation Pause) 1024M->256M(2048M) 15.123ms
```
Event, cause, heap before → after (total), pause time. Watch pause times, frequency, and the heap *after* GC trending upwards (a leak).

### 🔵 Q31. Direct (off-heap) memory — what is it?
Memory allocated outside the heap (`ByteBuffer.allocateDirect`, Netty, memory-mapped files). It isn't counted by `-Xmx`; limit it with `-XX:MaxDirectMemorySize` and include it in container sizing.

### 🔵 Q32. What is Native Memory Tracking?
`-XX:NativeMemoryTracking=summary` then `jcmd <pid> VM.native_memory summary` shows heap, metaspace, threads, code cache, GC and internal memory — essential when the container RSS is larger than the heap.

### 🔵 Q33. How much memory does a Java object use?
A header (12 bytes with compressed class pointers, 16 without) + fields, padded to 8 bytes. An empty object ≈ 16 bytes; an `Integer` ≈ 16 bytes. Measure with JOL (Java Object Layout).

### 🔵 Q34. What are compressed oops?
32-bit object references on 64-bit JVMs, used when the heap is under ~32 GB, which saves memory. Going just above 32 GB can give you *less* usable memory.

### 🟣 Q35. ZGC in one paragraph
A concurrent, region-based collector that uses coloured pointers and load barriers to relocate objects while the app runs. Pauses are sub-millisecond regardless of heap size (up to terabytes). Generational ZGC (Java 21) improves throughput. Costs: some CPU and memory overhead.

### 🟣 Q36. How do you tune G1?
Mostly: set `-Xmx` and `-XX:MaxGCPauseMillis` and leave the rest. If needed: `-XX:InitiatingHeapOccupancyPercent` (start marking earlier), the region size for humongous objects, and `ParallelGCThreads`/`ConcGCThreads`. Measure before and after every change.

### 🟣 Q37. Allocation rate vs promotion rate
Allocation rate (MB/s created) drives young-GC frequency. Promotion rate (MB/s moved to old) drives old-gen GC. High promotion is often caused by caches or a too-small young gen.

### 🟣 Q38. What is JIT warm-up and how do you handle it in production?
The first requests run interpreted and slow. Options: warm-up traffic before the readiness probe passes, AppCDS, CRaC, or a GraalVM native image. Kubernetes readiness should reflect real readiness.

### 🟣 Q39. What is a class-loader leak?
A class loader can't be collected because something still references one of its classes (a thread, a `ThreadLocal`, a JDBC driver registration, a static cache in a parent loader). Typical after hot redeploys in app servers → metaspace OOM.

### 🟣 Q40. Java Flight Recorder — what can it show?
Low-overhead (~1 %) continuous profiling: CPU hot methods, allocations by site, GC, locks and contention, I/O, exceptions and thread states. Run it continuously in production and analyse in JDK Mission Control.

### 🟣 Q41. How do you find what's allocating the most?
JFR allocation profiling, or async-profiler in `-e alloc` mode → flame graph. Then reduce: reuse buffers, avoid boxing, use streaming parsers, reduce intermediate collections.

### 🟣 Q42. What is `-XX:+ExitOnOutOfMemoryError` and why use it in Kubernetes?
After an OOM the JVM may be in a broken state. Exiting lets Kubernetes restart the pod cleanly; combine it with a heap dump on OOM for diagnosis.

### 🟣 Q43. Biased locking — what happened to it?
It was an optimisation for uncontended locks, disabled by default in Java 15 and later removed, because modern workloads rarely benefited and it complicated the JVM.

### 🟣 Q44. Explain inlining limits and why small methods are fine
The JIT inlines hot methods up to a bytecode size (`MaxInlineSize` ≈ 35 bytes, `FreqInlineSize` ≈ 325 for hot code). Small, well-named methods don't hurt performance — they're inlined.

### 🟣 Q45. What is the code cache, and what happens if it fills up?
It stores JIT-compiled native code. When full, compilation stops (log: "CodeCache is full. Compiler has been disabled") and performance drops. Increase it with `-XX:ReservedCodeCacheSize`.

### 🟣 Q46. How do you benchmark Java code correctly?
JMH: forks, warm-up iterations, `Blackhole` to prevent dead-code elimination, and reported error margins. Benchmark realistic data and compare against a baseline.

### 🔴 Q47. Latency spikes every few minutes — how do you investigate?
Correlate spike timestamps with GC logs (long pauses? full GC?), safepoint logs, CPU throttling in the container (`nr_throttled` in cgroup stats), connection-pool waits, and downstream latency. JFR over the spike window usually pinpoints it. Common culprits: CPU-limit throttling, full GCs, cache expiry stampedes, log flushing.

### 🔴 Q48. Container memory: the pod is OOM-killed but the heap looks fine. Why?
The total process memory is heap + metaspace + thread stacks + code cache + direct buffers + GC structures + native libraries (glibc malloc arenas). Use NMT to see the breakdown; lower `MaxRAMPercentage`, cap direct memory, set `MALLOC_ARENA_MAX=2`, and reduce the thread count.

### 🔴 Q49. How would you standardise JVM settings across 100 services?
A base container image with tested defaults (`MaxRAMPercentage`, GC choice, GC logging, heap dump on OOM, NMT summary, JFR continuous), overridable per service via env vars. Dashboards for GC pause, heap after GC and allocation rate. A playbook for memory and CPU incidents.

### 🔴 Q50. Would you move to Java 21 for performance? How do you justify it?
Yes when the gains are real: generational ZGC, virtual threads for I/O-bound services, plus JIT and GC improvements, and a longer support window. Justify it with a benchmark of a representative service (throughput, p99, memory), the migration cost (usually low from 17), and the risk plan (canary, rollback).

---

### Quick revision
- Heap (young/old) · stack per thread · Metaspace replaced PermGen
- G1 default · ZGC for sub-ms pauses · CMS removed
- `jcmd` + JFR + MAT · `MaxRAMPercentage` in containers
- Leaks: static maps, ThreadLocal, unbounded caches, listeners
