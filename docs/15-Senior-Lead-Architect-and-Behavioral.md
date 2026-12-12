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

## More frequently asked senior & leadership questions (Q11–Q50)

### 🟣 Q11. Tell me about yourself (senior version)
90 seconds: current role and scope (team size, systems, scale), 2–3 achievements with numbers, the technologies you're strongest in, and why this role is the logical next step. Don't recite your CV chronologically.

### 🟣 Q12. What's the most challenging bug you've fixed?
Pick a hard one (a race condition, memory leak, data corruption). Cover the symptoms, your hypotheses, the tools (heap dump, JFR, logs, reproduction), the root cause, the fix, and the guardrail you added so it can't recur.

### 🟣 Q13. Describe a time you improved performance significantly
Baseline metric → profiling → the bottleneck you found (N+1 queries, a missing index, lock contention, GC) → the change → result (e.g. p99 from 1.2 s to 180 ms) → how you kept it (performance tests, dashboards).

### 🟣 Q14. How do you handle a production outage at 2 a.m.?
Acknowledge, assess the impact, communicate, mitigate quickly (roll back, scale, flag off), escalate if needed, keep a timeline, then root-cause and a blameless post-mortem the next day. Stay calm — prioritise restoring service over diagnosis.

### 🟣 Q15. How do you do code reviews?
Review within hours, focus on correctness, design and readability over style (linters handle style), ask questions rather than give orders, explain why, approve with minor comments, and keep PRs small. A review is also for sharing knowledge.

### 🟣 Q16. A teammate disagrees with your design in review. What do you do?
Listen and understand their concern, compare the options against the requirements with data, prototype if needed, involve a third view if you're stuck, then decide and document it. Being right matters less than the best outcome and the relationship.

### 🟣 Q17. How do you onboard a new engineer quickly?
A prepared environment (one-command setup), architecture docs and a domain overview, a buddy, a small real ticket in week 1 that gets shipped, gradual ownership, regular check-ins, and asking them to improve the onboarding docs as they go.

### 🟣 Q18. How do you handle unclear requirements?
Clarify with the product owner using examples and acceptance criteria, identify assumptions and risks, propose a thin vertical slice for feedback, and document decisions. Don't build on guesses for expensive work.

### 🟣 Q19. Tell me about a time you missed a deadline
Be honest: what caused it (underestimation, dependency), when you raised the risk (early is the key point), what you did (re-scoped, added help, phased delivery), the outcome, and how you estimate or communicate differently now.

### 🟣 Q20. How do you prioritise tech debt vs features?
Quantify the impact of the debt (incidents, slower delivery, risk), discuss it with product in business terms, use a fixed capacity share, attach debt work to related features, and fix critical risks (security, data loss) immediately.

### 🔴 Q21. How do you build a high-performing team?
Clear goals and ownership, psychological safety, a strong hiring bar, regular feedback, growth paths, removing blockers, celebrating outcomes, healthy on-call, and protecting focus time. Measure outcomes (delivery, quality, engagement), not hours.

### 🔴 Q22. How do you handle an underperforming senior engineer?
Find the cause first (skills, motivation, personal issues, unclear expectations). Give specific feedback with examples, agree on clear goals and support, run regular check-ins, document progress, and involve HR if there's no improvement. Be fair and timely.

### 🔴 Q23. How do you mentor engineers towards senior level?
Stretch assignments (leading a design or an incident), design-review coaching, pairing, exposure to stakeholders, feedback on impact and influence (not just code), and sponsoring their visibility.

### 🔴 Q24. Describe a time you influenced a decision without authority
Example: convincing several teams to adopt a shared observability standard. You wrote an RFC with a cost analysis, built a demo, found early adopters, gathered feedback, made adoption easy (a starter library), and showed results that persuaded the rest.

### 🔴 Q25. How do you handle conflict between two engineers on your team?
Talk to each privately first, focus on behaviour and impact rather than personality, find shared goals, facilitate a joint conversation, agree on working norms, and follow up. Escalate only for repeated or serious issues.

### 🔴 Q26. How do you manage stakeholders who want everything now?
Make trade-offs visible (scope, time, quality, people), prioritise with them by business value, offer phased delivery, communicate progress and risks regularly, and say no — or "not now" — with reasons and alternatives.

### 🔴 Q27. How do you measure your team's engineering effectiveness?
The DORA metrics, SLO attainment, incident trends, cycle time, PR review time, developer-satisfaction surveys and business outcomes delivered. Use metrics to improve the system, never to rank individuals.

### 🔴 Q28. How do you plan a quarterly roadmap?
Inputs: business goals, customer pain, tech health and dependencies. Size the work at a high level, reserve capacity for unplanned work and debt, agree on priorities with product, define measurable outcomes (OKRs), and review mid-quarter.

### 🔴 Q29. How do you introduce a big change (e.g. moving to Kubernetes or microservices)?
Explain the why (the problem and expected benefits), run a pilot with one team, build platform support and docs, train people, migrate incrementally with clear success criteria, gather feedback, and keep the old path supported until the new one is proven.

