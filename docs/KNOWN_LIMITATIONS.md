# ClauseLens — Known Limitations

This file records what the artefact does not do and what was not verified on the build machine. It is
deliberately blunt; the tool's claims should be no stronger than this list allows.

## Measurement

- **Uncalibrated rubric.** Indicator floors, ceilings, weights and category bands in
  `scoring-config.yml` v1.0.0 are plausible starting assumptions, not empirically validated values.
- **Heuristic NLP.** Sentence splitting, passive detection, pronoun and reference detection, jargon
  matching and syllable counting are rules, not a full syntactic parse. Errors are expected on unusual
  punctuation, tables, lists and non-standard drafting.
- **English only.** No other language is modelled.
- **Readability formulas are general-prose tools.** Flesch and Flesch-Kincaid were not calibrated on
  legal drafting and are unstable on very short clauses. Short clauses are scored but flagged
  low-confidence.
- **Headings are unscored.** Document averages are word-count weighted means of scored clauses only.
- **Dictionary dependence.** Jargon scoring depends on the shared legal-term dictionary. Different
  dictionary states change scores; exports record config and backend but not a dictionary snapshot.
- **Interpretation is conservative.** The rule-based provider only performs safe replacements and
  punctuation splits. It does not rewrite passive voice or reorder conditions, and it withholds a
  simplification entirely when the preservation check fails.

## Product scope

- No OCR. Scanned PDFs without a text layer fail with `NO_EXTRACTABLE_TEXT`.
- No legal advice, risk rating, fairness judgment or enforceability assessment.
- No document sharing, collaboration, folders, tags or bulk operations.
- No email verification, password reset, account deletion or MFA.
- No admin user interface. ADMIN dictionary mutation exists only as API endpoints.
- CSV/JSON export is per document; there is no corpus-level export or analysis across documents.
- Search is title-only and case-insensitive; there is no full-text search.
- The UI is English-only and not localised.

## Robustness and scale

- Single API instance: the pipeline queue, login throttle and rate limits are in memory. A restart
  marks in-flight documents `FAILED`; they can be retried. Horizontal scaling would need shared state.
- Uploads are stored on the local filesystem, not object storage. Multi-instance deployment would
  break file access.
- Pipeline work is bounded by a thread pool and queue. Saturation returns a service-unavailable style
  failure rather than unbounded memory growth, but there is no backpressure UI.
- Analysis reads every clause's analysis in the browser (`/clauses/{id}/analysis` per clause). Very
  large documents therefore create many requests; the configured PDF page cap limits this.
- The dashboard and summary recompute aggregates from stored rows on each request; no materialised
  statistics table exists.
- No automated load, endurance or memory-leak test was run. No performance speedup is claimed.

## Security residuals

- JWT sessions are stateless and cannot be revoked before expiry; logout only clears the cookie.
- Login throttling is per instance and keyed by email + address; distributed attacks are not defeated.
- CSRF defence is Origin/Referer allow-listing plus `SameSite=Lax`, not a per-request token. Non-browser
  clients must send `Origin`, which is documented rather than negotiated.
- No third-party penetration test, SAST/DAST scan or dependency-audit report was performed beyond the
  tests in the repository.
- File parsing relies on Apache Tika/PDFBox/POI; a parser vulnerability is outside this project's
  control. Uploads are never executed or served from a web root.
- `Content-Security-Policy` and other hardening response headers are not set by the API; a reverse
  proxy should add them in a real deployment.

## Verification gaps on this machine

- **Docker is not installed.** `docker compose up` is unverified. PostgreSQL-only tests
  (`PostgresMigrationTest`, `TestcontainersPostgresTest`) and the Testcontainers integration path skip.
- **Windows Device Guard blocks PostgreSQL binaries**, so an embedded/local PostgreSQL fallback could
  not be used either. All executed integration tests used H2 in PostgreSQL compatibility mode.
- **Flyway migrations are therefore unverified on PostgreSQL here**, although the migration SQL and
  schema tests exist and the PostgreSQL path is designed to run when Docker is available.
- **No browser walkthrough or screenshot review was performed** for the final frontend. Lint,
  typecheck, component tests and a production build pass; visual layout, real sign-in/session flows and
  cross-browser behaviour were not manually inspected.
- **Coverage tool warnings.** JaCoCo 0.8.13 on JDK 26 logs instrumentation warnings for JDK-internal
  classes (class file major version 70). Project classes are measured normally, but coverage numbers
  come from this JDK/tool combination.
- **No deployment was performed.** The project runs locally; hosting configuration is not included.
