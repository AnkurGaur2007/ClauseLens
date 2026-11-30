# ClauseLens — Final Report (v1.0.0)

Date: 2026-11-19. Scope: prompts 1–5 of the project brief.

## Outcome

ClauseLens is a working local web application that segments agreement text, scores clause complexity
with a transparent rubric, explains the score, offers a preservation-checked plain-language
interpretation, and exposes the results through a full frontend and a research export. It does not
make legal judgments.

## Delivered

| Area | Result |
| --- | --- |
| Authentication | BCrypt, HS256 JWT in an HttpOnly `SameSite=Lax` cookie, single-origin CORS, Origin CSRF guard, login throttling |
| Ingestion | PDF/DOCX/pasted text, magic-byte detection, size/page/zip-bomb limits, restart recovery, retry |
| Segmentation | Numbered/nested clauses, headings, paragraphs, page and UTF-16 offsets |
| Analysis | Five-indicator deterministic score, breakdown, bands, warnings, low-confidence flag, immutable runs |
| Explanations | Rule-based `v1`, safe replacements only, preservation validator, explicit disclaimer |
| Frontend | Landing, dashboard, upload/stepper, history with delete, two-column analysis with highlights/compare/rating/export, methodology |
| Research | Per-document CSV/JSON export with human ratings, config and backend metadata |
| Documentation | README, architecture, API, methodology, research guide, limitations, decisions, progress, this report |

## Verification actually run

| Check | Command | Result |
| --- | --- | --- |
| Backend build, tests, coverage | `cd backend && ./mvnw -B clean verify` | BUILD SUCCESS; **120 tests, 0 failures, 0 errors, 4 skipped** |
| Frontend lint | `cd frontend && npm run lint` | exit 0 |
| Frontend types | `cd frontend && npm run typecheck` | exit 0 |
| Frontend tests | `cd frontend && npm test` | **27 passed**, 7 files |
| Frontend production build | `cd frontend && npm run build` | exit 0; 10 routes |
| Golden output | `GoldenOutputTest` | fixed feature vector matches reviewed `golden/complexity-score.json` |

JaCoCo (`backend/target/site/jacoco/index.html`):

| Metric | Covered |
| --- | --- |
| Instructions | 90.93% (13,878 / 15,263) |
| Branches | 72.70% (759 / 1,044) |
| Lines | 89.75% (2,514 / 2,801) |

JaCoCo 0.8.13 runs on JDK 26 and logs instrumentation warnings for JDK-internal classes with class
file major version 70. Project classes are reported normally; the percentages above are for
`com.clauselens`.

## Security review

Ten adversarial integration tests were added in `SecurityHardeningIntegrationTest`, covering:

- anonymous access to private endpoints (401) and public methodology (200);
- a normal user attempting dictionary create/update/delete (403 `FORBIDDEN`);
- malformed UUIDs, invalid pagination, unknown sort fields and missing documents;
- SQL-injection-shaped search treated literally, returning no foreign rows;
- pasted text over 200,000 characters (400) and a 10 MB + 1 byte upload (413);
- IDOR on read, text, delete and retry (404), with the owner still able to read;
- uniform login failure messages for wrong password and unknown account;
- HttpOnly/SameSite/Path cookie flags and absence of token/password in response bodies;
- CSV formula injection: document text beginning `=SUM(...)` is exported with a leading apostrophe.

Existing coverage also exercises CORS rejection, Origin CSRF rejection, login rate limiting, upload
type spoofing, user-scoped document access and analysis ownership.

Residual security limitations (stateless JWT revocation, in-memory throttling, Origin-based CSRF, no
CSP, no external penetration test) are listed in `docs/KNOWN_LIMITATIONS.md`.

## Robustness and performance

- Failure paths return the standard envelope; unexpected errors log a request id and return a generic
  message.
- Pipeline queue and worker pool are bounded; per-page and paste limits bound input size.
- Determinism is asserted by reanalysis tests: a new immutable run produces identical breakdowns.
- No load or endurance test was run, and no performance improvement is claimed.
- Sample document-level scores observed on H2 during this revision: rental 25.41, employment 27.68,
  software 26.51, control 12.02. These depend on seeded dictionary state and are illustrative, not
  calibrated benchmarks.

## Not verified here

- Docker is absent: `docker compose up`, Testcontainers PostgreSQL and Flyway-on-PostgreSQL are
  unverified; four Docker/PG/opt-in generator tests skip.
- Windows Device Guard blocks local PostgreSQL binaries, so no alternative PostgreSQL path was
  available.
- The final UI was not walked through in a browser or screenshotted; only lint, typecheck, component
  tests and the production build were run.
- No deployment, custom domain, TLS termination or backup restore was performed.

## Reproducing

```bash
cd backend && ./mvnw -B clean verify
cd frontend && npm run lint && npm run typecheck && npm test && npm run build
```

Coverage report: `backend/target/site/jacoco/index.html`. Golden fixture:
`backend/src/test/resources/golden/complexity-score.json`.

## Conclusion

The artefact meets the functional brief to the extent verifiable on this machine. Its central claim is
narrow and testable: it exposes linguistic complexity with a reproducible breakdown and never presents
that as a legal conclusion. The rubric's defaults remain uncalibrated, and the PostgreSQL and browser
paths require verification on a Docker-capable machine before any production claim.
