# ClauseLens — Project Contract

Source of truth for the HTTP API, data shapes, and conventions shared by the backend and frontend.
Later prompts extend this file; they never silently diverge from it.

ClauseLens explains **linguistic complexity**. It never judges legality, fairness, or
enforceability, and it is not legal advice.

---

## 1. Conventions

### 1.1 Envelope

Every JSON response uses one envelope. Exactly one of `data` and `error` is non-null.

```json
{
  "data": { },
  "error": null,
  "meta": {
    "requestId": "6f4c1f0e-8e42-4d6d-9f8c-5f4a4b1d2c3a",
    "timestamp": "2026-11-17T10:15:30.123Z",
    "page": null
  }
}
```

- `meta.requestId` is also returned in the `X-Request-Id` header.
- `meta.timestamp` is UTC ISO-8601.
- `meta.page` is `null` except on paginated lists.
- `204 No Content` responses (logout, delete) have no body.

### 1.2 Errors

```json
{
  "data": null,
  "error": {
    "code": "UNSUPPORTED_FILE_TYPE",
    "message": "ClauseLens can only read PDF and DOCX files. This file looks like a Windows executable.",
    "details": { "detectedMediaType": "application/x-msdownload" }
  },
  "meta": { "requestId": "…", "timestamp": "…", "page": null }
}
```

`message` is written for end users and never contains storage paths, SQL, stack traces, or document
text. Validation errors put field problems in `details.fields`:

```json
{ "fields": [{ "field": "email", "message": "Enter a valid email address." }] }
```

| Code | HTTP | Meaning |
| --- | --- | --- |
| `VALIDATION_FAILED` | 400 | Invalid body, query parameter, or pagination |
| `MALFORMED_REQUEST` | 400 | Body is not readable JSON |
| `INVALID_CREDENTIALS` | 401 | Email or password incorrect |
| `AUTH_REQUIRED` | 401 | No valid session cookie |
| `CSRF_ORIGIN_REJECTED` | 403 | Unsafe request without an allowed `Origin`/`Referer` |
| `NOT_FOUND` | 404 | Missing resource, **including another user's resource** |
| `METHOD_NOT_ALLOWED` | 405 | Wrong HTTP method |
| `EMAIL_ALREADY_REGISTERED` | 409 | Email uniqueness violation |
| `DOCUMENT_NOT_READY` | 409 | Extracted text requested before it exists |
| `DOCUMENT_NOT_RETRYABLE` | 409 | Retry requested for a document that has not failed |
| `PAYLOAD_TOO_LARGE` | 413 | File or multipart body over the configured limit |
| `UNSUPPORTED_FILE_TYPE` | 415 | Content is not a readable PDF/DOCX |
| `ENCRYPTED_DOCUMENT` | 422 | Password-protected document |
| `CORRUPT_DOCUMENT` | 422 | Damaged or unreadable document |
| `EMPTY_FILE` | 422 | Zero-byte upload |
| `NO_EXTRACTABLE_TEXT` | 422 | Scanned/blank document (OCR is not supported) |
| `DOCX_ARCHIVE_REJECTED` | 422 | DOCX zip-bomb/path guard failed |
| `TOO_MANY_PAGES` | 422 | PDF over the page limit |
| `RATE_LIMITED` | 429 | Too many credential attempts; see `details.retryAfterSeconds` and `Retry-After` |
| `INTERNAL_ERROR` | 500 | Unexpected failure; message quotes the request id |
| `SERVICE_UNAVAILABLE` | 503 | Temporary unavailability |

### 1.3 IDs, timestamps, numbers

- IDs are UUID strings.
- Timestamps are ISO-8601 UTC with a `Z` suffix.
- Scores are JSON numbers; counts are integers.

### 1.4 Pagination

Pages are **1-based**. Lists accept `page` (default `1`) and `size` (default `20`, maximum `100`);
document lists also accept `search`, `sort` (`uploadedAt` | `title`) and `direction` (`asc` | `desc`).
`data` is the array; pagination lives in `meta.page`:

```json
{
  "data": [ { } ],
  "error": null,
  "meta": {
    "requestId": "…",
    "timestamp": "…",
    "page": { "page": 1, "size": 20, "totalElements": 42, "totalPages": 3 }
  }
}
```

`page=0`, `size>100`, or an unknown `sort`/`direction` returns `400 VALIDATION_FAILED`.

### 1.5 Offsets

**All term and highlight offsets are UTF-16 code-unit offsets into a clause's `originalText`,
start-inclusive and end-exclusive.** This matches `text.slice(start, end)` in JavaScript.

- `clause.startOffset`/`endOffset` index the document's normalised full text.
- `page.startOffset`/`endOffset` index the same normalised full text.
- `detectedTerm.startOffset`/`endOffset` index `clause.originalText`.
- Offsets are computed after normalisation (NFC, CRLF→LF, collapsed horizontal whitespace,
  zero-width characters removed, at most one blank line between paragraphs).

### 1.6 Authentication and CSRF

- `POST /api/auth/register` and `POST /api/auth/login` set one cookie:
  `cl_session` — the JWT. `HttpOnly`, `SameSite=Lax`, `Path=/`, `Secure` when
  `CLAUSELENS_COOKIE_SECURE=true`.
