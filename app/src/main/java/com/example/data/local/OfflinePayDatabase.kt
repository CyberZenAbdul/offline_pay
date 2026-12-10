package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [TransactionEntity::class], version = 1, exportSchema = false)
abstract class OfflinePayDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao

    companion object {
        @Volatile
        private var instance: OfflinePayDatabase? = null

        fun getInstance(context: Context): OfflinePayDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    OfflinePayDatabase::class.java,
                    "offlinepay_local.db"
                ).build().also { instance = it }
            }
        }
    }
}
