# SplitBridge - Approval, Submit, Known People, and OAuth Login Design

Date: 2026-05-15
Status: Approved direction; pending implementation plan

## Summary

This spec defines the next implementation slice after the initial ports/adapters scaffold:

- Add an OAuth-first login/onboarding gate for both YNAB and Splitwise.
- Replace spouse-specific configuration with generic known people imported from Splitwise and assigned local roles.
- Make Review approval durable by saving approved proposals locally.
- Let Submit build and execute daily submit plans from approved proposals.

The goal is to keep the workflow approval-first while moving from a useful scaffold into a reliable local state machine.

## Decisions

### OAuth Is The Only Login Path For V1

SplitBridge uses OAuth for both YNAB and Splitwise.

The app should show a first-run Login screen before the main tabs when either account is not connected. The user must connect:

- YNAB OAuth
- Splitwise OAuth

After both are connected, the app can move to setup steps for:

- selecting a YNAB budget
- selecting one or more credit-card accounts to monitor
- selecting the bank account used for Splitwise-related offset entries
- selecting or confirming the clearing category
- importing Splitwise people and assigning local roles

Manual personal access tokens and API keys are not the preferred V1 path. Existing fields may remain temporarily for development, but product behavior should assume OAuth.

### Known People Come From Splitwise

The app should fetch people from Splitwise and let the user choose which ones SplitBridge should treat as known people.

Splitwise identity and SplitBridge role are separate:

- Splitwise identity is external and stable: Splitwise user ID, display name, optional email/avatar, and group membership.
- SplitBridge role is local metadata: spouse, roommate, friend, family, travel companion, coworker, or custom.

The app must not hard-code spouse behavior. `spouseUserId` is a temporary scaffold field and should be replaced by `KnownPerson` records.

Minimum `KnownPerson` data:

- `id`: local stable ID
- `splitwiseUserId`
- `displayName`
- `role`
- `defaultShareRatio`
- `defaultGroupId`
- `active`
- `createdAtEpochMs`
- `updatedAtEpochMs`

Known people can be used in Review, Batches, Submit, rollup generation, and rollup ingestion. YNAB category IDs remain local to the current user and must never be inferred from another person's budget.

### Approval Saves A Durable Proposal

Approving a Review proposal must not immediately write to YNAB or Splitwise.

Instead, approval creates or updates an `ApprovedProposal` record with:

- source YNAB transaction ID
- transaction date
- payee and merchant key
- approved YNAB category splits
- selected known people
- split ratio
- optional batch ID
- proposal source: rule, model, user edit, or template
- decision metadata: confidence, reasons, question resolved, zero-edit flag
- status: approved, submitted, needs repair, ignored
- timestamps

Every approved proposal should also create:

- a training example for future suggestions
- an audit event showing the model suggestion and the final approved state

This keeps Review focused on decisions, not external side effects.

### Submit Builds Plans From Approved Proposals

The Submit screen should gather approved, unsubmitted proposals for a rollup date and build a dry-run `SubmitPlan`.

For each rollup date, the plan groups proposals by:

- payer
- people set
- split ratio
- currency
- optional Splitwise group

Each group produces one Splitwise daily rollup operation. The YNAB split updates for the source transactions depend on that Splitwise operation.

Submit execution order is mandatory:

1. Create the Splitwise rollup.
2. If Splitwise is blocked or fails, mark the rollup blocked and do not attempt dependent YNAB writes.
3. If Splitwise succeeds, update the corresponding YNAB imported transactions with category splits.
4. If a YNAB update fails, keep the successful Splitwise link and mark the YNAB operation retryable or needing user repair.

The plan must preserve idempotency keys and remote IDs so retries do not create duplicate Splitwise expenses or duplicate YNAB writes.

## UX

### Login Screen

The first screen for a new install should be a concise connection gate:

- app name
- YNAB connection row with Connect button and connected state
- Splitwise connection row with Connect button and connected state
- Continue button enabled only after both providers are connected

OAuth redirects return to the app via the existing `splitbridge://oauth/...` deep links.

Connection errors should stay on the login screen and explain what failed. The app should not navigate into the main workflow while either account is missing.

### Setup After Login

After login, setup should continue in guided steps:

1. YNAB budget and accounts
2. Splitwise group and known people
3. Default ratios and roles
4. Clearing category confirmation

This can be implemented as a simple setup flow before polished onboarding is needed.

### Review Screen

Review should let the user edit:

- YNAB category splits
- known people involved
- split ratio
- batch assignment when applicable

Approve saves `ApprovedProposal`; it does not submit external writes.

### Submit Screen

Submit should show:

- rollup date
- approved proposals included
- generated Splitwise rollup groups
- YNAB updates that depend on each rollup
- blocked, retryable, needs-user, and completed states

The first version can be text-heavy and utilitarian, but it must expose the ordering and partial-state recovery clearly.

## Data Model

Minimum new tables:

- `KnownPerson`
- `ApprovedProposal`
- `SubmitPlanEntity`
- `SubmitOperationEntity`
- `AuditEvent`
- `Rule`

Existing `TrainingExampleEntity` can remain, but it should be written alongside `ApprovedProposal`, not used as the only approval record.

Existing `ProcessedLinkEntity` can either evolve into a richer link table or be replaced by submit operation/link entities. The important behavior is stable idempotency and recoverable retry state.

## Ports And Use Cases

New or expanded ports:

- `AuthStatusPort`: reports YNAB and Splitwise connection state.
- `SplitwisePeoplePort`: lists Splitwise friends/group members available to import.
- `KnownPersonStorePort`: saves and reads known people.
- `ApprovedProposalStorePort`: saves Review approvals and reads pending approved proposals.
- `SubmitPlanStorePort`: persists plans, operations, remote IDs, and state transitions.
- `AuditPort`: persists append-only audit events.

New use cases:

- `GetLoginStateUseCase`
- `ImportKnownPeopleUseCase`
- `SaveKnownPersonRolesUseCase`
- `ApproveReviewProposalUseCase`
- `BuildDailySubmitPlanUseCase`
- `ExecuteSubmitPlanUseCase`
- `PrepareSubmitRetryUseCase`

## Error Handling

- OAuth failure: stay on Login and show provider-specific error.
- Splitwise people fetch failure: allow retry; do not proceed to known-people setup until data loads or the user explicitly skips.
- Splitwise rollup create failure: block dependent YNAB writes.
- YNAB write failure after Splitwise success: keep the Splitwise remote ID and require retry or repair for the YNAB operations.
- Unknown category or missing known person: require user input before approval or submit.

## Testing

Unit tests should cover:

- login state requires both OAuth providers
- known people are imported from Splitwise identity and assigned local roles
- approval writes an `ApprovedProposal`, a training example, and an audit event
- submit plan groups approved proposals by date, people set, ratio, payer, and currency
- YNAB operations do not run when their Splitwise rollup is blocked
- retry preserves idempotency keys and remote IDs

UI/ViewModel tests should cover:

- login screen gating
- setup flow progression
- review approval persistence
- submit dry-run rendering from approved proposals

## Implementation Notes

The next implementation plan should start with persistence and domain use cases before polishing UI. The recommended order is:

1. Add login state and route gating.
2. Add `KnownPerson` storage and Splitwise people import.
3. Add `ApprovedProposal` storage and wire Review approval to it.
4. Add durable submit plan storage and dependency-aware operation ordering.
5. Replace spouse-specific settings with known people in Review and Submit.

This keeps the app testable and prevents UI screens from promising behavior that is not backed by durable state.
