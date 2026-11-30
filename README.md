# ClauseLens

ClauseLens is an undergraduate IT research project: a web application that finds hard-to-read language
in agreements (rental, employment and terms of service), explains **why** it is hard, and offers a
cautious plain-language interpretation.

It explains **linguistic complexity**. It never judges legality, fairness or enforceability, and it is
**not legal advice**.

## What works

- Register, sign in and sign out with BCrypt passwords and a stateless JWT in an HttpOnly cookie.
- Upload PDF/DOCX (content verified from bytes, not the filename) or paste text.
- Asynchronous pipeline: `EXTRACT → SEGMENT → ANALYZE`, settling at `COMPLETED`; failed documents can
  be retried.
- Deterministic scoring on five indicators with a reproducible per-clause breakdown, warnings,
  readability formulas and low-confidence handling.
- Rule-based "why this is hard" explanations and plain-language interpretations guarded by a
  preservation check; a failed check withholds the simplification and states why.
- Dashboard statistics and category chart, searchable/sortable history with permanent delete.
- Two-column analysis screen with clause navigator, filters, highlight toggles, jump-to-high,
  original/interpretation/compare views, ratings and CSV/JSON research export.
- Methodology page generated from the live scoring configuration.
- Admin-only dictionary editing endpoints; normal users can read but not mutate the dictionary.

## Stack

| Tool | Version |
| --- | --- |
| JDK | 25+ (project targets Java 25; JDK 26 compiles it) |
| Spring Boot | 4.1.2 |
| PostgreSQL | 17 (Docker Compose); H2 fallback for tests |
| Next.js | 16.4.6 (App Router) |
| React | 19.3.1 |
| Tailwind CSS | 4.3.5 |
| Recharts | 3.10 |
| Node.js | 24 LTS |
| Vitest | 5.1.0 |

No paid APIs, no external NLP service and no mock data. All text processing is local.

## One-click start (Windows, no Docker)

Double-click `start.cmd` (or run `./start.cmd` from Git Bash). It needs only a JDK 25+ and
Node.js 24+ installed:

- starts the API on <http://localhost:8080> with the `dev` profile and an embedded H2 database,
- runs `npm ci` on first use when `frontend/node_modules` is missing,
- starts the UI on <http://localhost:3000>, waits until both answer, and opens the browser.

The API and UI run in two minimised console windows; close them to stop. Accounts, documents and
uploads survive restarts in `backend/data` (database) and `backend/storage` (files). Delete
`backend/data` for a clean database.

The `dev` profile lets Hibernate generate the schema and seeds the dictionary from the same SQL as
the PostgreSQL migrations (see [`docs/DECISIONS.md`](docs/DECISIONS.md) D-45). PostgreSQL through
Docker Compose below remains the full-fidelity path.

## Quick start with Docker Compose

```bash
cp .env.example .env
# edit .env and set a real secret: openssl rand -base64 48
docker compose up --build
```

```powershell
Copy-Item .env.example .env
# edit .env; generate a secret in PowerShell:
# [Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Max 256 }))
docker compose up --build
```

- Frontend: <http://localhost:3000>
- API: <http://localhost:8080>
- Swagger UI: <http://localhost:8080/swagger-ui.html>
- Health: <http://localhost:8080/actuator/health>

Compose starts PostgreSQL, the API, then the frontend. Uploads live in `clauselens-files`; the
database in `clauselens-db`.

## Local development without Docker

PostgreSQL 17 must be running and matching the variables below.

```bash
# terminal 1 — API
cd backend
export CLAUSELENS_DB_URL='jdbc:postgresql://localhost:5432/clauselens'
export CLAUSELENS_DB_USER=clauselens
export CLAUSELENS_DB_PASSWORD=clauselens
export CLAUSELENS_JWT_SECRET="$(openssl rand -base64 48)"
./mvnw spring-boot:run
```

```bash
# terminal 2 — UI
cd frontend
npm ci
export NEXT_PUBLIC_API_BASE_URL=http://localhost:8080
npm run dev
```

```powershell
# terminal 1 — API
cd backend
$env:CLAUSELENS_DB_URL = "jdbc:postgresql://localhost:5432/clauselens"
$env:CLAUSELENS_DB_USER = "clauselens"
$env:CLAUSELENS_DB_PASSWORD = "clauselens"
$env:CLAUSELENS_JWT_SECRET = [Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Max 256 }))
.\mvnw.cmd spring-boot:run
```

