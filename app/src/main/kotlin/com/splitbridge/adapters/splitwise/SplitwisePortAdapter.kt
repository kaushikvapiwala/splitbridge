package com.splitbridge.adapters.splitwise

import com.splitbridge.data.splitwise.SplitwiseRepository
import com.splitbridge.domain.port.SplitwisePort

/**
 * Thin boundary adapter from domain ports to the Splitwise repository.
 *
 * Policy: no internal retry/catch logic; upstream failures are propagated so callers can decide
 * retry/backoff behavior consistently.
 */
class SplitwisePortAdapter(
  private val repository: SplitwiseRepository,
) : SplitwisePort {
  override suspend fun currentUserId(): Long? = repository.currentUser()?.id
}
