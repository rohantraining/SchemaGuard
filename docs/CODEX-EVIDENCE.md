# Codex evidence pack

## Session 1 — Initial vertical slice

| Stage | Work and evidence |
| --- | --- |
| Understand | Defined PostgreSQL migration compatibility and explicitly supplied consumer references as the first scope. |
| Plan | Selected Spring Boot, React and a deterministic SQL subset. Deferred persistence until reports need storage. |
| Build | Implemented the analyzer, HTTP endpoint and report UI. See backend/src and frontend/src. |
| Test | Ran six JUnit tests and built the Vite frontend. |
| Review | Checked supported SQL boundaries and added a warning for comma-containing ALTER actions. |
| Document | Added setup, limitations and project conventions in README.md and AGENTS.md. |
| Ship | Built a Spring Boot executable JAR and frontend production assets locally. Public deployment remains pending. |
| Automate | Added GitHub Actions jobs for backend verification and frontend build. Remote execution remains pending. |

### Capability and model record

Codex assisted with workspace inspection, source editing, terminal commands and test execution. The exact model and reasoning effort were not exposed in this session. Record the actual values from the Codex interface for each subsequent session. Attach relevant session links or screenshots when available.

## Session template

- Date and commit:
- Stage and objective:
- Codex model and reasoning effort:
- Capability used and why:
- Prompt or session link:
- Verification command and result:
- Decision or limitation:

## Session 2 — Workbench and report history

| Stage | Work and evidence |
| --- | --- |
| Understand | Used the working demo and requested enterprise workflow improvements as context. |
| Plan | Chose editable references, rollout steps and optional PostgreSQL report history. |
| Build | Implemented dashboard scenarios, impact display, report export and history. |
| Test | Ten JUnit tests passed, including application-context and MockMvc API tests. The Vite production build passed. |
| Review | Cleared stale reports after edits and rejected incomplete references. |
| Document | Added PostgreSQL setup, submission checklist and transcript collection instructions. |
| Ship | Built an executable JAR containing the frontend assets. Public release remains pending. |
| Automate | Added a PowerShell evidence pack generator with a 10 MB size check. |

PostgreSQL integration has not yet been verified against a running database. Exact model, reasoning effort and token usage were unavailable to the assistant. See docs/evidence-sessions for the available session record.

## Session 3 — Runtime clarity and query import

Codex added a database-backed storage status check, on-demand status display and a limited SELECT projection importer. The importer does not execute queries and does not infer WHERE references. Codex ran 12 backend tests and the frontend production build successfully. The local Git repository was initialized. The public repository and release remain pending. Actual model, effort and token metadata were unavailable.


## Session 4 - Publication

The public repository was pushed, PR #1 merged after passing checks, and a functional @codex review request was posted. A response from the review bot was not verified. The Pages demo deployed successfully and was tested in the browser. The v0.1.0 pre-release contains the runnable Spring Boot JAR. See the session 4 notes for links and verification.
