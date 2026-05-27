package com.splitbridge.data.splitwise

import com.splitbridge.auth.OAuthManager
import com.splitbridge.auth.OAuthProvider
import com.splitbridge.data.SettingsStore
import kotlinx.coroutines.flow.first

class SplitwiseRepository(
  private val api: SplitwiseApi,
  private val settings: SettingsStore,
  private val oauthManager: OAuthManager
) {
  private suspend fun authHeader(): String {
    val token = oauthManager.getValidAccessToken(OAuthProvider.SPLITWISE)
      ?: settings.splitwiseAccessToken.first()
      ?: settings.splitwiseApiKey.first().orEmpty()
    return "Bearer $token"
  }

  suspend fun currentUser(): SplitwiseUser? = api.currentUser(authHeader()).data?.user

  suspend fun listGroups(): List<SplitwiseGroup> {
    val resp = api.listGroups(authHeader())
    com.splitbridge.core.AppLog.d("SplitwiseRepository", "Raw groups response: $resp")
    return resp.groups
  }

  suspend fun createSimpleExpense(
    groupId: Long,
    cost: String,
    description: String,
    otherUserId: Long,
    ratio: Float, // My share ratio (0.5 for 50/50)
  ): SplitwiseExpense? {
    val me = currentUser() ?: return null
    val totalDouble = cost.toDoubleOrNull() ?: return null
    val myOwed = totalDouble * ratio
    val otherOwed = totalDouble - myOwed

    val totalStr = "%.2f".format(totalDouble)
    val myOwedStr = "%.2f".format(myOwed)
    val otherOwedStr = "%.2f".format(otherOwed)

    val resp = api.createExpense(
      auth = authHeader(),
      cost = totalStr,
      description = description,
      details = "Sync via SplitBridge",
      groupId = groupId,
      currencyCode = "USD",
      payerUserId = me.id,
      payerPaidShare = totalStr,
      payerOwedShare = myOwedStr,
      otherUserId = otherUserId,
      otherPaidShare = "0.00",
      otherOwedShare = otherOwedStr,
    )
    return resp.expense ?: resp.expenses?.firstOrNull()
  }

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
