package com.example.callblocker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blocked_contacts")
data class BlockedContact(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val phoneNumber: String,
    val isPermanentlyBlocked: Boolean,
    val startBlockTime: String = "00:00", // HH:mm format
    val endBlockTime: String = "23:59",   // HH:mm format
    val daysOfWeek: String = "1,2,3,4,5,6,7" // 1=Mon, 7=Sun. Default all days.
)

@Entity(tableName = "blocked_calls")
data class BlockedCall(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val phoneNumber: String,
    val name: String,
    val timestamp: Long,
    val dayOfWeek: Int,
    val time: String
)
