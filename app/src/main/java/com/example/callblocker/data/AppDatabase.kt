package com.example.callblocker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(entities = [BlockedContact::class, AppSettings::class, BlockedCall::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun callBlockerDao(): CallBlockerDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "call_blocker_db"
                )
                .fallbackToDestructiveMigration()
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        // Pre-populate AppSettings
                        CoroutineScope(Dispatchers.IO).launch {
                            getInstance(context).callBlockerDao().insertAppSettings(AppSettings(id = 0, isBlockedPaused = false))
                        }
                    }
                })
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
