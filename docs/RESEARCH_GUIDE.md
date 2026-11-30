# ClauseLens — Research Guide

ClauseLens is built as an undergraduate IT research artefact. This guide describes how to use its
data honestly in a study of legal-text readability. It does not claim that the scores are validated.

## Research question the tool supports

> Which linguistic features make consumer agreement clauses difficult to read, and can a transparent,
> deterministic rubric expose them consistently?

The tool measures linguistic complexity only. It cannot answer whether a clause is lawful, fair or
enforceable, and it must not be presented as legal analysis.

## Data available

`GET /api/research/export?documentId={id}&format=csv|json` returns one row per analysed clause,
scoped to the signed-in owner:

| Field | Meaning |
| --- | --- |
| `clauseId`, `documentId`, `clauseNumber` | identifiers |
| `text` | original clause text |
| `features` | raw linguistic features |
| `subScores` | normalised indicator scores |
| `complexityScore`, `complexityCategory` | rubric output (`LOW` <35, `MODERATE` 35–65, `HIGH` >65) |
| `configVersion`, `methodName`, `nlpBackend` | reproducibility metadata |
| `warnings` | typed, non-conclusory warnings |
| `detectedTerms` | dictionary terms with offsets |
| `explanation`, `simplifiedText`, `generatedBy` | cautious interpretation and its generator |
| `processingMs` | server processing time |
| `humanRatings` | 1–5 difficulty ratings and notes for that clause |

CSV cells are quoted and prefixed with an apostrophe when they begin with `=`, `+`, `-` or `@`, so a
spreadsheet cannot evaluate document text as a formula. Use the JSON export for exact numeric work;
CSV remains suitable for spreadsheets after that guard.

## Suggested study protocol

1. **Fix the configuration.** Record the `configVersion` and commit hash used for every export.
   Scores from different config versions are not comparable.
2. **Use the bundled corpus first.** The four samples (rental, employment, software terms and a
   plain-language control) give a sanity check that the control scores lower. Do not treat that as
   validation.
3. **Collect ratings blind.** Ask participants to rate difficulty 1–5 before seeing the tool's score.
   One rating per participant per clause; the API upserts, so a second submission replaces the first.
4. **Report distributions, not just means.** Use clause-level category counts and word-count-weighted
   document scores. Both are returned by the summary endpoint.
5. **Check inter-rater agreement.** Report the number of raters, agreement statistic and missing data.
   The tool does not compute these.
6. **Compare against a baseline.** At minimum report a readability formula (Flesch) and a human
   baseline. Explain that Flesch was calibrated on general prose, not legal drafting.
7. **Publish the rubric.** Cite `docs/METHODOLOGY.md` and the scoring configuration resource so readers
   can reproduce every contribution.

## Reproducibility

- The scorer is deterministic: equal text, dictionary state and config version produce equal scores.
  Reanalysis creates a new immutable run rather than overwriting history.
- The dictionary is versioned by migration. On H2 tests, dictionary rows are seeded by the test; on
  PostgreSQL, Flyway seeds the full vocabulary. Dictionary state affects the jargon indicator, so
  record it.
- Sentence splitting and feature extraction use the local heuristic backend by default; the stored
  `nlpBackend` reports which one ran.

## Ethics and data protection

- Upload only documents you are entitled to use. Uploaded text is stored on the server for analysis.
- User accounts isolate documents; exports are scoped to the owner. There is no sharing feature.
- Ratings and notes are stored with the account. Do not collect identifiable participant data in
  notes.
- Obtain ethics approval before collecting human ratings, and provide a plain-language information
  sheet. The tool's interpretation is not advice to participants.
- Delete documents after the study if retention is not justified. Deletion removes rows, analysis
  children and the stored file.

## Reporting checklist

- [ ] `configVersion`, commit hash, dictionary state, NLP backend
- [ ] corpus source, inclusion criteria and sample size
- [ ] clause counts, unscored headings and low-confidence proportion
- [ ] score distribution and human-rating distribution
- [ ] inter-rater agreement and missing ratings
- [ ] known limitations from `docs/KNOWN_LIMITATIONS.md`
- [ ] explicit statement that no legal conclusion is drawn

## What would falsify the approach

If human difficulty ratings do not correlate with rubric scores above chance, or the plain-language
control does not score lower than dense agreements, the rubric's defaults are not useful. Report that
result; do not retune thresholds on the same data without a new config version and held-out sample.
