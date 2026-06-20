package com.example.callblocker

import android.telecom.Call
import android.telecom.CallScreeningService
import android.util.Log
import android.provider.CallLog
import android.telephony.PhoneNumberUtils
import com.example.callblocker.data.AppDatabase
import com.example.callblocker.data.BlockedCall
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class CustomCallScreeningService : CallScreeningService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        Log.d(TAG, "onScreenCall triggered. Direction: ${callDetails.callDirection}")
        // We only screening incoming calls
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            Log.d(TAG, "Not an incoming call. Allowing.")
            respondWithAllow(callDetails)
            return
        }

        val handle = callDetails.handle
        if (handle == null) {
            respondWithAllow(callDetails)
            return
        }

        val rawNumber = handle.schemeSpecificPart ?: ""
        if (rawNumber.isEmpty()) {
            respondWithAllow(callDetails)
            return
        }

        Log.d(TAG, "Screening incoming call from: $rawNumber")

        val shouldBlock = runBlocking(Dispatchers.IO) {
            try {
                val db = AppDatabase.getInstance(applicationContext)
                val dao = db.callBlockerDao()

                // 1. Check if global call blocking is paused
                val settings = dao.getAppSettingsSync()
                if (settings?.isBlockedPaused == true) {
                    Log.d(TAG, "Call screening is globally paused. Allowing call.")
                    return@runBlocking false
                }

                // 2. Fetch blocked contacts from Room
                val blockedContacts = dao.getAllBlockedContactsSync()
                val normalizedIncoming = normalizePhoneNumber(rawNumber)
                Log.d(TAG, "Normalized incoming: $normalizedIncoming. Total blocked contacts: ${blockedContacts.size}")

                if (normalizedIncoming.isEmpty()) {
                    return@runBlocking false
                }

                val matchingContact = blockedContacts.firstOrNull { contact ->
                    val normalizedDb = normalizePhoneNumber(contact.phoneNumber)
                    Log.v(TAG, "Checking against: ${contact.name} (${contact.phoneNumber}) -> Normalized: $normalizedDb")
                    if (normalizedDb.isEmpty()) return@firstOrNull false

                    // Match if exact match or if one ends with the other (suffix comparison, min length 7)
                    if (normalizedIncoming == normalizedDb) {
                        true
                    } else {
                        val minLength = 7
                        if (normalizedIncoming.length >= minLength && normalizedDb.length >= minLength) {
                            normalizedIncoming.endsWith(normalizedDb) || normalizedDb.endsWith(normalizedIncoming)
                        } else {
                            false
                        }
                    }
                }

                if (matchingContact != null) {
                    if (matchingContact.isPermanentlyBlocked) {
                        Log.i(TAG, "Silently dropping call from permanently blocked contact: ${matchingContact.name} ($rawNumber)")
                        // Log the blocked call to DB
                        dao.insertBlockedCall(
                            BlockedCall(
                                phoneNumber = rawNumber,
                                name = matchingContact.name,
                                timestamp = System.currentTimeMillis(),
                                dayOfWeek = LocalDate.now().dayOfWeek.value,
                                time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                            )
                        )
                        true
                    } else {
                        // Scheduled blocking time and day checking
                        val currentTime = LocalTime.now()
                        val currentDay = LocalDate.now().dayOfWeek.value // 1 (Mon) to 7 (Sun)
                        
                        val scheduledDays = matchingContact.daysOfWeek.split(",").mapNotNull { it.trim().toIntOrNull() }
                        val isDayActive = scheduledDays.contains(currentDay)

                        val isTimeBlocked = isTimeInWindow(
                            currentTime,
                            matchingContact.startBlockTime,
                            matchingContact.endBlockTime
                        )

                        val isBlockedNow = isDayActive && isTimeBlocked

                        if (isBlockedNow) {
                            Log.i(TAG, "Silently dropping scheduled call from: ${matchingContact.name} ($rawNumber) during active window [${matchingContact.startBlockTime} - ${matchingContact.endBlockTime}] on day $currentDay")
                            // Log the blocked call to DB
                            dao.insertBlockedCall(
                                BlockedCall(
                                    phoneNumber = rawNumber,
                                    name = matchingContact.name,
                                    timestamp = System.currentTimeMillis(),
                                    dayOfWeek = currentDay,
                                    time = currentTime.format(DateTimeFormatter.ofPattern("HH:mm"))
                                )
                            )
                        } else {
                            Log.d(TAG, "Allowing scheduled call from: ${matchingContact.name} ($rawNumber). ActiveDay: $isDayActive, TimeBlocked: $isTimeBlocked")
                        }
                        isBlockedNow
                    }
                } else {
                    Log.d(TAG, "Incoming call number $rawNumber did not match any blocked contacts. Allowing.")
                    false
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error in database lookup for call screening", e)
                false
            }
        }

        if (shouldBlock) {
            respondWithBlock(callDetails)
            // Manual cleanup: Attempt to delete the log entry after a short delay
            rawNumber.let { number ->
                serviceScope.launch {
                    deleteRecentCallLogEntry(number)
                }
            }
        } else {
            respondWithAllow(callDetails)
        }
    }

    private suspend fun deleteRecentCallLogEntry(phoneNumber: String) {
        try {
            Log.d(TAG, "Starting manual call log cleanup for: $phoneNumber")
            // Wait longer for the system to finish writing the entry (some devices are slow)
            delay(5000)
            
            val contentResolver = applicationContext.contentResolver
            val uri = CallLog.Calls.CONTENT_URI
            
            // Fetch the last 10 calls to find the one we just blocked
            val cursor = contentResolver.query(
                uri,
                arrayOf(CallLog.Calls._ID, CallLog.Calls.NUMBER, CallLog.Calls.TYPE),
                null,
                null,
                "${CallLog.Calls.DATE} DESC LIMIT 10"
            )

            cursor?.use {
                Log.d(TAG, "Found ${it.count} recent call log entries to scan")
                while (it.moveToNext()) {
                    val id = it.getLong(it.getColumnIndexOrThrow(CallLog.Calls._ID))
                    val numberInLog = it.getString(it.getColumnIndexOrThrow(CallLog.Calls.NUMBER))
                    val callType = it.getInt(it.getColumnIndexOrThrow(CallLog.Calls.TYPE))

                    // Use Android's utility to compare phone numbers (handles formatting/country codes)
                    val isMatch = PhoneNumberUtils.compare(phoneNumber, numberInLog)
                    
                    Log.v(TAG, "Checking log ID $id: $numberInLog (Type: $callType). Match: $isMatch")

                    if (isMatch && (callType == CallLog.Calls.MISSED_TYPE || callType == CallLog.Calls.REJECTED_TYPE || callType == CallLog.Calls.BLOCKED_TYPE)) {
                        val deletedRows = contentResolver.delete(uri, "${CallLog.Calls._ID} = ?", arrayOf(id.toString()))
                        Log.i(TAG, "SUCCESSFULLY deleted call log entry. ID: $id, Number: $numberInLog, Rows deleted: $deletedRows")
                        // Usually, there's only one entry to delete per block
                        return
                    }
                }
            }
            Log.w(TAG, "Cleanup finished but no matching call log entry was found for $phoneNumber")
        } catch (e: Exception) {
            Log.e(TAG, "CRITICAL: Failed to manually delete call log entry: ${e.message}", e)
        }
    }

    private fun normalizePhoneNumber(number: String): String {
        return number.filter { it.isDigit() }
    }

    private fun isTimeInWindow(currentTime: LocalTime, startTimeStr: String, endTimeStr: String): Boolean {
        return try {
            val formatter = DateTimeFormatter.ofPattern("HH:mm")
            val startTime = LocalTime.parse(startTimeStr, formatter)
            val endTime = LocalTime.parse(endTimeStr, formatter)

            if (startTime == endTime) {
                // If start and end times are equal, it covers the entire day
                true
            } else if (startTime.isBefore(endTime)) {
                // Daytime window: e.g. 09:00 to 17:00
                (currentTime >= startTime) && (currentTime <= endTime)
            } else {
                // Overnight spanning window: e.g. 19:30 to 07:30 next morning
                (currentTime >= startTime) || (currentTime <= endTime)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse time window [$startTimeStr - $endTimeStr]: ${e.message}")
            false
        }
    }

    private fun respondWithAllow(callDetails: Call.Details) {
        val response = CallResponse.Builder()
            .setDisallowCall(false)
            .setRejectCall(false)
            .setSkipCallLog(false)
            .setSkipNotification(false)
            .build()
        respondToCall(callDetails, response)
    }

    private fun respondWithBlock(callDetails: Call.Details) {
        val response = CallResponse.Builder()
            .setDisallowCall(true)
            .setRejectCall(true)  // Set to true so caller hears a "Busy" signal
            .setSilenceCall(true)
            .setSkipCallLog(true) // Hide from system call log
            .setSkipNotification(true)
            .build()
        respondToCall(callDetails, response)
    }

    companion object {
        private const val TAG = "CustomCallScreenService"
    }
}
