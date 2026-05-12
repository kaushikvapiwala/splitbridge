package com.splitbridge.ml

import com.splitbridge.data.ynab.YnabCategory
import com.splitbridge.domain.Categorizer
import com.splitbridge.domain.SplitSuggestion
import com.splitbridge.domain.TransactionContext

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

