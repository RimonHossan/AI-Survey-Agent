# Phase 57 — Conservative Autofill Target Selection (RM-22)

**Status:** Implementation candidate; CI verification required  
**Baseline:** Phase 56 merged to main  
**Branch:** `phase-57-safe-autofill-target-selection`

## 1. Objective

Reduce the chance that an approved answer is written into an unrelated field or activates a non-answer control when an accessibility tree contains ambiguous targets.

## 2. Implementation

- Text autofill is attempted only when exactly one focusable editable node is present in the active accessibility tree.
- If zero or multiple editable nodes are present, text autofill is skipped rather than guessing.
- Exact text matching remains mandatory for option selection.
- A matching node is clicked only when the matching node or its clickable ancestor is checkable and clickable.
- Generic clickable controls, including navigation and submit-style buttons, are not eligible for answer-option clicks.
- Existing package/window/command-age, allowlist, sensitive-app and emergency-stop checks remain in place.

## 3. Automated Tests

`Phase57SafeAutofillTargetSelectionTest.kt` verifies:
- Exactly one editable target is accepted.
- Zero or multiple editable targets are rejected.
- Only checkable and clickable controls qualify for option clicks.

These are deterministic policy tests. They do not simulate Android accessibility trees or certify behavior in third-party apps.

## 4. Safety and Limitations

- This phase does not submit surveys or activate generic buttons.
- It does not prove that a provider exposes reliable accessibility metadata.
- Some legitimate survey widgets may be skipped when their accessibility nodes do not expose checkable state; this conservative false-negative behavior is intentional.
- Physical-device and real-provider validation remain required.

## 5. Acceptance Criteria

- Ambiguous editable targets are never selected by first-match order.
- Non-checkable clickable controls are never selected as answer options.
- Exact option matching is preserved.
- Unit tests, lint, debug/release builds and instrumentation CI pass.

## 6. Evidence Status

| Evidence | Status |
|---|---|
| Conservative editable target policy | IMPLEMENTED — CI pending |
| Checkable option-only click policy | IMPLEMENTED — CI pending |
| Deterministic policy unit tests | IMPLEMENTED — CI pending |
| Real provider compatibility | NOT PROVEN |
| Physical-device acceptance | NOT PROVEN |

## 7. Exit Statement

Phase 57 narrows assisted autofill to unambiguous editable targets and explicit checkable options. It intentionally prefers skipping uncertain interactions over risking an unintended field or control.
