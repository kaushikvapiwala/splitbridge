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

  override suspend fun listGroups(): List<com.splitbridge.domain.port.GroupRef> {
    return repository.listGroups().map {
      com.splitbridge.domain.port.GroupRef(id = it.id, name = it.name)
    }
  }

  override suspend fun createSimpleExpense(
    groupId: Long,
    costMilliunits: Long,
    description: String,
    ratio: Float
  ): Long? {
    val groups = repository.listGroups()
    val group = groups.find { it.id == groupId } ?: return null
    val me = repository.currentUser() ?: return null
    val other = group.members?.firstOrNull { it.id != me.id } ?: return null

    val expense = repository.createSimpleExpense(
      groupId = groupId,
      cost = (costMilliunits / 1000.0).toString(),
      description = description,
      otherUserId = other.id,
      ratio = ratio
    )
    return expense?.id
  }
}
