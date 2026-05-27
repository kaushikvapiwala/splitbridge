package com.splitbridge.adapters.ml

import com.splitbridge.data.ynab.YnabCategory
import com.splitbridge.domain.Categorizer
import com.splitbridge.domain.TransactionContext
import com.splitbridge.domain.model.ProposedSplit
import com.splitbridge.domain.model.SplitProposal
import com.splitbridge.domain.model.AlternativeCategoryProposal
import com.splitbridge.domain.port.CategorizationInput
import com.splitbridge.domain.port.CategorizerPort
import com.splitbridge.domain.port.CategoryRef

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
      alternatives =
        suggestion.alternatives.map {
          AlternativeCategoryProposal(categoryId = it.categoryId, reason = it.reason)
        },
      question = suggestion.question,
    )
  }
}
