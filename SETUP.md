# Setup Guide (Windows)

From an empty machine to a running server. Commands are for **PowerShell**, run in the project folder unless stated.

> **Status:** written from the design, before the code exists. Lines marked **[CODEX-n]** must be confirmed or replaced by Codex with what really works (see the last section). Nothing here has been run.

## 1. What you need

| Tool | Version | Why |
|---|---|---|
| Git | any recent | get the code |
| JDK | **21** | build and run. The libraries do not support JDK 27 |
| Docker Desktop | with Compose v2 | PostgreSQL, and the containers used by tests |
| Node.js | LTS, at least 26.12.1 or 24.22.1 | only for the manual test client |
| IntelliJ IDEA | optional | editing, Codex plugin |

Maven is **not** needed: the project's wrapper (`mvnw.cmd`) downloads Maven 3.9.11.

## 2. Install

Install only what is missing, then **open a new PowerShell window**.

```powershell
winget install --id Git.Git -e
```

```powershell
winget install --id EclipseAdoptium.Temurin.21.JDK -e
```

```powershell
winget install --id Docker.DockerDesktop -e
```

```powershell
winget install --id OpenJS.NodeJS.LTS -e
```

Docker Desktop may ask to enable WSL 2 and restart. Start it once and wait until it says it is running.

## 3. Configure Java

Find the JDK 21 folder:

```powershell
Get-ChildItem "C:\Program Files\Eclipse Adoptium"
```

Use it in this window (replace the folder name with yours):

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21-replace-me"
```

```powershell
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
```

Check. Expect version 21 from both:

```powershell
java -version
```

```powershell
javac -version
```

To make it permanent, set `JAVA_HOME` and add `%JAVA_HOME%\bin` to `Path` in Windows "Edit environment variables". In IntelliJ: File → Project Structure → SDK → 21.

## 4. Check the other tools

```powershell
git --version
```

```powershell
docker info
```

`docker info` must show server details, not a connection error.

```powershell
node --version
```

## 5. Get the code

```powershell
git clone https://github.com/deepanshuraj099/Bonterra_Take_Home_Assignment.git
```

```powershell
cd Bonterra_Take_Home_Assignment
```

## 6. Settings

The defaults work with the included database; change nothing unless needed.

| Variable | Default | Meaning |
|---|---|---|
| `APP_FIXTURE_IDENTITY` | none | who the server acts as; set per MCP client entry |
| `DB_URL` | `jdbc:postgresql://localhost:5433/community_bridge` | database **[CODEX-1]** |
| `DB_USERNAME` | `cb_app` | |
| `DB_PASSWORD` | `cb_local_dev` | local fixture only; never a real secret |

Identities: `cw_org_a`, `pm_org_a`, `finance_org_a`, `cw_org_b`, `pm_org_b`, `finance_org_b`.

Port 5433 is used so that a PostgreSQL already installed on 5432 does not clash.

## 7. Start the database

```powershell
docker compose up -d --wait
```

```powershell
docker compose ps
```

Expect service `db` to be `healthy`. **[CODEX-2]**

## 8. Build

```powershell
.\mvnw.cmd clean package -DskipTests
```

Expect `BUILD SUCCESS` and the file `target\community-bridge.jar`. The first build downloads dependencies and takes longer. **[CODEX-3]**

## 9. Load the data (also the reset command)

```powershell
java -jar target/community-bridge.jar --spring.profiles.active=setup
```

Expect it to report 2 organizations, 6 staff, 4 participants and 5 funds, then exit. **It deletes all requests and payment history.** **[CODEX-4]**

## 10. Run and connect a client

The server speaks MCP over standard input and output, so **a client starts it**; running the jar by hand just waits silently.

**Quick check with the test client:**

```powershell
npx.cmd -y "@modelcontextprotocol/inspector@2.19.0" --cli --config manual-test-cases/inspector.json --server cw_org_a --method tools/list
```

Expect nine tools. The first run downloads the client. **[CODEX-5]**

**Your own MCP client** (for example one that reads an `mcpServers` file): use full paths, one entry per identity.

```json
{
  "mcpServers": {
    "community-bridge-manager": {
      "command": "C:\\Program Files\\Eclipse Adoptium\\jdk-21-replace-me\\bin\\java.exe",
      "args": ["-jar", "C:\\path\\to\\Bonterra_Take_Home_Assignment\\target\\community-bridge.jar"],
      "env": { "APP_FIXTURE_IDENTITY": "pm_org_a" }
    }
  }
}
```

Logs appear on the client's stderr log, never on stdout. **[CODEX-6]**

## 11. Run the tests

Unit tests only (no Docker):

```powershell
.\mvnw.cmd test
```

Everything, with the scenario report:

```powershell
.\mvnw.cmd clean verify "-Dmaven.test.failure.ignore=true"
```

Then read the report. With that option Maven says SUCCESS even when tests fail.

```powershell
Get-Content target/test-report.md
```

Demonstration only:

```powershell
.\mvnw.cmd verify "-Dit.test=McpEndToEndIT"
```

**[CODEX-7]**

Manual tests: [manual-test-cases/README.md](manual-test-cases/README.md).

## 12. Stop

Keep the data:

```powershell
docker compose down
```

Delete the data as well:

```powershell
docker compose down -v
```

## 13. Troubleshooting

| Symptom | Likely cause and fix |
|---|---|
| `release version 21 not supported`, or odd class-version errors | wrong JDK; repeat section 3 |
| `open //./pipe/dockerDesktopLinuxEngine` | Docker Desktop is not running |
| `port is already allocated` on 5433 | stop what uses it, or change the port in `compose.yaml` and `DB_URL` |
| `Schema-validation: missing table` | run section 9 first |
| every tool returns `UNAUTHENTICATED` | `APP_FIXTURE_IDENTITY` missing or misspelled in the client entry |
| client says invalid JSON | something wrote to stdout; report it as a defect |
| `npx` "running scripts is disabled" | use `npx.cmd`, as written here |
| client cannot start the server | run from the project folder, or use full paths |

## For Codex: what to confirm

Do this in Phase 7. Run each command on a clean clone, replace estimates with what you saw, remove the marker, and report anything that cannot work. Do not mark a command as verified without running it.

| Marker | Confirm or fill |
|---|---|
| CODEX-1 | exact variable names and defaults in `application.yml` |
| CODEX-2 | service name and healthy output from `compose.yaml` |
| CODEX-3 | jar name, and the real build time |
| CODEX-4 | the exact setup output and exit code |
| CODEX-5 | the client command, the tool count, and the Node version used |
| CODEX-6 | the client entry works; where logs appear |
| CODEX-7 | test commands, report path, test counts and run time |

Also in Phase 7: check every command in `manual-test-cases/`, especially that `--tool-arg` behaves as described (strings stay strings, unknown arguments reach the server) and the exact error text. Fix the documents, not the expected behaviour; if the behaviour differs from the specification, report it.
