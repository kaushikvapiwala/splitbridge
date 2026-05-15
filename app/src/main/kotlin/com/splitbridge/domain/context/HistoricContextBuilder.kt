package com.splitbridge.domain.context

import kotlin.math.abs

object HistoricContextBuilder {
  fun merchantKey(payee: String?): String {
    if (payee.isNullOrBlank()) return "unknown"
    val beforeLocation = payee.substringBefore(" - ")
    return beforeLocation
      .lowercase()
      .replace(Regex("[#']"), "")
      .replace(Regex("\\b\\d+\\b"), "")
      .replace(Regex("[^a-z0-9 ]"), " ")
      .replace(Regex("\\s+"), " ")
      .trim()
      .ifBlank { "unknown" }
  }

  fun build(transactions: List<HistoricTransactionRef>): HistoricContext {
    val merchants =
      transactions
        .groupBy { merchantKey(it.payee) }
        .map { (key, rows) ->
          val categoryUsage =
            rows
              .filter { !it.categoryId.isNullOrBlank() && !it.categoryName.isNullOrBlank() }
              .groupBy { it.categoryId.orEmpty() to it.categoryName.orEmpty() }
              .map { (category, categoryRows) ->
                HistoricCategoryUsage(
                  categoryId = category.first,
                  categoryName = category.second,
                  count = categoryRows.size,
                  totalAbsMilliunits = categoryRows.sumOf { abs(it.amountMilliunits) },
                )
              }
              .sortedWith(compareByDescending<HistoricCategoryUsage> { it.count }.thenBy { it.categoryName })

          MerchantContext(
            merchantKey = key,
            transactionCount = rows.size,
            totalAbsMilliunits = rows.sumOf { abs(it.amountMilliunits) },
            lastSeenDate = rows.maxOf { it.date },
            examplePayees = rows.mapNotNull { it.payee }.distinct().take(3),
            categories = categoryUsage,
          )
        }
        .sortedWith(compareByDescending<MerchantContext> { it.transactionCount }.thenBy { it.merchantKey })

    return HistoricContext(merchants = merchants)
  }

  fun renderPromptContext(context: HistoricContext, merchantKey: String? = null, limit: Int = 8): String {
    val normalizedKey = merchantKey?.takeIf { it.isNotBlank() }
    val selected =
      if (normalizedKey == null) {
        context.merchants.take(limit)
      } else {
        context.merchants.filter { it.merchantKey == normalizedKey }.take(limit)
      }

    if (selected.isEmpty()) return "Historic merchant context: none"

    return buildString {
      appendLine("Historic merchant context:")
      selected.forEach { merchant ->
        appendLine("- Merchant: ${merchant.merchantKey}")
        appendLine("  Transactions: ${merchant.transactionCount}")
        appendLine("  Last seen: ${merchant.lastSeenDate}")
        appendLine("  Example payees: ${merchant.examplePayees.joinToString()}")
        appendLine("  Common categories:")
        merchant.categories.take(5).forEach { category ->
          appendLine("    - ${category.categoryName} (${category.count}x)")
        }
      }
    }.trim()
  }
}
