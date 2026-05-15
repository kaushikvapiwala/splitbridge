# Core MVP Diagnostics Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a minimum working app surface for read-only API testing, historic YNAB context bootstrap, and local Gemma-family categorization probing.

**Architecture:** Add pure Kotlin context-building and JSON parsing first, then route ML Kit prompting through a testable client interface, then expose the checks in a simple Compose Diagnostics screen. Keep all external operations read-only.

**Tech Stack:** Kotlin, Coroutines, Jetpack Compose, Hilt, Retrofit, Room/DataStore as already configured, ML Kit GenAI Prompt API, JUnit4, Truth, kotlinx-coroutines-test.

---

### Task 1: Historic Context Builder

**Files:**
- Create: `app/src/main/kotlin/com/splitbridge/domain/context/HistoricContextModels.kt`
- Create: `app/src/main/kotlin/com/splitbridge/domain/context/HistoricContextBuilder.kt`
- Create: `app/src/test/kotlin/com/splitbridge/domain/context/HistoricContextBuilderTest.kt`

- [ ] Step 1: Write tests for merchant key normalization, category counts, and prompt summary rendering.
- [ ] Step 2: Run `./splitbridge gradle :app:testDebugUnitTest --tests com.splitbridge.domain.context.HistoricContextBuilderTest` and verify the tests fail because the classes do not exist.
- [ ] Step 3: Implement the context models and builder.
- [ ] Step 4: Re-run the targeted test and verify it passes.

### Task 2: Gemma Prompt Client And JSON Parser

**Files:**
- Create: `app/src/main/kotlin/com/splitbridge/ml/GemmaPromptClient.kt`
- Create: `app/src/main/kotlin/com/splitbridge/ml/JsonSplitSuggestionParser.kt`
- Modify: `app/src/main/kotlin/com/splitbridge/ml/MlKitPromptCategorizer.kt`
- Modify: `app/src/main/kotlin/com/splitbridge/di/AppGraphModule.kt`
- Modify: `app/src/main/kotlin/com/splitbridge/core/ServiceLocator.kt`
- Create: `app/src/test/kotlin/com/splitbridge/ml/JsonSplitSuggestionParserTest.kt`
- Create: `app/src/test/kotlin/com/splitbridge/ml/MlKitPromptCategorizerTest.kt`

- [ ] Step 1: Write parser tests for valid JSON, markdown-wrapped JSON, unknown categories, and amount mismatches.
- [ ] Step 2: Write categorizer tests using a fake prompt client that returns valid JSON and one that throws.
- [ ] Step 3: Run targeted ML tests and verify failures.
- [ ] Step 4: Implement the prompt client interface, ML Kit client, parser, and categorizer integration.
- [ ] Step 5: Re-run targeted ML tests and verify they pass.

### Task 3: Diagnostics Use Case And UI

**Files:**
- Modify: `app/src/main/kotlin/com/splitbridge/domain/port/Ports.kt`
- Modify: `app/src/main/kotlin/com/splitbridge/adapters/splitwise/SplitwisePortAdapter.kt`
- Modify: `app/src/main/kotlin/com/splitbridge/data/splitwise/SplitwiseRepository.kt`
- Create: `app/src/main/kotlin/com/splitbridge/domain/usecase/RunCoreDiagnosticsUseCase.kt`
- Create: `app/src/main/kotlin/com/splitbridge/ui/DiagnosticsScreen.kt`
- Modify: `app/src/main/kotlin/com/splitbridge/ui/AppViewModel.kt`
- Modify: `app/src/main/kotlin/com/splitbridge/SplitBridgeApp.kt`
- Modify: `app/src/main/kotlin/com/splitbridge/di/AppGraphModule.kt`
- Create: `app/src/test/kotlin/com/splitbridge/domain/usecase/RunCoreDiagnosticsUseCaseTest.kt`

- [ ] Step 1: Write use-case tests for YNAB success/failure, Splitwise success/failure, context summary, and model probe.
- [ ] Step 2: Run targeted diagnostics tests and verify failures.
- [ ] Step 3: Implement the diagnostics use case with read-only calls only.
- [ ] Step 4: Add a Diagnostics tab/screen that runs the use case and displays results.
- [ ] Step 5: Re-run targeted tests and full `./splitbridge test`.

### Task 4: Verification

**Files:**
- Modify: `README.md`

- [ ] Step 1: Update README with the Core MVP diagnostics workflow.
- [ ] Step 2: Run `./splitbridge test`.
- [ ] Step 3: Run `./splitbridge lint`.
- [ ] Step 4: Run `git status --short --branch`.
- [ ] Step 5: Commit with message `feat: add core mvp diagnostics`.
