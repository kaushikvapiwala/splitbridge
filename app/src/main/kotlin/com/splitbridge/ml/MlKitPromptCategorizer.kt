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
 * On-device prompt categorizer. It tries the device Gemma-family prompt client first and falls back
 * to local approved examples or a low-confidence General category suggestion when unavailable.
 */
class MlKitPromptCategorizer(
  private val trainingDao: TrainingExampleDao,
  @Suppress("UNUSED_PARAMETER") private val context: Context? = null,
  private val promptClient: GemmaPromptClient? = context?.let { MlKitGemmaPromptClient() },
) : Categorizer {
  override suspend fun suggest(context: TransactionContext, categories: List<YnabCategory>): SplitSuggestion {
    val payee = context.payee.trim()

    val examples = if (payee.isNotEmpty()) trainingDao.latestForPayee(payee, limit = 3) else emptyList()

    val client = promptClient
    if (client != null) {
      runCatching {
        val prompt =
          PromptTemplates.buildSuggestionPrompt(
            tx = context,
            categories = categories,
            examples = examples,
          )
        val raw = client.generate(prompt)
        JsonSplitSuggestionParser.parse(
          raw = raw,
          transactionAmountMilliunits = context.amountMilliunits,
          categories = categories,
        )
      }.getOrNull()?.let { return it }
    }

    if (payee.isNotEmpty()) {
      val example = examples.firstOrNull()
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