- There is no CSRF token. Every unsafe request (`POST`, `PUT`, `PATCH`, `DELETE`) must carry an
  `Origin` header equal to `CLAUSELENS_CORS_ALLOWED_ORIGIN` (the browser adds it automatically).
  A `Referer` that starts with that origin is accepted when `Origin` is absent. Anything else gets
  `403 CSRF_ORIGIN_REJECTED`.
- **Non-browser clients must send `Origin` explicitly**, e.g. `curl -H 'Origin: http://localhost:3000'`.
- CORS allows exactly the configured origin with credentials; wildcards are rejected at startup.
- Authenticated document queries are always scoped to the user. Another user's document returns
  `404`, never `403`.

### 1.7 OpenAPI

springdoc serves the live spec at `GET /v3/api-docs` and Swagger UI at `/swagger-ui.html`. This file
is the prose contract and takes precedence on semantics.

---

## 2. Auth endpoints

### `POST /api/auth/register`

```json
{ "name": "Ada Lovelace", "email": "ada@example.com", "password": "correct horse battery" }
```

`name` 1–120 chars, valid email ≤320, password 10–128. Email is trimmed and lowercased. Returns
`201` with `UserDto` and sets the session cookie. Duplicate email → `409`.

### `POST /api/auth/login`

```json
{ "email": "ada@example.com", "password": "correct horse battery" }
```

`200` with `UserDto`. Wrong credentials → `401 INVALID_CREDENTIALS` (same message whether or not the
email exists). Throttled per email + client address: `CLAUSELENS_LOGIN_MAX_ATTEMPTS` failures per
`CLAUSELENS_LOGIN_WINDOW` → `429`.

### `GET /api/auth/me`

`200` with `UserDto`, or `401 AUTH_REQUIRED`. Public so the SPA can probe the session.

### `POST /api/auth/logout`

Requires the Origin check. Clears the cookie, `204`. Safe to call when signed out.

### UserDto

```json
{
  "id": "uuid",
  "name": "Ada Lovelace",
  "email": "ada@example.com",
  "role": "USER",
  "createdAt": "2026-11-17T10:00:00Z"
}
```

`role` is `USER` or `ADMIN` (admin screens arrive later).

---

## 3. Document endpoints

All require a session and are scoped to the authenticated user.

### `POST /api/documents/upload` (multipart, part `file`)

The server ignores the filename extension and client MIME type, detects the type from the bytes, and
enforces size, PDF page count, and DOCX archive limits. Returns `202` with `DocumentSummaryDto` and
queues the pipeline.

### `POST /api/documents/text`

```json
{ "title": "Pasted lease", "text": "LEASE AGREEMENT\n\n…" }
```

`title` optional (≤200), `text` required (≤200,000 chars by default). Stored and queued immediately.
`202` with `DocumentSummaryDto`, `sourceType: "PASTED"`.

### `GET /api/documents?page=1&size=20&search=rent&sort=uploadedAt&direction=desc`

`data`: array of `DocumentSummaryDto`; `meta.page`: 1-based pagination. Search matches titles
case-insensitively.

### `GET /api/documents/{id}`

`data`: `DocumentDetailDto`. Poll this until `settled` is `true`.

### `GET /api/documents/{id}/text`

`200` with `DocumentTextDto` once extraction has produced text; otherwise
`409 DOCUMENT_NOT_READY`.

### `POST /api/documents/{id}/retry`

Re-runs a `FAILED` document from its stored file or pasted text. Returns `202` with
`DocumentDetailDto` in `UPLOADED`. Any other status → `409 DOCUMENT_NOT_RETRYABLE`.

### `DELETE /api/documents/{id}`

Deletes the document rows (text, pages, and future clause/analysis rows by cascade) and the stored
file. `204`.

### Processing states and `settled`

| Status | Meaning |
| --- | --- |
| `UPLOADED` | Queued |
| `EXTRACTING` | Extraction running |
| `EXTRACTED` | Extraction finished (resting state while only extraction is enabled) |
| `SEGMENTING` | Clause segmentation running |
| `SEGMENTED` | Segmentation finished |
| `ANALYZING` | Complexity analysis running |
| `COMPLETED` | All enabled stages finished |
| `FAILED` | Pipeline failed; see `failureReason` |

`settled` is `true` when the status is `FAILED`, `COMPLETED`, or the resting status of the last
enabled stage (for an extraction-only configuration, `EXTRACTED`). With all three stages enabled the
resting status is `COMPLETED`. **Clients poll until `settled`.**
Documents interrupted by an API restart are marked `FAILED` with a retry instruction at startup.

---

## 4. DTOs

### DocumentSummaryDto

```json
{
  "id": "uuid",
  "title": "Tenancy agreement",
  "originalFilename": "tenancy.pdf",
  "contentType": "application/pdf",
  "sourceType": "FILE",
  "fileSizeBytes": 20480,
  "pageCount": 2,
  "processingStatus": "COMPLETED",
  "settled": true,
  "failureReason": null,
  "uploadedAt": "2026-11-17T10:00:00Z",
  "completedAt": "2026-11-17T10:00:02Z"
}
```

