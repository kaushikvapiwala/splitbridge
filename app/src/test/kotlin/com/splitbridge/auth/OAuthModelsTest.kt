package com.splitbridge.auth

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.net.URI

class OAuthModelsTest {
  @Test
  fun ynabAuthorizationRequestUsesPkceAndState() {
    val config =
      OAuthProviderConfig.ynab(
        clientId = "ynab-client",
        redirectUri = "splitbridge://oauth/ynab",
      )

    val request =
      OAuthAuthorizationRequest(
        provider = OAuthProvider.YNAB,
        state = "state-123",
        codeVerifier = "verifier-123",
        codeChallenge = "challenge-123",
      )

    val uri = URI(config.authorizationUri(request).toString())
    val query = uri.rawQuery

    assertThat(uri.toString()).startsWith("https://app.ynab.com/oauth/authorize?")
    assertThat(query).contains("client_id=ynab-client")
    assertThat(query).contains("redirect_uri=splitbridge%3A%2F%2Foauth%2Fynab")
    assertThat(query).contains("response_type=code")
    assertThat(query).contains("state=state-123")
    assertThat(query).contains("code_challenge=challenge-123")
    assertThat(query).contains("code_challenge_method=S256")
  }

  @Test
  fun splitwiseAuthorizationRequestUsesProviderEndpointAndState() {
    val config =
      OAuthProviderConfig.splitwise(
        clientId = "splitwise-client",
        redirectUri = "splitbridge://oauth/splitwise",
      )

    val request =
      OAuthAuthorizationRequest(
        provider = OAuthProvider.SPLITWISE,
        state = "state-456",
        codeVerifier = "verifier-456",
        codeChallenge = "challenge-456",
      )

    val uri = URI(config.authorizationUri(request).toString())
    val query = uri.rawQuery

    assertThat(uri.toString()).startsWith("https://secure.splitwise.com/oauth/authorize?")
    assertThat(query).contains("client_id=splitwise-client")
    assertThat(query).contains("redirect_uri=splitbridge%3A%2F%2Foauth%2Fsplitwise")
    assertThat(query).contains("response_type=code")
    assertThat(query).contains("state=state-456")
  }

  @Test
  fun tokenResponseComputesExpiryFromIssuedTime() {
    val response =
      OAuthTokenResponse(
        accessToken = "access",
        tokenType = "bearer",
        expiresInSeconds = 7200,
        refreshToken = "refresh",
      )

    val token = response.toStoredToken(issuedAtEpochSeconds = 100)

    assertThat(token.accessToken).isEqualTo("access")
    assertThat(token.refreshToken).isEqualTo("refresh")
    assertThat(token.expiresAtEpochSeconds).isEqualTo(7300)
  }
}
