# Local verification and demo

Run the backend and frontend as described in README.md. Restart the backend after changing environment variables.

## Check the running application

```powershell
Invoke-RestMethod http://localhost:8080/api/health
Invoke-RestMethod http://localhost:8080/api/workspace
```

The workspace response reports ON_DEMAND analysis and either MEMORY or POSTGRESQL storage. POSTGRESQL requires a successful database connection. The browser shows the same storage mode after loading.

## Generate a report

```powershell
$body = @{
  sql = "ALTER TABLE orders DROP COLUMN total;"
  dependencies = @(@{table="orders"; column="total"; consumer="BillingService"})
} | ConvertTo-Json -Depth 5
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/analyze -ContentType "application/json" -Body $body | ConvertTo-Json -Depth 8
Invoke-RestMethod http://localhost:8080/api/reports | ConvertTo-Json -Depth 8
```

The report should show HIGH, score 90, and BillingService. A new entry appears in Report history.

## Import a query

In the workbench, expand Import references from a SQL query. Enter BillingService and SELECT id, total FROM orders; then import and analyze the sample DROP COLUMN. The importer reads explicit projected columns from one table. It never executes SQL. Add WHERE references manually.

## Verify PostgreSQL persistence

Set SCHEMAGUARD_JDBC_URL to the JDBC URL for your actual database name and set the user and password in the backend terminal before starting it. Check /api/workspace for POSTGRESQL. Generate a report, restart the backend with the same settings and open Report history. In DBeaver, open that database and run

```sql
SELECT id, created_ms FROM schemaguard_reports ORDER BY created_ms DESC LIMIT 10;
```

Analysis runs on each request. The app does not watch database changes or execute migrations. The report history table stores report JSON, not the full submitted SQL, although warnings may contain excerpts.

