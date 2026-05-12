package com.splitbridge.ml

import android.content.Context
import com.splitbridge.core.AppJson
import com.splitbridge.data.TrainingExampleDao
import com.splitbridge.data.ynab.YnabCategory
import com.splitbridge.domain.Categorizer
import com.splitbridge.domain.SplitSuggestion
import com.splitbridge.domain.SuggestedSplit
import com.splitbridge.domain.TransactionContext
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
