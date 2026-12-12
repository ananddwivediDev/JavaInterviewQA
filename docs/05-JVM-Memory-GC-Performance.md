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

### Quick revision
- Heap (young/old) · stack per thread · Metaspace replaced PermGen
- G1 default · ZGC for sub-ms pauses · CMS removed
- `jcmd` + JFR + MAT · `MaxRAMPercentage` in containers
- Leaks: static maps, ThreadLocal, unbounded caches, listeners
