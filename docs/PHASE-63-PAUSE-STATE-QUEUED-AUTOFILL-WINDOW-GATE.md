# Phase 63 — Pause-State Queued Autofill Window Gate (RM-28)

**Status:** Implementation candidate; CI verification required  
**Baseline:** Phase 62 merged to `main`  
**Branch:** `phase-63-pause-command-window-access-gate`

## Objective

Ensure a queued autofill command cannot access the active Android accessibility window while Pause or Emergency Stop is active.

## Risk Identified

Earlier phases rejected command dispatch and blocked execution while paused. However, the accessibility command collector obtained `rootInActiveWindow` before applying its execution policy. A queued command delivered during Pause or Emergency Stop therefore caused an unnecessary active-window lookup, even though no autofill action was permitted.

## Implementation

- Added `AutoFillCommandObservationPolicy`, which permits active-window access only when neither Pause nor Emergency Stop is active.
- Added an early state gate in the command collector before reading `rootInActiveWindow`.
- Retained the existing command execution policy, package/window binding, freshness, allowlist, and sensitive-app checks.
- Added a second Pause/Emergency Stop gate immediately before target-node traversal and autofill action.
- Added deterministic unit tests for paused, emergency-stopped, both-active, and normal states.

## Safety Scope

- This change prevents the command collector from obtaining the active window for queued commands while paused or emergency-stopped.
- It does not revoke Android accessibility permission.
- It does not add automatic survey submission, CAPTCHA/eligibility/attention-check bypass, or autonomous answer generation.
- Real-provider and physical-device validation are not claimed.

## Acceptance Criteria

- A queued command received while paused returns before `rootInActiveWindow` is accessed.
- A queued command received during Emergency Stop returns before `rootInActiveWindow` is accessed.
- The final action path rechecks both controls before traversing target nodes.
- Existing command freshness, package/window binding, allowlist, sensitive-app, and target-selection protections remain in force.
- Unit tests, lint, debug/release builds, and instrumentation CI pass.

## Evidence Status

| Evidence | Status |
|---|---|
| Early active-window access gate | IMPLEMENTED — CI pending |
| Final pre-action state gate | IMPLEMENTED — CI pending |
| Regression tests | IMPLEMENTED — CI pending |
| Real-provider validation | NOT PERFORMED |
| Physical-device acceptance | NOT PERFORMED |

## Exit Statement

Phase 63 closes the queued-command active-window access gap in source. Acceptance requires green automated CI; real-provider and physical-device behavior remain separate validation tasks.
