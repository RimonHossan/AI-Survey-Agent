# Phase 60 — Fail-Closed Autofill Route Selection (RM-25)

**Status:** Implementation candidate; CI verification required  
**Baseline:** Phase 59 merged to `main`  
**Branch:** `phase-60-fail-closed-autofill-routing`

## 1. Objective

Prevent the assisted autofill service from changing interaction modes when an editable target is present but text entry fails or the editable target set is ambiguous.

## 2. Risk Identified

Before this phase, the service attempted text entry when exactly one editable/focusable node existed. If that action returned false, or if multiple editable nodes existed, execution continued into option matching. A matching checkable/clickable node elsewhere in the accessibility tree could then be selected even though the original text route had not been safely resolved.

## 3. Implementation

- Added an explicit policy that permits option-search fallback only when the active accessibility tree contains zero editable/focusable targets.
- If exactly one editable target exists, the service attempts text entry and then returns regardless of the platform action result.
- If multiple editable targets exist, the service performs no action and returns.
- Option matching remains available only when there are no editable targets, and the existing exact safe-match plus checkable/clickable requirements remain in force.
- Existing package allowlist, sensitive-app shield, command freshness/window checks, and emergency-stop gates remain unchanged.

## 4. Automated Tests

`Phase60FailClosedAutofillRoutingTest.kt` verifies:
- Zero editable targets are the only case that permits option-search routing.
- One editable target selects only the text-entry route.
- Multiple editable targets fail closed.
- Option clicks still require both checkable and clickable semantics.

## 5. Scope and Limitations

- This phase changes route selection only; it does not change answer generation, provider detection, or survey submission.
- The app still does not submit surveys automatically.
- Android accessibility behavior varies by app and provider; automated unit tests do not establish real-provider compatibility.
- Physical-device acceptance and authorized real-provider testing remain outstanding.
- No CAPTCHA, eligibility, attention-check, or provider-control bypass is introduced.

## 6. Acceptance Criteria

- A failed text-entry action never triggers a secondary option-selection attempt.
- Ambiguous editable targets produce no action.
- Option matching is considered only when no editable/focusable target exists.
- Existing safe option-click semantics remain enforced.
- Unit tests, lint, debug/release builds, and instrumentation CI pass.

## 7. Evidence Status

| Evidence | Status |
|---|---|
| Fail-closed route policy | IMPLEMENTED — CI pending |
| Regression tests | IMPLEMENTED — CI pending |
| CI validation | PENDING |
| Real provider validation | NOT PERFORMED |
| Physical-device acceptance | NOT PERFORMED |
| Independent safety review | NOT PERFORMED |

## 8. Exit Statement

Phase 60 closes an unsafe cross-route fallback: editable-target ambiguity or text-entry failure now stops the operation rather than allowing an option click. This is a conservative interaction guard, not a claim of provider compatibility or production readiness.
