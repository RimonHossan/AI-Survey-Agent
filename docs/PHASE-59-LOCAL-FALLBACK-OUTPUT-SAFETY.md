# Phase 59 — Local Fallback Output Safety (RM-24)

**Status:** Implementation candidate; CI verification required  
**Baseline:** Phase 58 merged to `main`  
**Branch:** `phase-59-local-fallback-output-safety`

## 1. Objective

Apply the same conservative profile-data hygiene to local fallback answers that is already used when building cloud prompt profile context. Local fallback output must not pass profile strings through without cleanup.

## 2. Implementation

- Added a single local profile-value normalization path.
- Replaces ASCII control characters and DEL with spaces, collapses whitespace, and trims.
- Applies the existing `PiiRedactor` before returning profile-derived text.
- Limits the final value to 120 characters.
- Returns `Not specified` when the source value is null, blank, or normalizes to blank.
- Preserves the existing question-to-profile-field selection and local-only name fallback behavior.
- Does not send local fallback profile values to Gemini or change cloud routing.

## 3. Automated Tests

`Phase59LocalFallbackOutputSafetyTest.kt` covers:
- Phone-number redaction and control-character cleanup.
- Email redaction.
- Maximum output length and Bengali Unicode preservation.
- Blank and missing profile values.
- Existing local-only name fallback behavior.

## 4. Scope and Limitations

- This phase hardens the local fallback output boundary only.
- It does not prove semantic answer correctness or provider compatibility.
- It does not change profile storage, cloud prompt fields, model selection, API usage, or budget accounting.
- PII redaction is pattern-based and is not a guarantee that all personal data is detected.
- Physical-device acceptance remains a separate validation task.

## 5. Acceptance Criteria

- Every profile-derived local fallback answer is normalized, PII-redacted, and bounded.
- Missing values remain explicitly unknown.
- Existing field selection behavior is preserved.
- Unit tests, lint, debug/release builds, and instrumentation CI pass.

## 6. Evidence Status

| Evidence | Status |
|---|---|
| Local fallback normalization and redaction | IMPLEMENTED — CI pending |
| Regression tests | IMPLEMENTED — CI pending |
| Live survey/provider validation | NOT PERFORMED |
| Physical-device acceptance | NOT PERFORMED |
| Independent privacy/security review | NOT PERFORMED |

## 7. Exit Statement

Phase 59 reduces avoidable exposure and malformed output from profile-derived local fallback values. It does not establish complete PII detection, semantic truthfulness, or production readiness.
