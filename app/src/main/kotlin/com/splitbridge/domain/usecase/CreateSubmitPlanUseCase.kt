package com.splitbridge.domain.usecase

import com.splitbridge.domain.model.OperationResult
import com.splitbridge.domain.model.RuleUpdateDiff
import com.splitbridge.domain.model.SubmitOperation
import com.splitbridge.domain.model.SubmitOperationState
import com.splitbridge.domain.model.SubmitOperationType
import com.splitbridge.domain.model.SubmitPlan
import com.splitbridge.domain.model.SubmitPlanAuditEvent
import com.splitbridge.domain.model.SubmitSplit
import com.splitbridge.domain.port.ClockPort
import java.security.MessageDigest

data class CreateSubmitPlanRequest(
  val budgetId: String,
  val ynabTransactionId: String,
  val splitwiseUserId: Long,
  val payee: String,
  val memo: String?,
  val amountMilliunits: Long,
  val splits: List<SubmitSplit>,
  val ruleUpdateDiff: RuleUpdateDiff?,
  val existingOperations: List<SubmitOperation>,
)

class CreateSubmitPlanUseCase(
  private val clockPort: ClockPort,
) {
  operator fun invoke(request: CreateSubmitPlanRequest): SubmitPlan {
    val createdAt = clockPort.nowEpochMillis()
    val planKey = stablePlanKey(request)
    val operations =
      if (request.existingOperations.isNotEmpty()) {
        request.existingOperations
      } else {
        buildInitialOperations(planKey, request.ruleUpdateDiff)
      }

    val createdEvent =
      SubmitPlanAuditEvent(
        eventType = "SUBMIT_PLAN_CREATED",
        atEpochMillis = createdAt,
        message = "Submit plan initialized.",
        ruleUpdateDiff = request.ruleUpdateDiff,
      )

    return SubmitPlan(
      planId = "plan_${planKey.take(12)}",
      idempotencyKey = planKey,
      createdAtEpochMs = createdAt,
      operations = operations,
      auditEvents = listOf(createdEvent),
    )
  }

  fun applyOperationResult(
    plan: SubmitPlan,
    operationId: String,
    result: OperationResult,
  ): SubmitPlan {
    val index = plan.operations.indexOfFirst { it.operationId == operationId }
    if (index == -1) return plan

    val current = plan.operations[index]
    if (isTerminal(current.state)) return plan

    val next =
      when (result) {
        is OperationResult.Posted ->
          current.copy(
            state = SubmitOperationState.POSTED,
            remoteId = result.remoteId,
            errorCode = null,
            errorMessage = null,
          )
        OperationResult.Completed ->
          current.copy(
            state = SubmitOperationState.COMPLETED,
            errorCode = null,
            errorMessage = null,
          )
        is OperationResult.Blocked ->
          current.copy(
            state = SubmitOperationState.BLOCKED,
            errorCode = "BLOCKED",
            errorMessage = result.message,
          )
        is OperationResult.FailedRetryable ->
          current.copy(
            state = SubmitOperationState.FAILED_RETRYABLE,
            errorCode = result.code,
            errorMessage = result.message,
          )
        is OperationResult.FailedNeedsUser ->
          current.copy(
            state = SubmitOperationState.FAILED_NEEDS_USER,
            errorCode = result.code,
            errorMessage = result.message,
          )
      }

    val updated = plan.operations.toMutableList()
    updated[index] = next

    val event =
      SubmitPlanAuditEvent(
        eventType = "SUBMIT_OPERATION_STATE_CHANGED",
        atEpochMillis = clockPort.nowEpochMillis(),
        operationId = operationId,
        state = next.state,
        message = next.errorMessage,
        ruleUpdateDiff = next.ruleUpdateDiff,
      )

    return plan.copy(
      operations = updated,
      auditEvents = plan.auditEvents + event,
    )
  }

  fun prepareRetry(plan: SubmitPlan): SubmitPlan {
    val updated =
      plan.operations.map { op ->
        if (op.state == SubmitOperationState.FAILED_RETRYABLE) {
          op.copy(
            state = SubmitOperationState.PENDING,
            errorCode = null,
            errorMessage = null,
          )
        } else {
          op
        }
      }

    val event =
      SubmitPlanAuditEvent(
        eventType = "SUBMIT_PLAN_RETRY_PREPARED",
        atEpochMillis = clockPort.nowEpochMillis(),
        message = "Retryable operations reset to pending.",
      )

    return plan.copy(operations = updated, auditEvents = plan.auditEvents + event)
  }

  private fun buildInitialOperations(
    planKey: String,
    ruleUpdateDiff: RuleUpdateDiff?,
  ): List<SubmitOperation> {
    val base =
      mutableListOf(
        operation(
          type = SubmitOperationType.SPLITWISE_EXPENSE_CREATE,
          planKey = planKey,
          ruleUpdateDiff = null,
        ),
        operation(
          type = SubmitOperationType.YNAB_SPLIT_UPDATE,
          planKey = planKey,
          ruleUpdateDiff = null,
        ),
      )

    if (ruleUpdateDiff != null) {
      base +=
        operation(
          type = SubmitOperationType.RULE_UPDATE,
          planKey = planKey,
          ruleUpdateDiff = ruleUpdateDiff,
        )
    }

    return base
  }

  private fun operation(
    type: SubmitOperationType,
    planKey: String,
    ruleUpdateDiff: RuleUpdateDiff?,
  ): SubmitOperation {
    val opKey = sha256("$planKey|${type.name}")
    return SubmitOperation(
      operationId = "op_${type.name.lowercase()}_${opKey.take(8)}",
      type = type,
      state = SubmitOperationState.PENDING,
      idempotencyKey = opKey,
      ruleUpdateDiff = ruleUpdateDiff,
    )
  }

  private fun stablePlanKey(request: CreateSubmitPlanRequest): String {
    val splitsNormalized =
      request.splits
        .sortedWith(compareBy({ it.categoryId }, { it.amountMilliunits }))
        .joinToString(separator = "|") { "${it.categoryId}:${it.amountMilliunits}" }

    val ruleDiff = request.ruleUpdateDiff?.let { "${it.before}->${it.after}" }.orEmpty()
    val memo = request.memo.orEmpty()

    return sha256(
      listOf(
        request.budgetId,
        request.ynabTransactionId,
        request.splitwiseUserId.toString(),
        request.payee,
        memo,
        request.amountMilliunits.toString(),
        splitsNormalized,
        ruleDiff,
      ).joinToString(separator = "||")
    )
  }

  private fun sha256(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { b -> "%02x".format(b) }
  }

  private fun isTerminal(state: SubmitOperationState): Boolean =
    state == SubmitOperationState.COMPLETED || state == SubmitOperationState.FAILED_NEEDS_USER
}
