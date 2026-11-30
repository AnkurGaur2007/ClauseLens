# ClauseLens — Methodology (config v1.0.0)

This document describes the deterministic complexity analysis as implemented. Every default is an
**uncalibrated starting assumption** chosen to be plausible, not an empirically validated value. The
version string `1.0.0` is stored on every analysis run; changing any weight, floor, ceiling or band
requires a new version.

## What it measures, and what it does not

ClauseLens measures linguistic complexity. It does **not** judge legality, fairness, enforceability or
risk, and it is not legal advice. The indicators below are signals that text may be hard to follow;
they are not proof of ambiguity or of any legal conclusion.

## Five indicators

Each indicator produces a raw value from `ClauseFeatures`, is linearly normalised to 0–100 between a
configured floor (0 points) and ceiling (100 points), and is clamped:

```
indicatorScore = clamp((raw - floor) / (ceiling - floor) * 100, 0, 100)
```

| Indicator | Raw value | Weight | Floor | Ceiling | Why this starting assumption |
| --- | --- | --- | --- | --- | --- |
| sentenceLength | average sentence length (words) + 30 × long-sentence share | 0.20 | 15 | 45 | 15-word averages read easily; 45-word averages are consistently hard. The 30-word bonus reflects several very long sentences. |
| vocabulary | (difficult-word ratio + long-word ratio) × 50 | 0.20 | 5 | 35 | Below 5% unusual words is ordinary prose; above ~35% the vocabulary is dense. |
| legalJargon | legal-term density per 100 words, defined terms weighted 0.25 | 0.20 | 0 | 15 | One legal term per ~7 words is already heavy jargon; defined terms are technical but explained. |
| structural | passive ratio×100 + subordinate/sentence×20 + conjunction density×100 + multi-condition/sentence×25 + cross-references/100 words×10 + nesting/100 words×5 | 0.25 | 0 | 60 | Combines the structural signals that make a clause hard to parse; 60 is a deliberately reached ceiling for dense drafting. |
| referenceClarity | (vague qualifiers + unspecified references + unclear pronouns) / sentences | 0.15 | 0 | 3 | Three unresolved references per sentence is the practical limit before the text is hard to follow. |

Long-sentence warning threshold: 30 words. Low-confidence threshold: clauses under 12 words.
Document overall complexity: **word-count weighted mean** of clause scores, so long clauses count more
than headings and short fragments. Distribution: LOW (<35), MODERATE (35–65 inclusive), HIGH (>65).

## Final score

```
complexity = Σ(weight_i × indicatorScore_i) / Σ(weight_i)
```

Weights sum to 1.0 in v1.0.0, but the formula divides by the weight sum so a configuration with weights
that do not sum to 1 still produces a 0–100 score.

The per-clause `scoreBreakdown` stores each indicator's raw values, normalised value, weight,
contribution and a reason string. `contribution = normalised × weight`; the final score is the sum of
contributions divided by the sum of weights, so it can be reproduced by hand.

### Illustrative worked example (not a real clause)

Raw values: sentenceLength 34, vocabulary 18, legalJargon 6, structural 25, referenceClarity 1.5.

- sentenceLength: (34−15)/(45−15)×100 = 63.33 → 0.20×63.33 = 12.67
- vocabulary: (18−5)/(35−5)×100 = 43.33 → 0.20×43.33 = 8.67
- legalJargon: (6−0)/(15−0)×100 = 40.00 → 0.20×40.00 = 8.00
- structural: (25−0)/(60−0)×100 = 41.67 → 0.25×41.67 = 10.42
- referenceClarity: (1.5−0)/(3−0)×100 = 50.00 → 0.15×50.00 = 7.50

Sum of contributions = 47.26; weights sum to 1.0; complexity = **47.26 → MODERATE**.

## Readability formulas

Computed in Java over the whole clause text (and, where exposed, the whole document):

```
Flesch Reading Ease = 206.835 − 1.015 × (words / sentences) − 84.6 × (syllables / words)
Flesch-Kincaid Grade = 0.39 × (words / sentences) + 11.8 × (syllables / words) − 15.59
```

The syllable counter counts vowel groups, then applies silent-e, -ed and -es rules plus a small
exception dictionary. Measured accuracy on the 126-word hand-checked list: **94.44%** (7 mismatches,
mostly vowel hiatus such as "idea" and "created"). The formulas were calibrated on general English
prose, not legal drafting, and are unstable on very short clauses; zero-word input returns null scores
with a reason rather than NaN.

## Explanation and simplification

The baseline provider (`rule-based-v1`) uses only the actual score breakdown, warnings and detected
dictionary terms. It replaces a small documented list of archaic terms with plain equivalents and
splits at semicolons and ", and provided that". It does **not** rewrite passive voice or reorder
conditions, because without a parser that can change who must act; those transformations are recorded
as not attempted.

Before any simplified text is shown, `SimplificationValidator` checks that every number, currency
amount, percentage, date, duration, negation, modal verb, condition word and defined term from the
original survives unchanged. If not, the simplification is discarded, the preservation check is
stored as failed with reasons, and only "why this is hard" plus terminology remains. The original and
the interpretation are always separate fields.

## Warnings

`LONG_SENTENCE`, `PASSIVE_VOICE`, `MULTIPLE_CONDITIONS`, `MANY_CROSS_REFERENCES`, `VAGUE_QUALIFIER`,
`UNSPECIFIED_REFERENCE`, `UNCLEAR_PRONOUN`, `HEAVY_JARGON`, `LOW_CONFIDENCE`. Messages say "may be hard
to follow"; they never say unfair, illegal, suspicious or risky.

## Limitations

- English only.
- Floors, ceilings, weights and bands are uncalibrated starting assumptions.
- Passive voice, unclear pronouns and jargon detection are heuristics, not a full parse.
- The dictionary is not exhaustive and is not context-aware beyond the documented rules.
- Heading-only clauses are unscored; short clauses are low confidence.
- No OCR and no legal judgment.

## Disclaimer

ClauseLens is informational assistance, not legal advice. It reports linguistic complexity only.
