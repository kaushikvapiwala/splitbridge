package com.splitbridge.ml

import com.splitbridge.data.TrainingExampleEntity
import com.splitbridge.data.ynab.YnabCategory
import com.splitbridge.domain.TransactionContext

object PromptTemplates {
  fun buildSuggestionPrompt(
    tx: TransactionContext,
    categories: List<YnabCategory>,
    examples: List<TrainingExampleEntity>,
  ): String {
    val categoryList = categories.take(120).joinToString("\n") { "- ${it.id}: ${it.name}" }
    val exampleText =
      if (examples.isEmpty()) {
        "(none)"
      } else {
        examples.joinToString("\n") {
          "- payee=${it.payee} memo=${it.memo ?: ""} amountMilliunits=${it.amountMilliunits} splits=${it.jsonSplits}"
        }
      }

    return """
You are helping categorize a YNAB credit-card transaction by splitting it into YNAB categories.

Return ONLY valid JSON, with this schema:
{
  "confidence": number,  // 0.0 to 1.0. Set > 0.8 only if you are certain.
  "splits": [ { "categoryId": string, "amountMilliunits": integer } ],
  "alternatives": [ { "categoryId": string, "reason": string } ], // Up to 3 other likely categories
  "question": string|null
}

IMPORTANT: Even if confidence is high, ALWAYS provide 2-3 likely alternative categories in the "alternatives" array.

Constraints:
- The sum of all "amountMilliunits" must equal ${tx.amountMilliunits}.
- Use only categoryId values from the provided category list.
- If you are not confident, set confidence < 0.6 and set "question".

Transaction:
- id: ${tx.transactionId}
- date: ${tx.date}
- payee: ${tx.payee}
- memo: ${tx.memo ?: ""}
- amountMilliunits: ${tx.amountMilliunits}

Known categories (id: name):
$categoryList

Recent user-approved examples for this payee:
$exampleText
""".trim()
  }
}

