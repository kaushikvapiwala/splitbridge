package com.splitbridge.auth

data class OAuthAppConfig(
  val ynabClientId: String = "",
  val ynabClientSecret: String? = null,
  val splitwiseClientId: String = "",
  val splitwiseClientSecret: String? = null,
)

data class LegacyOAuthCredentials(
  val clientId: String,
  val clientSecret: String? = null,
)

class OAuthProviderConfigResolver(
  private val appConfig: OAuthAppConfig,
) {
  fun resolve(
    provider: OAuthProvider,
    legacy: LegacyOAuthCredentials? = null,
  ): OAuthProviderConfig {
    val buildClientId = appConfig.clientId(provider).trim()
    val legacyClientId = legacy?.clientId?.trim().orEmpty()
    val clientId =
      buildClientId.ifBlank { legacyClientId }.ifBlank {
        throw IllegalStateException("${provider.displayName} sign-in is not configured for this build.")
      }

    val clientSecret =
      appConfig.clientSecret(provider)?.trim()?.takeIf { it.isNotBlank() }
        ?: legacy?.clientSecret?.trim()?.takeIf { it.isNotBlank() }

    return when (provider) {
      OAuthProvider.YNAB ->
        OAuthProviderConfig.ynab(
          clientId = clientId,
          clientSecret = clientSecret,
          redirectUri = "splitbridge://oauth/ynab",
        )

      OAuthProvider.SPLITWISE ->
        OAuthProviderConfig.splitwise(
          clientId = clientId,
          clientSecret = clientSecret,
          redirectUri = "splitbridge://oauth/splitwise",
        )
    }
  }
}

private fun OAuthAppConfig.clientId(provider: OAuthProvider): String =
  when (provider) {
    OAuthProvider.YNAB -> ynabClientId
    OAuthProvider.SPLITWISE -> splitwiseClientId
  }

private fun OAuthAppConfig.clientSecret(provider: OAuthProvider): String? =
  when (provider) {
    OAuthProvider.YNAB -> ynabClientSecret
    OAuthProvider.SPLITWISE -> splitwiseClientSecret
  }

private val OAuthProvider.displayName: String
  get() =
    when (this) {
      OAuthProvider.YNAB -> "YNAB"
      OAuthProvider.SPLITWISE -> "Splitwise"
    }
