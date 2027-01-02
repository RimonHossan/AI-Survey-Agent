# Phase 56 — Gemini Response Validation and Safe Fallback (RM-21)

**Status:** Implementation candidate; CI verification required  
**Baseline:** Phase 55 merged to main  
**Branch:** `phase-56-gemini-response-validation`

## 1. Objective

Reject syntactically present but unusable Gemini responses before they can be surfaced as AI answers. Empty or whitespace-only candidate text must be classified as an invalid provider response so the existing routing layer can use its established local fallback.

## 2. Implementation

- Validate the extracted candidate text in both the structured JSON path and the JVM-test fallback extraction path.
- Return `AiErrorCategory.INVALID_RESPONSE` with HTTP status 200 when a successful HTTP payload contains no usable text.
- Preserve the existing response extraction behavior for non-empty candidate text.
- Preserve the existing routing behavior: an unsuccessful cloud outcome is passed to the current local fallback path.

## 3. Automated Tests

`Phase56GeminiResponseValidationTest.kt` covers:
- Empty response payload.
- Candidate array with no usable text.
- Whitespace-only candidate text.
- Valid non-empty candidate text.
- Escaped newline handling and response trimming.

All test payloads are synthetic. No live Gemini request, API key, or real profile is used.

## 4. Scope and Limitations

This phase does not add retries, alter billing, or change provider/model selection. It does not establish live Gemini reliability or semantic answer correctness. Existing local fallback behavior remains unchanged. Provider safety-block and malformed-response behavior still require real-provider validation.

## 5. Acceptance Criteria

- Empty or whitespace-only candidate text is never returned as a successful AI answer.
- Invalid provider output is classified as `INVALID_RESPONSE`.
- Non-empty candidate text continues to parse.
- Existing fallback routing remains unchanged.
- Unit tests, lint, debug/release builds, and instrumentation CI pass.

## 6. Evidence Status

| Evidence | Status |
|---|---|
| Empty-response rejection | IMPLEMENTED — CI pending |
| Valid response regression coverage | IMPLEMENTED — CI pending |
| Existing local fallback route | UNCHANGED |
| Live Gemini provider behavior | NOT PROVEN |
| Real survey provider compatibility | NOT PROVEN |
| Physical-device acceptance | NOT PROVEN |

## 7. Exit Statement

Phase 56 closes a narrow response-validation gap: a blank Gemini candidate is treated as an invalid response rather than a successful answer. It does not certify live provider reliability or AI truthfulness.
