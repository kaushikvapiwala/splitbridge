package com.splitbridge.domain.usecase

import com.splitbridge.domain.context.HistoricContextBuilder
import com.splitbridge.domain.context.HistoricTransactionRef
import com.splitbridge.domain.model.ProposedSplit
import com.splitbridge.domain.port.CategorizationInput
import com.splitbridge.domain.port.CategorizerPort
import com.splitbridge.domain.port.SplitwisePort
import com.splitbridge.domain.port.YnabPort

data class RunCoreDiagnosticsRequest(
  val budgetId: String,
  val sinceDate: String?,
)

enum class DiagnosticStatus {
  SUCCESS,
  FAILURE,
  SKIPPED,
}

data class DiagnosticCheck(
  val name: String,
  val status: DiagnosticStatus,
  val message: String,
)

data class RunCoreDiagnosticsResult(
  val ynab: DiagnosticCheck,
  val splitwise: DiagnosticCheck,
  val contextSummary: String,
  val modelProbe: DiagnosticCheck,
)

class RunCoreDiagnosticsUseCase(
  private val ynabPort: YnabPort,
  private val splitwisePort: SplitwisePort,
  private val categorizerPort: CategorizerPort,
) {
  suspend operator fun invoke(request: RunCoreDiagnosticsRequest): RunCoreDiagnosticsResult {
    var categories = emptyList<com.splitbridge.domain.port.CategoryRef>()
    var transactions = emptyList<com.splitbridge.domain.port.ImportedTransactionRef>()

    val ynab =
      runCatching {
        categories = ynabPort.listCategories(request.budgetId)
        transactions = ynabPort.listRecentCreditCardTransactions(request.budgetId, request.sinceDate)
        DiagnosticCheck(
          name = "YNAB",
          status = DiagnosticStatus.SUCCESS,
          message = "${categories.size} categories, ${transactions.size} transactions",
        )
      }.getOrElse {
        DiagnosticCheck(
          name = "YNAB",
          status = DiagnosticStatus.FAILURE,
          message = it.message ?: it::class.simpleName.orEmpty(),
        )
      }

    val splitwise =
      runCatching {
        val userId = splitwisePort.currentUserId()
        DiagnosticCheck(
          name = "Splitwise",
          status = DiagnosticStatus.SUCCESS,
          message = "Current user: ${userId ?: "unknown"}",
        )
      }.getOrElse {
        DiagnosticCheck(
          name = "Splitwise",
          status = DiagnosticStatus.FAILURE,
          message = it.message ?: it::class.simpleName.orEmpty(),
        )
      }

    val historicContext =
      HistoricContextBuilder.build(
        transactions =
          transactions.map {
            HistoricTransactionRef(
              id = it.id,
              date = it.date,
              payee = it.payee,
              amountMilliunits = it.amountMilliunits,
              categoryId = it.categoryId,
              categoryName = it.categoryName,
            )
          }
      )

    val contextSummary = HistoricContextBuilder.renderPromptContext(historicContext)

    val firstTransaction = transactions.firstOrNull()
    val modelProbe =
      if (ynab.status != DiagnosticStatus.SUCCESS || firstTransaction == null || categories.isEmpty()) {
        DiagnosticCheck(
          name = "Model probe",
          status = DiagnosticStatus.SKIPPED,
          message = "Needs at least one YNAB transaction and category.",
        )
      } else {
        runCatching {
          val proposal =
            categorizerPort.suggest(
              input =
                CategorizationInput(
                  transactionId = firstTransaction.id,
                  date = firstTransaction.date,
                  payee = firstTransaction.payee ?: "(unknown)",
                  memo = firstTransaction.memo,
                  amountMilliunits = firstTransaction.amountMilliunits,
                ),
              categories = categories,
            )
          DiagnosticCheck(
            name = "Model probe",
            status = DiagnosticStatus.SUCCESS,
            message = "confidence=${proposal.confidence}; splits=${proposal.splits.render()}",
          )
        }.getOrElse {
          DiagnosticCheck(
            name = "Model probe",
            status = DiagnosticStatus.FAILURE,
            message = it.message ?: it::class.simpleName.orEmpty(),
          )
        }
      }

    return RunCoreDiagnosticsResult(
      ynab = ynab,
      splitwise = splitwise,
      contextSummary = contextSummary,
      modelProbe = modelProbe,
    )
  }

  private fun List<ProposedSplit>.render(): String =
    joinToString(separator = ", ") { "${it.categoryId}:${it.amountMilliunits}" }
}
