package com.splitbridge.data.ynab

import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

interface YnabApi {
  @GET("budgets")
  suspend fun getBudgets(@Header("Authorization") auth: String): YnabResponse<YnabBudgets>

  @GET("budgets/{budgetId}/categories")
  suspend fun getCategories(
    @Header("Authorization") auth: String,
    @Path("budgetId") budgetId: String,
  ): YnabResponse<YnabCategories>

  @GET("budgets/{budgetId}/transactions")
  suspend fun getTransactions(
    @Header("Authorization") auth: String,
    @Path("budgetId") budgetId: String,
    @Query("since_date") sinceDate: String?,
    @Query("account_id") accountId: String?,
  ): YnabResponse<YnabTransactions>
}

