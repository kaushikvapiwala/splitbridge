package com.splitbridge.data.splitwise

import com.splitbridge.data.SettingsStore
import kotlinx.coroutines.flow.first

class SplitwiseRepository(private val api: SplitwiseApi, private val settings: SettingsStore) {
  private suspend fun authHeader(): String {
    val apiKey = settings.splitwiseApiKey.first().orEmpty()
    // Splitwise v3.0 supports ApiKeyAuth in the OpenAPI docs; this is a scaffold.
    return "Bearer $apiKey"
  }

  suspend fun currentUser(): SplitwiseUser? = api.currentUser(authHeader()).data?.user

  suspend fun createHalfSplitExpense(total: String, description: String, details: String?): SplitwiseExpense? {
    val groupId = settings.splitwiseGroupId.first() ?: return null
    val spouseId = settings.splitwiseSpouseUserId.first() ?: return null

    val me = currentUser() ?: return null

    val totalDouble = total.toDoubleOrNull() ?: return null
    val half = (totalDouble / 2.0)
    val halfStr = "%.2f".format(half)
    val totalStr = "%.2f".format(totalDouble)

    val resp =
      api.createExpense(
        auth = authHeader(),
        cost = totalStr,
        description = description,
        details = details,
        groupId = groupId,
        currencyCode = "USD",
        payerUserId = me.id,
        payerPaidShare = totalStr,
        payerOwedShare = halfStr,
        otherUserId = spouseId,
        otherPaidShare = "0.00",
        otherOwedShare = halfStr,
      )

    val errors = resp.errors?.base
    if (!errors.isNullOrEmpty()) return null

    return resp.expense ?: resp.expenses?.firstOrNull()
  }
}

