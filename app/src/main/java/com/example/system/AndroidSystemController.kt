package com.example.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.example.data.DeviceTelemetry
import com.example.data.InstalledAppItem
import java.util.Locale

class AndroidSystemController(private val context: Context) {

    private val appContext = context.applicationContext

    fun getDeviceTelemetry(): DeviceTelemetry {
        val batteryIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 100

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 310) ?: 310
        val tempC = tempTenths / 10f

        val actManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        actManager?.getMemoryInfo(memInfo)
        val totalRamGb = String.format(Locale.US, "%.1f GB", memInfo.totalMem.toDouble() / (1024 * 1024 * 1024))
        val availRamGb = String.format(Locale.US, "%.1f GB", memInfo.availMem.toDouble() / (1024 * 1024 * 1024))

        val statFs = StatFs(Environment.getDataDirectory().path)
        val availStorageBytes = statFs.availableBlocksLong * statFs.blockSizeLong
        val availStorageGb = String.format(Locale.US, "%.1f GB", availStorageBytes.toDouble() / (1024 * 1024 * 1024))

        val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val network = connectivityManager?.activeNetwork
        val capabilities = connectivityManager?.getNetworkCapabilities(network)
        val isOnline = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        return DeviceTelemetry(
            batteryPercentage = batteryPct,
            isCharging = isCharging,
            batteryTempCelsius = tempC,
            deviceModel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            androidVersion = "Android ${Build.VERSION.RELEASE}",
            sdkInt = Build.VERSION.SDK_INT,
            totalRamGb = totalRamGb,
            availableRamGb = availRamGb,
            availableStorageGb = availStorageGb,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            isNetworkOnline = isOnline
        )
    }

    fun setFlashlight(enabled: Boolean): Result<Boolean> {
        return try {
            val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val characteristics = cameraManager.getCameraCharacteristics(id)
                characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId != null) {
                cameraManager.setTorchMode(cameraId, enabled)
                Result.success(enabled)
            } else {
                Result.failure(IllegalStateException("Flashlight hardware unit not detected on this device/emulator."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getInstalledApps(): List<InstalledAppItem> {
        val pm = appContext.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val apps = resolveInfos.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
            if (label.isNotBlank() && pkg != appContext.packageName) {
                InstalledAppItem(appName = label, packageName = pkg)
            } else null
        }.distinctBy { it.packageName }
            .sortedBy { it.appName.lowercase(Locale.ROOT) }

        return apps
    }

    fun openApplicationByQuery(appQuery: String): Result<String> {
        val cleanQuery = appQuery.trim().lowercase(Locale.ROOT)
        if (cleanQuery.isBlank()) {
            return Result.failure(IllegalArgumentException("App name is empty"))
        }

        val installed = getInstalledApps()
        val matched = installed.firstOrNull {
            it.appName.lowercase(Locale.ROOT) == cleanQuery
        } ?: installed.firstOrNull {
            it.appName.lowercase(Locale.ROOT).contains(cleanQuery) ||
                cleanQuery.contains(it.appName.lowercase(Locale.ROOT)) ||
                it.packageName.lowercase(Locale.ROOT).contains(cleanQuery)
        }

        if (matched != null) {
            val launchIntent = appContext.packageManager.getLaunchIntentForPackage(matched.packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(launchIntent)
                return Result.success(matched.appName)
            }
        }

        // Common system app intents fallback (Settings, Camera, Clock, Contacts, Browser, YouTube, Maps)
        val systemFallbackIntent: Pair<String, Intent>? = when {
            cleanQuery.contains("setting") || cleanQuery.contains("அமைப்பு") ->
                "Settings" to Intent(Settings.ACTION_SETTINGS)
            cleanQuery.contains("wifi") || cleanQuery.contains("வைஃபை") ->
                "Wi-Fi Settings" to Intent(Settings.ACTION_WIFI_SETTINGS)
            cleanQuery.contains("bluetooth") || cleanQuery.contains("புளூடூத்") ->
                "Bluetooth Settings" to Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            cleanQuery.contains("alarm") || cleanQuery.contains("clock") || cleanQuery.contains("கடிகாரம்") ->
                "Clock / Alarms" to Intent(AlarmClock.ACTION_SHOW_ALARMS)
            cleanQuery.contains("youtube") || cleanQuery.contains("யூடியூப்") ->
                "YouTube" to Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com"))
            cleanQuery.contains("map") || cleanQuery.contains("வரைபடம்") ->
                "Google Maps" to Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com"))
            cleanQuery.contains("whatsapp") || cleanQuery.contains("வாட்ஸ்அப்") ->
                "WhatsApp Web" to Intent(Intent.ACTION_VIEW, Uri.parse("https://web.whatsapp.com"))
            cleanQuery.contains("chrome") || cleanQuery.contains("browser") || cleanQuery.contains("google") ->
                "Browser" to Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
            else -> null
        }

        if (systemFallbackIntent != null) {
            return try {
                val (label, intent) = systemFallbackIntent
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(intent)
                Result.success(label)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        return Result.failure(IllegalArgumentException("Could not find installed application matching '$appQuery'"))
    }

    fun launchInstalledPackage(packageName: String): Result<Unit> {
        return try {
            val intent = appContext.packageManager.getLaunchIntentForPackage(packageName)
                ?: return Result.failure(IllegalStateException("Unable to launch $packageName"))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openWebsite(urlOrQuery: String): Result<String> {
        return try {
            val raw = urlOrQuery.trim()
            val targetUrl = when {
                raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true) -> raw
                raw.contains(".") && !raw.contains(" ") -> "https://$raw"
                else -> "https://www.google.com/search?q=${Uri.encode(raw)}"
            }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            Result.success(targetUrl)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun setSystemAlarm(hour: Int, minutes: Int, message: String): Result<String> {
        return try {
            val validHour = hour.coerceIn(0, 23)
            val validMin = minutes.coerceIn(0, 59)
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, validHour)
                putExtra(AlarmClock.EXTRA_MINUTES, validMin)
                putExtra(AlarmClock.EXTRA_MESSAGE, message.ifBlank { "JARVIS Protocol Alarm" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            val formatted = String.format(Locale.US, "%02d:%02d", validHour, validMin)
            Result.success(formatted)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun launchPhoneDialer(phoneNumber: String): Result<Unit> {
        return try {
            val cleanNumber = phoneNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
            val uri = Uri.parse("tel:${cleanNumber.ifBlank { phoneNumber }}")
            val intent = Intent(Intent.ACTION_DIAL, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun isNotificationListenerEnabled(): Boolean {
        val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(appContext)
        return enabledPackages.contains(appContext.packageName)
    }

    fun openNotificationListenerSettings() {
        try {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        } catch (_: Exception) {
        }
    }
}
