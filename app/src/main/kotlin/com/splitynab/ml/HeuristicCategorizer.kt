package com.splitynab.ml

import com.splitynab.core.AppJson
import com.splitynab.data.TrainingExampleDao
import com.splitynab.data.ynab.YnabCategory
import com.splitynab.domain.Categorizer
import com.splitynab.domain.SplitSuggestion
import com.splitynab.domain.SuggestedSplit
import com.splitynab.domain.TransactionContext
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.parseToJsonElement

class HeuristicCategorizer(private val trainingDao: TrainingExampleDao) : Categorizer {
  override suspend fun suggest(context: TransactionContext, categories: List<YnabCategory>): SplitSuggestion {
    val payee = context.payee.trim()
    if (payee.isNotEmpty()) {
      val examples = trainingDao.latestForPayee(payee, limit = 1)
      val example = examples.firstOrNull()
      if (example != null) {
        val splits =
          AppJson
            .decodeFromJsonElement<List<SuggestedSplit>>(
              AppJson.parseToJsonElement(example.jsonSplits)
            )
        return SplitSuggestion(confidence = 0.65, splits = splits)
      }
    }

    // Fallback: single split to a “best guess” bucket if present, else empty requiring review.
    val defaultCategory = categories.firstOrNull { it.name.contains("General", ignoreCase = true) }
    return if (defaultCategory != null) {
      SplitSuggestion(
        confidence = 0.25,
        splits = listOf(SuggestedSplit(defaultCategory.id, context.amountMilliunits)),
        question = "Confirm category split (low confidence).",
      )
    } else {
      SplitSuggestion(
        confidence = 0.0,
        splits = emptyList(),
        question = "Pick categories to split this transaction.",
      )
    }
  }
}

