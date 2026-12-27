# SchemaGuard

[Live browser demo](https://rohantraining.github.io/SchemaGuard/) · [Runnable JAR release](https://github.com/rohantraining/SchemaGuard/releases/tag/v0.1.0)

A PostgreSQL migration compatibility workbench for reviewing schema changes and their declared downstream consumers.

## Run locally

Requirements are Java 17+, Maven 3.9+, Node.js 20+ and npm.

Start the backend in one terminal.

```powershell
cd backend
mvn spring-boot:run
```

Start the frontend in another terminal.

```powershell
cd frontend
npm ci
npm run dev
```

Open the URL printed by Vite. Vite proxies /api to localhost:8080.

## Use the workbench

Load a sample scenario or enter SQL and consumer references. Analyze the migration to view risk metrics, matched consumers and suggested rollout steps. Export a JSON report or open recent analyses from Report history.

Expand Import references from a SQL query to extract explicit SELECT columns from one table. WHERE references still require manual entry. Analysis runs when requested and does not monitor database changes. The workspace indicator shows the active report storage mode.

See [local verification and demo](docs/DEMO.md) for API and PostgreSQL checks.

By default the backend keeps the latest 50 reports in memory until restart. To retain reports, create a database named schemaguard in PostgreSQL using DBeaver and configure the backend environment before starting it.

```powershell
$env:SCHEMAGUARD_JDBC_URL = "jdbc:postgresql://localhost:5432/schemaguard"
$env:SCHEMAGUARD_DB_USER = "your_database_user"
$env:SCHEMAGUARD_DB_PASSWORD = Read-Host "Database password"
cd backend
mvn spring-boot:run
```

The backend creates the schemaguard_reports table on startup if it does not exist. The database account needs permission to create and use this table. Do not commit credentials. The history endpoint returns the latest 50 entries; PostgreSQL retains older entries until separately managed.

## Scope and limitations

The analyzer supports simple unquoted PostgreSQL ALTER TABLE actions for DROP COLUMN, RENAME COLUMN, ALTER COLUMN TYPE, SET NOT NULL and ADD COLUMN. It flags some unsupported syntax for manual review. It uses a limited parser and can misinterpret complex SQL. It does not inspect a live target schema or discover consumers automatically. Scores and rollout steps are heuristic and require validation against actual data, application behavior and PostgreSQL version.

Report history stores the report, including any warning excerpts, in memory or PostgreSQL. Use synthetic inputs for the public demo. This prototype is intended for local evaluation.

## Verify

```powershell
mvn -f backend/pom.xml test
npm --prefix frontend run build
```

GitHub Actions runs these checks on pushes and pull requests.

## Build a runnable release

From the repository root, run the release script with Maven on PATH.

```powershell
.\scripts\Build-Release.ps1
```

Alternatively, build the frontend first with `npm --prefix frontend run build`, then run `mvn -f backend/pom.xml clean verify`. Maven copies the frontend build into the executable JAR.

```powershell
java -jar backend/target/schemaguard-0.1.0.jar
```

Open http://localhost:8080 for the combined application.

## GitHub Pages demo

The Pages workflow publishes a browser-only demonstration of the workbench. It performs analysis in JavaScript and stores report history in the current browser. Spring Boot and PostgreSQL require the local or runnable JAR deployment described above.

In the repository, open Settings → Pages → Build and deployment → Source and select GitHub Actions. The Publish GitHub Pages demo workflow runs on pushes to main or can be started manually from Actions. The deployment URL appears in the workflow result and under Pages settings.

To build the demo locally in PowerShell, set `$env:VITE_STANDALONE = "true"` before `npm --prefix frontend run build`. Run `npm --prefix frontend test` to check the browser analyzer. Clear the variable before building the full JAR.

GitHub Actions also provides a manually triggered Build runnable release workflow. It builds and tests the combined JAR and uploads it as a workflow artifact. For the competition, attach the JAR to a GitHub Release and use the release link in the form.

## Competition submission

Prepare a public GitHub repository with commit history, AGENTS.md and tests, a Codex evidence pack under 10 MB, and a live URL or runnable release link with setup instructions. See [roadmap](docs/ROADMAP.md), [evidence log](docs/CODEX-EVIDENCE.md) and [submission checklist](docs/SUBMISSION.md).

Generate the draft evidence pack from the repository root.

```powershell
.\scripts\Build-EvidencePack.ps1
```

The script includes the evidence log, Markdown files in docs/evidence-sessions and available Git history. It cannot retrieve full Codex chats or usage telemetry. Add actual session exports or copied transcripts and available model, effort and token metadata before generating the final file.


To render the draft as a PDF, install the optional reportlab Python package and run `python scripts/build_evidence_pdf.py`. The output is `output/pdf/SchemaGuard-Codex-Evidence.pdf`. Confirm the submission form accepts PDF.
