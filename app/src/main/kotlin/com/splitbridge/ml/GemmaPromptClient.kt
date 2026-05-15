package com.splitbridge.ml

import com.google.mlkit.genai.prompt.Generation

interface GemmaPromptClient {
  suspend fun generate(prompt: String): String
}

class MlKitGemmaPromptClient : GemmaPromptClient {
  override suspend fun generate(prompt: String): String {
    val response = Generation.getClient().generateContent(prompt)
    return response.candidates.firstOrNull()?.text.orEmpty()
  }
}
