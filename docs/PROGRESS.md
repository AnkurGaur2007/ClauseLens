
---

## Prompt 3 — scoring, explanations, full API and research data (2026-11-19)

### Status: backend complete and verified; frontend analysis screens are not built yet

| Check | Command | Result |
| --- | --- | --- |
| Backend build and tests | `cd backend && ./mvnw -B clean verify` | **BUILD SUCCESS** — 109 tests, 0 failures, 0 errors, 4 skipped |
| Existing prompt-3 tests | segmentation, NLP, features, readability, syllables, terms, ownership | green |
| New scoring tests | `ComplexityScorerTest` (6) | hand-reproduced breakdown, boundaries, warnings, invalid config |
| Explanation tests | `SimplificationValidatorTest` (6), `RuleBasedExplanationProviderTest` (4) | adversarial shall-to-may, dropped not/unless, changed duration, money/percent |
| Pipeline/API integration | `AnalysisIntegrationTest` (5) | all four samples end to end, determinism, reanalyze, summary, rating, export, ownership |

Measured sample scores (document-level, config 1.0.0, H2 test database):
`rental=24.56`, `employment=27.68`, `software=26.51`, `control=12.02`. The plain-language control is
clearly lower than all three dense legal samples, so the defaults were not retuned.

Measured syllable-counter accuracy: **94.44%** on 126 hand-checked words (7 mismatches).

### Implemented

- `analysis/`: versioned `ScoringConfig`, `ComplexityScorer` (five indicators, breakdown, typed
  warnings, LOW/MODERATE/HIGH bands, low-confidence flag, unscored headings), `ClauseScore`.
- `explanation/`: provider boundary, rule-based `v1`, documented plain equivalents, disabled LLM
  boundary, `SimplificationValidator`.
- Persistence entities for `analysis_run`, `clause_analysis`, `detected_term`, `clause_explanation`,
  `clause_human_rating`; V5 makes `simplified_text` optional.
- Pipeline: `EXTRACT → SEGMENT → ANALYZE` (default enabled), settles at `COMPLETED`.
- APIs: `GET /api/clauses/{id}/analysis`, `/explanation`, `/api/documents/{id}/summary`,
  `POST /api/documents/{id}/reanalyze`, `GET /api/dashboard/statistics`, `GET /api/methodology`,
  `POST /api/clauses/{id}/rating`, `GET /api/research/export`, plus `/api/documents/analyze` and
  `/api/documents/analyze-text` aliases. All scoped to the owner, 404 otherwise.
- Docs: `docs/METHODOLOGY.md`.

### Still outstanding from prompt 5

The prompt-5 security/verification/docs polish is **not built**.
Docker/PostgreSQL verification remains unavailable on this machine (no Docker, Device Guard blocks
PostgreSQL binaries), so the PostgreSQL-only tests and `docker compose up` are unverified here.

---

## Prompt 4 — full frontend (2026-11-19)

### Status: complete and verified against the real API contract

| Check | Command | Result |
| --- | --- | --- |
| Lint | `cd frontend && npm run lint` | exit 0 |
| Typecheck | `cd frontend && npm run typecheck` | exit 0 |
| Unit/component tests | `cd frontend && npm test` | **27 passed** across 7 files |
| Production build | `cd frontend && npm run build` | exit 0; 10 routes |
| Backend regression | `cd backend && ./mvnw -B clean verify` | BUILD SUCCESS — 109 tests, 4 skipped |

### Implemented

- Landing page at `/` with a clear non-advice disclaimer and sign-in/register calls to action.
- `/dashboard`: four stat cards from `/api/dashboard/statistics`, a Recharts category bar chart,
  recent documents with complexity chips, loading skeletons and retry.
- `/documents`: searchable, sortable, paginated history table with per-document summary fetch and a
  confirmed permanent-delete flow.
- `/documents/[id]`: two-column analysis screen — clause navigator, filter (all/moderate+/high),
  next-high jump, overlapping-safe highlights with per-type toggles, sticky score gauge, reproducible
  breakdown, readability, terms, warnings, why-hard text, original/interpretation/compare modes with
  preservation reasons, rating form, re-analyse, CSV/JSON export and keyboard `j`/`k` navigation.
- `/methodology`: indicators, weights, floors, ceilings, bands, formulas, limitations and disclaimers
  loaded from `/api/methodology`.
- Shared UI: toast region, complexity chip/gauge (colour always paired with icon and text), header nav
  (Dashboard, Documents, Upload, Methodology, Terms), upload stepper and Open-analysis link.
- Tests: highlight segmentation, complexity chip/gauge, upload validation, polling hook, interpretation
  toggle, history deletion confirmation, API client.
- Reduced motion is respected globally (`globals.css`); responsive layouts collapse to one column.

---

## Prompt 5 — security, robustness, coverage and final documentation (2026-11-19)

### Status: complete; local verification recorded, Docker/PostgreSQL paths unverified

