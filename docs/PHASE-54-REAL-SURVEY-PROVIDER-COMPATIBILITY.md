# Phase 54 — Real Survey Form Compatibility Implementation (RM-19)

**Status:** Implementation baseline; provider/device execution evidence remains required  
**Branch:** phase-54-real-survey-provider-compatibility  
**Baseline:** Phase 53 merged main

## 1. Objective

Implement a provider-neutral accessibility compatibility layer that recognizes common survey form controls from Android accessibility semantics. The implementation must work with native Android controls and accessible WebView content without relying on screen coordinates or provider-specific assumptions.

This phase does not claim that Google Forms, Qualtrics, SurveyMonkey, or any other provider has passed real-world testing. A control-detection result is not a provider support certification.

## 2. Implementation

### 2.1 Bounded accessibility context

The accessibility service now collects a bounded, transient representation of visible nodes, including accessible text, content description, hint text, Android class name, view resource identifier, and editable/checkable/clickable/scrollable semantics.

Traversal is limited by depth, element count, and text length. The existing allowlist and sensitive-app shield remain in force. Context is cleared when the active package is not allowed, a sensitive app is opened, the service is interrupted, or the app is destroyed.

### 2.2 Control analyzer

SurveyFormCompatibilityAnalyzer conservatively identifies text input, single-choice, multiple-choice, dropdown, rating/slider, navigation, and unknown interactive controls.

The analyzer uses class names, accessibility flags, hints, labels, and resource identifiers. Unknown clickable controls are reported as unknown rather than guessed. Duplicate controls are removed and output is capped.

### 2.3 Safety boundary

The analyzer is read-only. It does not select options, enter text, navigate pages, bypass eligibility or attention checks, or submit surveys. Existing answer execution remains subject to the explicit user approval flow, package/window binding, freshness checks, allowlist, sensitive-app shield, and Emergency Stop.

The analyzer does not validate the truth of profile answers. Users must review suggestions and must not submit fabricated personal facts.

## 3. Compatibility Scope and Evidence

| Surface/control | Implementation coverage | Real provider evidence |
|---|---|---|
| Native text input | Semantic detection | NOT TESTED |
| Native radio / checkbox | Semantic detection | NOT TESTED |
| Native dropdown / spinner | Semantic detection | NOT TESTED |
| Rating / slider | Semantic detection | NOT TESTED |
| Accessible WebView controls | Best-effort semantic detection | NOT TESTED |
| Custom canvas / inaccessible widgets | Unknown / unsupported | NOT TESTED |
| Multi-page navigation | Navigation control detection only | NOT TESTED |
| Attention / eligibility checks | Existing detector and user-only policy remain authoritative | NOT TESTED |

Provider names are deliberately not mapped to a PASS state. WebView and custom-widget accessibility trees vary by browser, provider, version, and accessibility settings.

## 4. Test Coverage Added

Automated unit tests cover native text, radio, checkbox, spinner and rating/slider semantics; web-style editable hints and resource-ID hints; navigation controls; conservative unknown-control reporting; bounded output; and ignored non-interactive containers.

These tests validate deterministic behavior against synthetic accessibility-node metadata. They do not replace tests on real provider pages.

## 5. Real-World Test Requirements

Before a provider/platform combination may be called supported, execute the Phase 52 plan using a tester-owned account and survey invitation with provider permission; record exact provider surface/version, device model, Android build, and app commit; cover representative controls and failure cases; confirm user edit/reject and no unintended submission.

Do not commit private invitation URLs, account identifiers, raw survey answers, credentials, tokens, or unredacted screenshots.

## 6. Acceptance Criteria

- Accessibility traversal is bounded and captured node metadata is not persisted by this analyzer.
- Supported control types are detected deterministically from semantics.
- Unknown controls remain explicitly unknown.
- Sensitive-app and allowlist restrictions remain unchanged.
- No automatic survey submission or attention-check bypass is introduced.
- Unit tests, lint, debug/release builds, and emulator instrumentation pass.
- Real provider support claims remain absent until evidence satisfies Phase 52.

## 7. Current Evidence Status

| Evidence | Status |
|---|---|
| Accessibility metadata capture | IMPLEMENTED — CI pending |
| Native/Web semantic control analyzer | IMPLEMENTED — CI pending |
| Synthetic compatibility unit tests | IMPLEMENTED — CI pending |
| Real Google Forms execution | NOT RUN |
| Real Qualtrics execution | NOT RUN |
| Real SurveyMonkey execution | NOT RUN |
| Other provider execution | NOT RUN |
| Physical handset execution | NOT RUN |
| Provider support claims | NONE |

## 8. Exit Statement

Phase 54 delivers a conservative accessibility-semantic compatibility implementation and automated synthetic tests. It does not certify a third-party provider. Provider compatibility and physical-device acceptance remain evidence-gated.
