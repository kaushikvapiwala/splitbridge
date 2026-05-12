# Ports And Adapters Phase 1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Introduce pragmatic hexagonal boundaries (ports + use-cases) in the existing Android module while keeping delivery chunked, test-first, and commit-safe.

**Architecture:** Keep a single Gradle module for now, but move business behavior into pure domain packages with stable ports. Adapters wrap existing Retrofit/Room/ML code and UI talks only to use-cases. Build confidence with unit tests first, then wire concrete implementations.

**Tech Stack:** Kotlin, Coroutines, JUnit4, kotlinx-coroutines-test, Truth, MockK (or fakes), Android Gradle Plugin.

---

### Task 1: Test Foundation + Domain Port Carve-Out

**Files:**
- Modify: `app/build.gradle.kts`
- Create: `app/src/test/kotlin/com/splitbridge/domain/ReviewDecisionPolicyTest.kt`
- Create: `app/src/main/kotlin/com/splitbridge/domain/model/ReviewModels.kt`
- Create: `app/src/main/kotlin/com/splitbridge/domain/port/Ports.kt`

- [ ] Step 1: Add unit-test dependencies and test runner config.
- [ ] Step 2: Write failing tests for confidence and "ask user" decision policy.
- [ ] Step 3: Implement minimal pure domain models and decision policy to pass tests.
- [ ] Step 4: Run targeted unit tests and ensure they pass.
- [ ] Step 5: Commit with message `refactor(domain): introduce pure models, ports, and test stack`.

### Task 2: Proposal Use-Cases (Test First)

**Files:**
- Create: `app/src/test/kotlin/com/splitbridge/domain/usecase/BuildReviewProposalUseCaseTest.kt`
- Create: `app/src/main/kotlin/com/splitbridge/domain/usecase/BuildReviewProposalUseCase.kt`
- Create: `app/src/main/kotlin/com/splitbridge/domain/usecase/ApproveProposalUseCase.kt`

- [ ] Step 1: Add failing tests for known merchant, unknown merchant, and low-confidence flows.
- [ ] Step 2: Implement minimal use-cases over ports to satisfy tests.
- [ ] Step 3: Add tests for category constraints (choose only existing category IDs).
- [ ] Step 4: Run domain unit suite and verify green.
- [ ] Step 5: Commit with message `feat(domain): add proposal use cases with unit coverage`.

### Task 3: Adapter Layer Over Existing Infrastructure

**Files:**
- Create: `app/src/main/kotlin/com/splitbridge/adapters/ynab/YnabPortAdapter.kt`
- Create: `app/src/main/kotlin/com/splitbridge/adapters/splitwise/SplitwisePortAdapter.kt`
- Create: `app/src/main/kotlin/com/splitbridge/adapters/ml/CategorizerPortAdapter.kt`
- Create: `app/src/test/kotlin/com/splitbridge/adapters/AdaptersContractTest.kt`

- [ ] Step 1: Write failing adapter contract tests around mapping and error behavior.
- [ ] Step 2: Implement adapter wrappers against existing repositories/categorizer.
- [ ] Step 3: Run adapter tests and fix boundary mismatches.
- [ ] Step 4: Keep old call paths intact while adding new ports for safe migration.
- [ ] Step 5: Commit with message `feat(adapters): implement ynab splitwise categorizer port adapters`.

### Task 4: UI Decoupling (ViewModel to Use-Cases)

**Files:**
- Modify: `app/src/main/kotlin/com/splitbridge/ui/AppViewModel.kt`
- Modify: `app/src/main/kotlin/com/splitbridge/core/ServiceLocator.kt`
- Create: `app/src/test/kotlin/com/splitbridge/ui/AppViewModelTest.kt`

- [ ] Step 1: Write failing ViewModel tests using fake ports/use-cases.
- [ ] Step 2: Refactor ViewModel to depend on use-cases instead of direct repositories.
- [ ] Step 3: Update ServiceLocator to provide use-case graph.
- [ ] Step 4: Run ViewModel + domain tests and ensure all pass.
- [ ] Step 5: Commit with message `refactor(ui): decouple viewmodel from direct infra dependencies`.

### Task 5: Submit Plan + Audit State Machine

**Files:**
- Create: `app/src/main/kotlin/com/splitbridge/domain/model/SubmitPlanModels.kt`
- Create: `app/src/main/kotlin/com/splitbridge/domain/usecase/CreateSubmitPlanUseCase.kt`
- Create: `app/src/test/kotlin/com/splitbridge/domain/usecase/CreateSubmitPlanUseCaseTest.kt`
- Modify: `app/src/main/kotlin/com/splitbridge/data/ProcessedLinkEntity.kt` (or replacement model path if superseded)

- [ ] Step 1: Write failing tests for idempotency key stability and partial-failure transitions.
- [ ] Step 2: Implement submit-plan creation and transition logic.
- [ ] Step 3: Add audit payload diff fields for before/after rule updates.
- [ ] Step 4: Run full test suite and verify green.
- [ ] Step 5: Commit with message `feat(submit): add idempotent submit planning and audit transitions`.

### Task 6: Final Verification

**Files:**
- Modify: `README.md` (architecture/test section only if needed)

- [ ] Step 1: Run `./gradlew test` and capture pass/fail summary.
- [ ] Step 2: Run lint/format checks if available and reconcile findings.
- [ ] Step 3: Update lightweight docs to reflect new boundaries.
- [ ] Step 4: Commit with message `docs: document ports-and-adapters architecture and test flow`.
- [ ] Step 5: Run final `git status` and produce handoff summary.