### 🔴 Q30. How do you make build vs buy vs open-source decisions?
Core differentiator → build. Commodity → buy or use open source. Weigh total cost of ownership (licences, operations, upgrades, people), vendor lock-in and exit cost, security and compliance, community health, and time to market. Record it in an ADR.

### 🔴 Q31. What is an ADR and what goes in it?
An Architecture Decision Record: title, status, context (the forces and constraints), the decision, the alternatives considered, and the consequences (good and bad). It's short, versioned in the repo, and never edited after acceptance (superseded instead).

### 🔴 Q32. How do you ensure systems are observable before go-live?
A production-readiness checklist: dashboards for the golden signals, SLOs and alerts with runbooks, structured logs with trace IDs, tracing across services, business KPIs, a tested on-call handover, and a load test at expected peak.

### 🔴 Q33. How do you run a blameless post-mortem?
Timeline from data; ask "what made this possible?" rather than "who did it?"; find contributing factors (detection, tooling, process); agree action items with owners and dates; share it widely; and track the actions to completion.

### 🔴 Q34. How do you handle a security vulnerability reported in production (e.g. Log4Shell)?
Triage severity and exposure, inventory affected services (the SBOM helps), apply mitigations immediately (WAF rules, config flags), patch and deploy by priority, check logs for exploitation, communicate to stakeholders, and improve dependency-update speed afterwards.

### 🔴 Q35. How do you approach hiring for your team?
Define the role and the competencies, use structured interviews with rubrics, include realistic exercises (pairing, design), get diverse interviewers, hold a calibrated debrief, look for growth potential and team fit (values, not sameness), and give a good candidate experience.

### 🔴 Q36. How do you balance hands-on coding with leadership?
Code on non-critical-path work (tooling, prototypes, reviews, fixing debt), stay deep in design reviews, pair occasionally, and never be the bottleneck on critical tickets. Your leverage is the team's output, not your commits.

### 🔴 Q37. Describe a decision you made that turned out wrong
For example, choosing a NoSQL store for data that turned out to be relational and report-heavy. Explain how you recognised it (metrics, pain), how you corrected course (a phased migration), what it cost, and what you now do differently (prototype the access patterns first).

### 🔴 Q38. How do you keep your technical skills current?
Reading release notes (Java, Spring), conference talks, building small prototypes, internal tech talks, open-source contributions, and learning from incidents. Share what you learn with the team.

### 🔴 Q39. How do you handle a request from leadership that you think is technically wrong?
Understand the goal behind it, present the risks and alternatives with data, propose an option that meets the goal, escalate respectfully if needed, then commit to the decision and document the risks you raised.

### 🔴 Q40. How do you set coding standards across teams?
Co-create them with the teams, automate enforcement (formatters, linters, ArchUnit, Sonar gates), provide templates and examples, keep the standards short and explain the "why", and review them yearly.

### 🔴 Q41. What does "ownership" mean to you?
Owning the outcome, not just the task: quality, operability, documentation, monitoring, and following through after release. Raising problems early and fixing things outside your strict scope when it helps the team.

### 🔴 Q42. How do you decide when a system needs re-architecture?
Repeated incidents from the same design limits, inability to meet SLOs or scale cost-effectively, feature delivery slowing measurably, or business direction changing (new markets, multi-tenancy). Prefer incremental evolution over big-bang rewrites.

### 🔴 Q43. How do you handle cross-team dependencies on a critical project?
Identify them early, agree on interfaces and dates, use contracts and mocks to decouple timelines, hold regular sync points, maintain a risk log, and escalate blockers quickly with options rather than complaints.

### 🔴 Q44. What's your approach to documentation?
Docs as code next to the service (a README, runbooks, ADRs, API specs generated from code), architecture diagrams with the C4 model, and keeping docs minimal but current. If it isn't maintained, delete it.

### 🔴 Q45. How do you reduce on-call burden?
Fix noisy alerts (alert on SLO burn, not every error), automate remediation, write runbooks, do post-incident fixes, give quality and reliability work dedicated capacity, run fair rotations with compensation, and review on-call metrics monthly.

### 🔴 Q46. How do you approach a cloud migration for legacy Java apps?
Assess (the 6 Rs: rehost, replatform, refactor, repurchase, retire, retain), start with low-risk apps, containerise, externalise config and state, use managed DB and messaging services, set up observability and security baselines, migrate data carefully with a rollback plan, and optimise cost after migrating.

### 🔴 Q47. Why should we hire you for a lead/architect role?
Link your track record to their needs: scale you've handled, migrations you've led, teams you've grown, measurable business outcomes, and how you'd approach their known challenges. Be specific and confident without arrogance.

### 🔴 Q48. Where do you see yourself in five years?
Show direction aligned with the role: deeper architecture or principal-engineer impact, or engineering leadership — growing people and systems that matter to the business. Avoid "your job" or vague answers.

### 🔴 Q49. What's your leadership style?
Situational: directive in an incident, coaching for growth, delegating to experienced people. Grounded in clarity of goals, trust, transparency and accountability. Give a short example of adapting your style.

### 🔴 Q50. Do you have any questions for us?
Always yes. Ask about success criteria for the role, the biggest technical challenges, how decisions get made, on-call and quality practices, and team growth (see the list below). It shows you're evaluating the fit too.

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