`sourceType`: `FILE` | `PASTED`. `storagePath` is never exposed.

### DocumentDetailDto

All summary fields plus:

```json
{
  "extraction": {
    "method": "pdfbox",
    "charCount": 2480,
    "wordCount": 401,
    "extractedAt": "2026-11-17T10:00:02Z"
  }
}
```

`extraction` is `null` until text exists.

### DocumentTextDto

```json
{
  "documentId": "uuid",
  "text": "RESIDENTIAL TENANCY AGREEMENT\n\n1. TERM…",
  "pages": [{ "pageNumber": 1, "startOffset": 0, "endOffset": 812 }],
  "extraction": { "method": "pdfbox", "charCount": 2480, "wordCount": 401, "extractedAt": "…" }
}
```

`pages` is `[]` for DOCX and pasted text.

---

## 5. Analysis endpoints (implemented)

A concise endpoint table is in [`API.md`](API.md). Key shapes follow.

### `GET /api/documents/{id}/clauses`

```json
{
  "id": "uuid",
  "documentId": "uuid",
  "parentClauseId": null,
  "clauseNumber": "4.2",
  "heading": "Inspection and access",
  "pageNumber": 2,
  "sequenceNumber": 12,
  "startOffset": 1820,
  "endOffset": 2410,
  "originalText": "Notwithstanding clause 8…"
}
```

### `POST /api/documents/{id}/reanalyze` → `202` with `AnalysisRunDto`

Creates a new immutable run; old runs are retained. `/api/documents/{id}/analysis/latest` returns the
latest run metadata.

```json
{
  "id": "uuid",
  "documentId": "uuid",
  "configVersion": "1.0.0",
  "methodName": "rule-based-v1",
  "nlpBackend": "opennlp",
  "startedAt": "…",
  "finishedAt": "…",
  "processingMs": 3120,
  "status": "COMPLETED",
  "errorMessage": null
}
```

### `GET /api/clauses/{id}/analysis`

`data`: `ClauseAnalysisDto` (one clause; the frontend requests each clause separately).

```json
{
  "id": "uuid",
  "clauseId": "uuid",
  "analysisRunId": "uuid",
  "complexityScore": 72.4,
  "complexityCategory": "HIGH",
  "scoreUnavailableReason": null,
  "lowConfidence": false,
  "sentenceCount": 2,
  "wordCount": 68,
  "avgSentenceLength": 34.0,
  "difficultWordCount": 9,
  "legalTermCount": 3,
  "fleschReadingEase": 31.2,
  "fleschKincaidGrade": 16.8,
  "indicatorScores": { "sentenceLength": 0.82 },
  "features": { "meanDependencyDepth": 4.1 },
  "warnings": [
    { "type": "LONG_SENTENCE", "message": "Very long sentence detected", "startOffset": 0, "endOffset": 42 }
  ],
  "scoreBreakdown": [
    { "indicator": "sentenceLength", "rawValue": 34.0, "normalisedValue": 0.82, "weight": 0.3, "contribution": 24.6 }
  ],
  "configVersion": "1.0.0",
  "processingMs": 41
}
```

`complexityCategory` is exactly `LOW` | `MODERATE` | `HIGH`. Heading-only or otherwise unscorable
clauses have `complexityScore`/`complexityCategory` null and a `scoreUnavailableReason`.

### `GET /api/clauses/{id}`

`data`: the clause record. Analysis, detected terms and explanation are returned by their own
documented endpoints; `detectedTerm` offsets index `clause.originalText`.

```json
{
  "id": "uuid",
  "term": "indemnify",
  "category": "LIABILITY",
  "definition": "To promise to cover someone else's loss or costs.",
  "startOffset": 47,
  "endOffset": 57
}
```

### `POST /api/clauses/{id}/rating`

```json
{ "rating": 4, "notes": "Hard to follow, but the meaning is clear." }
```

`rating` 1–5; upserted per user per clause; `200` with the rating. Notes max 2,000 characters.

### `GET /api/methodology` (public)

`{ configVersion, methodName, summary, indicators[], bands[], formulas[], limitations[], disclaimers[] }`.

### `GET /api/dashboard/statistics`

`{ documentCount, clauseCount, analysedClauseCount, averageComplexityScore, highComplexityCount, categoryDistribution, recentDocuments[] }`.

### `GET /api/research/export?documentId={id}&format=csv|json`

Per-document research dataset with clause text, features, sub-scores, warnings, terms, explanation,
processing time and human ratings. Owner-scoped. CSV cells beginning `=`, `+`, `-` or `@` are prefixed
with `'` to prevent spreadsheet formula injection.

---

## 6. Client expectations

- Poll `GET /api/documents/{id}` until `settled`; then load text from `/{id}/text`.
- Show `failureReason` verbatim and offer retry (`POST /{id}/retry`).
- Never show status by colour alone: pair it with text and an icon.
- Send cookies (`credentials: "include"`); the browser supplies `Origin`.
- Slice with offsets: `clause.originalText.slice(startOffset, endOffset)`.
