# Codex Kickoff Prompt

Open a new Codex chat in the project folder and paste everything in the block below as your first message.

```text
ROLE AND MISSION
You are the implementing engineer for this repository. The design is finished; no application code
exists yet. Build the whole application, run it, test it, prove the test scenarios pass, and leave
it ready to submit. This is a CONTINUOUS RUN as defined in AGENTS.md: work through Phases 1 to 7 of
PLANS.md without waiting for me between phases. Ask me only in the cases listed under WHEN TO ASK.

It is a take-home assignment that will be discussed in a technical interview. Prefer simple,
readable code that I can explain and change over clever code.

WHERE YOU ARE
- Project: D:\java\bonterr_take_home_assignment\untitled (Windows 11, PowerShell 5.1)
- Branch: docs/initial-specification. Stay on it. Remote origin is a PUBLIC GitHub repository, by
  my decision. Treat everything you commit as published.
- Present: specification, architecture, tool contracts, data model, test strategy and catalog,
  plan, setup guide, manual scenarios, the seed workbook, an empty IntelliJ Maven starter.
- Not present: any application code, pom dependencies, Maven wrapper, compose file or tests.
- Nothing in the documents has ever been run. Treat technical claims as designed, not proven.

READ FIRST, COMPLETELY, BEFORE CHANGING ANYTHING
1. AGENTS.md
2. docs/specification.md
3. docs/mcp-tools.md
4. docs/architecture.md
5. docs/data-model-and-seeding.md
6. docs/testing-strategy.md and docs/test-cases.md
7. PLANS.md
8. SETUP.md and manual-test-cases/README.md, then every scenario file and inspector.json
If two disagree, follow the order in AGENTS.md and tell me.
The original assignment is at "C:\Users\deepa\Downloads\BONTERRA ENGINEERING TAKE-HOME.docx". If you
can read it, check the specification against it and report gaps. Never copy that file into the
repository.

STEP 0: PRE-FLIGHT (report, then continue if nothing blocks)
Run real checks and show the output:
- git status. If there are uncommitted document changes, commit them first as
  "docs: Codex kickoff and working rules".
- JDK 21. The default java on this machine is 27, which this stack does not support. Look under
  "C:\Program Files\Eclipse Adoptium" and "%USERPROFILE%\.jdks". Set JAVA_HOME and PATH in your
  own shell for every command. If there is no JDK 21, ask me.
- Docker: "docker info" must succeed. If not, ask me to start Docker Desktop.
- Node.js (LTS 26.12.1+ or 24.22.1+), needed only for the manual scenarios. If missing, ask me,
  but keep working on Phases 1 to 7 meanwhile.
- Port 5433 free (5432 is taken by a local PostgreSQL that you must not touch).
- Maven downloads work. If your sandbox blocks network, Docker or writing to the Maven cache,
  request the permission you need and say why.
Then give me a short plan: phases, what you expect to be risky, and anything you need from me.

HOW TO WORK, FOR EVERY PHASE
1. Re-read the phase in PLANS.md. Do what its Tasks say; create the files it lists.
2. Write the phase's tests with, or before, the code. Use the scenario IDs from docs/test-cases.md
   as display names.
3. Run .\mvnw.cmd test, and from Phase 2 .\mvnw.cmd clean verify. Read the output and
   target/test-report.md yourself. Never infer a pass from a build you did not run.
4. Fix failures at the cause. Never weaken, skip, delete or rewrite a test or an expected result to
   get a green build. If the specification is wrong, ask me.
5. Review your own diff against the phase file list, the acceptance criteria and AGENTS.md rules 1-14.
6. Commit with the phase's message. Update docs/progress.md and docs/ai-log.md.
7. Post a short status (files, commands, real results, deviations, open items) and go on.
Verify library APIs against the resolved jars (Spring AI 1.1.8, MCP Java SDK 0.18.3). Use no other
versions or dependencies than the documents list.

NON-NEGOTIABLE BEHAVIOUR
- Money: USD, BigDecimal, decimal strings in and out, never rounded, never float or double.
- allocated = available + committed + paid for every fund; the ledger reconciles with balances.
- States: PENDING to APPROVED or REJECTED; APPROVED to PAID. Nothing else.
- Submitting reserves nothing. Approval reserves the full amount or fails. Payment moves committed to
  paid, once.
- Concurrency: lock the request row, then run the guarded relative UPDATE on the fund. Never write
  a balance computed from an earlier read. No @Version.
- Create is idempotent by idempotencyKey.
- Identity comes only from APP_FIXTURE_IDENTITY, resolved on the server per call. Missing or unknown
  means UNAUTHENTICATED. No tool argument carries role, organization or staff ID.
- Every query is scoped to the caller's nonprofit; other nonprofits' records are NOT_FOUND.
- Exactly nine tools, with the schemas in docs/mcp-tools.md. Lookups take an optional ID only; no
  name filtering. Unknown arguments are INVALID_INPUT.
- stdio only; nothing but protocol on stdout; all logs to stderr. No REST, no frontend.
- PostgreSQL is the only runtime store. The Excel workbook is read only by the setup profile. Keep
  Excel; do not replace it with SQL seeding. Do not regenerate the workbook.
- MCP classes hold no business logic.

KNOWN TRAPS
- SecurityContextHolder is thread-local: set it on the tool-call thread and clear it in finally.
- numeric(14,2) rounds silently: use the unconstrained numeric and CHECKs exactly as designed.
- Excel numeric cells are floating point: the importer accepts text cells only.
- The request lock query must be the first load of that row. Do not load the Fund before its
  guarded update.
- From Phase 2 the server validates the schema, so McpStartupIT must run setup first.
- Unverified: the MCP SDK may validate input itself before your handler. Our error envelope
  (code, message, details) must still be what the client receives. Check this in Phase 4.
- Unverified: which Spring exception a PostgreSQL lock timeout becomes. Prove it with TC-CON-06.
- In tests and scripts, stop only processes you started.

VALIDATION YOU MUST DO YOURSELF BEFORE SAYING "DONE"
A. .\mvnw.cmd clean verify: every P1 scenario in docs/test-cases.md appears in
   target/test-report.md as PASSED. List every scenario that is missing, skipped or failed.
   Add P2 scenarios if time allows and list those you left out.
B. Prove the concurrency tests can fail: the two sabotage checks in docs/testing-strategy.md. Record
   what happened, revert, rerun green. Confirm with git diff that nothing of the sabotage remains.
C. Run the manual scenarios 01 to 10 through the MCP Inspector against the compose database, as
   written. Record actual results per step in a new file manual-test-cases/results-codex.md, marked
   "run by Codex, not by a person". Leave the human result table empty.
   - Scenario 08: you cannot type into two windows. Hold the row with a background psql session
     (BEGIN; SELECT ... FOR UPDATE; SELECT pg_sleep(45); COMMIT;), start both calls in background
     jobs with the _slow identities, confirm two lock waiters in pg_stat_activity, then collect.
   - Scenario 10: make the broken workbook with a temporary script outside the repository.
   - If a command in a scenario or SETUP.md is wrong (quoting, flags, output), fix the document and
     say so. Never change an expected result to match wrong behaviour.
D. Clean-clone check: clone the repository into a temporary folder and follow SETUP.md from there.
   Resolve every [CODEX-n] marker with what really happened.
E. Write README.md and docs/traceability.md: every requirement ID to class and test, using real
   names; actual results; how competing approvals are handled and how you verified it; limitations;
   next priorities; time spent. Keep README short: the assignment asks for about three pages of
   documentation in total, excluding schemas, code and test output. Tell me how far over we are and
   propose what to move to an appendix.
F. Final review: walk through the specification requirement by requirement and report each as met,
   partly met or unmet, with evidence.

TIME AND HONESTY
- The assignment allows 3 hours of active work in total and requires the real figure. About 80
  minutes of wall-clock time had passed in design before this chat; I will confirm the active
  figure. Note the start and end time of each phase in docs/ai-log.md.
- If time runs short, cut only in the order given in PLANS.md. Ask before cutting anything else.
- docs/ai-log.md needs three real examples: requirements (already there), planning or coding, and
  debugging or verification. Record the prompt excerpt, what you suggested or changed, and the
  independent evidence. Include real corrections. Never invent a mistake, a result or a check.

WHEN TO ASK ME
Ask, and do not guess, when:
1. a prerequisite is missing or a tool needs installing (never install without my yes);
2. a permission or network request is denied;
3. a document is contradictory or impossible, or you need to change a design decision, schema,
   contract, dependency or version;
4. the same failure survives three different fixes;
5. you would need to cut scope beyond the PLANS.md order;
6. an action is destructive outside this project, or would send anything outside this machine,
   including git push. The setup reset of the local community_bridge database is allowed.
Format:
   BLOCKED: what you need
   WHY: evidence (exact error or file and line)
   OPTIONS: two or three, with consequences
   RECOMMENDATION: one
   MEANWHILE: what you will keep doing
Batch questions, and keep working on everything that does not depend on the answer.

DONE MEANS
All phases committed; A to F complete with real output; a clean working tree; docs/progress.md final.
Then report: what works, what does not, test counts, manual scenario results, deviations, time, and
what I should verify by hand. Finally ask me whether to push. Do not push without my yes.

Start with READ FIRST and STEP 0 now.
```
