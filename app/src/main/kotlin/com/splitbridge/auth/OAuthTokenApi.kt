package com.splitbridge.auth

import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST
import retrofit2.http.Url

interface OAuthTokenApi {
  @FormUrlEncoded
  @POST
  suspend fun exchangeAuthorizationCode(
    @Url url: String,
    @Field("grant_type") grantType: String = "authorization_code",
    @Field("code") code: String,
    @Field("redirect_uri") redirectUri: String,
    @Field("client_id") clientId: String,
    @Field("client_secret") clientSecret: String?,
    @Field("code_verifier") codeVerifier: String?,
  ): OAuthTokenResponse

  @FormUrlEncoded
  @POST
  suspend fun refreshAccessToken(
    @Url url: String,
    @Field("grant_type") grantType: String = "refresh_token",
    @Field("refresh_token") refreshToken: String,
    @Field("client_id") clientId: String,
    @Field("client_secret") clientSecret: String?,
  ): OAuthTokenResponse
}
