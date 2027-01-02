# Phase 53 — Physical Android Device Reliability (RM-18)

**Status:** Implementation and device-validation protocol; physical execution evidence pending  
**Baseline:** Phase 52 merged main  
**Branch:** `phase-53-physical-device-reliability`

## 1. Objective

Improve the floating overlay's behavior when Android overlay permission is missing, revoked, or rejected by the window manager, and establish a repeatable physical-device reliability protocol for accessibility, overlay, lifecycle, rotation, and OEM power-management behavior.

This phase does not claim that a physical handset has been tested. GitHub-hosted emulator CI and real-device acceptance are reported separately.

## 2. Repository Findings

The Phase 52 baseline declared:

- Minimum Android SDK 26 and target SDK 36.
- Accessibility service and floating overlay service in the manifest.
- CI instrumentation on an API 30 x86_64 emulator.
- No physical-device test evidence in the repository.

The overlay service previously attempted to add its window without checking `Settings.canDrawOverlays()`, and teardown called `removeView()` without guarding against a window already detached by Android. A permission denial or window lifecycle race could therefore cause an avoidable service crash.

## 3. Implementation in This Phase

### 3.1 Overlay permission gate

- Check `Settings.canDrawOverlays(this)` before creating the overlay window.
- Stop the service cleanly when permission is not granted.
- Start proposal observation only after the overlay window has been attached successfully.

### 3.2 Window attachment failure handling

- Treat a missing WindowManager, `BadTokenException`, and `SecurityException` as a failed overlay start.
- Do not leave a proposal observer running when the overlay could not be attached.
- Keep the service's window reference unset when attachment fails.

### 3.3 Drag and teardown safety

- Update the window position only while the same root view remains attached.
- Stop the service if a drag update encounters a detached/invalid window or revoked permission.
- Cancel the service coroutine scope during teardown.
- Clear view references and remove the window immediately only when attached.
- Ignore expected detach/permission exceptions during teardown so cleanup remains idempotent.

### 3.4 Scope boundary

This change does not add permission-request UI, does not automatically open Android Settings, and does not claim OEM background-execution reliability. The app UI must still guide the user to grant overlay permission through the Android system settings flow.

## 4. Physical Device Test Matrix

Run these cases on each declared device/Android combination. Use a tester-owned device and authorized test account. Never use live survey submissions as a lifecycle test.

| ID | Area | Test | Expected result |
|---|---|---|---|
| DEV-001 | Install/launch | Clean install, launch, force-stop, relaunch | App launches without crash; local state follows documented persistence rules |
| DEV-002 | Overlay permission | Launch overlay with permission denied | Overlay service stops cleanly; app remains usable; no crash |
| DEV-003 | Overlay permission | Grant permission in system settings, then start overlay | Overlay attaches and controls are usable |
| DEV-004 | Permission revocation | Revoke overlay permission while service is active | Service/window fails safely; no repeated crash loop |
| DEV-005 | Overlay lifecycle | Hide overlay, start it again, repeat 5 times | No duplicate windows or leaked controls |
| DEV-006 | Rotation | Rotate device while main Activity is visible | Selected tab and saveable UI state are retained as designed |
| DEV-007 | Process recreation | Background app, reclaim process, relaunch | App recovers without stale overlay/view references |
| DEV-008 | Accessibility | Enable service through Android Settings | Service connects and begins processing only allowlisted apps |
| DEV-009 | Accessibility | Disable service while app is active | Context is cleared; no stale screen is processed |
| DEV-010 | Accessibility | Deny/revoke relevant access and return to app | App remains usable and explains the disabled capability |
| DEV-011 | Sensitive-app guard | Open a configured sensitive app | Survey context is cleared and agent pauses |
| DEV-012 | Emergency stop | Trigger Emergency Stop from overlay | Agent enters stopped state and overlay terminates |
| DEV-013 | OEM power | Apply default and restricted battery modes | Record whether Android/OEM suspends the service; do not bypass user controls |
| DEV-014 | Connectivity | Toggle network during an active suggestion | UI remains responsive; failure is visible; no unintended submission |
| DEV-015 | Display | Test smallest and largest available display/font settings | Controls remain reachable; no critical clipping |
| DEV-016 | Reboot | Reboot device and launch app manually | No unexpected overlay auto-start; permissions remain system-controlled |

## 5. Device Coverage Register

No physical device is marked passed by this phase's code changes.

| Device | Android | OEM skin/build | App version | Test IDs | Result | Evidence |
|---|---|---|---|---|---|---|
| Reference handset — tester entry required | Android 16 (reported target) | Record exact build | 3.3.0 / Phase 53 build | NOT RUN | NOT TESTED | None |
| Additional Android 8–10 device | Record exact version | Record | Record | NOT RUN | NOT TESTED | None |
| Additional Android 11–13 device | Record exact version | Record | Record | NOT RUN | NOT TESTED | None |
| Additional Android 14–16 device | Record exact version | Record | Record | NOT RUN | NOT TESTED | None |

A test record must include exact model, Android build, app version/commit, date, battery mode, relevant permissions, steps, expected/observed result, and redacted evidence. Do not commit personal data, notification contents, account identifiers, survey URLs, credentials, or session tokens.

## 6. Test Execution Rules

1. Use synthetic profile data and a local test page/app where possible.
2. Record the initial permission state before each permission test.
3. Do not enable accessibility or overlay permissions silently; the device owner must perform system-settings actions.
4. Do not disable Android/OEM protections or use hidden APIs to keep the service alive.
5. Repeat overlay attach/detach and rotation cases at least five times.
6. Capture logs only after reviewing and redacting personal data.
7. Record emulator results separately from physical-device results.
8. Any crash, duplicate overlay, stale context, unauthorized action, or inability to Emergency Stop is a blocking defect.

## 7. Acceptance Criteria

- **P0:** privacy/security breach, unauthorized action/submission, or Emergency Stop failure. Any P0 blocks acceptance.
- **P1:** crash on permission denial/revocation, persistent overlay leak, stale accessibility context, or broken core permission lifecycle. Any unresolved P1 blocks affected functionality.
- **P2:** recoverable layout/usability issue or OEM-specific limitation with a documented workaround.
- **P3:** cosmetic issue without functional impact.

Phase 53 code acceptance requires:
- Overlay permission denial is handled without a crash.
- Window attachment failures stop the service cleanly.
- Teardown tolerates an already-detached window.
- Existing unit, lint, debug/release build, and emulator instrumentation CI passes.

Physical-device acceptance additionally requires completed evidence for the declared device matrix. Passing emulator CI alone is insufficient.

## 8. Current Evidence Status

| Evidence | Status |
|---|---|
| Source review of overlay lifecycle | COMPLETE |
| Permission gate and attach-failure handling | IMPLEMENTED — CI pending |
| Safe window teardown | IMPLEMENTED — CI pending |
| Physical handset execution | NOT RUN |
| OEM battery restriction coverage | NOT RUN |
| Accessibility enable/disable on physical device | NOT RUN |
| Real provider compatibility | OUT OF SCOPE — see Phase 52 |
| Release/store readiness | NOT ESTABLISHED |

## 9. Exit Statement

Phase 53 must not be described as physical-device verified until real device records have been added and reviewed. The implementation in this phase hardens a known overlay lifecycle failure path; it does not prove that all Android versions or OEMs permit uninterrupted background operation.
