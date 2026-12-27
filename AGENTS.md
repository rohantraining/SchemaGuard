# SchemaGuard

## Project
Spring Boot Java backend and React/Vite frontend for PostgreSQL migration compatibility analysis.

## Working conventions
- Keep analysis deterministic and surface unsupported SQL for manual review.
- Add regression tests for each supported SQL operation.
- Run backend tests with Maven and build the frontend with npm.
- Do not commit credentials or private database data.

