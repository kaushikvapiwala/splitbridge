package com.splitbridge.data.ynab

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable data class YnabResponse<T>(val data: T)

@Serializable data class YnabBudgets(val budgets: List<YnabBudget>)

@Serializable data class YnabBudget(val id: String, val name: String)

@Serializable data class YnabCategories(val category_groups: List<YnabCategoryGroup>)

@Serializable
data class YnabCategoryGroup(
  val id: String,
  val name: String,
  val categories: List<YnabCategory>,
)

@Serializable
data class YnabCategory(
  val id: String,
  val name: String,
  val hidden: Boolean = false,
  val deleted: Boolean = false,
)

@Serializable data class YnabTransactions(val transactions: List<YnabTransaction>)

@Serializable
data class YnabTransaction(
  val id: String,
  val date: String,
  val amount: Long,
  val memo: String? = null,
  @SerialName("payee_name") val payeeName: String? = null,
  @SerialName("category_id") val categoryId: String? = null,
  @SerialName("category_name") val categoryName: String? = null,
  @SerialName("account_id") val accountId: String,
  @SerialName("cleared") val cleared: String? = null,
  @SerialName("approved") val approved: Boolean? = null,
)

@Serializable
data class YnabUpdateTransactionWrapper(
  val transaction: YnabSaveTransaction
)

@Serializable
data class YnabSaveTransaction(
  @SerialName("category_id") val categoryId: String? = null,
  val memo: String? = null,
  val approved: Boolean? = null,
  val cleared: String? = null,
  @SerialName("subtransactions") val subtransactions: List<YnabSubtransaction>? = null,
)

@Serializable
data class YnabSubtransaction(
  @SerialName("amount") val amount: Long,
  @SerialName("category_id") val categoryId: String? = null,
  val memo: String? = null,
)

@Serializable
data class YnabTransactionWrapper(
  val transaction: YnabTransaction
)
