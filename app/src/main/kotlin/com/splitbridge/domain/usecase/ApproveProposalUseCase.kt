package com.splitbridge.domain.usecase

import com.splitbridge.domain.model.SplitProposal
import com.splitbridge.domain.port.AuditPort
import com.splitbridge.domain.port.ClockPort
import com.splitbridge.domain.port.RuleStorePort

data class ApproveProposalRequest(
  val payee: String,
  val proposal: SplitProposal,
  val previousRuleText: String?,
  val updatedRuleText: String?,
)

class ApproveProposalUseCase(
  private val ruleStorePort: RuleStorePort,
  private val auditPort: AuditPort,
  private val clockPort: ClockPort,
) {
  suspend operator fun invoke(request: ApproveProposalRequest) {
    if (!request.updatedRuleText.isNullOrBlank() && request.updatedRuleText != request.previousRuleText) {
      ruleStorePort.upsertRule(request.updatedRuleText)
    }

    val payload =
      buildString {
        append("{")
        append("\"event\":\"PROPOSAL_APPROVED\",")
        append("\"payee\":\"${escape(request.payee)}\",")
        append("\"confidence\":${request.proposal.confidence},")
        append("\"splitCount\":${request.proposal.splits.size},")
        append("\"updatedRuleApplied\":${request.updatedRuleText != request.previousRuleText},")
        append("\"atEpochMillis\":${clockPort.nowEpochMillis()}")
        append("}")
      }

    auditPort.append(eventType = "PROPOSAL_APPROVED", payloadJson = payload)
  }

  private fun escape(value: String): String = value.replace("\"", "\\\"")
}
