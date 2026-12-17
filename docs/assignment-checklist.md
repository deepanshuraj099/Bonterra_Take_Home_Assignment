# Assignment Checklist

The assignment has no scoring table, so every "provide", "cover" and "include" line is treated as a criterion.
✅ done and checked · ⚠️ done differently or incomplete

## Specification

| Asked for | Where | |
|---|---|---|
| Users, workflows, goals, non-goals, assumptions, requirement IDs | [specification](specification.md) 1–3, 8 | ✅ |
| States, transitions, budget calculation, validation, retries | [specification](specification.md) 4–5 | ✅ |
| Entities, relationships, ownership, exact money | [architecture](architecture.md#4-database-flyway-v1__initsql) 4–5 | ✅ |
| Tool names, schemas, side effects, errors | [MCP tools](mcp-tools.md) | ✅ |
| Identity, roles, nonprofit boundaries | [specification](specification.md) 6, [architecture](architecture.md#6-security) 6 | ✅ |
| Acceptance examples with failure cases | [specification](specification.md) 7 | ✅ |
| Ordered tasks, gates, scoping and reviewing AI work | [implementation plan](implementation-plan.md) | ✅ |
| Production OAuth explanation | [architecture](architecture.md#6-security) 6 | ✅ |
| Open questions | [specification](specification.md) 9 | ✅ |
| Saved before coding; changes and reasons recorded | commit `91c09be`; [specification](specification.md) 10 | ✅ |

## Implementation

| Asked for | Evidence | |
|---|---|---|
| Nine discoverable tools, schemas, structured results | TC-MCP-01, 04 | ✅ |
| Persistent local storage | TC-DAT-05 | ✅ |
| Synthetic data for two nonprofits with staff identities | TC-DAT-01 | ✅ |
| Repeatable setup/reset, separate from startup | TC-DAT-02, 05 | ✅ |
| stdio; documented, pinned dependencies | `pom.xml`, `compose.yaml`, Maven Wrapper | ✅ |
| Only the three allowed transitions; no editing | TC-STA-01, TC-MCP-01 | ✅ |
| Submitting reserves nothing; approving reserves everything; rejecting changes nothing | TC-FIN-01, 02, 03 | ✅ |
| Full payment, only once | TC-FIN-04, TC-IDM-08 | ✅ |
| Positive, cent-exact USD | TC-VAL-01 to 06, TC-FIN-07 | ✅ |
| Atomic approval, no overspending | TC-CON-01, TC-FIN-09 | ✅ |
| Refused actions change nothing | TC-FIN-06, 09, TC-TEN-02 | ✅ |
| Role permissions | TC-SEC-03 (3 roles × 9 tools) | ✅ |
| Trusted identity; missing or unknown refused | TC-SEC-01, 02 | ✅ |
| Arguments, prompts and stored text grant nothing | TC-VAL-08, TC-SEC-05 | ✅ |
| Logs separate from protocol output | TC-MCP-02 over real stdio | ✅ |

## Verification

| Asked for | Evidence | |
|---|---|---|
| Tests for the five named areas | [test cases](test-cases.md) | ✅ |
| Competing approvals explained and verified | [README](../README.md#competing-approvals) | ✅ |
| Requirement → code → test | [traceability](traceability.md) | ✅ |
| Actual results, including unrun checks | [README](../README.md#6-what-was-checked) | ✅ |
| Automated end-to-end MCP test and reproducible demo | `McpEndToEndIT` | ✅ |

## AI use, time, submission

| Asked for | Where | |
|---|---|---|
| Three AI examples with evidence and corrections | [AI log](ai-log.md) | ⚠️ the three "My own check" lines still need the developer |
| Actual time, limitations, next priorities | [AI log](ai-log.md), [README](../README.md#7-limitations-and-what-is-next) | ✅ |
| Three hours of active work | [AI log](ai-log.md) | ⚠️ working version after 165 minutes, not counting a 34-minute gap with no session activity; documents were improved afterwards |
| Private repository or archive | | ⚠️ public, by the developer's decision; all data is synthetic |
| About three pages of documentation | [README](../README.md) is the short version | ⚠️ the full set is longer, kept as reference |
