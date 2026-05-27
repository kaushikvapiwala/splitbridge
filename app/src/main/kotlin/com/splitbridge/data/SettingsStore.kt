package com.splitbridge.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.splitbridge.auth.OAuthProvider
import com.splitbridge.auth.PendingOAuth
import com.splitbridge.auth.StoredOAuthToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {
  private object Keys {
    val ynabToken = stringPreferencesKey("ynab_token")
    val ynabRefreshToken = stringPreferencesKey("ynab_refresh_token")
    val ynabTokenExpiresAt = longPreferencesKey("ynab_token_expires_at")
    val ynabOAuthClientId = stringPreferencesKey("ynab_oauth_client_id")
    val ynabOAuthClientSecret = stringPreferencesKey("ynab_oauth_client_secret")
    val ynabOAuthState = stringPreferencesKey("ynab_oauth_state")
    val ynabOAuthCodeVerifier = stringPreferencesKey("ynab_oauth_code_verifier")
    val ynabBudgetId = stringPreferencesKey("ynab_budget_id")
    val ynabCreditCardAccountId = stringPreferencesKey("ynab_credit_card_account_id")

    val splitwiseApiKey = stringPreferencesKey("splitwise_api_key")
    val splitwiseAccessToken = stringPreferencesKey("splitwise_access_token")
    val splitwiseRefreshToken = stringPreferencesKey("splitwise_refresh_token")
    val splitwiseTokenExpiresAt = longPreferencesKey("splitwise_token_expires_at")
    val splitwiseOAuthClientId = stringPreferencesKey("splitwise_oauth_client_id")
    val splitwiseOAuthClientSecret = stringPreferencesKey("splitwise_oauth_client_secret")
    val splitwiseOAuthState = stringPreferencesKey("splitwise_oauth_state")
    val splitwiseOAuthCodeVerifier = stringPreferencesKey("splitwise_oauth_code_verifier")
    val splitwiseGroupId = longPreferencesKey("splitwise_group_id")
    val splitwiseSpouseUserId = longPreferencesKey("splitwise_spouse_user_id")
    val autoCategorizeEnabled = booleanPreferencesKey("auto_categorize_enabled")
  }

  val ynabToken: Flow<String?> = context.dataStore.data.map { it[Keys.ynabToken] }
  val ynabRefreshToken: Flow<String?> = context.dataStore.data.map { it[Keys.ynabRefreshToken] }
  val ynabTokenExpiresAt: Flow<Long?> = context.dataStore.data.map { it[Keys.ynabTokenExpiresAt] }
  val ynabOAuthClientId: Flow<String?> = context.dataStore.data.map { it[Keys.ynabOAuthClientId] }
  val ynabOAuthClientSecret: Flow<String?> =
    context.dataStore.data.map { it[Keys.ynabOAuthClientSecret] }
  val ynabBudgetId: Flow<String?> = context.dataStore.data.map { it[Keys.ynabBudgetId] }
  val ynabCreditCardAccountId: Flow<String?> =
    context.dataStore.data.map { it[Keys.ynabCreditCardAccountId] }

  val splitwiseApiKey: Flow<String?> = context.dataStore.data.map { it[Keys.splitwiseApiKey] }
  val splitwiseAccessToken: Flow<String?> =
    context.dataStore.data.map { it[Keys.splitwiseAccessToken] }
  val splitwiseRefreshToken: Flow<String?> =
    context.dataStore.data.map { it[Keys.splitwiseRefreshToken] }
  val splitwiseTokenExpiresAt: Flow<Long?> =
    context.dataStore.data.map { it[Keys.splitwiseTokenExpiresAt] }
  val splitwiseOAuthClientId: Flow<String?> =
    context.dataStore.data.map { it[Keys.splitwiseOAuthClientId] }
  val splitwiseOAuthClientSecret: Flow<String?> =
    context.dataStore.data.map { it[Keys.splitwiseOAuthClientSecret] }
  val splitwiseGroupId: Flow<Long?> = context.dataStore.data.map { it[Keys.splitwiseGroupId] }
  val splitwiseSpouseUserId: Flow<Long?> =
    context.dataStore.data.map { it[Keys.splitwiseSpouseUserId] }
  val autoCategorizeEnabled: Flow<Boolean> =
    context.dataStore.data.map { it[Keys.autoCategorizeEnabled] ?: false }

  suspend fun setYnabToken(token: String) = context.dataStore.edit { it[Keys.ynabToken] = token }

  suspend fun setYnabOAuthClientId(id: String) =
    context.dataStore.edit { it[Keys.ynabOAuthClientId] = id }

  suspend fun setYnabOAuthClientSecret(secret: String) =
    context.dataStore.edit { it[Keys.ynabOAuthClientSecret] = secret }

  suspend fun setYnabBudgetId(id: String) = context.dataStore.edit { it[Keys.ynabBudgetId] = id }

  suspend fun setYnabCreditCardAccountId(id: String) =
    context.dataStore.edit { it[Keys.ynabCreditCardAccountId] = id }

  suspend fun setSplitwiseApiKey(key: String) =
    context.dataStore.edit { it[Keys.splitwiseApiKey] = key }

  suspend fun setSplitwiseOAuthClientId(id: String) =
    context.dataStore.edit { it[Keys.splitwiseOAuthClientId] = id }

  suspend fun setSplitwiseOAuthClientSecret(secret: String) =
    context.dataStore.edit { it[Keys.splitwiseOAuthClientSecret] = secret }

  suspend fun setSplitwiseGroupId(id: Long) = context.dataStore.edit { it[Keys.splitwiseGroupId] = id }

  suspend fun setSplitwiseSpouseUserId(id: Long) =
    context.dataStore.edit { it[Keys.splitwiseSpouseUserId] = id }

  suspend fun setAutoCategorizeEnabled(enabled: Boolean) =
    context.dataStore.edit { it[Keys.autoCategorizeEnabled] = enabled }

  suspend fun ynabOAuthClientId(): String = ynabOAuthClientId.first().orEmpty()

  suspend fun ynabOAuthClientSecret(): String? = ynabOAuthClientSecret.first()

  suspend fun splitwiseOAuthClientId(): String = splitwiseOAuthClientId.first().orEmpty()

  suspend fun splitwiseOAuthClientSecret(): String? = splitwiseOAuthClientSecret.first()

  suspend fun setPendingOAuth(provider: OAuthProvider, state: String, codeVerifier: String) {
    context.dataStore.edit {
      when (provider) {
        OAuthProvider.YNAB -> {
          it[Keys.ynabOAuthState] = state
          it[Keys.ynabOAuthCodeVerifier] = codeVerifier
        }

        OAuthProvider.SPLITWISE -> {
          it[Keys.splitwiseOAuthState] = state
          it[Keys.splitwiseOAuthCodeVerifier] = codeVerifier
        }
      }
    }
  }

  suspend fun pendingOAuth(provider: OAuthProvider): PendingOAuth? {
    val prefs = context.dataStore.data.first()
    val state: String?
    val verifier: String?
    when (provider) {
      OAuthProvider.YNAB -> {
        state = prefs[Keys.ynabOAuthState]
        verifier = prefs[Keys.ynabOAuthCodeVerifier]
      }

      OAuthProvider.SPLITWISE -> {
        state = prefs[Keys.splitwiseOAuthState]
        verifier = prefs[Keys.splitwiseOAuthCodeVerifier]
      }
    }
    return if (state.isNullOrBlank() || verifier.isNullOrBlank()) null else PendingOAuth(state, verifier)
  }

  suspend fun clearPendingOAuth(provider: OAuthProvider) {
    context.dataStore.edit {
      when (provider) {
        OAuthProvider.YNAB -> {
          it.remove(Keys.ynabOAuthState)
          it.remove(Keys.ynabOAuthCodeVerifier)
        }

        OAuthProvider.SPLITWISE -> {
          it.remove(Keys.splitwiseOAuthState)
          it.remove(Keys.splitwiseOAuthCodeVerifier)
        }
      }
    }
  }

  suspend fun getOAuthToken(provider: OAuthProvider): StoredOAuthToken? {
    val prefs = context.dataStore.data.first()
    return when (provider) {
      OAuthProvider.YNAB -> {
        val access = prefs[Keys.ynabToken] ?: return null
        StoredOAuthToken(
          accessToken = access,
          refreshToken = prefs[Keys.ynabRefreshToken],
          expiresAtEpochSeconds = prefs[Keys.ynabTokenExpiresAt]
        )
      }

      OAuthProvider.SPLITWISE -> {
        val access = prefs[Keys.splitwiseAccessToken] ?: return null
        StoredOAuthToken(
          accessToken = access,
          refreshToken = prefs[Keys.splitwiseRefreshToken],
          expiresAtEpochSeconds = prefs[Keys.splitwiseTokenExpiresAt]
        )
      }
    }
  }

  suspend fun setOAuthToken(provider: OAuthProvider, token: StoredOAuthToken) {
    context.dataStore.edit {
      when (provider) {
        OAuthProvider.YNAB -> {
          it[Keys.ynabToken] = token.accessToken
          token.refreshToken?.let { refresh -> it[Keys.ynabRefreshToken] = refresh }
          token.expiresAtEpochSeconds?.let { expiresAt -> it[Keys.ynabTokenExpiresAt] = expiresAt }
        }

        OAuthProvider.SPLITWISE -> {
          it[Keys.splitwiseAccessToken] = token.accessToken
          token.refreshToken?.let { refresh -> it[Keys.splitwiseRefreshToken] = refresh }
          token.expiresAtEpochSeconds?.let { expiresAt -> it[Keys.splitwiseTokenExpiresAt] = expiresAt }
        }
      }
    }
  }
}
