package com.splitynab.ml

import android.content.Context
import com.splitynab.core.AppJson
import com.splitynab.data.TrainingExampleDao
import com.splitynab.data.ynab.YnabCategory
import com.splitynab.domain.Categorizer
import com.splitynab.domain.SplitSuggestion
import com.splitynab.domain.SuggestedSplit
import com.splitynab.domain.TransactionContext
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * Stable scaffold implementation that can be upgraded to AI Core later.
 * For now we keep behavior deterministic and local by reusing approved examples first.
 */
class MlKitPromptCategorizer(
  @Suppress("UNUSED_PARAMETER") private val context: Context,
  private val trainingDao: TrainingExampleDao,
) : Categorizer {
  override suspend fun suggest(context: TransactionContext, categories: List<YnabCategory>): SplitSuggestion {
    val payee = context.payee.trim()
    if (payee.isNotEmpty()) {
      val example = trainingDao.latestForPayee(payee, limit = 1).firstOrNull()
      if (example != null) {
        val splits =
          AppJson.decodeFromJsonElement<List<SuggestedSplit>>(AppJson.parseToJsonElement(example.jsonSplits))
        return SplitSuggestion(confidence = 0.7, splits = splits)
      }
    }

    val defaultCategory = categories.firstOrNull { it.name.contains("General", ignoreCase = true) }
    return if (defaultCategory != null) {
      SplitSuggestion(
        confidence = 0.35,
        splits = listOf(SuggestedSplit(defaultCategory.id, context.amountMilliunits)),
        question = "Low confidence suggestion. Please review before approval.",
      )
    } else {
      SplitSuggestion(
        confidence = 0.0,
        splits = emptyList(),
        question = "No confident match. Please choose categories.",
      )
    }
  }
}
