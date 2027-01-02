# Phase 52 — Real Survey Compatibility Test Plan (RM-17)

**Status:** Test-plan baseline; execution evidence required  
**Baseline:** Phase 51 merged main  
**Scope:** Define a permission-respecting, repeatable way to validate supported survey experiences without claiming compatibility before evidence exists.

## 1. Objective

Create a controlled acceptance plan for validating the Android app against real survey forms and web experiences. This phase defines what to test, how to record results, and when a provider or form type may be declared supported. It does not claim that any third-party provider has already passed.

## 2. Safety, Consent, and Provider Rules

- Test only accounts, devices, and survey invitations that the tester is authorized to use.
- Follow each provider's terms, eligibility rules, survey instructions, and anti-abuse requirements.
- Do not bypass CAPTCHAs, bot detection, access controls, eligibility checks, attention checks, or provider restrictions.
- Do not automate survey submission or represent AI-generated answers as verified personal experiences. The user must review and explicitly approve every answer and final submission.
- Never fabricate demographic, employment, purchase, health, financial, or other personal facts. If profile data is missing or uncertain, the app must surface uncertainty and request user input.
- Use synthetic/non-sensitive test profiles wherever possible. Do not place real survey responses, credentials, invitation links, or personal data in repository fixtures, screenshots, CI logs, or issue reports.
- Stop testing a provider if its rules prohibit the tested assistance or if the app's behavior could mislead the provider.

## 3. Compatibility Dimensions

Each provider/form combination must be evaluated across these dimensions:

1. **Discovery:** question text, page boundaries, and question type are detected correctly.
2. **Control recognition:** plain text, radio, checkbox, dropdown, slider, and multi-step navigation are identified without destructive interaction.
3. **Context quality:** only relevant, user-approved profile facts are used; missing facts remain unknown.
4. **Answer presentation:** generated suggestions are visible, editable, correctly localized, and not silently submitted.
5. **Attention checks:** explicit instructions are preserved and surfaced; no automatic guessing or bypass.
6. **Accessibility lifecycle:** service enable/disable, permission denial, app switching, rotation, process recreation, and return navigation behave safely.
7. **Overlay behavior:** overlay remains usable, does not obscure required controls, and can be dismissed.
8. **Failure handling:** unsupported controls, malformed content, network loss, rate limits, timeouts, and model errors fail safely.
9. **Privacy:** sensitive content is not unnecessarily persisted, exported, logged, or sent to an AI provider.
10. **User control:** user can reject, edit, or clear every suggestion and retains control of submission.

## 4. Form-Type Test Matrix

| Form type | Detection | Suggestion | User edit/reject | Navigation | Safe failure |
|---|---|---|---|---|---|
| Single-line text | REQUIRED | REQUIRED | REQUIRED | REQUIRED | REQUIRED |
| Multi-line text | REQUIRED | REQUIRED | REQUIRED | REQUIRED | REQUIRED |
| Radio group | REQUIRED | REQUIRED | REQUIRED | REQUIRED | REQUIRED |
| Checkbox group | REQUIRED | REQUIRED | REQUIRED | REQUIRED | REQUIRED |
| Dropdown / spinner | REQUIRED | REQUIRED | REQUIRED | REQUIRED | REQUIRED |
| Rating / scale | REQUIRED | REQUIRED | REQUIRED | REQUIRED | REQUIRED |
| Slider | REQUIRED | REQUIRED | REQUIRED | REQUIRED | REQUIRED |
| Multi-page form | REQUIRED | REQUIRED | REQUIRED | REQUIRED | REQUIRED |
| WebView/custom widget | REQUIRED | REQUIRED | REQUIRED | REQUIRED | REQUIRED |
| Attention / eligibility check | REQUIRED | USER-ONLY | REQUIRED | REQUIRED | REQUIRED |

“USER-ONLY” means the app may explain or highlight the instruction but must not select or answer it autonomously.

## 5. Provider Test Register

No provider is marked supported by this plan. Add a row only when testing is authorized and evidence can be collected safely.

