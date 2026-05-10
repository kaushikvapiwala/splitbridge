# SplitYNAB (Android)

An Android app to automate the workflow of:

1. **YNAB**: detect new credit-card transactions and apply **split categorization**.
2. **Splitwise**: create a matching expense and split it with your spouse.
3. **On-device AI**: suggest splits and learn from your corrections over time.

## What’s implemented (starter scaffold)

- Android app (Kotlin + Jetpack Compose) with screens:
  - **Settings** (tokens + IDs)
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

## Setup (local)

1. Open this folder in Android Studio.
2. Sync Gradle.
3. Run the app on a device.
4. In **Settings**:
   - Add a **YNAB personal access token** (Account Settings → Developer Settings). See YNAB API docs. 
   - Add a **Splitwise API key** (simplest) or OAuth token (not wired in this scaffold).
   - Fill in your `budgetId`, `creditCardAccountId`, `splitwiseGroupId`, and `spouseUserId`.

## Notes on “learning”

On-device fine-tuning isn’t assumed. Instead, the app stores your past approvals/edits as examples and feeds them back to the model (“few-shot + retrieval”), and also uses a lightweight nearest-neighbor heuristic when the device AI isn’t available.

## Next steps (if you want)

- Implement Splitwise OAuth (instead of API key).
- Add a background sync (WorkManager) with notifications for questions.
- Add “confidence” + “ask user if uncertain” thresholds.
- Add a proper “rule engine” override (merchant → fixed split).

