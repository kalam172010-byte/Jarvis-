package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ownerName: String = "KALAM",
    val assistantName: String = "JARVIS",
    val languageCode: String = "BOTH", // "EN", "TA", "BOTH"
    val aiMode: String = "ONLINE",     // "ONLINE", "OFFLINE"
    val voiceEnabled: Boolean = true,
    val wakeWordEnabled: Boolean = true,
    val speechRate: Long = 100L,       // 50..200 (100 = 1.0x)
    val speechPitch: Long = 100L,      // 50..200 (100 = 1.0x)
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = "JARVIS",     // "USER", "JARVIS", "SYSTEM"
    val text: String = "",
    val language: String = "EN",       // "EN", "TA"
    val commandType: String = "NONE",  // "NONE", "WAKE_WORD", "FLASHLIGHT", "BATTERY", "ALARM", "REMINDER", "CALL", "OPEN_APP", "WEBSITE", "DEVICE_INFO", "NOTIFICATIONS"
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JarvisReminder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val scheduledTimeText: String = "",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class InstalledAppItem(
    val appName: String,
    val packageName: String
)

data class DeviceTelemetry(
    val batteryPercentage: Int = 100,
    val isCharging: Boolean = false,
    val batteryTempCelsius: Float = 31.5f,
    val deviceModel: String = "Stark Mk-85 Terminal",
    val manufacturer: String = "Stark Industries",
    val androidVersion: String = "Android 16",
    val sdkInt: Int = 36,
    val totalRamGb: String = "12.0 GB",
    val availableRamGb: String = "6.8 GB",
    val availableStorageGb: String = "128 GB",
    val cpuCores: Int = 8,
    val isNetworkOnline: Boolean = true
)

data class CapturedNotification(
    val id: String,
    val appName: String,
    val packageName: String,
    val title: String,
    val text: String,
    val timestampMillis: Long
)

data class PendingCallConfirmation(
    val contactNameOrNumber: String,
    val phoneNumber: String
)
