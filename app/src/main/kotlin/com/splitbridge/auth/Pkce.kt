package com.splitbridge.auth

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

data class PkcePair(
  val verifier: String,
  val challenge: String,
)

object Pkce {
  private val random = SecureRandom()

  fun create(): PkcePair {
    val bytes = ByteArray(32)
    random.nextBytes(bytes)
    val verifier = bytes.base64Url()
    val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
    return PkcePair(verifier = verifier, challenge = digest.base64Url())
  }

  fun randomState(): String {
    val bytes = ByteArray(24)
    random.nextBytes(bytes)
    return bytes.base64Url()
  }
}

private fun ByteArray.base64Url(): String =
  Base64.encodeToString(this, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