| Check | Command | Result |
| --- | --- | --- |
| Backend build, tests, coverage | `cd backend && ./mvnw -B clean verify` | BUILD SUCCESS — 120 tests, 0 failures, 0 errors, 4 skipped |
| JaCoCo | `backend/target/site/jacoco/index.html` | 90.93% instructions, 72.70% branches, 89.75% lines |
| Frontend lint/typecheck/tests/build | `npm run lint`, `npm run typecheck`, `npm test`, `npm run build` | all exit 0; 27 tests |
| Golden output | `GoldenOutputTest` | matches `golden/complexity-score.json` |

### Implemented

- `SecurityHardeningIntegrationTest`: anonymous access, role escalation, malformed UUID/query input,
  literal injection-shaped search, paste/upload limits, IDOR on read/text/delete/retry, account
  enumeration, cookie flags and CSV formula injection (10 tests).
- `GET /api/methodology` made intentionally public (read-only, no user data); all other endpoints stay
  authenticated.
- JaCoCo bound to `verify` with a report phase.
- Reviewed deterministic golden fixture for a fixed feature vector and a regression test.
- Final docs: rewritten README, ARCHITECTURE, PROJECT_CONTRACT analysis section, new API.md,
  RESEARCH_GUIDE.md, KNOWN_LIMITATIONS.md and FINAL_REPORT.md.
- Local tag `v1.0.0`.

### Verification caveats

- Docker is absent and Windows Device Guard blocks PostgreSQL binaries. `PostgresMigrationTest`,
  `TestcontainersPostgresTest` and the opt-in sample generators skip. `docker compose up` is unverified.
- Sample scores on H2 shifted slightly from the prompt-3 record (rental 24.56 → 25.41) because the H2
  fallback seeds only the dictionary rows used by tests; this is dictionary-state sensitivity, not a
  scoring-code change. PostgreSQL uses the full Flyway seed.
- No browser walkthrough of the final UI was performed; only automated frontend checks and the build.

## One-click dev start (2026-11-29)

### Status: complete; verified end to end on this machine's embedded-database path

| Check | Command | Result |
| --- | --- | --- |
| Backend build and tests | `cd backend && ./mvnw -B verify` | **BUILD SUCCESS** — 120 tests, 0 failures, 0 errors, 4 skipped |
| Launcher, cold start | `cmd /c start.cmd` | exit 0; API health `200`, UI `200`; both console windows opened |
| Launcher, reuse path | `cmd /c start.cmd` again | exit 0; reports both ports already listening instead of starting duplicates |
| Dev dictionary | startup log | `Dev dictionary seeded with 73 terms from the PostgreSQL migrations.` |
| Real pipeline on the dev database | register → `POST /api/documents/upload` with `samples/rental-agreement.pdf` | `COMPLETED`; 26 clauses, 25 scored, overall 28.41; dashboard reflected the document |
| Persistence across restart | stopped both servers, relaunched, logged in | same account; 1 document, 26 clauses, 73 terms still present |
| Hyperframes check | `cd brag-output/composition && npm run check` | **passed**, 0 errors (advisory warnings: no music bed, small mono metadata type) |
| Brag render | `npx hyperframes render -o ../brag.mp4 -f 30 -q looks` | 1920×1080, 30 fps, 22.0 s, 660 frames, silent |
| Poster baked as frame 0 | `ffprobe` after the ffmpeg frame replacement | 660 frames, 22.000 s — frame 0 replaced, not added |

### Implemented

- `start.cmd`: double-click launcher. Checks Java/Node/npm, installs frontend dependencies once
  when `frontend/node_modules` is missing, starts the API in the `dev` profile and the UI, waits for
  both health endpoints, opens the browser and reports the URLs. Reuses anything already listening.
- `backend/src/main/resources/application-dev.yml`: file-based H2 in PostgreSQL mode, Flyway off,
  Hibernate `ddl-auto=update`, data under `backend/data`.
- `DevDataSeeder`: replays the production V2/V4 dictionary seed into H2 once (73 real glossary
  terms), translating only `::jsonb` into H2's `FORMAT JSON`.
- `brag-output/`: `brag-plan.md`, the Hyperframes composition in `composition/`, `brag.mp4`,
  `brag.jpg` (poster, also frame 0) and `share-copy.txt`. Every number on screen is real output
  from the dev database (clause 4.2: 55.02 MODERATE; structure 100.0, vocabulary 89.5, legal
  jargon 60.6; preservation check failed, simplification withheld).
- Determinism fix found by this run's suite: `ScoringConfig` and `ComplexityScorer` used
  `Map.copyOf`, whose iteration order is not stable, so the score breakdown order changed between
  JVM runs and `GoldenOutputTest` failed on a later run with identical values. Both now keep the
  configuration file's order; the golden file was regenerated deliberately (same score, same
  values, config order).

### Caveats

- The `dev` schema is generated by Hibernate, so PostgreSQL's constraints and triggers are not
  exercised there. `docker compose` remains the full-fidelity path and is still unverified on this
  machine (no Docker, Device Guard blocks PostgreSQL binaries).
- `start.cmd` was exercised through `cmd /c`; double-clicking it opens the same console windows.
