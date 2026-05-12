package com.splitynab.adapters.ml

import com.splitynab.data.ynab.YnabCategory
import com.splitynab.domain.Categorizer
import com.splitynab.domain.TransactionContext
import com.splitynab.domain.model.ProposedSplit
import com.splitynab.domain.model.SplitProposal
import com.splitynab.domain.port.CategorizationInput
import com.splitynab.domain.port.CategorizerPort
import com.splitynab.domain.port.CategoryRef

/**
 * Domain boundary adapter for categorization suggestions.
 *
 * Policy: perform model mapping only, with no retry/catch logic in this layer. Categorizer errors
 * are surfaced unchanged so use-cases can apply shared failure handling.
 */
class CategorizerPortAdapter(
  private val categorizer: Categorizer,
) : CategorizerPort {
  override suspend fun suggest(input: CategorizationInput, categories: List<CategoryRef>): SplitProposal {
    val suggestion =
      categorizer.suggest(
        context =
          TransactionContext(
            transactionId = input.transactionId,
            date = input.date,
            payee = input.payee,
            memo = input.memo,
            amountMilliunits = input.amountMilliunits,
          ),
        categories = categories.map { YnabCategory(id = it.id, name = it.name) },
      )

    return SplitProposal(
      confidence = suggestion.confidence,
      splits =
        suggestion.splits.map {
          ProposedSplit(categoryId = it.categoryId, amountMilliunits = it.amountMilliunits)
        },
      question = suggestion.question,
    )
  }
}
