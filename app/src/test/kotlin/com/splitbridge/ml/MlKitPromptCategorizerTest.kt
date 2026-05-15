package com.splitbridge.ml

import com.google.common.truth.Truth.assertThat
import com.splitbridge.data.TrainingExampleDao
import com.splitbridge.data.TrainingExampleEntity
import com.splitbridge.data.ynab.YnabCategory
import com.splitbridge.domain.TransactionContext
import kotlinx.coroutines.test.runTest
import org.junit.Test

class MlKitPromptCategorizerTest {
  @Test
  fun suggest_usesPromptClientJsonWhenAvailable() = runTest {
    val categorizer =
      MlKitPromptCategorizer(
        trainingDao = EmptyTrainingExampleDao,
        promptClient =
          FakePromptClient(
            response =
              """
              {"confidence":0.92,"splits":[{"categoryId":"cat-food","amountMilliunits":-1200}],"question":null}
              """.trimIndent()
          ),
      )

    val suggestion =
      categorizer.suggest(
        context =
          TransactionContext(
            transactionId = "txn-1",
            date = "2026-05-15",
            payee = "Cafe",
            memo = null,
            amountMilliunits = -1200,
          ),
        categories = listOf(YnabCategory(id = "cat-food", name = "Food")),
      )

    assertThat(suggestion.confidence).isEqualTo(0.92)
    assertThat(suggestion.splits.single().categoryId).isEqualTo("cat-food")
  }

  @Test
  fun suggest_fallsBackToHeuristicWhenPromptClientFails() = runTest {
    val categorizer =
      MlKitPromptCategorizer(
        trainingDao = EmptyTrainingExampleDao,
        promptClient = ThrowingPromptClient,
      )

    val suggestion =
      categorizer.suggest(
        context =
          TransactionContext(
            transactionId = "txn-1",
            date = "2026-05-15",
            payee = "Cafe",
            memo = null,
            amountMilliunits = -1200,
          ),
        categories = listOf(YnabCategory(id = "cat-general", name = "General")),
      )

    assertThat(suggestion.confidence).isLessThan(0.8)
    assertThat(suggestion.splits.single().categoryId).isEqualTo("cat-general")
    assertThat(suggestion.question).contains("Low confidence")
  }
}

private class FakePromptClient(private val response: String) : GemmaPromptClient {
  override suspend fun generate(prompt: String): String = response
}

private object ThrowingPromptClient : GemmaPromptClient {
  override suspend fun generate(prompt: String): String = error("model unavailable")
}

private object EmptyTrainingExampleDao : TrainingExampleDao {
  override suspend fun insert(example: TrainingExampleEntity) = Unit

  override suspend fun latestForPayee(payee: String, limit: Int): List<TrainingExampleEntity> = emptyList()
}
