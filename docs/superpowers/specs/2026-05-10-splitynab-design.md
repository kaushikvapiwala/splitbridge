# SplitYNAB (Android) — Design Spec

Date: 2026-05-10  
Status: Draft (approved in chat; pending implementation)  

## Summary

Build an Android app that automates the “YNAB + Splitwise” workflow for two people (e.g., spouses/roommates) by:

- Reviewing **yesterday’s** imported YNAB transactions in-app (approval-first).
- On the next day, submitting changes to:
  - Create a **Splitwise daily rollup** expense (one per day, per payer, per people+ratio combination).
  - Apply **YNAB split categorization** to the corresponding YNAB transactions.
- Ingesting the other person’s Splitwise rollups to create **two offsetting YNAB bank-account entries** (net $0) to reflect shared spend and “clearing / lent” tracking.

The app uses a local model (Gemma-family on-device) to propose categorization and rule updates, but keeps outputs deterministic by enforcing JSON schemas, canonicalization, idempotency, and explicit user approval when uncertain.

## Goals

- Approval-first UX: user reviews and approves proposals before any writes.
- Deterministic, auditable automation:
  - Model outputs are constrained to JSON and normalized by code.
  - Every external write is logged and idempotent.
- “Learns over time” without fine-tuning:
  - Store structured rules + approved examples and feed them back each time.
- Two-person household support:
  - Each person uses their own YNAB + Splitwise account on their own phone.
  - Daily rollups flow between Splitwise accounts naturally (Splitwise shows expenses to both parties).
- Batch/trip mode:
  - User can select multiple transactions and apply a single template (“Replace all”).
  - Rollups remain daily; batch metadata is preserved for audit/reporting.

## Non-goals (v1)

- Global hands-off automation without any approval.
- Shared household memory sync (we start with per-person local memory; add encrypted sync later).
- Relying on published Splitwise free-tier numeric limits (we treat failures as variable and queue/retry).
- Uploading any transaction data to a server by default.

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
- `integration/splitwise`: auth, expenses read/write, rollup creation, spouse-rollup ingestion.
- `domain/proposals`: builds per-transaction proposals and per-day submit plans.
- `domain/batching`: batch/trip templates; selection tools; recurring-charge exclusion heuristics.
- `memory`: structured rule store + example store + retrieval.
- `llm`: provider abstraction (AI Core → LiteRT-LM fallback), JSON-only outputs, validation.
- `audit`: append-only log of model IO, user edits, API calls, and outcomes.
- `ui`: Compose screens and flows described below.

### Storage (local-first)

Room DB tables (minimum):

- `CategoryCache`: last known YNAB categories (IDs + names + groups).
- `ImportedTxn`: imported YNAB txn snapshots for “yesterday inbox”.
- `Proposal`: suggested split categories + splitwise ratio/people + questions + status.
- `SplitwiseRollup`: rollup status, retry schedule, response metadata.
- `Link`: idempotency keys and mapping between (YNAB txns) ↔ (Splitwise rollup item) ↔ (created YNAB txns).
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

## Determinism: memory + model + normalization

### Category selection policy

- The model must choose from the fetched YNAB category list (IDs).
- If it cannot map confidently, it must ask the user.
- The model may suggest creating a new category, but the app only creates categories via explicit user action.

First-run bootstrap:

- On first launch, fetch YNAB categories and show dropdowns.
- If user skips selection, create category group + category (e.g., `Splitwise` / `Splitwise Clearing`) and refresh the cache.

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
  - `approved_category_splits[]` (category_id + amount)
  - `batch_id` (optional)

Human summary:

- A readable list of items and totals for quick inspection in Splitwise.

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

## Spouse rollup ingestion → my YNAB bank-account entries

Trigger (approved): only ingest when the expense is a **daily rollup** for yesterday (not arbitrary Splitwise expenses).

When spouse rollup appears in my Splitwise:

1. Parse the JSON machine block.
2. For each item involving me:
   - Derive the category from the rollup data.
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

