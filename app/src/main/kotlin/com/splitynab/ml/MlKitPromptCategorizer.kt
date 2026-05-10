package com.splitynab.ml

import android.content.Context
import com.google.mlkit.genai.prompt.DownloadStatus
import com.google.mlkit.genai.prompt.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.Prompt
import com.splitynab.core.AppJson
import com.splitynab.data.TrainingExampleDao
import com.splitynab.data.ynab.YnabCategory
import com.splitynab.domain.Categorizer
import com.splitynab.domain.SplitSuggestion
import com.splitynab.domain.SuggestedSplit
import com.splitynab.domain.TransactionContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.parseToJsonElement

class MlKitPromptCategorizer(
  private val context: Context,
  private val trainingDao: TrainingExampleDao,
) : Categorizer {
  override suspend fun suggest(context: TransactionContext, categories: List<YnabCategory>): SplitSuggestion =
    withContext(Dispatchers.Default) {
      val model = Generation.getClient()

      when (model.checkStatus()) {
        FeatureStatus.UNAVAILABLE ->
          return@withContext SplitSuggestion(
            confidence = 0.0,
            splits = emptyList(),
            question = "On-device model unavailable on this device. Use manual review.",
          )
        FeatureStatus.DOWNLOADABLE -> {
          // Download is async; do a best-effort attempt once.
          val status = model.download().first()
          if (status != DownloadStatus.DownloadCompleted) {
            return@withContext SplitSuggestion(
              confidence = 0.0,
              splits = emptyList(),
              question = "On-device model download in progress. Try again soon.",
            )
          }
        }
        FeatureStatus.AVAILABLE -> Unit
      }

      val payeeExamples = trainingDao.latestForPayee(context.payee, limit = 3)

      val promptText = PromptTemplates.buildSuggestionPrompt(context, categories, payeeExamples)
      val prompt = Prompt.Builder().addText(promptText).build()
      val raw = model.generateContent(prompt).text ?: ""

      parseSuggestion(raw, context.amountMilliunits)
    }

  private fun parseSuggestion(raw: String, amountMilliunits: Long): SplitSuggestion {
    // Expect JSON object:
    // { "confidence": 0.0-1.0, "splits":[{"categoryId":"...","amountMilliunits":123}], "question":"..." }
    val jsonText = raw.substringAfter("```json", raw).substringAfter('{', raw).let { "{" + it }
      .substringBeforeLast('}', missingDelimiterValue = raw) + "}"

    return try {
      val root = AppJson.parseToJsonElement(jsonText).jsonObject
      val confidence = root["confidence"]?.jsonPrimitive?.doubleOrNull ?: 0.5
      val question = root["question"]?.jsonPrimitive?.contentOrNull
      val splitsJson = root["splits"] as? JsonArray ?: JsonArray(emptyList())
      val splits =
        splitsJson.mapNotNull { el ->
          val obj = (el as? JsonObject) ?: return@mapNotNull null
          val categoryId = obj["categoryId"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
          val amt = obj["amountMilliunits"]?.jsonPrimitive?.longOrNull
          if (amt == null) null else SuggestedSplit(categoryId, amt)
        }

      val normalized = normalizeSplits(splits, amountMilliunits)
      SplitSuggestion(confidence = confidence, splits = normalized, question = question)
    } catch (_: Throwable) {
      SplitSuggestion(
        confidence = 0.2,
        splits = emptyList(),
        question = "Could not parse model output; please review manually.",
      )
    }
  }

  private fun normalizeSplits(splits: List<SuggestedSplit>, total: Long): List<SuggestedSplit> {
    if (splits.isEmpty()) return splits
    val sum = splits.sumOf { it.amountMilliunits }
    if (sum == total) return splits
    // If close, adjust the last split to make totals match.
    val delta = total - sum
    if (kotlin.math.abs(delta) <= 10L) {
      val last = splits.last()
      return splits.dropLast(1) + last.copy(amountMilliunits = last.amountMilliunits + delta)
    }
    return splits
  }

  private val JsonPrimitive.doubleOrNull: Double?
    get() = content.toDoubleOrNull()

  private val JsonPrimitive.longOrNull: Long?
    get() = content.toLongOrNull()
}

