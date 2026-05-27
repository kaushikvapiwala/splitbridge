package com.splitbridge.auth

import android.net.Uri
import com.splitbridge.data.SettingsStore

class OAuthManager(
  private val settingsStore: SettingsStore,
  private val tokenApi: OAuthTokenApi,
  private val configResolver: OAuthProviderConfigResolver,
  private val clock: () -> Long = { System.currentTimeMillis() / 1000L },
) {
  suspend fun authorizationUri(provider: OAuthProvider): Uri {
    val config = configResolver.resolve(provider = provider, legacy = settingsStore.legacyOAuthCredentials(provider))
    val pkce = Pkce.create()
    val state = Pkce.randomState()
    settingsStore.setPendingOAuth(provider, state, pkce.verifier)

    val request =
      OAuthAuthorizationRequest(
        provider = provider,
        state = state,
        codeVerifier = pkce.verifier,
        codeChallenge = pkce.challenge,
      )
    return Uri.parse(config.authorizationUri(request))
  }

  suspend fun handleRedirect(uri: Uri): Boolean {
    val provider = uri.providerFromRedirect() ?: return false
    val code = uri.getQueryParameter("code") ?: return false
    val returnedState = uri.getQueryParameter("state") ?: return false
    val pending = settingsStore.pendingOAuth(provider)
    if (pending?.state != returnedState) return false

    val config = configResolver.resolve(provider = provider, legacy = settingsStore.legacyOAuthCredentials(provider))
    val response =
      tokenApi.exchangeAuthorizationCode(
        url = config.tokenEndpoint,
        code = code,
        redirectUri = config.redirectUri,
        clientId = config.clientId,
        clientSecret = config.clientSecret?.takeIf { it.isNotBlank() },
        codeVerifier = pending.codeVerifier.takeIf { provider == OAuthProvider.YNAB },
      )

    val token = response.toStoredToken(issuedAtEpochSeconds = clock())
    settingsStore.setOAuthToken(provider, token)
    settingsStore.clearPendingOAuth(provider)
    return true
  }

  suspend fun getValidAccessToken(provider: OAuthProvider): String? {
    val stored = settingsStore.getOAuthToken(provider) ?: return null
    if (!stored.isExpired(clock())) {
      return stored.accessToken
    }

    val refreshToken = stored.refreshToken ?: return null
    com.splitbridge.core.AppLog.d("OAuthManager", "Refreshing access token for ${provider.id}")

    return try {
      val config = configResolver.resolve(provider = provider, legacy = settingsStore.legacyOAuthCredentials(provider))
      val response =
        tokenApi.refreshAccessToken(
          url = config.tokenEndpoint,
          refreshToken = refreshToken,
          clientId = config.clientId,
          clientSecret = config.clientSecret?.takeIf { it.isNotBlank() },
        )
      val newToken = response.toStoredToken(issuedAtEpochSeconds = clock())
      settingsStore.setOAuthToken(provider, newToken)
      newToken.accessToken
    } catch (e: Exception) {
      com.splitbridge.core.AppLog.e("OAuthManager", "Failed to refresh token for ${provider.id}", e)
      null
    }
  }
}

data class PendingOAuth(
  val state: String,
  val codeVerifier: String,
)

private suspend fun SettingsStore.legacyOAuthCredentials(provider: OAuthProvider): LegacyOAuthCredentials? =
  when (provider) {
    OAuthProvider.YNAB ->
      LegacyOAuthCredentials(
        clientId = ynabOAuthClientId(),
        clientSecret = ynabOAuthClientSecret(),
      )

    OAuthProvider.SPLITWISE ->
      LegacyOAuthCredentials(
        clientId = splitwiseOAuthClientId(),
        clientSecret = splitwiseOAuthClientSecret(),
      )
  }

private fun Uri.providerFromRedirect(): OAuthProvider? {
  if (scheme != "splitbridge" || host != "oauth") return null
  return when (lastPathSegment) {
    OAuthProvider.YNAB.id -> OAuthProvider.YNAB
    OAuthProvider.SPLITWISE.id -> OAuthProvider.SPLITWISE
    else -> null
  }
}
