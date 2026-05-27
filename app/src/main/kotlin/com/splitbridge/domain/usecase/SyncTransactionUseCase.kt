package com.splitbridge.domain.usecase

import com.splitbridge.data.ApprovedProposalDao
import com.splitbridge.data.ApprovedProposalEntity
import com.splitbridge.data.TrainingExampleDao
import com.splitbridge.data.TrainingExampleEntity
import com.splitbridge.domain.port.ClockPort
import com.splitbridge.domain.port.SplitAmount
import com.splitbridge.domain.port.SplitwisePort
import com.splitbridge.domain.port.YnabPort

data class SyncTransactionRequest(
  val budgetId: String,
  val transactionId: String,
  val date: String,
  val payee: String?,
  val amountMilliunits: Long,
  val ynabCategoryId: String,
  val splitwiseGroupId: Long?,
  val ratio: Float,
  val memo: String? = null,
)

class SyncTransactionUseCase(
  private val ynabPort: YnabPort,
  private val splitwisePort: SplitwisePort,
  private val approvedProposalDao: ApprovedProposalDao,
  private val trainingExampleDao: TrainingExampleDao,
  private val clock: ClockPort,
) {
  suspend operator fun invoke(request: SyncTransactionRequest) {
    // 1. Save to ApprovedProposal as PENDING
    val entity = ApprovedProposalEntity(
      ynabTransactionId = request.transactionId,
      budgetId = request.budgetId,
      date = request.date,
      payee = request.payee,
      amountMilliunits = request.amountMilliunits,
      ynabCategoryId = request.ynabCategoryId,
      splitwiseGroupId = request.splitwiseGroupId,
      ratio = request.ratio,
      status = "PENDING",
      createdAtEpochMs = clock.nowEpochMillis()
    )
    approvedProposalDao.insert(entity)

    com.splitbridge.core.AppLog.d("SyncTransactionUseCase", "Starting sync for ${request.payee} (${request.amountMilliunits})")

    runCatching {
      // 2. Create Splitwise expense if needed
      if (request.splitwiseGroupId != null && request.ratio < 1.0f) {
        com.splitbridge.core.AppLog.d("SyncTransactionUseCase", "Creating Splitwise expense in group ${request.splitwiseGroupId}...")
        val splitwiseExpenseId = splitwisePort.createSimpleExpense(
          groupId = request.splitwiseGroupId,
          costMilliunits = request.amountMilliunits,
          description = request.payee ?: "Shared Expense",
          ratio = request.ratio
        )
        com.splitbridge.core.AppLog.d("SyncTransactionUseCase", "Splitwise expense created successfully: $splitwiseExpenseId")
      } else {
        com.splitbridge.core.AppLog.d("SyncTransactionUseCase", "Skipping Splitwise expense (Ratio: ${request.ratio}, Group: ${request.splitwiseGroupId})")
      }

      // 3. Update YNAB with splits
      com.splitbridge.core.AppLog.d("SyncTransactionUseCase", "Updating YNAB transaction ${request.transactionId}...")
      ynabPort.updateTransactionWithSplits(
        budgetId = request.budgetId,
        transactionId = request.transactionId,
        splits = listOf(
          SplitAmount(categoryId = request.ynabCategoryId, amountMilliunits = request.amountMilliunits)
        )
      )
      com.splitbridge.core.AppLog.d("SyncTransactionUseCase", "YNAB update successful")

      // 4. Update status to SYNCED
      val syncedEntity = entity.copy(
        status = "SYNCED",
        syncedAtEpochMs = clock.nowEpochMillis()
      )
      approvedProposalDao.insert(syncedEntity)
      com.splitbridge.core.AppLog.d("SyncTransactionUseCase", "Final status marked as SYNCED")

      // 5. Save training example
      trainingExampleDao.insert(TrainingExampleEntity(
        payee = request.payee ?: "(unknown)",
        memo = request.memo,
        amountMilliunits = request.amountMilliunits,
        jsonSplits = "[{\"categoryId\":\"${request.ynabCategoryId}\",\"amountMilliunits\":${request.amountMilliunits}}]",
        createdAtEpochMs = clock.nowEpochMillis()
      ))

    }.getOrElse {
      approvedProposalDao.insert(entity.copy(
        status = "FAILED",
        errorMessage = it.message
      ))
      throw it
    }
  }
}
