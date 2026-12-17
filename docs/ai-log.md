# AI workflow evidence and time log

Real entries only. The assignment needs three: requirements/specification, planning/coding, debugging/verification.

## How the prompt was built

Three AI tools were used in sequence. Each step corrected the one before it.

```mermaid
flowchart TD
  G[Gemini<br/>first prompt template] --> C[ChatGPT<br/>template + assignment document]
  C --> L[Claude<br/>design review, then code and tests]
  L --> R[Specification, code, test results]
```

| Topic | Gemini template | ChatGPT, given the assignment | Claude, final design |
|---|---|---|---|
| Scope | "3 operations", with a placeholder for the assignment text | Nine tools, three roles, state rules | Nine tools; name filters removed after developer review |
| Transport | End-to-end tests over HTTP | stdio, as the assignment requires | stdio only (ADR-02) |
| Simultaneous approvals | Optimistic locking with `@Version` | Asked for a comparison, using two 400 approvals on a 500 fund | Row lock and guarded update, no `@Version` (ADR-04) |
| Money | Not covered | allocation = available + committed + paid; never round | Same rule, also enforced by database constraints |
| Retries | Not covered | Duplicate payment must be refused | Idempotency key added for creation too |
| Who writes the code | A separate coding agent | The same, in seven phases | Claude, directly from the specification |

**Lesson:** the template gave structure, but only the assignment document gave correct requirements. The template's HTTP tests did not match the required stdio transport, and its `@Version` approach would have needed extra retry logic.

## 1. Requirements analysis and design (2026-12-17)

- **Context:** asked an AI architect (Claude) to review a proposed design against the assignment before coding (Spring Boot 3.x, Spring AI annotations, PostgreSQL, Excel seed, `numeric` with two decimals).
- **Suggestions and changes:** require an idempotency key on create; reject opening committed amounts; unconstrained `numeric` with a `round` check instead of `numeric(14,2)`; register tools programmatically instead of `@McpTool`; use JDK 21.
- **Independent evidence checked by the AI:** versions read from Maven Central and Spring's support API; the annotation and output-validation behaviour read from library source (`mcp-annotations` 0.9.0, MCP Java SDK 0.18.3).
- **Correction:** the AI's first design locked the fund row and saved balances from Java, and claimed the `CHECK` constraint would catch a missed lock. On re-reading, absolute writes would lose an update without breaking the `CHECK`. It was replaced by a guarded relative `UPDATE` before any code.
- **Verified later by running it:** `10.005` is refused and not rounded (TC-DAT-04), and the guarded update holds under forced races (TC-CON-01).
- **My own check:** _to fill in_

## 2. Implementation planning or coding (2026-12-17)

- **Context:** Claude implemented the server from the specification. Prompt excerpt: "start the implementation part and do everything which we have discussed".
- **What happened:** the code compiled and the server started, but it offered **no tools**. The design said to register tools as `SyncToolSpecification` beans.
- **Evidence:** a raw `tools/list` call over stdio returned an empty list. The method signature in the Spring AI 1.1.8 jar (read with `javap`) showed that it collects only beans of type `List<SyncToolSpecification>`.
- **Correction:** one list bean with all nine tools, and the design text was fixed. TC-MCP-01 now fails unless exactly nine tools are discovered.
- **My own check:** _to fill in_

## 3. Debugging or verification (2026-12-17)

- **Context:** all tests were green, but most had been written after the code, so green alone proved little. Claude ran them against copies of the code with one protection removed each time.
- **Result:** every removal was caught (table in the [README](../README.md#competing-approvals)). It also showed that the database constraints alone stop an overspend, but with an unclear `INTERNAL_ERROR`.
- **Correction to the method:** the first attempt to remove the role check did not change the file, so its tests passed. The script's own check exposed this; after fixing the script, two role tests failed as they should.
- **Also found, by reading the code again:** a purpose containing a NUL character was accepted by validation and would have failed in the database. A test was written, seen failing, and then the code was fixed (TC-VAL-13).
- **My own check:** _to fill in_

## Time log (2026-12-17)

From commit and session timestamps, except the first row, which is the developer's own figure. This is elapsed time, not active time: the second row includes a 34-minute gap with no session activity (00:47 to 01:21), and the 29 minutes of manual scenarios ran mostly unattended. Drafting the prompt with Gemini and ChatGPT happened before the session and was not timed, so it is **not included** in the 179 minutes.

| Block | Clock | Minutes |
|---|---|---|
| Draft the prompt with Gemini and ChatGPT | before the session | not timed |
| Read the assignment line by line | before the session | 20 |
| Brainstorm with AI, review the first design | 00:34 to 01:21 | 47 |
| Plan: requirements, HLD, LLD, data model, workbook, test scenarios | 01:21 to 02:00 | 39 |
| Implementation by the AI agent | 02:00 to 02:17 | 17 |
| Steer, test, break on purpose, fix | 02:17 to 02:44 | 27 |
| Manual scenarios on a fresh clone (scripted), final push | 02:44 to 03:13 | 29 |
| **Working submission** | | **179** |
| Later: README, checklist and Javadoc, no change in behaviour | 07:22 to about 07:50 | about 30 |
