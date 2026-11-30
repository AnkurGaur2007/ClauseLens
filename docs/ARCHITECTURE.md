# ClauseLens — Architecture

## 1. System shape

```
Browser (Next.js 16 App Router, React 19, Tailwind 4, Recharts)
        │  fetch/XHR, credentials include, Origin header (CSRF)
        ▼
Spring Boot 4 API (Java 25, MVC, Security, JPA, springdoc)
        │
        ├── PostgreSQL 17 (Flyway schema, user/document/analysis data)
        ├── Local file storage (CLAUSELENS_STORAGE_ROOT/files/<uuid>)
        └── Bounded pipeline executor (EXTRACT → SEGMENT → ANALYZE)
```

Three containers via `docker-compose.yml`: `db`, `backend` and `frontend`, with health-gated startup.
There are no extra services, paid APIs or external text-processing calls.

## 2. Repository layout

```
backend/src/main/java/com/clauselens/
├── analysis/      ScoringConfig, ClauseFeatures, ComplexityScorer, ClauseScore
├── config/        typed app.* properties, executor, request ids, OpenAPI
├── controller/    auth, documents, clauses, analysis, legal terms
├── document/      storage, type detection, extraction, segmentation stage, pipeline
├── dto/           request/response records and the API envelope
├── entity/        JPA entities (users, documents, clauses, runs, analyses, terms, ratings)
├── exception/     ErrorCode catalogue, ApiException, global envelope handler
├── explanation/   provider boundary, RuleBasedExplanationProvider, SimplificationValidator
├── nlp/           heuristic/OpenNLP feature extraction, readability, syllables
├── repository/    Spring Data repositories, user-scoped queries
├── security/      JWT filter/issuer, cookie handling, Origin filter, rate limiting
├── service/       auth, documents, clauses, analysis, reporting, cleanup
└── utility/       request id helper
backend/src/main/resources/db/migration/   Flyway V1–V5
backend/src/test/resources/golden/          reviewed deterministic output fixture
frontend/src/app/                            /, /dashboard, /documents, /documents/[id],
                                             /upload, /methodology, /terms, /login, /register
frontend/src/components/                     shell, toasts, complexity chip/gauge, UI primitives
frontend/src/lib/                            typed API client, highlights, polling, validation
docs/                                        contract, API, methodology, research, limitations
samples/                                     PDF/DOCX/TXT agreements and a plain-language control
```

## 3. Package responsibilities

| Package | Responsibility |
| --- | --- |
| `controller` | Thin HTTP layer, parameter validation, principal checks, envelope |
| `service` | Use cases, ownership scoping, transactional boundaries, report/export |
| `document` | Magic-byte type detection, bounded storage, normalisation, PDF/DOCX extraction, pipeline stages |
| `analysis` | Versioned rubric, feature vector, normalisation, weighted score, warnings |
| `explanation` | Deterministic safe rewriting and the preservation validator |
| `security` | HS256 JWT cookie authentication, Origin/Referer CSRF guard, login throttle |
| `repository` | Persistence; document/analysis access always joins through the owner |
| `exception` | Stable error codes and one JSON error envelope |

## 4. Request and processing flows

### 4.1 Authentication

`POST /api/auth/login` verifies BCrypt (dummy hash for unknown emails to equalise timing), applies a
per-email+address throttle, issues an HS256 JWT (`iss=clauselens-api`, `sub=userId`) and sets
`cl_session` HttpOnly, `SameSite=Lax`, `Path=/`. `JwtCookieAuthenticationFilter` populates a stateless
security context. Logout clears the cookie; the token cannot be revoked before expiry.

Every unsafe request passes `OriginCheckFilter` before the security chain. It accepts only the
configured frontend origin (`Origin`, or a `Referer` prefix) and returns
`403 CSRF_ORIGIN_REJECTED` otherwise. CORS allows exactly one credential-bearing origin; wildcards are
rejected at startup.

### 4.2 Upload and extraction

`POST /api/documents/upload` stores a random-named file with a byte-counted cap, detects type from
bytes only, validates PDF encryption/page count or DOCX archive safety, commits a document row, then
queues the pipeline. Rejected uploads delete the stored file. Pasted text is normalised and stored
directly with `sourceType=PASTED`.

Extraction uses PDFBox per page (page offsets preserved) or Tika's OOXML handler with block-boundary
newlines for DOCX. Text is NFC-normalised, zero-width characters removed, horizontal whitespace
collapsed and paragraph breaks preserved. Empty extraction fails with a no-OCR explanation.

### 4.3 Pipeline

