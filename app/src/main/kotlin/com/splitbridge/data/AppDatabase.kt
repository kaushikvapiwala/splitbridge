package com.splitbridge.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [ProcessedLinkEntity::class, TrainingExampleEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun processedLinkDao(): ProcessedLinkDao
  abstract fun trainingExampleDao(): TrainingExampleDao

  companion object {
    fun create(context: Context): AppDatabase =
      Room.databaseBuilder(context, AppDatabase::class.java, "splitbridge.db").build()
  }
}

