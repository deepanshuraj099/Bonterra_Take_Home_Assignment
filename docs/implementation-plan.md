# Implementation Plan

Ordered tasks with dependencies, completion criteria and gates. The first version was committed with the specification, before any code (commit `91c09be`). This version adds the outcome.

| # | Task | Depends on | Done when (gate) | Outcome |
|---|---|---|---|---|
| 1 | Build, configuration, database container | none | jar builds; stdout carries only MCP messages | done |
| 2 | Schema, domain, workbook import | 1 | setup run twice gives the same data; a bad workbook changes nothing | done |
| 3 | Identity and role boundary | 2 | missing or unknown identity and wrong roles are refused; context cleared after each call | done |
| 4 | Read tools | 3 | nonprofit B cannot see nonprofit A | done |
| 5 | Create, approve, reject | 4 | `ConcurrencyIT` passes, and **fails** when the protection is removed | done |
| 6 | Payment | 5 | concurrent double payment has one effect; balances match the ledger | done |
| 7 | End-to-end test, demonstration, clean-clone check, documents | 6 | every P1 scenario in [test-cases.md](test-cases.md) PASSED; every requirement maps to code and a test that ran | done |

**Deviation from the plan:** tasks 1 to 6 were coded in one pass and committed together, and most tests were written after the code they check. To compensate, the important tests were run against deliberately broken copies of the code to prove that they can fail ([results](../README.md#competing-approvals)).

**Cut order if time ran out:** P2 scenarios first. Never cut: locking, nonprofit scoping, role checks, concurrency tests, the end-to-end test.

## Scoping and reviewing work given to an AI coding agent

**Scope.** One task at a time, with its files, its acceptance criteria and the commands that prove it. The specification decides behaviour; the agent must stop and ask rather than invent or change a rule. Standing rules are in [AGENTS.md](../AGENTS.md).

**Review**, before each commit:

1. Read the diff against the task's scope. Anything extra is removed or justified.
2. Rerun the commands; a reported result is not evidence.
3. Check the risky points by hand: role check, nonprofit filter in each query, transaction boundary, lock order, no floating point.
4. For protection code, break it on purpose and confirm a test fails.
5. Log what was asked, what came back, and what was corrected in the [AI log](ai-log.md).
