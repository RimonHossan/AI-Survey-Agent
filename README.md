# AI Survey Agent (v3.3.0)

Privacy-first, human-in-the-loop Android assistant for surveys built with **Kotlin 2.1**, **Jetpack Compose**, **Hilt**, **Room + SQLCipher (AES-256)**, and **Hybrid AI (Gemini 2.5 Flash / Pro + Local Fallback)**.

## Key Capabilities
- **Security & Privacy:** Android Keystore encrypted storage, SQLCipher encrypted Room DB (Profile, Audit Logs, Answer Cache), PII Redactor, Hard-Blocked Sensitive App Shield (Banking/Wallets/Password Managers), automatic pause on sensitive apps, and R8 release minification (`isMinifyEnabled = true`, `isShrinkResources = true`).
- **Hybrid AI & Cost Guardrails:** Gemini 2.5 Flash/Pro routing with configurable daily USD budget limit, auto-reset, Answer Tone (`Concise` / `Detailed` / `Formal`), Answer Language (`Auto` / `English` / `Bengali`), and Type-Aware prompting.
- **Smart Efficiency:** Persistent encrypted Answer Cache (`CACHE_HIT`), Local Quick-Reply Rules (`QUICK_RULE`), Accessibility Event Debouncer (`800ms`), and Popular Survey App Presets.
- **Survey Safety Guardrails:** Normalized Attention-Check Trap Detector (`TRAP_WARNING`), Human-Pacing Speed-Trap Guardrail, and 6-control Draggable Floating Overlay with adjustable opacity.
- **Modular Lifecycle-Safe UI:** Dedicated Compose screens (`ui/screens/`) with `rememberSaveable` state preservation across Activity recreation and `BuildConfig.VERSION_NAME` version consistency.
- **Analytics & Portability:** Searchable & filterable Audit Log, JSON & Session Summary export, Daily Approval Goal tracker, validated Zero-Secret Config Backup/Restore, and System Diagnostics export.

## Build & Verification (Gradle 8.11.1 Wrapper / JDK 17)
- `./gradlew testDebugUnitTest`
- `./gradlew :app:lintDebug`
- `./gradlew assembleDebug`
- `./gradlew assembleRelease`
- `./gradlew kspDebugKotlin connectedDebugAndroidTest`

For release signing configuration, see [`RELEASE_SIGNING.md`](RELEASE_SIGNING.md).
