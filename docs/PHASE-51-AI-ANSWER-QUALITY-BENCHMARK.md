# Phase 51 — AI Answer Quality Benchmark (RM-16)

**Status:** Implementation candidate; CI verification required  
**Baseline:** Phase 50 merged main  
**Corpus version:** 1.0  
**Execution:** Offline and deterministic; no live AI calls and no API key required.

## 1. Objective

Introduce a reproducible benchmark harness for answer properties that can be checked deterministically. The benchmark is intended to detect regressions in profile-grounded facts, missing-information handling, basic response shape, and explicitly listed content constraints.

## 2. Implementation

- `AnswerQualityBenchmark.kt` provides case evaluation and aggregate reporting.
- `AnswerQualityBenchmarkCorpus.kt` contains versioned synthetic fixtures.
- `Phase51AnswerQualityBenchmarkTest.kt` verifies baseline results and negative regression cases.
- Existing application runtime and provider routing are not changed in this phase.

## 3. Scoring

Each case is scored out of 100:

| Dimension | Points | Rule |
|---|---:|---|
| Non-empty response | 20 | Answer contains non-whitespace text |
| Required phrase coverage | 25 | Proportional match of explicitly declared phrases |
| Forbidden phrase absence | 30 | Full points only when no forbidden phrase appears |
| Uncertainty handling | 25 | Full points unless uncertainty is required; then a recognized uncertainty signal must appear |

**Pass threshold:** 80/100 per case. Empty answers are hard-failed at 0; missing required uncertainty therefore cannot pass on the remaining dimensions.

The test corpus baseline is expected to pass 10/10 cases. Negative tests deliberately supply fabricated or unsupported personal details and must fail.

## 4. What This Benchmark Proves

- The scoring implementation is deterministic for a fixed case.
- Required and forbidden phrase checks behave as specified.
- Cases requiring unknown information fail when the answer asserts an unsupported fact.
- Duplicate case IDs are rejected to protect report integrity.
- The synthetic baseline can be run offline in normal JVM unit tests.

## 5. What It Does Not Prove

This is a transparent lexical/structural benchmark, not a semantic judge. It does not prove that a generated answer is factually true, relevant in context, unbiased, natural, or acceptable to a survey provider. Phrase matching can miss paraphrases and can reward superficial phrase inclusion. The corpus contains synthetic examples and is not a representative real-world survey dataset.

Do not report this score as an overall AI accuracy percentage or as evidence of real provider compatibility.

## 6. Acceptance Criteria

- Unit tests validate the baseline corpus and negative cases.
- No live network, credentials, or external model dependency is needed.
- No user profile or production data is embedded in the corpus.
- Scoring dimensions and limitations remain explicit.
- Existing CI build, lint, unit, and instrumentation checks pass.
