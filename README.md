# SplitBridge (Android)

An Android app to automate the workflow of:

1. **YNAB**: detect new credit-card transactions and apply **split categorization**.
2. **Splitwise**: create a matching expense and split it with your spouse.
3. **On-device AI**: suggest splits and learn from your corrections over time.

## What’s implemented (starter scaffold)

- Android app (Kotlin + Jetpack Compose) with screens:
  - **Settings** (OAuth connect buttons + IDs)
  - **Inbox** (candidate YNAB transactions)
  - **Review** (AI suggested splits + approve)
  - **Audit** (log of actions)
- YNAB + Splitwise API clients (Retrofit) with minimal endpoints
- Categorization engine abstraction:
  - `MlKitPromptCategorizer` (Gemma 4 via ML Kit Prompt API, device dependent)
  - `HeuristicCategorizer` fallback
- Room DB for processed links and training examples (for “learn over time”)

## Requirements

- Android Studio (recommended)
- Android device (API 26+) for on-device AI; emulator may not support AICore / Gemini Nano.

## Standard Build Commands

Use the repo command wrapper for all builds and tests:

```bash
./splitbridge <command>
```

Available commands:

- `./splitbridge build` -> builds debug APK (`:app:assembleDebug`)
- `./splitbridge test` -> runs unit tests (`:app:testDebugUnitTest`)
- `./splitbridge lint` -> runs lint (`:app:lintDebug`)
- `./splitbridge check` -> runs checks (`:app:check`)
- `./splitbridge clean` -> cleans outputs (`clean`)
- `./splitbridge doctor` -> prints Java + Gradle environment
- `./splitbridge gradle <args...>` -> passes args directly to `./gradlew`

Why this wrapper exists:

- Uses a consistent JDK (`JAVA_HOME`) when available.
- Uses repo-local Gradle cache (`.gradle-user-home`) to avoid sandbox/home-directory lock issues in agent environments.
- Keeps build commands predictable across local shell, Android Studio terminal, and Codex.

## Architecture (Ports + Adapters)

- **Domain core**
  - `domain/model`: proposal and split models used by business logic.
  - `domain/port`: boundary interfaces (`YnabPort`, `SplitwisePort`, `CategorizerPort`, etc.).
  - `domain/usecase`: orchestration for proposal building/approval and review decisions.
- **Adapters**
  - `adapters/ynab`, `adapters/splitwise`, `adapters/ml` implement domain ports.
  - Adapters are intentionally thin: mapping only, no embedded retry policy.
  - Upstream failures are propagated to use-cases, where retry/backoff policy can be applied consistently.
- **DI**
  - Hilt composes the graph (`SplitBridgeApplication`, `di/AppGraphModule`).
  - UI/ViewModel consume injected use-cases; UI does not call repositories directly.

## Setup (local)

1. Open this folder in Android Studio.
2. Sync Gradle.
3. Run the app on a device.
4. Configure OAuth app credentials for your local build with Gradle properties or environment variables:
   - `splitbridge.ynabOAuthClientId` or `SPLITBRIDGE_YNAB_OAUTH_CLIENT_ID`
   - `splitbridge.ynabOAuthClientSecret` or `SPLITBRIDGE_YNAB_OAUTH_CLIENT_SECRET`
   - `splitbridge.splitwiseOAuthClientId` or `SPLITBRIDGE_SPLITWISE_OAUTH_CLIENT_ID`
   - `splitbridge.splitwiseOAuthClientSecret` or `SPLITBRIDGE_SPLITWISE_OAUTH_CLIENT_SECRET`
5. In the app:
   - Tap **Connect YNAB**.
   - Tap **Connect Splitwise**.
   - Fill in your `budgetId`, `creditCardAccountId`, `splitwiseGroupId`, and `spouseUserId`.

## Notes on “learning”

On-device fine-tuning isn’t assumed. Instead, the app stores your past approvals/edits as examples and feeds them back to the model (“few-shot + retrieval”), and also uses a lightweight nearest-neighbor heuristic when the device AI isn’t available.

## Next steps (if you want)

- Add token refresh and Android Keystore-backed encryption for stored OAuth tokens.
- Add a background sync (WorkManager) with notifications for questions.
- Add “confidence” + “ask user if uncertain” thresholds.
- Add a proper “rule engine” override (merchant → fixed split).
