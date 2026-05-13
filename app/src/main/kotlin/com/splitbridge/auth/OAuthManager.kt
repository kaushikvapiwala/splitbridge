package com.splitbridge.auth

import android.net.Uri
import com.splitbridge.data.SettingsStore

class OAuthManager(
  private val settingsStore: SettingsStore,
  private val tokenApi: OAuthTokenApi,
  private val clock: () -> Long = { System.currentTimeMillis() / 1000L },
) {
  suspend fun authorizationUri(provider: OAuthProvider): Uri {
    val config = settingsStore.oauthConfig(provider)
    require(config.clientId.isNotBlank()) { "${provider.id} OAuth client ID is required." }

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

    val config = settingsStore.oauthConfig(provider)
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
}

data class PendingOAuth(
  val state: String,
  val codeVerifier: String,
)

private suspend fun SettingsStore.oauthConfig(provider: OAuthProvider): OAuthProviderConfig =
  when (provider) {
    OAuthProvider.YNAB ->
      OAuthProviderConfig.ynab(
        clientId = ynabOAuthClientId(),
        clientSecret = ynabOAuthClientSecret(),
        redirectUri = "splitbridge://oauth/ynab",
      )

    OAuthProvider.SPLITWISE ->
      OAuthProviderConfig.splitwise(
        clientId = splitwiseOAuthClientId(),
        clientSecret = splitwiseOAuthClientSecret(),
        redirectUri = "splitbridge://oauth/splitwise",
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
