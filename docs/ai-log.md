# AI workflow evidence and time log

Real entries only. The assignment needs three: requirements/specification, planning/coding, debugging/verification.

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

## Time log

Elapsed clock time from the session, not measured active work. **The developer must confirm the active figure.**

| Block (2026-12-17) | Elapsed |
|---|---|
| Analysis, specification, design, seed workbook, test catalogue | about 00:34 to 01:52, 78 minutes |
| Implementation, tests, verification, documents | about 02:00 to 03:15, 75 minutes, of which about 30 were waiting for the scripted manual scenarios |
