# 15 · Senior, Tech Lead & Architect Round (10–15+ yrs) + Behavioural

> At this level interviewers test **judgement**: trade-offs, ownership, influence and handling failure. They check every answer for scope ("I" vs "we"), impact (numbers) and what you learned.

---

## The STAR(L) answer format
```mermaid
flowchart LR
    S[Situation<br/>context, 1–2 lines] --> T[Task<br/>your responsibility] --> A[Action<br/>what YOU did – most time here] --> R[Result<br/>measurable impact] --> L[Learning<br/>what you'd do differently]
```
Prepare **8–10 stories** that you can reuse across questions: a production incident, a migration, a conflict, a failure, mentoring, a tough trade-off, influencing without authority, a delivery under pressure.

---

## 🔴 Technical leadership questions

### Q1. "Tell me about the most complex system you designed."
**Cover:** the business goal → constraints (scale, SLO, team, budget) → the options you considered → why you chose this one → what went wrong → metrics after launch → what you'd change.
**Example skeleton:** "We moved order processing from a 6-year-old monolith to event-driven services. Peak was 3k orders/min with p99 under 300 ms. I proposed outbox + Kafka over synchronous REST because… We hit a duplicate-payment issue in canary and fixed it with idempotency keys… Result: 4× the throughput, failed checkouts down from 1.2 % to 0.2 %, and deployments from weekly to daily."

### Q2. "How do you make architecture decisions as a team?"
RFCs or design docs for big changes → review with senior engineers and the stakeholders affected → record the decision in an **ADR** (context, decision, consequences) → time-box the debate → "disagree and commit" → revisit when the stated signals appear.

### Q3. "How do you handle technical debt?"
Make it visible (a debt register with cost-of-delay), tie it to business outcomes ("this slows every payments feature by about 2 days"), reserve capacity (around 15–20 % per sprint), use the boy-scout rule for small items and dedicated epics for big ones. Prevent new debt with quality gates.

### Q4. "Build vs buy?"
Build when it's a core differentiator and you have the capability. Buy or use open source for commodity needs (auth, payments gateway, observability). Factor in total cost of ownership: run, upgrade, security, on-call and exit cost (lock-in).

### Q5. "Walk me through a major production incident you led."
Detection → declare the incident and assign roles (incident commander, comms, ops) → **mitigate first** (rollback, feature flag, scale out, shed load) → communicate status on a cadence → find the root cause after stability → blameless post-mortem with timeline, contributing factors and action items with owners → track to closure.

### Q6. "How do you ensure quality and reliability across many teams?"
SLOs with error budgets · golden-path templates · paved-road CI/CD · a definition of done that includes observability · architecture fitness functions (ArchUnit, performance budgets) · game days and chaos testing · shared on-call learnings.

### Q7. "How do you estimate and plan a large program?"
Break it down to vertical slices, spike the unknowns first, estimate with ranges and confidence levels, identify the critical path and dependencies, ship a walking skeleton early, re-plan every iteration, and communicate scope/time/quality trade-offs explicitly to stakeholders.

### Q8. "How do you evaluate a new technology (for example a new framework or database)?"
Problem first → criteria (fit, maturity, community, licence, operability, team skills, exit cost) → proof of concept on the hardest real use case → pilot in one non-critical service → decide with data → write the ADR → enablement (docs, training) → set a review date.

### Q9. "Java 8 monolith, 1 million lines — modernise it. Where do you start?"
1. Understand: dependency graph, change hotspots (git churn × complexity), incident history.
2. Stabilise: CI, tests around the hotspots, observability.
3. Upgrade the runtime: Java 17/21, Spring Boot 3 — the cheapest big win.
4. Modularise in place (a modular monolith with enforced boundaries).
5. Strangler-fig the high-value or high-change modules into services where it's justified.
6. Measure: lead time, change failure rate, cost.

### Q10. "What is your approach to cloud cost?"
Tag every resource by team, right-size (CPU/memory requests vs actual usage), autoscale, use spot instances for stateless work, storage lifecycle policies, reserved/savings plans for the baseline, watch data-egress cost, and put a cost dashboard per team (FinOps culture).

---

## 🔴 People & behavioural questions

| Question | What they want to hear |
|---|---|
| Tell me about a conflict with a peer/architect | You listened, used data, found common goals, escalated respectfully only if needed |
| A time you failed | Real failure, your ownership, concrete learning, changed behaviour |
| Disagreed with your manager | Respectful challenge with evidence, then committed |
| An underperforming team member | Early feedback, clear expectations, support plan, documentation, fairness |
| How do you mentor? | Pairing, delegating stretch tasks, code-review coaching, career conversations |
| Hiring | Structured interviews, rubrics, bias awareness, raising the bar |
| Influence without authority | RFCs, prototypes, data, building allies, making it easy to say yes |
| Delivering with an impossible deadline | Negotiate scope, phased delivery, transparent risk communication |
| Why are you leaving / why us? | Growth and impact, positive framing, knowledge of their product and stack |

### Example: "Tell me about a time you failed"
> **S:** We launched a new pricing service just before a sale. **T:** I was tech lead and owned the rollout. **A:** I skipped a full load test to make the date; at 3× traffic the DB connection pool was exhausted and checkout errors spiked for 18 minutes. I led the rollback, then ran the post-mortem. **R:** We added a mandatory performance gate for any change on the checkout path, plus pool-saturation alerts; there have been no repeats in 2 years. **L:** I now treat "no load test" as an explicit risk decision for the business, not a silent engineering shortcut.

---

## Questions *you* should ask (a senior signal)
- What does success look like in this role at 6 and 12 months?
- What are the biggest technical risks or debts right now?
- How are architecture decisions made, and who owns them?
- What do on-call and incident management look like?
- How do you measure engineering effectiveness (DORA, SLOs)?
- How do engineers grow here (IC track vs management)?

---

## Experience-level expectations at a glance

| Level | Coding | Design | Ownership | Influence |
|---|---|---|---|---|
| 🟢 0–2 yrs | Correct, readable code; core Java and SQL | Classes and methods | Tasks | Self |
| 🔵 3–6 yrs | Clean code, tests, Spring Boot fluency | A feature or service | Features end to end | Team |
| 🟣 7–10 yrs | Performance, concurrency, debugging in production | Multi-service systems, data consistency | Systems + on-call | Multiple teams |
| 🔴 10–15+ yrs | Reviews, prototypes, LLD | Platform/architecture, trade-offs, cost | Business outcomes | Organisation-wide |