```powershell
# terminal 2 — UI
cd frontend
npm ci
$env:NEXT_PUBLIC_API_BASE_URL = "http://localhost:8080"
npm run dev
```

Flyway creates the schema. The default allowed frontend origin is `http://localhost:3000`.

Without PostgreSQL, run the API against the embedded dev database instead:

```bash
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

```powershell
cd backend; .\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev
```

## Tests and coverage

```bash
cd backend && ./mvnw -B clean verify
cd frontend && npm run lint && npm run typecheck && npm test && npm run build
```

```powershell
cd backend; .\mvnw.cmd -B clean verify
cd frontend; npm run lint; npm run typecheck; npm test; npm run build
```

`verify` runs JaCoCo and writes `backend/target/site/jacoco/index.html` (CSV/XML beside it).
Recorded result for this revision:

| Metric | Covered |
| --- | --- |
| Instructions | 90.93% (13,878 / 15,263) |
| Branches | 72.70% (759 / 1,044) |
| Lines | 89.75% (2,514 / 2,801) |

Backend integration tests use Testcontainers PostgreSQL when Docker is reachable and otherwise H2 in
PostgreSQL mode. Tests that require Docker skip with a reason on machines without it; they do not
silently pass. There are **120 backend tests (4 skipped on this machine)** and **27 frontend tests**.

## API in one minute

- Every JSON response uses `{data, error, meta}`; errors carry a stable code. See
  [`docs/API.md`](docs/API.md) and [`docs/PROJECT_CONTRACT.md`](docs/PROJECT_CONTRACT.md).
- Pages are 1-based (`?page=1`); `size` is 1–100.
- Poll `GET /api/documents/{id}` until `settled`, then load the summary and clauses.
- The session is an HttpOnly cookie. Unsafe requests need an `Origin` equal to
  `CLAUSELENS_CORS_ALLOWED_ORIGIN`, so non-browser clients must send it:

```bash
curl -i -H 'Origin: http://localhost:3000' -H 'Content-Type: application/json' \
  -d '{"email":"ada@example.com","password":"correct horse battery"}' \
  http://localhost:8080/api/auth/login
```

## Sample files

`samples/` contains rental, employment, software-terms and plain-language-control agreements in PDF,
DOCX and TXT forms. Regeneration tests are opt-in: `SampleFilesGeneratorTest` and
`SampleAgreementFilesGeneratorTest`.

## Documentation

- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) — system shape, packages, data flow.
- [`docs/API.md`](docs/API.md) — endpoint reference.
- [`docs/METHODOLOGY.md`](docs/METHODOLOGY.md) — indicators, formulas, explanation rules.
- [`docs/RESEARCH_GUIDE.md`](docs/RESEARCH_GUIDE.md) — using the export for a study.
- [`docs/KNOWN_LIMITATIONS.md`](docs/KNOWN_LIMITATIONS.md) — what is not measured or verified.
- [`docs/DECISIONS.md`](docs/DECISIONS.md) — dated design decisions and assumptions.
- [`docs/PROGRESS.md`](docs/PROGRESS.md) — verified milestone history.
- [`docs/FINAL_REPORT.md`](docs/FINAL_REPORT.md) — completion report and verification evidence.

## Troubleshooting

- **`CLAUSELENS_JWT_SECRET` required / startup refuses dev secret in prod.** Set a secret of at least
  32 bytes; the `prod` profile rejects the development default.
- **`403 CSRF_ORIGIN_REJECTED` from curl/Postman.** Send `Origin: http://localhost:3000`.
- **Signed out after an API restart.** Keep the JWT secret stable; changing it invalidates sessions.
- **PostgreSQL tests skip.** No Docker daemon is reachable. Set `CLAUSELENS_TEST_DB=testcontainers`
  to require that path.
- **Windows Device Guard blocks PostgreSQL binaries.** Use Docker Compose or a machine where the
  policy allows `postgres.exe`/`initdb.exe`.
- **Port already in use.** Change `POSTGRES_PORT`, `BACKEND_PORT` or `FRONTEND_PORT`; update
  `NEXT_PUBLIC_API_BASE_URL` and `CLAUSELENS_CORS_ALLOWED_ORIGIN` to match.

## Scope and disclaimer

ClauseLens reports readability and linguistic complexity only. It does not decide whether a clause is
legal, fair or enforceable. If a decision matters, consult a qualified adviser.
