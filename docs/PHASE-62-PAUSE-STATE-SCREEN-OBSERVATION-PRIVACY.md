# Phase 62 — Pause-State Screen Observation Privacy (RM-27)

**Status:** Implementation candidate; CI verification required  
**Baseline:** Phase 61 merged to `main`  
**Branch:** `phase-62-pause-screen-observation-privacy`

## Objective

Extend the Pause boundary from assisted autofill to accessibility screen observation. When the user pauses the agent, the accessibility service must stop reading screen content into the app's transient survey context and clear any context already captured.

## Risk Identified

Phase 61 prevented new autofill commands and blocked queued commands at execution time while paused. However, the accessibility event handler could still traverse the active window and collect screen text and node metadata while Pause was active. That observation was unnecessary while the user had explicitly paused the agent.

## Implementation

- Added `AccessibilityObservationPolicy`, which permits observation only when neither Pause nor Emergency Stop is active.
- Added an observer for the overlay's pause StateFlow. When Pause becomes active, the service immediately clears the current screen context and resets event debouncing.
- Added an early gate in `onAccessibilityEvent` before reading the active window. Paused and emergency-stopped states clear context, reset debouncing, and return without traversing accessibility nodes.
- Cancels the pause-state observer during service teardown.
- Existing allowlist, sensitive-app, package/window binding, command-age, and autofill execution protections remain unchanged.

## Automated Tests

`Phase62PauseScreenObservationTest.kt` covers:
- Pause blocks screen observation.
- Emergency Stop blocks screen observation.
- Normal observation remains eligible only when neither state is active.
- Simultaneous Pause and Emergency Stop remain blocked.

## Safety Scope

- Pause does not disable Android's accessibility permission; it gates this app's own screen observation and transient context handling.
- Resume allows observation of subsequent accessibility events; it does not restore previously cleared context.
- No survey submission, provider bypass, CAPTCHA/eligibility/attention-check bypass, or autonomous answer generation is introduced.
- Real-provider and physical-device validation are not claimed.

## Acceptance Criteria

- Activating Pause clears already captured screen context.
- While paused, accessibility events do not traverse the active window to collect survey text or node metadata.
- Emergency Stop continues to suppress observation.
- Resume permits only newly observed screen context.
- Unit tests, lint, debug/release builds, and instrumentation CI pass.

## Evidence Status

| Evidence | Status |
|---|---|
| Pause-aware observation policy | IMPLEMENTED — CI pending |
| Immediate context clear on Pause | IMPLEMENTED — CI pending |
| Early event-handler gate | IMPLEMENTED — CI pending |
| Regression tests | IMPLEMENTED — CI pending |
| Real-provider validation | NOT PERFORMED |
| Physical-device acceptance | NOT PERFORMED |

## Exit Statement

Phase 62 closes the pause-state observation gap in source: when Pause is active, the service clears transient context and does not inspect subsequent accessibility events. Automated CI and real-device behavior must still be verified before acceptance.
