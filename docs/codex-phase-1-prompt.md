# Codex prompt: Phase 1

> **Superseded** by [codex-kickoff-prompt.md](codex-kickoff-prompt.md), which runs all phases. Use this only to run Phase 1 by itself.

```text
Read AGENTS.md, PLANS.md and docs/architecture.md completely before changing anything.

Execute ONLY "Phase 1: Scaffolding" from PLANS.md. Do not implement entities, migrations,
business logic, security, seed import or any MCP tool. Stop when Phase 1 is complete.

First inspect the existing files (pom.xml, src/main/java/org/example/Main.java, .gitignore,
.idea) and check `java -version` reports 21 and Docker is running. If either is not true,
stop and tell me.

Build:
1. pom.xml: parent org.springframework.boot:spring-boot-starter-parent:3.5.16; import
   org.springframework.ai:spring-ai-bom:1.1.8; java.version 21; groupId com.communitybridge;
   artifactId and finalName community-bridge. Dependencies exactly as listed in Phase 1.
   poi-ooxml is 5.5.1. Let the parents manage every other version. Surefire runs *Test,
   Failsafe runs *IT bound to verify.
2. Maven Wrapper for Maven 3.9.11 (mvn wrapper:wrapper -Dmaven=3.9.11). Keep mvnw with LF
   line endings via .gitattributes.
3. compose.yaml: service db, image postgres:17.9-alpine, database community_bridge, user
   cb_app, password cb_local_dev (local fixture only), port "127.0.0.1:5433:5432", named
   volume, pg_isready healthcheck.
4. application.yml: web-application-type none; banner off; spring.ai.mcp.server name
   community-bridge, version 1.0.0, type SYNC, stdio true, only the tool capability;
   datasource ${DB_URL:jdbc:postgresql://localhost:5433/community_bridge},
   ${DB_USERNAME:cb_app}, ${DB_PASSWORD:cb_local_dev}; Hikari connection-init-sql
   SET lock_timeout = '5s'; jpa ddl-auto validate, open-in-view false; flyway disabled;
   app.fixture-identity ${APP_FIXTURE_IDENTITY:}.
   application-setup.yml: flyway enabled, MCP server disabled.
   Exclude UserDetailsServiceAutoConfiguration.
5. logback-spring.xml: the only console appender targets System.err.
6. CommunityBridgeApplication in com.communitybridge. Delete org/example/Main.java.
7. .gitignore for target/, *.class, .env and IDE files.
8. McpStartupIT: start PostgreSQL 17.9-alpine with Testcontainers, launch
   target/community-bridge.jar as a subprocess with DB_* environment variables, connect with
   the MCP Java SDK client over stdio, assert initialize succeeds. This proves stdout is clean.

9. TestReportListener in src/test/java/com/communitybridge/support, exactly as described in
   docs/testing-strategy.md (JUnit TestExecutionListener, ServiceLoader registration,
   junit-platform-launcher test dependency). Give McpStartupIT a @DisplayName and check it
   appears in target/test-report.md.

Verify and report real output:
- docker compose up -d --wait
- ./mvnw test   and   ./mvnw verify   (.\mvnw.cmd on Windows)
- Start the jar against the compose database and show from the stderr log that it connected,
  then stop only the process you started.

If a dependency cannot be resolved, an API differs from the documents, or you lack network
permission, stop and explain. Do not substitute versions or skip tests.

Finish with the end-of-phase report from AGENTS.md. Do not commit. Do not start Phase 2.
```
