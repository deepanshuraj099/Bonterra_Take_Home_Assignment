# Requirement to Implementation to Test

Main classes are under `src/main/java/com/communitybridge`, tests under `src/test/java/com/communitybridge`. TC IDs are listed in [test-cases.md](test-cases.md) and appear in `target/test-report.md` after a run.

| Requirement | Implementation | Tests |
|---|---|---|
| REQ-001 participant lookup | `DirectoryService.lookupParticipants` | TC-LKP-01, 02, 03 |
| REQ-002 fund lookup | `DirectoryService.lookupFunds` | TC-LKP-02, 03, 04 |
| REQ-003 create request | `RequestService.create` | TC-FIN-01, TC-IDM-01 to 05 |
| REQ-004 approve | `RequestService.approve`, `FundRepository.reserve` | TC-FIN-02, 05, 06; TC-STA-01 |
| REQ-005 reject | `RequestService.reject` | TC-FIN-03, TC-STA-01 |
| REQ-006 payment | `PaymentService.recordPayment`, `FundRepository.settle` | TC-FIN-04, TC-IDM-08, TC-CON-04 |
| REQ-007 get and list requests | `RequestService.get`, `list` | TC-GET-01, TC-LST-01 to 04 |
| REQ-008 funding summary | `FundingSummaryService.summary` | TC-FIN-08, TC-MCP-02 |
| REQ-009 no edit or delete | no such tool in `McpToolConfig` | TC-MCP-01 (exactly nine tools) |
| FIN-001 balance equation | `Fund.available`, `CHECK`s in `V1__init.sql` | TC-FIN-02, 04; TC-DAT-04 |
| FIN-002 exact cents | `Money`, `numeric` columns with `round` check | TC-VAL-01 to 06, TC-FIN-07, TC-DAT-04 |
| FIN-003 atomic approval | `RequestService.approve`, `AssistanceRequestRepository.findForUpdate`, `FundRepository.reserve` | TC-CON-01, 02, 03, 07; TC-FIN-09 |
| FIN-004 payment keeps available | `FundRepository.settle` | TC-FIN-04 |
| FIN-005 ledger reconciles | `LedgerEntry`, `fund_ledger` | `assertReconciled()` after every integration test |
| SEC-001 trusted identity | `CallerResolver`, `ToolExecutor`, `CurrentCaller` | TC-SEC-03, 04; TC-MCP-02 |
| SEC-002 missing or unknown identity | `CallerResolver` | TC-SEC-01, 02; TC-MCP-05 |
| SEC-003 role matrix | `@PreAuthorize` in `RequestService`, `PaymentService` | TC-SEC-03 (3 roles × 9 tools) |
| SEC-004 nonprofit isolation | `organizationId` in every service query; composite foreign keys | TC-TEN-01 to 05, TC-DAT-04 |
| SEC-005 input grants nothing | `ToolArguments.rejectUnknown` | TC-VAL-08, TC-SEC-05, TC-MCP-03 |
| MCP-001 discovery and schemas | `ToolSpecs`, `McpToolConfig`, `resources/mcp/*.json` | TC-MCP-01, 04 |
| MCP-002 stdio, clean stdout | `application.yml`, `logback-spring.xml` | `McpEndToEndIT` runs over real stdio |
| MCP-003 stable errors, no change | `ToolExecutor`, `ErrorCode` | TC-MCP-03; TC-FIN-06, 09, 10 |
| NFR-001 data survives restart | PostgreSQL | TC-DAT-05, manual scenario 10 |
| NFR-002 separate reset | `seed.SeedRunner`, `setup` profile | TC-DAT-01, 02, 03, 06 |
| NFR-003 two nonprofits in Excel | `data/seed/community-bridge-seed.xlsx`, `WorkbookReader`, `SeedValidator` | TC-DAT-01, 03 |
| NFR-004 pinned and documented | `pom.xml`, Maven Wrapper, `compose.yaml`, [SETUP.md](../SETUP.md) | clean-clone run, by hand |
