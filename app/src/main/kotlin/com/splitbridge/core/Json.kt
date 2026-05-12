package com.splitbridge.core

import kotlinx.serialization.json.Json

val AppJson: Json =
  Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    isLenient = true
  }

