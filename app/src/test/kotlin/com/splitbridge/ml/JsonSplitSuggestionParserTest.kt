package com.splitbridge.ml

import com.google.common.truth.Truth.assertThat
import com.splitbridge.data.ynab.YnabCategory
import org.junit.Test

class JsonSplitSuggestionParserTest {
  private val categories =
    listOf(
      YnabCategory(id = "cat-food", name = "Food"),
      YnabCategory(id = "cat-household", name = "Household"),
    )

  @Test
  fun parse_acceptsValidModelJson() {
    val suggestion =
      JsonSplitSuggestionParser.parse(
        raw =
          """
          {"confidence":0.91,"splits":[{"categoryId":"cat-food","amountMilliunits":-1200}],"question":null}
          """.trimIndent(),
        transactionAmountMilliunits = -1200,
        categories = categories,
      )

    assertThat(suggestion.confidence).isEqualTo(0.91)
    assertThat(suggestion.splits.single().categoryId).isEqualTo("cat-food")
    assertThat(suggestion.question).isNull()
  }

  @Test
  fun parse_acceptsMarkdownWrappedJson() {
    val suggestion =
      JsonSplitSuggestionParser.parse(
        raw =
          """
          ```json
          {"confidence":0.8,"splits":[{"categoryId":"cat-food","amountMilliunits":-1200}],"question":null}
          ```
          """.trimIndent(),
        transactionAmountMilliunits = -1200,
        categories = categories,
      )

    assertThat(suggestion.confidence).isEqualTo(0.8)
  }

  @Test
  fun parse_rejectsUnknownCategory() {
    val thrown =
      runCatching {
        JsonSplitSuggestionParser.parse(
          raw =
            """
            {"confidence":0.9,"splits":[{"categoryId":"cat-unknown","amountMilliunits":-1200}],"question":null}
            """.trimIndent(),
          transactionAmountMilliunits = -1200,
          categories = categories,
        )
      }.exceptionOrNull()

    assertThat(thrown).isInstanceOf(IllegalArgumentException::class.java)
    assertThat(thrown).hasMessageThat().contains("unknown category")
  }

  @Test
  fun parse_rejectsAmountMismatch() {
    val thrown =
      runCatching {
        JsonSplitSuggestionParser.parse(
          raw =
            """
            {"confidence":0.9,"splits":[{"categoryId":"cat-food","amountMilliunits":-500}],"question":null}
            """.trimIndent(),
          transactionAmountMilliunits = -1200,
          categories = categories,
        )
      }.exceptionOrNull()

    assertThat(thrown).isInstanceOf(IllegalArgumentException::class.java)
    assertThat(thrown).hasMessageThat().contains("sum")
  }
}
