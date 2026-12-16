# AGENTS.md

Headless MCP server for nonprofit emergency assistance funding. Java 21, Spring Boot 3.5.16, Spring AI 1.1.8, PostgreSQL 17, Maven.

## Sources of truth (read before changing code)

1. `docs/specification.md` and `docs/mcp-tools.md`: behaviour and contracts
2. `docs/architecture.md`: structure, schema, transactions
3. `docs/data-model-and-seeding.md`, `docs/testing-strategy.md`
4. `PLANS.md`: the current phase

Never edit these documents or change an approved decision. If something is wrong, missing or impossible, stop, explain it with evidence, propose a change and wait.

## Coding standards

- Java 21; constructor injection only; records for DTOs and value objects.
- `BigDecimal` for money, built from strings, compared with `compareTo`.
- Meaningful names, small focused classes, the packages in architecture.md section 3.
- All errors are `AppException` with an `ErrorCode`, mapped only in `ToolExecutor`.
- No new dependencies, entities, tables, tools or versions beyond the documents.

## Mandatory rules

1. Never bypass the security boundary.
2. Never take role, organization or staff identity from MCP input.
3. Never use `float` or `double` for money.
4. Never change the schema except through Flyway.
5. Never use `ddl-auto=update` or `create`.
6. Never return entities as MCP responses.
7. Never change money or request state outside a transaction.
8. Never approve or pay without the request row lock and the guarded fund update in architecture.md section 5. Never write a fund balance computed from an earlier read.
9. Never add a frontend or REST endpoints.
10. Never silently change an approved decision.
11. Never write to stdout; it carries the MCP protocol. Log to stderr.
12. Never call an un-scoped repository lookup from a service.
13. Never weaken, skip or delete a test to make a build pass.
14. Never put business logic in the `mcp` package. Tool handlers parse arguments, call one application service and return its DTO; services and domain classes must not depend on MCP types.

## Working method

- Do only the requested phase, then stop. Do not start the next one.
- Inspect existing files before changing them.
- Check library APIs against the resolved jars; do not guess method names.
- Run relevant tests after each meaningful change.
- A phase is complete only after `./mvnw test`, and from Phase 2 `./mvnw verify`. On Windows use `.\mvnw.cmd`.
- Do not commit; propose a commit message. The developer reviews and commits.

## End-of-phase report

1. Files created, changed, deleted
2. Commands run and their actual results (test counts, failures)
3. Checks not run, and why
4. Known failures and limitations
5. Deviations from the documents
6. Proposed commit message

Never say something passed unless you ran it.
