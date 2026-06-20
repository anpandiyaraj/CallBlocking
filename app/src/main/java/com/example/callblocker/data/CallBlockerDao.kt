package com.example.callblocker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
@JvmSuppressWildcards
interface CallBlockerDao {

    @Query("SELECT * FROM blocked_contacts ORDER BY name ASC")
    fun getAllBlockedContacts(): Flow<List<BlockedContact>>

    @Query("SELECT * FROM blocked_contacts")
    fun getAllBlockedContactsSync(): List<BlockedContact>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlockedContact(contact: BlockedContact): Long

    @Delete
    suspend fun deleteBlockedContact(contact: BlockedContact): Int

    @Query("DELETE FROM blocked_contacts WHERE name = :name OR phoneNumber = :phoneNumber")
    suspend fun deleteByNameOrNumber(name: String, phoneNumber: String): Int

    @Query("SELECT * FROM app_settings WHERE id = 0")
    fun getAppSettings(): Flow<AppSettings?>

    @Query("SELECT * FROM app_settings WHERE id = 0")
    fun getAppSettingsSync(): AppSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppSettings(settings: AppSettings): Long

    @Insert
    suspend fun insertBlockedCall(call: BlockedCall): Long

    @Query("SELECT * FROM blocked_calls ORDER BY timestamp DESC LIMIT 50")
    fun getRecentBlockedCalls(): Flow<List<BlockedCall>>

    @Query("DELETE FROM blocked_calls")
    suspend fun clearCallLogs(): Int
}
