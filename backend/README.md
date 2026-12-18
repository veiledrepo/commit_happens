# Backend setup and verification

Java 17, Spring Boot, Maven, PostgreSQL and Liquibase. Use the Maven wrapper
from the backend directory. A full JDK (not just a Java runtime) is required.

## Three configuration files

| File | Purpose |
| --- | --- |
| `application.properties` | Shared connection, pool, CORS and AI settings |
| `application-dev.properties` | Default profile; real data, no demo movement |
| `application-demo.properties` | Demo shipment compatibility; movement still opt-in |

Both profiles validate the database schema. Liquibase is off until explicitly
enabled; never use Hibernate `update` or `create` on the shared database.

## Run in PowerShell

Use the Supabase PostgreSQL session-pooler connection details supplied by
your team. Do not put credentials in a committed properties or frontend file.

```powershell
cd backend
$env:SPRING_PROFILES_ACTIVE="dev"
$env:DB_URL="jdbc:postgresql://<pooler-host>:5432/postgres?sslmode=require"
$env:DB_USER="<pooler-username>"
$env:DB_PASSWORD="<database-password>"
$env:LIQUIBASE_ENABLED="true"
.\mvnw.cmd spring-boot:run
```

Enable migrations only when the team agrees to update its shared database.
After the migration succeeds, stop the app and restart with
`$env:LIQUIBASE_ENABLED="false"`. For a fresh local disposable database use
the same procedure with its own JDBC URL. On a migrated database, validation
with `JPA_DDL_AUTO=validate` is the default. Troubleshoot a schema error by
checking the migrations, not by disabling validation permanently.

The backend health endpoint is `GET http://localhost:8080/api/health`.
In the Vite frontend's local `.env` use:

```dotenv
VITE_USE_MOCK=false
VITE_API_URL=http://localhost:8080/api
```

Restart Vite after changing its environment. If using another frontend origin,
set `APP_CORS_ORIGINS` to the comma-separated list of exact permitted origins.
AI is off by default; see [AI_INTEGRATION.md](AI_INTEGRATION.md).
Use a disposable database for the demo profile, and explicitly set
`APP_DEMO_AUTOMOVE=true` only when demonstrating movement. The demo profile
alone does not start the scheduler.

## Tests

Normal tests do not connect to Supabase:

```powershell
.\mvnw.cmd clean test
```

For real HTTP integration tests, create an empty PostgreSQL database named
`commit_happens_test` on your own machine (or a similarly named disposable
database with an alphanumeric suffix, e.g. `commit_happens_test_team1`).
Give a local test role permission to create tables there. Then run:

```powershell
$env:RUN_DB_INTEGRATION="true"
$env:TEST_DB_URL="jdbc:postgresql://127.0.0.1:5432/commit_happens_test"
$env:TEST_DB_USER="<local-test-user>"
$env:TEST_DB_PASSWORD="<local-test-password>"
.\mvnw.cmd clean verify
Remove-Item Env:RUN_DB_INTEGRATION
```

The opt-in tests reject non-loopback URLs and unexpected database names.
They apply the full Liquibase changelog, validate Hibernate mappings, start
the real web server, and exercise requests on random ports. They insert
test rows, including shipped/received orders; never point them at a shared
or valuable database. Use a fresh disposable DB to prove first-run migrations.
A later run also checks that already-applied migrations are not repeated.
Without the opt-in, these database-dependent tests are skipped.

The tests cover health and read endpoints, CORS, request validation, disabled
AI, order reservation and dispatch, stock and fleet consistency, manual
delivery and tracking history, concurrent reservations, cumulative PO
receipts, and demo compatibility. Unit tests cover business and analytics
rules and AI provider behavior without a live provider key.

For API contracts and remaining UI wiring, see
[API_INTEGRATION.md](API_INTEGRATION.md), [openapi.yaml](openapi.yaml),
[BUSINESS_RULES.md](BUSINESS_RULES.md) and [ANALYTICS.md](ANALYTICS.md).
