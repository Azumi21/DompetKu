package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProfileEntity::class,
        WalletEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        DebtEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class DompetKuDatabase : RoomDatabase() {
    abstract fun dao(): DompetKuDao

    companion object {
        @Volatile
        private var INSTANCE: DompetKuDatabase? = null

        fun getInstance(context: Context): DompetKuDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DompetKuDatabase::class.java,
                    "dompetku_secure.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
