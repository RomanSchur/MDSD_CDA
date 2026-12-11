package com.example.rgr_23.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.rgr_23.data.local.dao.CompensationEventDao
import com.example.rgr_23.data.local.dao.CompensationNodeDao
import com.example.rgr_23.data.local.dao.CompensationReadingDao
import com.example.rgr_23.data.local.entity.CompensationEventEntity
import com.example.rgr_23.data.local.entity.CompensationNodeEntity
import com.example.rgr_23.data.local.entity.CompensationReadingEntity

@Database(
    entities = [
        CompensationNodeEntity::class,
        CompensationReadingEntity::class,
        CompensationEventEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun nodeDao(): CompensationNodeDao
    abstract fun readingDao(): CompensationReadingDao
    abstract fun eventDao(): CompensationEventDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "reactive_control.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