`UPLOADED → EXTRACTING → EXTRACTED → SEGMENTING → SEGMENTED → ANALYZING → COMPLETED`, or `FAILED` with
a user-facing `failureReason`. Stages are ordered Spring beans (`EXTRACT`, `SEGMENT`, `ANALYZE`), and
`settled` reflects the resting status of the last enabled stage. Startup recovery marks interrupted
documents `FAILED`; retry re-queues from stored text or file.

Segmentation produces an ordered, parent-linked clause tree with clause numbers, headings, type,
depth, page and document offsets. Analysis then creates one immutable `analysis_run`; every clause gets
an optional score, breakdown, warnings, terms and explanation. Reanalysis stores a new run and keeps
history; re-segmentation explicitly deletes old analysis children first because H2 has no cascade.

### 4.4 Ownership and deletion

All document and analysis reads resolve the authenticated user and query by owner. Another user's id
returns `404`, never `403`. Deletion removes analysis children, clauses, pages and text explicitly,
deletes the document, and removes the file only after the transaction commits.

## 5. Database

Flyway migrations create and evolve:

`app_user`, `document`, `document_text`, `document_page`, `clause`, `analysis_run`,
`clause_analysis`, `detected_term`, `clause_explanation`, `clause_human_rating`, `legal_term`.

UUID keys, `timestamptz`, FK cascades for document-owned rows, CHECK constraints for enums/ranges and
`jsonb` payloads for features, warnings, breakdowns and preservation checks. Indexes follow access
paths: documents by owner/date, clauses by document/sequence, terms by lower(term), detected terms by
analysis/offset. V5 makes simplified text optional so a failed preservation check is distinguishable
from a missing explanation.

## 6. Frontend

- **App shell:** header navigation (Dashboard, Documents, Upload, Methodology, Terms), session
  controls, footer disclaimer on every page.
- **Auth:** `AuthProvider` probes `/api/auth/me`; protected pages redirect to `/login` once auth has
  resolved.
- **API client:** one envelope-aware `request<T>()`, cookies included, typed `ApiClientError` with field
  errors; uploads use XHR for real progress events.
- **Analysis screen:** clause navigator, filters, highlight toggles (terms/vague references/cross
  references), jump-to-next-high, keyboard `j`/`k`, sticky gauge, reproducible breakdown, readability,
  terms, warnings, why-hard text, original/interpretation/compare, preservation reasons, rating,
  reanalyse and CSV/JSON export.
- **States:** skeletons, empty states, error alerts with retry, toasts for mutations.
- **Accessibility:** labelled controls, `aria-invalid`, `role="alert"`, visible focus, skip link,
  `aria-live` toasts, colour never the only signal, `prefers-reduced-motion` respected globally.
- **Design:** a cool chalk ground (`#e6ecf1`) with electric cobalt, highlighter acid and coral signals;
  Instrument Serif display type, Space Grotesk body text and IBM Plex Mono for data; 2px ink borders,
  hard offset shadows and a collapsible mobile index. The landing page reads the live rubric from
  `GET /api/methodology` and shows an explicit offline state rather than invented weights.

## 7. Security posture

- Passwords hashed with BCrypt and never returned or logged.
- JWT secret ≥32 bytes enforced; production profile rejects the development default.
- Single-origin CORS with credentials plus Origin/Referer CSRF defence.
- Login and registration throttling; uniform login failure response.
- Content-based upload validation, size/page/zip-bomb limits; files stored outside any web root.
- Owner scoping on every document/analysis query; ADMIN-only dictionary mutations.
- Stable error codes; unexpected errors hide paths, SQL and stack traces behind a request id.
- CSV export prefixes formula-leading cells to prevent spreadsheet injection.
- Methodology is the only intentionally public data endpoint; it contains no user data.

## 8. Testing and verification

- **Unit:** scoring breakdown and boundaries, warnings wording, explanation rules, preservation
  validator, readability/syllables, heuristic NLP, type detection, normalisation, zip guards.
- **Golden:** a fixed feature vector must match `golden/complexity-score.json`; changes require review.
- **Integration:** real HTTP on a random port with cookies and Origin; auth, throttling, CORS/CSRF,
  uploads, polling, segmentation, scoring, reanalysis, summary, ratings, export, dashboard, OpenAPI,
  ownership and adversarial security cases.
- **Frontend:** highlight segmentation, complexity labels, polling, upload validation, interpretation
  toggling, history deletion, API client.
- **Coverage:** JaCoCo bound to `verify`; see `docs/FINAL_REPORT.md`.
- **Database:** Testcontainers PostgreSQL is the primary path; H2 PostgreSQL mode is the fallback when
  no Docker daemon exists. Migration tests skip rather than pretend to pass.
