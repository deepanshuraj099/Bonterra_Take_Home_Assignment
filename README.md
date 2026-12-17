# Community Bridge: Emergency Assistance Funding

**Built** a headless MCP server that lets nonprofit staff request, approve and pay emergency assistance through AI assistants (**X**), **measured by** 203 of 203 automated tests, 148 of 148 checks through a real MCP client, and no overspending under forced simultaneous approvals (**Y**), **by** writing the specification first, enforcing money rules inside PostgreSQL transactions, and steering an AI agent through reviewed steps (**Z**).

*Five-minute read. Every section links to its full document.*

## 1. The problem

1. A nonprofit tracks rent, utility and transport assistance in spreadsheets.
2. Money can be promised twice, paid twice, or seen by the wrong organization.
3. Staff need safe tools, usable from any AI assistant, that always show what is committed, paid and available.

## 2. How it works

```mermaid
flowchart TD
  C[Staff, through an AI assistant or any MCP client] -- tool call over stdio --> S{Known identity?}
  S -- no --> X[Refused]
  S -- yes: role + nonprofit --> T[One of 9 tools checks the input]
  T --> B[Business rules, in one transaction]
  B --> D[(PostgreSQL: balances and ledger)]
  E[Excel workbook] -- setup command only --> D
  classDef in fill:#dbeafe,stroke:#2563eb,color:#111
  classDef work fill:#dcfce7,stroke:#16a34a,color:#111
  classDef stop fill:#fee2e2,stroke:#dc2626,color:#111
  classDef data fill:#fef3c7,stroke:#d97706,color:#111
  class C,E in
  class S,T,B work
  class X stop
  class D data
```

**Life of a request**

```mermaid
flowchart TD
  P[PENDING<br/>case worker submits] -- manager approves --> A[APPROVED<br/>money reserved]
  P -- manager rejects --> R[REJECTED<br/>nothing changes]
  A -- finance pays, once --> F[PAID<br/>reserved becomes paid]
  classDef wait fill:#fef3c7,stroke:#d97706,color:#111
  classDef good fill:#dcfce7,stroke:#16a34a,color:#111
  classDef stop fill:#fee2e2,stroke:#dc2626,color:#111
  class P wait
  class A,F good
  class R stop
```

| A 10,000 fund, a 300 request | Committed | Paid | Available |
|---|---|---|---|
| Submitted | 0 | 0 | 10,000 |
| Approved | **300** | 0 | **9,700** |
| Paid | 0 | **300** | 9,700 |

→ Rules: [specification](docs/specification.md) · Diagrams: [architecture](docs/architecture.md) · Tools: [MCP contracts](docs/mcp-tools.md)

## 3. Tech stack

| Choice | Why this one |
|---|---|
| Java 21, Spring Boot 3.5 | Strong support for transactions, exact decimals and security |
| Spring AI 1.1 (official MCP Java SDK) | Local stdio support without writing the protocol |
| PostgreSQL 17, Flyway | Row locks and constraints protect the money; schema changes are versioned |
| Excel seed file (Apache POI) | Matches the spreadsheets staff use today |
| JUnit 5, Testcontainers | Tests run on a real PostgreSQL, not an imitation |
| Maven Wrapper, Docker Compose | Pinned versions, same result on every machine |

## 4. Approach: decisions that matter

| Risk | Decision |
|---|---|
| Two approvals spend the same money | PostgreSQL re-checks the balance in the same step that reserves it |
| A retry pays or creates twice | Row lock, idempotency key, and one ledger row per effect |
| Someone claims a role in a message | Identity comes only from the launcher; role and nonprofit from the database |
| One nonprofit sees another's data | Every query is limited to the caller's nonprofit; others get `NOT_FOUND` |
| Rounding errors | Exact decimals; `10.005` is refused, never rounded |

