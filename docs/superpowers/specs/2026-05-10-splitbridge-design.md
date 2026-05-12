# SplitBridge — Android V1 Design Spec

Date: 2026-05-10  
Status: Draft (approved in chat; pending implementation)  

## Summary

Build an Android V1 app that automates the “YNAB + Splitwise” workflow for shared expenses with known Splitwise people (e.g., spouse, roommate, friends, family) by:

- Reviewing **yesterday’s** imported YNAB transactions in-app (approval-first).
- On the next day, submitting changes to:
  - Create a **Splitwise daily rollup** expense (one per day, per payer, per people+ratio combination).
  - Apply **YNAB split categorization** to the corresponding YNAB transactions.
- Ingesting the other person’s Splitwise rollups to create **two offsetting YNAB bank-account entries** (net $0) to reflect shared spend and “clearing / lent” tracking.

The app uses a local model (Gemma-family on-device) to propose categorization and rule updates, but keeps outputs deterministic by enforcing JSON schemas, canonicalization, idempotency, and explicit user approval when uncertain.

V1 is Android-only. The architecture should keep business logic portable so a future iOS app can be added after V1 by extracting the shared core into Kotlin Multiplatform (KMP).

## Goals

- Approval-first UX: user reviews and approves proposals before any writes.
- Deterministic, auditable automation:
  - Model outputs are constrained to JSON and normalized by code.
  - Every external write is logged and idempotent.
- “Learns over time” without fine-tuning:
  - Store structured rules + approved examples and feed them back each time.
- Known Splitwise people support:
  - User configures spouse, roommate, friends, or family as known people using their Splitwise profiles.
  - Each person may use their own YNAB + Splitwise account on their own phone.
  - Daily rollups flow through Splitwise naturally (Splitwise shows expenses to involved people).
- Batch/trip mode:
  - User can select multiple transactions and apply a single template (“Replace all”).
  - Rollups remain daily; batch metadata is preserved for audit/reporting.
- iOS-ready architecture:
  - Keep domain logic, schemas, rule evaluation, reporting math, and API contracts isolated from Android UI/framework code.
  - Defer iOS implementation until after Android V1 proves the workflow.

## Non-goals (v1)

- Global hands-off automation without any approval.
- Shared household memory sync (we start with per-person local memory; add encrypted sync later).
- Relying on published Splitwise free-tier numeric limits (we treat failures as variable and queue/retry).
- Uploading any transaction data to a server by default.
- iOS app implementation in V1.

## Key definitions

- **Imported transaction (YNAB)**: a transaction that appears due to bank/CC import.
- **Split transaction (YNAB)**: one transaction with multiple category “subtransactions” (category splits).
- **Rollup**: one Splitwise expense summarizing a single day’s shared spend for a payer, ratio, and people set.
- **Batch**: a multi-day grouping (e.g., a trip) used for bulk application of templates and reporting.
- **merchant_key**: normalized merchant identifier derived from the transaction title/payee (strip store numbers, punctuation, locations where possible).

## Constraints & assumptions

- YNAB API has a strict rate limit (design assumes we must minimize requests and batch where possible).
- Splitwise free tier has a daily expense-creation limit; the number is not published. Design assumes rollup creation can fail and must be queued/retried.
- YNAB API capability to “modify an already-imported transaction into a split” must be verified during implementation:
  - Preferred: update existing imported transaction with splits.
  - Fallback (approved): create a new split transaction via API and mark “Needs Match in YNAB”.

## Architecture overview

### Modules

- `integration/ynab`: auth, plans, accounts, categories, transactions read/write, category creation.
- `integration/splitwise`: auth, expenses read/write, rollup creation, known-person rollup ingestion.
- `domain/proposals`: builds per-transaction proposals and per-day submit plans.
- `domain/batching`: batch/trip templates; selection tools; recurring-charge exclusion heuristics.
- `domain/entities`: known Splitwise people, default ratios, and relationship labels such as spouse/roommate/friend/family.
- `memory`: structured rule store + example store + retrieval.
- `llm`: provider abstraction (AI Core → LiteRT-LM fallback), JSON-only outputs, validation.
- `audit`: append-only log of model IO, user edits, API calls, and outcomes.
- `ui`: Compose screens and flows described below.

### Platform strategy

V1 is Android-only:

- UI: Jetpack Compose with Material 3.
- Secure storage: Android Keystore-backed token storage.
- Background work: Android WorkManager.
- Local model runtime: Android AI Core first, LiteRT-LM fallback.

Post-V1 iOS expansion:

- Extract shared domain logic into Kotlin Multiplatform:
  - API clients
  - proposal engine
  - rollup JSON schemas
  - rule evaluation
  - reporting logic
  - idempotency keys
- Add an iOS app later with either SwiftUI for the most native Apple feel or Compose Multiplatform if shared UI becomes more important.
- V1 should avoid Android framework dependencies inside domain modules so this extraction is straightforward.

