package com.splitbridge.domain

import com.splitbridge.data.ynab.YnabCategory

interface Categorizer {
  suspend fun suggest(
    context: TransactionContext,
    categories: List<YnabCategory>,
  ): SplitSuggestion
}

