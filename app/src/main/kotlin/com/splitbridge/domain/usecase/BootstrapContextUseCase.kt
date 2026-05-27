package com.splitbridge.domain.usecase

import com.splitbridge.data.MerchantContextDao
import com.splitbridge.data.MerchantContextEntity
import com.splitbridge.domain.context.HistoricContextBuilder
import com.splitbridge.domain.port.YnabPort
import java.time.LocalDate

class BootstrapContextUseCase(
  private val ynabPort: YnabPort,
  private val merchantContextDao: MerchantContextDao,
) {
  suspend operator fun invoke(budgetId: String) {
    // 1. Fetch last 6 months of transactions
    val sinceDate = LocalDate.now().minusMonths(6).toString()
    val transactions = ynabPort.listRecentCreditCardTransactions(budgetId, sinceDate)

    // 2. Group by merchant and summarize
    val merchantSummaries = transactions
      .filter { it.approved } // Only learn from approved past decisions
      .groupBy { HistoricContextBuilder.merchantKey(it.payee) }
      .map { (key, rows) ->
        val mostFrequentCategory = rows
          .groupBy { it.categoryId to it.categoryName }
          .maxByOrNull { it.value.size }
        
        MerchantContextEntity(
          merchantKey = key,
          transactionCount = rows.size,
          lastCategoryId = mostFrequentCategory?.key?.first,
          lastCategoryName = mostFrequentCategory?.key?.second,
          lastSeenDate = rows.maxOf { it.date },
          totalAbsMilliunits = rows.sumOf { Math.abs(it.amountMilliunits) }
        )
      }

    // 3. Save to database
    merchantContextDao.insertAll(merchantSummaries)
    
    // 4. Prune to keep it light
    merchantContextDao.pruneByUsage()
  }
}