### Storage (local-first)

Room DB tables (minimum):

- `CategoryCache`: last known YNAB categories (IDs + names + groups).
- `ImportedTxn`: imported YNAB txn snapshots for “yesterday inbox”.
- `Proposal`: suggested split categories + splitwise ratio/people + questions + status.
- `SplitwiseRollup`: rollup status, retry schedule, response metadata.
- `SubmitPlan`: durable plan for one submit attempt, including per-write status and retry/repair state.
- `Link`: idempotency keys and mapping between (YNAB txns) ↔ (Splitwise rollup item) ↔ (created YNAB txns).
- `KnownPerson`: Splitwise user profile, display name, relationship label, default split ratio, active/inactive state.
- `Rule`: structured rules (payee/merchant matchers → actions).
- `Example`: approved examples used for retrieval-based “learning”.
- `AuditEvent`: append-only audit log.

Secrets:

- Tokens are stored on-device with Android Keystore-backed encryption. They are never synced.

## UX

### Navigation

Bottom tabs:

1. **Inbox**: yesterday’s YNAB imports needing review; multi-select + bulk tools.
2. **Batches**: trip/groups; create, apply templates, manage members.
3. **Submit**: pending rollups and YNAB writes; “dry run” preview; execute.
4. **Audit**: log of everything (inputs → model outputs → edits → API writes).
5. **Chat**: natural-language “teach the system” edits to rules with before/after diff.

### First-run setup

Required setup steps:

- Connect YNAB and select:
  - budget
  - credit-card account(s) to monitor
  - bank account used for manually added Splitwise-related entries from friends/family (for example, Bank of America)
  - clearing category for the offsetting inflow entry
- Connect Splitwise and select:
  - default group, if applicable
  - known people (spouse, roommate, friends, family) from Splitwise profiles
  - default split ratios per known person/group
- Fetch YNAB categories and show dropdowns for setup choices.
- If the user skips selecting a clearing category, show an explicit confirmation before creating `Splitwise` / `Splitwise Clearing`.

### Inbox

- Default view: “Yesterday” + “Not submitted”.
- Each row shows payee/merchant, amount, confidence badge, status.
- Multi-select actions:
  - Select all
  - Add to batch
  - Apply template to selected (**Replace all**)
  - Bulk review

### Review (single transaction)

- Transaction details at top.
- Suggested YNAB category splits (editable category dropdown + amounts).
- Splitwise section: people + ratio.
- Shows “why”: top matched rules + similar examples.
- Buttons: Approve / Ask again / Mark uncertain.

### Bulk review

- List of selected txns on one side and a template editor on the other.
- “Apply template to all (Replace all)” applies even to already-edited transactions.
- Outliers can still be tweaked individually afterward.

### Submit

For a given rollup date (yesterday):

1. Dry-run:
   - Show “will create Splitwise rollup(s)” and “will update YNAB transactions” summary.
2. Execute:
   - Create Splitwise rollup first.
   - If Splitwise blocked: queue retry next day; do **not** proceed with YNAB writes for that rollup date.
   - Otherwise: attempt YNAB updates and record outcomes.

### Batches (trip mode)

- Create a batch: name + date range + default people/ratio + default split template.
- Batch does not change the “daily rollup” cadence:
  - Each day’s rollup includes items with `batch_id` so the trip can be audited as a whole.
- Monthly/recurring charges inside the date range should be excluded by default:
  - Recurring detection heuristic: merchant_key appears monthly with similar amount.
  - UI: candidate list with one-tap include/exclude.

### Chat (“teach the system”)

- Chat messages produce a structured `RulePatch` proposal (JSON).
- UI shows a before/after diff of rule store changes.
- On approval: apply immediately; log `AuditEvent`.
- Supports statements like:
  - “Use Fuel for Chevron; never split.”
  - “Trip with spouse May 1–May 5.”
  - “Costco: 70% groceries, 30% household.”

### Submit queue and recovery

- Every submit creates a durable `SubmitPlan` before API writes begin.
- Each external write has a stable idempotency key and lifecycle state:
  - `pending`
  - `blocked`
  - `posted`
  - `failed_retryable`
  - `failed_needs_user`
  - `completed`
- If a failure happens after some writes succeed, the app does not hide the partial state. It shows exactly which Splitwise/YNAB writes succeeded and which remain pending.
- Retry uses stored links and idempotency keys first so re-running Submit cannot create duplicate Splitwise expenses or duplicate YNAB entries.

## Determinism: memory + model + normalization

### Category selection policy

- The model must choose from the fetched YNAB category list (IDs).
- If it cannot map confidently, it must ask the user.
- The model may suggest creating a new category, but the app only creates categories via explicit user action.

First-run bootstrap:

- On first launch, fetch YNAB categories and show dropdowns.
- If user skips selecting a clearing category, ask for explicit confirmation before creating category group + category (e.g., `Splitwise` / `Splitwise Clearing`) and refreshing the cache.

