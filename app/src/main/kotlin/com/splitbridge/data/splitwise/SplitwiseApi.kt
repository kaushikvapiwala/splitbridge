package com.splitbridge.data.splitwise

import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

interface SplitwiseApi {
  @GET("get_current_user")
  suspend fun currentUser(@Header("Authorization") auth: String): SplitwiseResponse<SplitwiseUserData>

  @FormUrlEncoded
  @POST("create_expense")
  suspend fun createExpense(
    @Header("Authorization") auth: String,
    @Field("cost") cost: String,
    @Field("description") description: String,
    @Field("details") details: String?,
    @Field("group_id") groupId: Long,
    @Field("currency_code") currencyCode: String?,
    @Field("users__0__user_id") payerUserId: Long,
    @Field("users__0__paid_share") payerPaidShare: String,
    @Field("users__0__owed_share") payerOwedShare: String,
    @Field("users__1__user_id") otherUserId: Long,
    @Field("users__1__paid_share") otherPaidShare: String,
    @Field("users__1__owed_share") otherOwedShare: String,
  ): SplitwiseCreateExpenseResponse

  @GET("get_expenses")
  suspend fun listExpenses(
    @Header("Authorization") auth: String,
    @Query("limit") limit: Int,
  ): SplitwiseResponse<SplitwiseExpensesData>

  @GET("get_groups")
  suspend fun listGroups(
    @Header("Authorization") auth: String,
  ): SplitwiseGroupsData
}

