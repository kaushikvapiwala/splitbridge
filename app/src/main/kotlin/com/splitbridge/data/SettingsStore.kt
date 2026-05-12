package com.splitbridge.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {
  private object Keys {
    val ynabToken = stringPreferencesKey("ynab_token")
    val ynabBudgetId = stringPreferencesKey("ynab_budget_id")
    val ynabCreditCardAccountId = stringPreferencesKey("ynab_credit_card_account_id")

    val splitwiseApiKey = stringPreferencesKey("splitwise_api_key")
    val splitwiseGroupId = longPreferencesKey("splitwise_group_id")
    val splitwiseSpouseUserId = longPreferencesKey("splitwise_spouse_user_id")
  }

  val ynabToken: Flow<String?> = context.dataStore.data.map { it[Keys.ynabToken] }
  val ynabBudgetId: Flow<String?> = context.dataStore.data.map { it[Keys.ynabBudgetId] }
  val ynabCreditCardAccountId: Flow<String?> =
    context.dataStore.data.map { it[Keys.ynabCreditCardAccountId] }

  val splitwiseApiKey: Flow<String?> = context.dataStore.data.map { it[Keys.splitwiseApiKey] }
  val splitwiseGroupId: Flow<Long?> = context.dataStore.data.map { it[Keys.splitwiseGroupId] }
  val splitwiseSpouseUserId: Flow<Long?> =
    context.dataStore.data.map { it[Keys.splitwiseSpouseUserId] }

  suspend fun setYnabToken(token: String) = context.dataStore.edit { it[Keys.ynabToken] = token }

  suspend fun setYnabBudgetId(id: String) = context.dataStore.edit { it[Keys.ynabBudgetId] = id }

  suspend fun setYnabCreditCardAccountId(id: String) =
    context.dataStore.edit { it[Keys.ynabCreditCardAccountId] = id }

  suspend fun setSplitwiseApiKey(key: String) =
    context.dataStore.edit { it[Keys.splitwiseApiKey] = key }

  suspend fun setSplitwiseGroupId(id: Long) = context.dataStore.edit { it[Keys.splitwiseGroupId] = id }

  suspend fun setSplitwiseSpouseUserId(id: Long) =
    context.dataStore.edit { it[Keys.splitwiseSpouseUserId] = id }
}

