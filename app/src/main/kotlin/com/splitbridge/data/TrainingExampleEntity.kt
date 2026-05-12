package com.splitbridge.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "training_examples")
data class TrainingExampleEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val payee: String,
  val memo: String?,
  val amountMilliunits: Long,
  val jsonSplits: String,
  val createdAtEpochMs: Long,
)

