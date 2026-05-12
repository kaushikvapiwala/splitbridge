package com.splitbridge.ui

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull

suspend fun <T> Flow<T>.firstOrNull(): T? = try { first() } catch (_: Throwable) { null }

