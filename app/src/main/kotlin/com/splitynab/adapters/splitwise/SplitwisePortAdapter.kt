package com.splitynab.adapters.splitwise

import com.splitynab.data.splitwise.SplitwiseRepository
import com.splitynab.domain.port.SplitwisePort

class SplitwisePortAdapter(
  private val repository: SplitwiseRepository,
) : SplitwisePort {
  override suspend fun currentUserId(): Long? = repository.currentUser()?.id
}
