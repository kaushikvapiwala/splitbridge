package com.splitbridge.auth

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.Assert.assertThrows

class OAuthProviderConfigResolverTest {
  @Test
  fun resolveUsesBuildConfigCredentialsBeforeLegacyCredentials() {
    val resolver =
      OAuthProviderConfigResolver(
        appConfig =
          OAuthAppConfig(
            ynabClientId = "ynab-build-client",
            ynabClientSecret = "ynab-build-secret",
            splitwiseClientId = "splitwise-build-client",
            splitwiseClientSecret = "splitwise-build-secret",
          )
      )

    val config =
      resolver.resolve(
        provider = OAuthProvider.SPLITWISE,
        legacy =
          LegacyOAuthCredentials(
            clientId = "legacy-client",
            clientSecret = "legacy-secret",
          ),
      )

    assertThat(config.clientId).isEqualTo("splitwise-build-client")
    assertThat(config.clientSecret).isEqualTo("splitwise-build-secret")
    assertThat(config.authorizationEndpoint).isEqualTo("https://secure.splitwise.com/oauth/authorize")
  }

  @Test
  fun resolveFallsBackToLegacyCredentialsWhenBuildConfigMissing() {
    val resolver = OAuthProviderConfigResolver(appConfig = OAuthAppConfig())

    val config =
      resolver.resolve(
        provider = OAuthProvider.YNAB,
        legacy =
          LegacyOAuthCredentials(
            clientId = "legacy-ynab-client",
            clientSecret = "legacy-ynab-secret",
          ),
      )

    assertThat(config.clientId).isEqualTo("legacy-ynab-client")
    assertThat(config.clientSecret).isEqualTo("legacy-ynab-secret")
    assertThat(config.authorizationEndpoint).isEqualTo("https://app.ynab.com/oauth/authorize")
  }

  @Test
  fun resolveThrowsHelpfulErrorWhenProviderIsNotConfigured() {
    val resolver = OAuthProviderConfigResolver(appConfig = OAuthAppConfig())

    val error =
      assertThrows(IllegalStateException::class.java) {
        resolver.resolve(provider = OAuthProvider.SPLITWISE, legacy = null)
      }

    assertThat(error).hasMessageThat().isEqualTo("Splitwise sign-in is not configured for this build.")
  }
}
