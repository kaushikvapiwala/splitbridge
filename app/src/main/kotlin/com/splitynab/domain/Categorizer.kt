package com.splitynab.domain

import com.splitynab.data.ynab.YnabCategory

interface Categorizer {
  suspend fun suggest(
    context: TransactionContext,
    categories: List<YnabCategory>,
  ): SplitSuggestion
}