### Confidence

Do not trust self-reported LLM confidence as a single source of truth. Compute confidence deterministically from:

- Rule match strength (exact merchant_key rule beats heuristic).
- Retrieval agreement among similar examples.
- Validation checks (splits sum, valid category IDs).
- Optional consistency check (second constrained pass) if needed for high-stakes auto mode.

### “Learns over time” mechanism

- Every approved transaction becomes an `Example`.
- Retrieval is deterministic:
  - stable scoring over merchant_key/token overlap and recentness.
- Model prompt always includes:
  - top matching rules
  - top similar examples
  - current category list snapshot (IDs + names)

## Splitwise rollup format (machine-parseable + human)

Splitwise expense fields:

- `description` (short, stable, searchable):
  - `SY|ROLLUP|v1|date=YYYY-MM-DD|payer=<id>|ratio=50:50|people=<hash>|currency=USD`
- `details` begins with a JSON machine block, then a human summary.

Machine JSON schema (v1):

- `schema_version`
- `rollup_date`
- `payer_splitwise_user_id`
- `ratio` (e.g., `{ "payer": 0.5, "other": 0.5 }`)
- `people` (Splitwise user IDs)
- `items[]` where each item includes:
  - `ynab` (best-effort reference: date, amount, merchant_key, payee/memo)
  - `approved_category_splits[]` (source category name/group + amount; source YNAB category IDs are optional debug metadata only and are not used for mapping)
  - `batch_id` (optional)

Human summary:

- A readable list of items and totals for quick inspection in Splitwise.

Category identity across people:

- A rollup created by another person should never require or trust that person’s YNAB category IDs.
- When ingesting someone else’s rollup, the app maps category names, category groups, merchant keys, and local rules to the current user’s own YNAB category IDs.
- If a category cannot be mapped confidently in the current user’s YNAB budget, the app asks for approval and category selection.

## Submit pipeline (per person)

For rollup_date = yesterday:

1. Ensure all relevant proposals are “approved”.
2. Create Splitwise rollup expense(s) for that day:
   - One per (people set, ratio).
3. If Splitwise create is blocked (free-tier daily limit):
   - Mark rollup as queued and retry next day.
   - Do not proceed to YNAB writes for that day.
4. Otherwise write to YNAB:
   - For each imported CC txn, attempt to update existing txn to apply category splits.
   - If unsupported/failed, fallback:
     - Create a new split transaction and mark “Needs Match in YNAB”.
5. Record all API responses and local links for dedupe and audit.

Atomicity rule:

- Splitwise and YNAB writes are treated as one logical submit unit.
- If Splitwise fails, YNAB writes are not attempted.
- If Splitwise succeeds but one or more YNAB writes fail, the app records a partial-submit state and keeps the failed YNAB work in a retry/repair queue.
- The Submit screen must show pending, blocked, partial, and completed work clearly so the user can finish unresolved items later without creating duplicates.

## Known-person rollup ingestion → my YNAB bank-account entries

Trigger (approved): only ingest when the expense is a **daily rollup** for yesterday (not arbitrary Splitwise expenses).

When another known person’s rollup appears in my Splitwise:

1. Parse the JSON machine block.
2. For each item involving me:
   - Derive the local YNAB category from the rollup data (category names/groups, merchant keys, and local rules).
   - If uncertain: require approval (no defaulting).
3. On submit, create two YNAB bank-account entries (net $0):
   - Outflow: category A (derived) for my share
   - Inflow: “Splitwise Clearing” (or user-selected category)
4. Log links and idempotency keys so repeats don’t create duplicates.

## Automation ramp (“eventually fully automatic”)

Automation turns on per merchant/rule, not globally:

- Track per-merchant “zero-edit accuracy”.
- If a merchant consistently reaches high accuracy over N examples, it becomes auto-approve eligible.
- New merchants remain ask-first but get suggestions via retrieval + constrained LLM inference.

## Reporting

Reports are local-only by default and fully auditable:

- “Selected correctly” = zero edits (user confirmed).
- Correction rate and breakdowns:
  - by merchant_key, category, batch, confidence bucket.
- Confusions:
  - predicted vs corrected categories.
- “Where to improve” suggestions:
  - repeated corrections → propose a new explicit rule patch with diff preview.

## Open-source posture & safety

- No model weights committed to the repo.
- No API keys committed; secrets are device-local.
- Clear UX warnings for “writes to YNAB/Splitwise”.
- All behaviors are explainable:
  - show rules/examples used
  - show exact API calls attempted in Audit (without secrets)

## Open questions (to resolve during implementation)

- Confirm exact YNAB API behavior for modifying already-imported transactions to add splits.
- Confirm best-practice delta sync strategy for YNAB transactions and Splitwise expenses.
- Decide initial “merchant_key” normalization rules and test against real-world payees.
