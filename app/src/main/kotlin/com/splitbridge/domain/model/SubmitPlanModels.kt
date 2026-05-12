package com.splitbridge.domain.model

data class SubmitSplit(
  val categoryId: String,
  val amountMilliunits: Long,
)

data class RuleUpdateDiff(
  val before: String,
  val after: String,
)

enum class SubmitOperationType {
  SPLITWISE_EXPENSE_CREATE,
  YNAB_SPLIT_UPDATE,
  RULE_UPDATE,
}

enum class SubmitOperationState {
  PENDING,
  BLOCKED,
  POSTED,
  FAILED_RETRYABLE,
  FAILED_NEEDS_USER,
  COMPLETED,
}

data class SubmitOperation(
  val operationId: String,
  val type: SubmitOperationType,
  val state: SubmitOperationState,
  val idempotencyKey: String,
  val remoteId: String? = null,
  val errorCode: String? = null,
  val errorMessage: String? = null,
  val ruleUpdateDiff: RuleUpdateDiff? = null,
)

data class SubmitPlanAuditEvent(
  val eventType: String,
  val atEpochMillis: Long,
  val operationId: String? = null,
  val state: SubmitOperationState? = null,
  val message: String? = null,
  val ruleUpdateDiff: RuleUpdateDiff? = null,
)

data class SubmitPlan(
  val planId: String,
  val idempotencyKey: String,
  val createdAtEpochMs: Long,
  val operations: List<SubmitOperation>,
  val auditEvents: List<SubmitPlanAuditEvent>,
) {
  fun unresolvedOperationIds(): List<String> =
    operations
      .filter {
        it.state == SubmitOperationState.PENDING ||
          it.state == SubmitOperationState.BLOCKED ||
          it.state == SubmitOperationState.FAILED_RETRYABLE ||
          it.state == SubmitOperationState.FAILED_NEEDS_USER
      }
      .map { it.operationId }
}

sealed interface OperationResult {
  data class Posted(val remoteId: String?) : OperationResult

  data object Completed : OperationResult

  data class Blocked(val message: String) : OperationResult

  data class FailedRetryable(val code: String, val message: String) : OperationResult

  data class FailedNeedsUser(val code: String, val message: String) : OperationResult
}
