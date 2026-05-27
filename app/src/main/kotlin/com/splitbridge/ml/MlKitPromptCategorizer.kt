package com.splitbridge.ml

import android.content.Context
import com.splitbridge.core.AppJson
import com.splitbridge.data.TrainingExampleDao
import com.splitbridge.data.ynab.YnabCategory
import com.splitbridge.domain.Categorizer
import com.splitbridge.domain.SplitSuggestion
import com.splitbridge.domain.SuggestedSplit
import com.splitbridge.domain.TransactionContext
import com.splitbridge.domain.context.HistoricContextBuilder
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * On-device prompt categorizer. It tries the device Gemma-family prompt client first and falls back
 * to local approved examples or a low-confidence General category suggestion when unavailable.
 */
class MlKitPromptCategorizer(
  private val trainingDao: TrainingExampleDao,
  private val merchantContextDao: com.splitbridge.data.MerchantContextDao? = null,
  @Suppress("UNUSED_PARAMETER") private val context: Context? = null,
  private val promptClient: GemmaPromptClient? = context?.let { MlKitGemmaPromptClient() },
) : Categorizer {
  override suspend fun suggest(context: TransactionContext, categories: List<YnabCategory>): SplitSuggestion {
    val payee = context.payee.trim()
    com.splitbridge.core.AppLog.d("MlKitPromptCategorizer", "Suggesting for payee: $payee")

    val merchantKey = HistoricContextBuilder.merchantKey(payee)
    val merchantContext = merchantContextDao?.getByKey(merchantKey)
    com.splitbridge.core.AppLog.d("MlKitPromptCategorizer", "Found merchant context: $merchantContext")

    // If we have seen this merchant before in YNAB, just use that category immediately.
    // This bypasses the LLM's "uncertainty" and ensures the MVA feels snappy.
    if (merchantContext != null && !merchantContext.lastCategoryId.isNullOrBlank()) {
        val targetId = merchantContext.lastCategoryId
        val targetName = merchantContext.lastCategoryName

        // 1. Try exact ID match
        var matchedCategory = categories.find { it.id == targetId }

        // 2. Fallback: Try name match (in case of budget switch/ID change)
        if (matchedCategory == null && !targetName.isNullOrBlank() && !targetName.equals("Split", ignoreCase = true)) {
            matchedCategory = categories.find {
                it.name.equals(targetName, ignoreCase = true) ||
                it.name.contains(targetName, ignoreCase = true) ||
                targetName.contains(it.name, ignoreCase = true)
            }
            if (matchedCategory != null) {
                com.splitbridge.core.AppLog.d("MlKitPromptCategorizer", "HEURISTIC MATCH (Fuzzy Name): Found ${matchedCategory.name} for $targetName")
            }
        }

        if (matchedCategory != null) {
            com.splitbridge.core.AppLog.d("MlKitPromptCategorizer", "HEURISTIC MATCH: Using history for $merchantKey (${matchedCategory.name})")
            return SplitSuggestion(
                confidence = 1.0, // Force high confidence
                splits = listOf(SuggestedSplit(matchedCategory.id, context.amountMilliunits)),
                question = null
            )
        } else {
            com.splitbridge.core.AppLog.w("MlKitPromptCategorizer", "HEURISTIC MISS: Category '$targetName' ($targetId) not found or is 'Split'")
        }
    }

    // If the payee name contains a category name (or vice versa), use it immediately.
    // This is very reliable for things like "Coffee", "Grocery", "Gas".
    val keywordMatch = categories.find { cat ->
        val cleanCat = cat.name.lowercase().replace(Regex("[^a-z0-9 ]"), "").trim()
        val cleanPayee = payee.lowercase().replace(Regex("[^a-z0-9 ]"), "").trim()

        if (cleanCat.length < 3) return@find false

        val catWords = cleanCat.split(" ").filter { it.length >= 3 }
        val payeeWords = cleanPayee.split(" ").filter { it.length >= 3 }

        cleanPayee.contains(cleanCat) ||
        cleanCat.contains(cleanPayee) ||
        catWords.any { cw -> payeeWords.any { pw -> cw == pw } }
    }

    if (keywordMatch != null) {
        com.splitbridge.core.AppLog.d("MlKitPromptCategorizer", "KEYWORD MATCH: Found ${keywordMatch.name} for $payee")
        return SplitSuggestion(
            confidence = 0.85, // High confidence for keyword match
            splits = listOf(SuggestedSplit(keywordMatch.id, context.amountMilliunits)),
            alternatives = getGeneralAlternatives(categories, excludeId = keywordMatch.id),
            question = null
        )
    }

    val examples = if (payee.isNotEmpty()) trainingDao.latestForPayee(payee, limit = 3) else emptyList()
    com.splitbridge.core.AppLog.d("MlKitPromptCategorizer", "Found ${examples.size} local examples")

    val client = promptClient
    if (client != null) {
      com.splitbridge.core.AppLog.d("MlKitPromptCategorizer", "Calling LLM client (Gemma)...")
      try {
        // Prune categories to avoid prompt overflow.
        // We take the top 20 most likely ones (e.g. by history match, recent use, or keyword)
        // For now, let's just take top 25 to be safe but manageable.
        val prunedCategories = pruneCategories(categories, merchantContext)
        com.splitbridge.core.AppLog.d("MlKitPromptCategorizer", "Pruned categories from ${categories.size} to ${prunedCategories.size}")

        val prompt =
          PromptTemplates.buildSuggestionPrompt(
            tx = context,
            categories = prunedCategories,
            examples = examples,
          ).let {
              if (merchantContext != null) {
                  it + "\n\nHistoric context for this merchant:\n- Usual category: ${merchantContext.lastCategoryName}\n- Frequency: ${merchantContext.transactionCount} times" +
                       "\n\nIMPORTANT: Use this historic category if it matches your analysis. Highly confident in this history."
              } else it
          }
        com.splitbridge.core.AppLog.d("MlKitPromptCategorizer", "Generated Prompt Length: ${prompt.length}")
        val raw = withTimeoutOrNull(20000) { client.generate(prompt) }

        if (raw == null) {
            com.splitbridge.core.AppLog.e("MlKitPromptCategorizer", "LLM timed out after 20s")
            throw Exception("AI timed out")
        }

        com.splitbridge.core.AppLog.d("MlKitPromptCategorizer", "LLM Raw output received. Length: ${raw.length}")
        if (raw.isBlank()) {
            com.splitbridge.core.AppLog.w("MlKitPromptCategorizer", "LLM returned empty string!")
        } else {
            com.splitbridge.core.AppLog.d("MlKitPromptCategorizer", "LLM Raw output: $raw")
        }

        val parsed = JsonSplitSuggestionParser.parse(
          raw = raw,
          transactionAmountMilliunits = context.amountMilliunits,
          categories = categories,
        )
        com.splitbridge.core.AppLog.d("MlKitPromptCategorizer", "Parsed suggestion: confidence=${parsed.confidence}, alts=${parsed.alternatives.size}")
        return parsed
      } catch (e: Exception) {
          com.splitbridge.core.AppLog.e("MlKitPromptCategorizer", "LLM call or parse failed", e)
          // Fall through to heuristics
      }
    } else {
        com.splitbridge.core.AppLog.w("MlKitPromptCategorizer", "No promptClient available (Gemma might not be initialized)")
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

  private fun pruneCategories(
    categories: List<YnabCategory>,
    merchantContext: com.splitbridge.data.MerchantContextEntity?,
  ): List<YnabCategory> {
    if (categories.size <= 10) return categories

    val selected = mutableSetOf<YnabCategory>()

    // 1. Priority: Last used category for this merchant (if not Split)
    merchantContext?.lastCategoryId?.let { lastId ->
        if (merchantContext.lastCategoryName?.equals("Split", ignoreCase = true) == false) {
            categories.find { it.id == lastId }?.let { selected.add(it) }
        }
    }

    // 2. Priority: Common "Bucket" categories (heuristics)
    val keywords = listOf("Dining", "Food", "Grocery", "Household", "Personal", "Rent", "Utility", "Gas", "Auto", "Entertainment")
    categories.filter { cat -> keywords.any { cat.name.contains(it, ignoreCase = true) } }
        .take(5)
        .forEach { selected.add(it) }

    // 3. Fill remaining up to 10 with whatever is left
    if (selected.size < 10) {
        categories.filter { it !in selected }.take(10 - selected.size).forEach { selected.add(it) }
    }

    return selected.toList()
  }

  private fun getGeneralAlternatives(categories: List<YnabCategory>, excludeId: String): List<com.splitbridge.domain.AlternativeCategory> {
    val commonKeywords = listOf("Dining", "Grocery", "Household", "Personal", "Coffee", "General")
    return categories
        .filter { it.id != excludeId }
        .filter { cat -> commonKeywords.any { cat.name.contains(it, ignoreCase = true) } }
        .take(3)
        .map { com.splitbridge.domain.AlternativeCategory(categoryId = it.id, reason = "Commonly used category") }
  }
}
