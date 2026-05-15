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
    val json = stripMarkdownFence(raw)
    val suggestion =
      AppJson.decodeFromJsonElement<SplitSuggestion>(
        AppJson.parseToJsonElement(json)
      )

    val knownCategoryIds = categories.map { it.id }.toSet()
    val unknown = suggestion.splits.map { it.categoryId }.firstOrNull { it !in knownCategoryIds }
    require(unknown == null) { "Model returned unknown category: $unknown" }

    val sum = suggestion.splits.sumOf { it.amountMilliunits }
    require(sum == transactionAmountMilliunits) {
      "Model split sum $sum does not match transaction amount $transactionAmountMilliunits"
    }

    require(suggestion.confidence in 0.0..1.0) {
      "Model confidence ${suggestion.confidence} must be between 0.0 and 1.0"
    }

    return suggestion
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
