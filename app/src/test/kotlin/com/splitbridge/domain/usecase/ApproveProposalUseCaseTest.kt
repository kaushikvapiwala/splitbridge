package com.splitbridge.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.splitbridge.domain.model.ProposedSplit
import com.splitbridge.domain.model.SplitProposal
import com.splitbridge.domain.port.AuditPort
import com.splitbridge.domain.port.ClockPort
import com.splitbridge.domain.port.RuleStorePort
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ApproveProposalUseCaseTest {

  @Test
  fun appliesRuleUpdateWhenChanged_andAppendsAuditEvent() = runTest {
    val rules = RecordingRuleStorePort()
    val audit = RecordingAuditPort()
    val useCase =
      ApproveProposalUseCase(
        ruleStorePort = rules,
        auditPort = audit,
        clockPort = FixedClockPort(now = 1234L),
      )

    useCase(
      ApproveProposalRequest(
        payee = "Trader Joe's",
        proposal = SplitProposal(0.9, listOf(ProposedSplit("cat-food", 1200)), question = null),
        previousRuleText = "old",
        updatedRuleText = "new",
      )
    )

    assertThat(rules.upserts).containsExactly("new")
    assertThat(audit.events).hasSize(1)
    assertThat(audit.events.single().eventType).isEqualTo("PROPOSAL_APPROVED")
    assertThat(audit.events.single().payloadJson).contains("\"updatedRuleApplied\":true")
  }

  @Test
  fun doesNotApplyRuleUpdateWhenUnchanged() = runTest {
    val rules = RecordingRuleStorePort()
    val audit = RecordingAuditPort()
    val useCase =
      ApproveProposalUseCase(
        ruleStorePort = rules,
        auditPort = audit,
        clockPort = FixedClockPort(now = 1234L),
      )

    useCase(
      ApproveProposalRequest(
        payee = "Trader Joe's",
        proposal = SplitProposal(0.9, listOf(ProposedSplit("cat-food", 1200)), question = null),
        previousRuleText = "same",
        updatedRuleText = "same",
      )
    )

    assertThat(rules.upserts).isEmpty()
    assertThat(audit.events).hasSize(1)
    assertThat(audit.events.single().payloadJson).contains("\"updatedRuleApplied\":false")
  }
}

private class RecordingRuleStorePort : RuleStorePort {
  val upserts = mutableListOf<String>()

  override suspend fun upsertRule(ruleText: String) {
    upserts += ruleText
  }

  override suspend fun findPayeeRule(payee: String): SplitProposal? = null
}

private class RecordingAuditPort : AuditPort {
  data class Event(val eventType: String, val payloadJson: String)

  val events = mutableListOf<Event>()

  override suspend fun append(eventType: String, payloadJson: String) {
    events += Event(eventType, payloadJson)
  }
}

private class FixedClockPort(private val now: Long) : ClockPort {
  override fun nowEpochMillis(): Long = now
}
