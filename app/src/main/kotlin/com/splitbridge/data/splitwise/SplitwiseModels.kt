package com.splitbridge.data.splitwise

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable data class SplitwiseResponse<T>(val errors: SplitwiseErrors? = null, val data: T? = null)

@Serializable data class SplitwiseErrors(val base: List<String>? = null)

@Serializable data class SplitwiseUserData(@SerialName("user") val user: SplitwiseUser)

@Serializable data class SplitwiseUser(val id: Long, val email: String? = null, val first_name: String? = null)

@Serializable data class SplitwiseExpensesData(@SerialName("expenses") val expenses: List<SplitwiseExpense>)

@Serializable data class SplitwiseGroupsData(@SerialName("groups") val groups: List<SplitwiseGroup>)

@Serializable
data class SplitwiseGroup(
  val id: Long,
  val name: String,
  val members: List<SplitwiseUser>? = null,
)

@Serializable
data class SplitwiseExpense(
  val id: Long,
  val cost: String,
  val description: String,
  val date: String? = null,
)

@Serializable
data class SplitwiseCreateExpenseResponse(
  val errors: SplitwiseErrors? = null,
  @SerialName("expenses") val expenses: List<SplitwiseExpense>? = null,
  @SerialName("expense") val expense: SplitwiseExpense? = null,
)

