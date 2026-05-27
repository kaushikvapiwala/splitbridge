package com.splitbridge.ml

import com.splitbridge.core.AppJson
import com.splitbridge.data.ynab.YnabCategory
import com.splitbridge.domain.SplitSuggestion
import kotlinx.serialization.json.decodeFromJsonElement

object JsonSplitSuggestionParser {
  fun parse(
    raw: String,
    transactionAmountMilliunits: Long,
    categories: List<YnabCategory>,
  ): SplitSuggestion {
    com.splitbridge.core.AppLog.d("JsonSplitSuggestionParser", "Parsing raw output: $raw")
    val json = try {
        stripMarkdownFence(raw)
    } catch (e: Exception) {
        com.splitbridge.core.AppLog.e("JsonSplitSuggestionParser", "Fence stripping failed", e)
        raw
    }

    val suggestion = try {
      AppJson.decodeFromJsonElement<SplitSuggestion>(
        AppJson.parseToJsonElement(json)
      )
    } catch (e: Exception) {
      com.splitbridge.core.AppLog.e("JsonSplitSuggestionParser", "JSON decoding failed for: $json", e)
      return SplitSuggestion(
          confidence = 0.0,
          splits = emptyList(),
          question = "AI returned invalid JSON: ${e.message}"
      )
    }
    com.splitbridge.core.AppLog.d("JsonSplitSuggestionParser", "Decoded suggestion: $suggestion")

    val knownCategoryIds = categories.map { it.id }.toSet()
    val unknown = suggestion.splits.map { it.categoryId }.firstOrNull { it !in knownCategoryIds }
    if (unknown != null) {
      com.splitbridge.core.AppLog.e("JsonSplitSuggestionParser", "Model returned unknown category: $unknown")
      return SplitSuggestion(
        confidence = 0.0,
        splits = emptyList(),
        question = "Model returned unknown category: $unknown",
      )
    }

    val sum = suggestion.splits.sumOf { it.amountMilliunits }
    if (sum != transactionAmountMilliunits) {
      com.splitbridge.core.AppLog.e("JsonSplitSuggestionParser", "Sum mismatch: $sum vs $transactionAmountMilliunits")
      // Don't throw, just return low confidence
      return suggestion.copy(confidence = 0.1, question = "Amount mismatch in AI suggestion.")
    }

    require(suggestion.confidence in 0.0..1.0) {
      "Model confidence ${suggestion.confidence} must be between 0.0 and 1.0"
    }

    // NEW: Handle alternatives
    val validAlternatives = suggestion.alternatives.filter { it.categoryId in knownCategoryIds }

    return suggestion.copy(alternatives = validAlternatives)
  }

  private fun stripMarkdownFence(raw: String): String {
    val trimmed = raw.trim()
    if (!trimmed.startsWith("```")) return trimmed
    return trimmed
      .lineSequence()
      .toList()
      .drop(1)
      .dropLastWhile { it.trim().startsWith("```") }
      .joinToString("\n")
      .trim()
  }
}
