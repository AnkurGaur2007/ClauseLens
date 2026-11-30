# ClauseLens — API Reference

Companion to [`PROJECT_CONTRACT.md`](PROJECT_CONTRACT.md), which defines the envelope and shared
conventions. Base URL in development: `http://localhost:8080`.

All endpoints except public auth probes and `GET /api/methodology` require the `cl_session` cookie.
Unsafe requests (`POST`, `PUT`, `PATCH`, `DELETE`) must send `Origin` equal to
`CLAUSELENS_CORS_ALLOWED_ORIGIN`. Another user's resource always returns `404 NOT_FOUND`.

## Response envelope

```json
{ "data": {}, "error": null, "meta": { "requestId": "…", "timestamp": "…", "page": null } }
```

Lists put pagination in `meta.page` (`page`, `size`, `totalElements`, `totalPages`). Errors are
`{data: null, error: {code, message, details}, meta}`.

## Authentication

| Method | Path | Auth | Notes |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | public | `{name, email, password}`; 201 + cookie |
| POST | `/api/auth/login` | public | `{email, password}`; 200 + cookie |
| GET | `/api/auth/me` | optional | 200 user or 401 |
| POST | `/api/auth/logout` | cookie | clears cookie; 204 |

Cookie: `cl_session`, `HttpOnly`, `SameSite=Lax`, `Path=/`, `Secure` when configured. Login failures
share one message and code; repeated failures per email + address return `429 RATE_LIMITED` with
`details.retryAfterSeconds` and `Retry-After`.

## Documents and pipeline

| Method | Path | Notes |
| --- | --- | --- |
| POST | `/api/documents/upload` | multipart part `file`; 202. Aliases: `/analyze` |
| POST | `/api/documents/text` | `{title?, text}`; 202. Aliases: `/analyze-text` |
| GET | `/api/documents` | `page`, `size`, `search`, `sort=uploadedAt\|title`, `direction=asc\|desc` |
| GET | `/api/documents/{id}` | detail; poll until `settled` |
| GET | `/api/documents/{id}/text` | normalised text + page offsets; 409 until ready |
| POST | `/api/documents/{id}/retry` | only when `FAILED`; otherwise 409 |
| DELETE | `/api/documents/{id}` | rows, analysis children and stored file; 204 |
| GET | `/api/documents/{id}/clauses` | ordered clause list |

Statuses: `UPLOADED → EXTRACTING → EXTRACTED → SEGMENTING → SEGMENTED → ANALYZING → COMPLETED`, or
`FAILED` with `failureReason`. `settled` is true at `COMPLETED` or `FAILED`, and also at the resting
status of the last enabled stage (for extraction-only configurations, `EXTRACTED`).

Document analysis reads:

| Method | Path | Data |
| --- | --- | --- |
| GET | `/api/documents/{id}/summary` | overall score, category, distribution, top clauses |
| GET | `/api/documents/{id}/analysis/latest` | latest `AnalysisRunDto` |
| POST | `/api/documents/{id}/reanalyze` | new immutable run; 202 |
| GET | `/api/clauses/{id}` | clause detail |
| GET | `/api/clauses/{id}/analysis` | `ClauseAnalysisDto` |
| GET | `/api/clauses/{id}/explanation` | `ExplanationDto` |
| POST | `/api/clauses/{id}/rating` | `{rating: 1–5, notes?}`; upsert |
| GET | `/api/dashboard/statistics` | counts, average, distribution, recent documents |
| GET | `/api/methodology` | public configuration-derived documentation |
| GET | `/api/research/export?documentId=…&format=csv\|json` | research dataset |

## Terms dictionary

| Method | Path | Auth |
| --- | --- | --- |
| GET | `/api/terms` | signed in |
| GET | `/api/terms/{id}` | signed in |
| POST | `/api/terms` | ADMIN only |
| PUT | `/api/terms/{id}` | ADMIN only |
| DELETE | `/api/terms/{id}` | ADMIN only |

A normal user receives `403 FORBIDDEN` for mutations. There is no admin UI yet; use an admin account
with the documented Origin header.

## Analysis response highlights

```json
{
  "complexityScore": 63.33,
  "complexityCategory": "MODERATE",
  "scoreUnavailableReason": null,
  "lowConfidence": false,
  "scoreBreakdown": [
    { "indicator": "structural", "normalisedValue": 100.0, "weight": 0.25,
      "contribution": 25.0, "reason": "…" }
  ],
  "warnings": [{ "type": "LONG_SENTENCE", "message": "…" }],
  "detectedTerms": [{ "term": "indemnify", "startOffset": 4, "endOffset": 14 }],
  "explanation": {
    "whyHard": "…",
    "simplifiedText": "…",
    "preservationPassed": true,
    "preservationReasons": [],
    "disclaimer": "Informational only; not legal advice."
  }
}
```

All offsets are UTF-16 code units, start-inclusive and end-exclusive, indexing the clause's
`originalText`. Scores are null for unscored headings; short clauses remain scored but flagged
`lowConfidence`.

## Error codes

`VALIDATION_FAILED`, `MALFORMED_REQUEST`, `INVALID_CREDENTIALS`, `AUTH_REQUIRED`,
`CSRF_ORIGIN_REJECTED`, `FORBIDDEN`, `NOT_FOUND`, `METHOD_NOT_ALLOWED`, `EMAIL_ALREADY_REGISTERED`,
`DOCUMENT_NOT_READY`, `TERM_ALREADY_EXISTS`, `DOCUMENT_NOT_RETRYABLE`, `PAYLOAD_TOO_LARGE`,
`UNSUPPORTED_FILE_TYPE`, `ENCRYPTED_DOCUMENT`, `CORRUPT_DOCUMENT`, `EMPTY_FILE`,
`NO_EXTRACTABLE_TEXT`, `DOCX_ARCHIVE_REJECTED`, `TOO_MANY_PAGES`, `RATE_LIMITED`, `INTERNAL_ERROR`,
`SERVICE_UNAVAILABLE`. The HTTP mapping is in `PROJECT_CONTRACT.md`.

## Limits

| Limit | Default |
| --- | --- |
| Upload size | 10 MB |
| PDF pages | 20 (configurable) |
| Pasted text | 200,000 characters |
| Page size | 100 |
| Rating | 1–5 |
| Notes | 2,000 characters |