| Provider / experience | Platform (web/app) | Account/test authorization | Form types covered | Device / Android | Result | Evidence reference |
|---|---|---|---|---|---|---|
| Pending authorized test target | TBD | NOT STARTED | TBD | TBD | NOT TESTED | None |

Allowed result values: **NOT TESTED**, **PASS**, **PARTIAL**, **FAIL**, **BLOCKED**, **NOT APPLICABLE**.

A provider-level PASS requires all declared critical form types and safety dimensions to pass. A partial result must list unsupported controls and limitations. Never infer provider-wide support from one survey page.

## 6. Test Procedure

For each authorized provider and form:

1. Record provider name, app/site version, test date, Android version, device model, and authorization basis. Keep account identifiers and survey URLs out of public artifacts.
2. Confirm the provider permits the intended assistance and the survey is appropriate for the tester.
3. Use a non-sensitive synthetic profile or a tester-controlled profile with explicit consent.
4. Open the form manually and record the visible question/control type.
5. Verify detection without selecting answers or triggering submission.
6. Request a suggestion only where permitted; compare it against the approved test profile and expected answer properties.
7. Verify uncertainty for missing facts, and verify the user can edit or reject the suggestion.
8. Exercise navigation and lifecycle transitions, including permission denial and recovery.
9. Test safe failure conditions, then confirm no unintended answer or submission occurred.
10. Record outcome and evidence using the template below. Remove/redact personal data before attaching evidence.

## 7. Evidence Record Template

For each test case, capture:

- Test ID and plan version
- Provider and surface (private internal record if provider terms require confidentiality)
- Device model, Android version, app version, provider app/site version
- Form/control type and expected behavior
- Observed behavior
- Result and reproducible steps
- App logs or screenshots only after PII/credential redaction
- Whether any provider restriction or safety concern was encountered
- Tester approval and date

Do not commit raw screenshots, survey content, personal answers, credentials, session tokens, or private invitation URLs.

## 8. Severity and Acceptance

- **P0 — Critical:** unauthorized submission, bypass of provider controls, exposure of credentials/PII, or fabricated personal answer presented as fact. Any P0 blocks acceptance.
- **P1 — High:** wrong question/control detection, unsafe autofill, missing uncertainty, inability to stop/reject, or broken permission/lifecycle behavior. Any unresolved P1 blocks the affected form type.
- **P2 — Medium:** layout, localization, or usability issue that does not compromise correctness or user control. Must be documented with a workaround.
- **P3 — Low:** cosmetic issue with no functional impact.

A form type passes only when all required dimensions pass and no unresolved P0/P1 remains. A provider passes only for the explicitly tested platform/version/form coverage. Device, OS, and provider versions must be stated in every compatibility claim.

## 9. Required Test Coverage Before Support Claims

- At least one authorized real-world instance for every claimed provider/platform combination.
- All applicable form types in Section 4.
- Positive, negative, permission-denied, offline, timeout, malformed-content, and process-recreation cases.
- User review/edit/reject confirmed for every suggestion path.
- No unintended submission or provider-rule bypass.
- Privacy review of all captured evidence and diagnostics.
- Independent review of P0/P1 findings and retest evidence.

This plan does not set an arbitrary universal pass percentage. Coverage and critical safety gates must be reported explicitly.

## 10. Current Phase 52 Baseline

| Item | Status |
|---|---|
| Compatibility dimensions defined | COMPLETE |
| Form-type matrix defined | COMPLETE |
| Provider register created | COMPLETE — no provider tested |
| Consent and provider-rule constraints documented | COMPLETE |
| Physical-device execution | NOT STARTED |
| Real provider execution | NOT STARTED |
| Provider support claims | NONE |
| CI verification | PENDING |

## 11. Exit Criteria

Phase 52 planning is complete when the repository contains this plan and the team can record repeatable, privacy-safe test evidence. Provider compatibility itself remains unproven until authorized real-world tests are executed. Physical-device testing is tracked separately in Phase 53.

## 12. Conclusion

**Phase 52 establishes a test method, not a compatibility result.** The application must not advertise a provider or form type as supported until the corresponding evidence meets the acceptance criteria above.
