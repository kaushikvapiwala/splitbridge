package com.splitbridge.ml

import com.splitbridge.core.AppJson
import com.splitbridge.data.TrainingExampleDao
import com.splitbridge.data.ynab.YnabCategory
import com.splitbridge.domain.Categorizer
import com.splitbridge.domain.SplitSuggestion
import com.splitbridge.domain.SuggestedSplit
import com.splitbridge.domain.TransactionContext
import kotlinx.serialization.json.decodeFromJsonElement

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
        return SplitSuggestion(confidence = 0.85, splits = splits)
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
