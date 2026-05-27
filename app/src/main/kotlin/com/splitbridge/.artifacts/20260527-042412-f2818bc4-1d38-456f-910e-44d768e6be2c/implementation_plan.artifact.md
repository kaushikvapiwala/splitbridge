# LLM-based Categorization and UX Enhancements

This plan integrates on-device LLM (Gemma) to automatically suggest categories for transactions in the Inbox. It also improves the Inbox UX by displaying the suggested category and adding a swipe-to-approve gesture.

## User Review Required

- **LLM Performance**: Categorization takes ~2-5 seconds per transaction using Gemma on-device. We will run this asynchronously during the refresh to avoid blocking the UI, but the "Review Needed" labels will update to categories as they resolve.
- **Model**: We are using **Gemma** via Google's AI Core (on-device). This ensures privacy as transactions never leave the device for categorization.
- **Swipe-to-Approve**: Left swipe will approve the transaction using the LLM-suggested category (if high confidence) or a fallback.

## Proposed Changes

### Domain & Data

#### [SettingsStore.kt](file:///Users/ketaki/Documents/splitbridge/app/src/main/kotlin/com/splitbridge/data/SettingsStore.kt)
- Add `autoCategorizeEnabled` setting to toggle background LLM processing.

---

### ViewModels

#### [AppViewModel.kt](file:///Users/ketaki/Documents/splitbridge/app/src/main/kotlin/com/splitbridge/ui/AppViewModel.kt)
- Update `_transactions` to hold suggested category info.
- In `performRefresh`, trigger `buildReviewSuggestion` for all new transactions asynchronously if `autoCategorizeEnabled`.
- Maintain a state flow of `transactionId -> suggestion` for the Inbox to consume.

---

### UI Components

#### [InboxScreen.kt](file:///Users/ketaki/Documents/splitbridge/app/src/main/kotlin/com/splitbridge/ui/InboxScreen.kt)
- Replace "Review Needed" chip with the suggested category name (or "Thinking..." if still processing).
- Implement `SwipeToDismiss` or custom swipe logic to trigger `syncTransaction` on left swipe.
- Add visual feedback for swiping.

#### [SettingsScreen.kt](file:///Users/ketaki/Documents/splitbridge/app/src/main/kotlin/com/splitbridge/ui/SettingsScreen.kt)
- Add a toggle for "Enable Auto-Categorization (LLM)".

---

## Verification Plan

### Automated Tests
- `gradle_build("app:testDebugUnitTest --tests com.splitbridge.ui.AppViewModelTest")`
- `gradle_build("app:testDebugUnitTest --tests com.splitbridge.ml.MlKitPromptCategorizerTest")`

### Manual Verification
1.  Open the app and navigate to **Settings**.
2.  Enable **Auto-Categorization**.
3.  Go to **Inbox** and pull to refresh.
4.  Observe "Review Needed" labels changing to category names after a few seconds.
5.  Left-swipe a transaction to approve it and verify it disappears from the Inbox and syncs to YNAB/Splitwise.
