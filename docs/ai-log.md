# AI workflow evidence and time log

Real entries only. The assignment needs three: requirements/specification, planning/coding, debugging/verification.

## 1. Requirements analysis and design (2026-12-17)

- **Context:** asked an AI architect (Claude) to review a proposed design against the assignment before coding (Spring Boot 3.x, Spring AI annotations, PostgreSQL, Excel seed, `numeric` with two decimals).
- **Suggestions and changes:** require an idempotency key on create; reject opening committed amounts; unconstrained `numeric` with a `round` check instead of `numeric(14,2)`; register tools programmatically instead of `@McpTool`; use JDK 21.
- **Independent evidence checked by the AI:** versions read from Maven Central and Spring's support API; the annotation and output-validation behaviour read from library source (`mcp-annotations` 0.9.0, MCP Java SDK 0.18.3).
- **Correction:** the AI's first design locked the fund row and saved balances from Java, and claimed the `CHECK` constraint would catch a missed lock. On re-reading, absolute writes would lose an update without breaking the `CHECK`. It was replaced by a guarded relative `UPDATE` before any code.
- **Still unverified:** the `numeric` rounding behaviour and locking design have not been run. `SchemaIT` and `ConcurrencyIT` will check them.
- **My own check:** _to fill in_

## 2. Implementation planning or coding

_Fill in after a Codex phase: prompt excerpt, result, correction if any, how you checked it._

## 3. Debugging or verification

_Fill in when it happens._

## Time log (active work)

| Block | Minutes |
|---|---|
| Reading the assignment, preparing the plan, design review | _to fill in_ |
