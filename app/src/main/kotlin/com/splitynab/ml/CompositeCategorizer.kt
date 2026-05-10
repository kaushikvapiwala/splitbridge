package com.splitynab.ml

import com.splitynab.data.ynab.YnabCategory
import com.splitynab.domain.Categorizer
import com.splitynab.domain.SplitSuggestion
import com.splitynab.domain.TransactionContext

class CompositeCategorizer(
  private val primary: Categorizer,
  private val fallback: Categorizer,
) : Categorizer {
  override suspend fun suggest(context: TransactionContext, categories: List<YnabCategory>): SplitSuggestion {
    return try {
      primary.suggest(context, categories)
    } catch (_: Throwable) {
      fallback.suggest(context, categories)
    }
  }
}