→ [Why each was chosen over the alternatives](docs/architecture.md#2-decisions)

### Competing approvals

```mermaid
sequenceDiagram
  participant A as Approval 1 (400)
  participant F as Fund (500 available)
  participant B as Approval 2 (400)
  A->>F: reserve 400
  B->>F: reserve 400
  Note over B,F: waits for approval 1
  A->>F: commit, 100 left
  F-->>B: checks again, INSUFFICIENT_FUNDS
```

The tests force this overlap instead of hoping for it. To prove that they can fail, each protection was removed from a copy of the code:

| Protection removed | Scenarios that then failed |
|---|---|
| Balance check in the reserve step | 21 of 35 |
| Lock on the request | 3 of 35 |
| Role check on approve | 2 of 63 |
| Nonprofit filter on approve, reject and pay | 1 of 63 |

## 5. Time: the three-hour budget

| Step | Minutes | |
|---|---|---|
| Read the assignment line by line | 20 | 🟦🟦🟦🟦 |
| Draft the prompt with Gemini and ChatGPT | 20 | 🟦🟦🟦🟦 |
| Brainstorm and review the design with AI | 13 | 🟦🟦🟦 |
| Plan: requirements, HLD, LLD, data model, test scenarios | 39 | 🟦🟦🟦🟦🟦🟦🟦🟦 |
| Implementation by the AI agent | 17 | 🟦🟦🟦 |
| Steer, test, fix | 27 | 🟦🟦🟦🟦🟦 |
| Final validation and push | 29 | 🟦🟦🟦🟦🟦🟦 |
| **Working submission** | **165** | of 180 |

Planning took the most time on purpose: a precise specification let the agent build the first working version in 17 minutes. Times come from commit and session timestamps, except the first two rows, which are the developer's own figures. Not counted: a 34-minute gap with no session activity during the design review. A later documentation pass (this page and Javadoc, no change in behaviour) took about 30 minutes more.

**AI tools:** Gemini (prompt template) → ChatGPT (checked it against the assignment) → Claude (design, code, tests). [What each step corrected](docs/ai-log.md#how-the-prompt-was-built)

→ [AI log and time log](docs/ai-log.md) · [Implementation plan and how AI work was reviewed](docs/implementation-plan.md)

## 6. What was checked

| Check | Result |
|---|---|
| Automated tests, one command, about 2 minutes | **203 of 203 passed** |
| Ten manual scenarios through MCP Inspector, scripted | **148 of 148 passed** |
| Fresh clone, following the setup guide | worked |
| Every assignment requirement | [checklist](docs/assignment-checklist.md) · [requirement → code → test](docs/traceability.md) |
| Not checked | macOS, Linux, other MCP clients, manual run by a person |

## 7. Limitations and what is next

| Today | Next step |
|---|---|
| Approved money cannot be released (cancellation is out of scope) | Cancellation, then refunds |
| Identity comes from a local setting, fine for a demo only | HTTP with OAuth ([design](docs/architecture.md#6-security)) |
| A client that invents a new key on retry creates a second pending request | Warn about likely duplicates |
| Spring Boot 3.5 no longer gets free updates | Boot 4 with Spring AI 2 |

→ Full roadmap: [TODO](docs/extras/TODO.md) · [What was left out, and why](docs/extras/out-of-scope.md)

## 8. Run it

Needs JDK 21 and Docker. [Full Windows guide](SETUP.md); on macOS or Linux use `./mvnw`.

| Step | Command |
|---|---|
| 1. Database | `docker compose up -d --wait` |
| 2. Build | `.\mvnw.cmd clean package -DskipTests` |
| 3. Load or reset data | `java -jar target/community-bridge.jar --spring.profiles.active=setup` |
| 4. All tests, report in `target/test-report.md` | `.\mvnw.cmd clean verify` |
| 5. Demo: discover, create, approve, pay, summary | `.\mvnw.cmd verify "-Dit.test=McpEndToEndIT"` |
| 6. Code documentation in `target/reports/apidocs` | `.\mvnw.cmd javadoc:javadoc` |

An MCP client starts the server itself: [ready-made client configuration](manual-test-cases/inspector.json).

## 9. Every document in one line

| Document | What it answers |
|---|---|
| [Specification](docs/specification.md) | What must it do? Requirements, rules, permissions, acceptance examples |
| [Architecture](docs/architecture.md) | How is it built? HLD, LLD, database, transactions, production OAuth |
| [MCP tools](docs/mcp-tools.md) | What can a client call? Nine tools, schemas, error codes |
| [Data model and seeding](docs/data-model-and-seeding.md) | What data exists, and how does Excel become a database? |
| [Implementation plan](docs/implementation-plan.md) | In what order was it built, and how was the AI's work reviewed? |
| [Testing strategy](docs/testing-strategy.md) | How do we know it works? |
| [Test cases](docs/test-cases.md) | Which 69 scenarios are covered? |
| [Traceability](docs/traceability.md) | Where is each requirement in code and tests? |
| [Assignment checklist](docs/assignment-checklist.md) | Is everything that was asked for here? |
| [AI log](docs/ai-log.md) | How was AI used, what went wrong, how long did it take? |
| [Manual test cases](manual-test-cases/README.md) | How can I try it myself? |
| [Setup guide](SETUP.md) | How do I install it from nothing? |
| [TODO](docs/extras/TODO.md) and [out of scope](docs/extras/out-of-scope.md) | What comes next, and what was left out? |
| [AGENTS.md](AGENTS.md) | Which rules must an AI agent follow in this code? |
