package com.splitbridge.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class OAuthProvider(val id: String) {
  YNAB("ynab"),
  SPLITWISE("splitwise"),
}

data class OAuthAuthorizationRequest(
  val provider: OAuthProvider,
  val state: String,
  val codeVerifier: String,
  val codeChallenge: String,
)

data class OAuthProviderConfig(
  val provider: OAuthProvider,
  val clientId: String,
  val clientSecret: String?,
  val redirectUri: String,
  val authorizationEndpoint: String,
  val tokenEndpoint: String,
  val scope: String? = null,
) {
  fun authorizationUri(request: OAuthAuthorizationRequest): String {
    val params =
      buildList {
        add("client_id" to clientId)
        add("redirect_uri" to redirectUri)
        add("response_type" to "code")
        add("state" to request.state)
        scope?.takeIf { it.isNotBlank() }?.let { add("scope" to it) }
        if (request.provider == OAuthProvider.YNAB) {
          add("code_challenge" to request.codeChallenge)
          add("code_challenge_method" to "S256")
        }
      }
    return "$authorizationEndpoint?${params.toFormBody()}"
  }

  companion object {
    fun ynab(
      clientId: String,
      redirectUri: String,
      clientSecret: String? = null,
    ): OAuthProviderConfig =
      OAuthProviderConfig(
        provider = OAuthProvider.YNAB,
        clientId = clientId,
        clientSecret = clientSecret,
        redirectUri = redirectUri,
        authorizationEndpoint = "https://app.ynab.com/oauth/authorize",
        tokenEndpoint = "https://api.ynab.com/oauth/token",
      )

    fun splitwise(
      clientId: String,
      redirectUri: String,
      clientSecret: String? = null,
    ): OAuthProviderConfig =
      OAuthProviderConfig(
        provider = OAuthProvider.SPLITWISE,
        clientId = clientId,
        clientSecret = clientSecret,
        redirectUri = redirectUri,
        authorizationEndpoint = "https://secure.splitwise.com/oauth/authorize",
        tokenEndpoint = "https://secure.splitwise.com/oauth/token",
      )
  }
}

@Serializable
data class OAuthTokenResponse(
  @SerialName("access_token") val accessToken: String,
  @SerialName("token_type") val tokenType: String? = null,
  @SerialName("expires_in") val expiresInSeconds: Long? = null,
  @SerialName("refresh_token") val refreshToken: String? = null,
) {
  fun toStoredToken(issuedAtEpochSeconds: Long): StoredOAuthToken =
    StoredOAuthToken(
      accessToken = accessToken,
      refreshToken = refreshToken,
      expiresAtEpochSeconds = expiresInSeconds?.let { issuedAtEpochSeconds + it },
    )
}

data class StoredOAuthToken(
  val accessToken: String,
  val refreshToken: String?,
  val expiresAtEpochSeconds: Long?,
) {
  fun isExpired(nowSeconds: Long): Boolean {
    if (expiresAtEpochSeconds == null) return false
    // Buffer of 60 seconds to be safe
    return nowSeconds >= (expiresAtEpochSeconds - 60)
  }
}

private fun List<Pair<String, String>>.toFormBody(): String =
  joinToString("&") { (key, value) -> "${key.urlEncode()}=${value.urlEncode()}" }

private fun String.urlEncode(): String = URLEncoder.encode(this, StandardCharsets.UTF_8.name())
