# SplitBridge - Core MVP Diagnostics Design

Date: 2026-05-15
Status: Approved for immediate implementation

## Summary

Build the smallest useful app milestone that proves the core integrations work before implementing roles, batches, daily rollups, or external writes.

The MVP should let the user:

- connect via OAuth using the existing YNAB and Splitwise plumbing
- test YNAB API reads
- test Splitwise API reads
- build a first local context summary from historic YNAB transactions and categories
- run a local Gemma-family model probe against one transaction and the category list

No YNAB or Splitwise writes are included in this MVP.

## MVP Scope

### API Diagnostics

Add a Core/Diagnostics screen that can run read-only checks:

- YNAB budgets/plans reachable
- YNAB categories reachable
- YNAB recent or historic transactions reachable
- Splitwise current user reachable
- Splitwise recent expenses reachable when available

The screen should display success/failure text and counts. It should not hide raw failure messages during development.

### Historic Context Bootstrap

Fetch historic YNAB transactions and use them to create local merchant/category context.

The first version should produce a compact summary:

- merchant key
- transaction count
- total amount
- category frequency
- last seen date
- example payees

The context should be structured first and rendered into a prompt-friendly text block second. The model should receive only the relevant merchant slice later, not the full budget history.

### Gemma Model Probe

Use the current on-device model abstraction to run a prompt against:

- one transaction
- fetched YNAB categories
- historic merchant context if available

The first success criterion is valid JSON that can be parsed into category splits. If the on-device model is unavailable, the screen should show that clearly and keep the heuristic fallback result visible.

### Non-goals

- creating Splitwise expenses
- updating YNAB transactions
- known-person roles
- daily rollup submit plans
- background sync
- polished onboarding

## Implementation Notes

- Keep historic context code pure Kotlin and unit-tested.
- Keep Gemma/ML Kit calls behind a small interface so tests can use fakes.
- The existing `MlKitPromptCategorizer` may still fall back to local examples/heuristics when the model is unavailable.
- Existing `/budgets` endpoints may remain temporarily, but future YNAB API work should move toward `/plans` naming because that is the current documented path.
