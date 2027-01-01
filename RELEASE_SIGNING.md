# Release Signing Configuration

Production release builds use R8 minification (`isMinifyEnabled = true`) and resource shrinking (`isShrinkResources = true`). Release signing is configured strictly via environment variables and never falls back to debug signing.

## Required Environment Variables / GitHub Actions Secrets

Configure all four values in **GitHub Repository → Settings → Secrets and variables → Actions** (or export them locally before running `gradle assembleRelease`):

* `RELEASE_STORE_FILE`: Absolute or project-relative path to the `.jks` / `.keystore` file.
* `RELEASE_STORE_PASSWORD`: Keystore password.
* `RELEASE_KEY_ALIAS`: Signing key alias.
* `RELEASE_KEY_PASSWORD`: Signing key password.

## Safety Guarantees

* Never commit `.jks`, `.keystore`, or `secrets.properties` files (all are ignored via `.gitignore`).
* If all four variables are unset, `gradle assembleRelease` builds an **unsigned** release APK for R8 verification.
* If only a subset of variables is set, the build fails immediately to prevent misconfigured releases.
