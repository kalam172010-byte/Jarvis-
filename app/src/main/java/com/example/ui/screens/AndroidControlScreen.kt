package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.CapturedNotification
import com.example.data.DeviceTelemetry
import com.example.data.InstalledAppItem
import com.example.data.JarvisReminder
import com.example.ui.components.GlassmorphicHudCard
import com.example.ui.theme.JarvisAmberGold
import com.example.ui.theme.JarvisArcBlue
import com.example.ui.theme.JarvisBlack
import com.example.ui.theme.JarvisEmeraldOnline
import com.example.ui.theme.JarvisGlassBorder
import com.example.ui.theme.JarvisGlassSurface
import com.example.ui.theme.JarvisNeonCyan
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.viewmodel.DataUiState

@Composable
fun AndroidControlScreen(
    telemetry: DeviceTelemetry,
    isFlashlightOn: Boolean,
    installedApps: List<InstalledAppItem>,
    remindersState: DataUiState<List<JarvisReminder>>,
    capturedNotifications: List<CapturedNotification>,
    isNotificationAccessGranted: Boolean,
    onToggleFlashlight: (Boolean) -> Unit,
    onRefreshTelemetry: () -> Unit,
    onAddReminder: (title: String, timeText: String, setSystemAlarm: Boolean) -> Unit,
    onToggleReminder: (JarvisReminder) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onRequestCallWithConfirmation: (name: String, phone: String) -> Unit,
    onOpenWebsite: (String) -> Unit,
    onLaunchApp: (InstalledAppItem) -> Unit,
    onOpenAppByQuery: (String) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onNavigateBackToHud: () -> Unit
) {
    BackHandler {
        onNavigateBackToHud()
    }

    var reminderTitle by remember { mutableStateOf("") }
    var reminderTime by remember { mutableStateOf("07:30") }
    var triggerAlarmClock by remember { mutableStateOf(true) }

    var callName by remember { mutableStateOf("Stark Command") }
    var callNumber by remember { mutableStateOf("+18005550199") }

    var websiteInput by remember { mutableStateOf("https://developer.android.com") }
    var appSearchQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "ANDROID SYSTEM CONTROL",
                    style = MaterialTheme.typography.headlineMedium,
                    color = JarvisNeonCyan
                )
                Text(
                    text = "Hardware Telemetry • Torch • Alarms • Apps • Calls",
                    style = MaterialTheme.typography.labelSmall,
                    color = JarvisTextSecondary
                )
            }
            IconButton(
                onClick = onRefreshTelemetry,
                modifier = Modifier.testTag("refresh_telemetry_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh Telemetry",
                    tint = JarvisNeonCyan
                )
            }
        }

        // 1. Hardware Telemetry & Flashlight Control
        GlassmorphicHudCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorderColor = JarvisNeonCyan
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isFlashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                        contentDescription = "Flashlight Torch",
                        tint = if (isFlashlightOn) JarvisAmberGold else JarvisNeonCyan,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text(
                            text = "TACTICAL FLASHLIGHT TORCH",
                            style = MaterialTheme.typography.titleMedium,
                            color = JarvisTextPrimary
                        )
                        Text(
                            text = if (isFlashlightOn) "STATUS: ACTIVE BEAM" else "STATUS: STANDBY (Camera Permission)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isFlashlightOn) JarvisAmberGold else JarvisTextSecondary
                        )
                    }
                }

                Switch(
                    checked = isFlashlightOn,
                    onCheckedChange = { onToggleFlashlight(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = JarvisBlack,
                        checkedTrackColor = JarvisAmberGold,
                        uncheckedThumbColor = JarvisNeonCyan,
                        uncheckedTrackColor = JarvisGlassSurface
                    ),
                    modifier = Modifier.testTag("flashlight_switch")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Device Information & Battery Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(JarvisBlack.copy(alpha = 0.6f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.BatteryChargingFull,
                            contentDescription = null,
                            tint = JarvisEmeraldOnline,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("BATTERY CORE", style = MaterialTheme.typography.labelSmall, color = JarvisEmeraldOnline)
                    }
                    Text(
                        text = "${telemetry.batteryPercentage}% (${if (telemetry.isCharging) "CHARGING" else "ON BATTERY"})",
                        style = MaterialTheme.typography.titleMedium,
                        color = JarvisTextPrimary
                    )
                    Text(
                        text = "Temp: ${telemetry.batteryTempCelsius}°C",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextSecondary
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(JarvisBlack.copy(alpha = 0.6f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Memory,
                            contentDescription = null,
                            tint = JarvisArcBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("DEVICE SPECS", style = MaterialTheme.typography.labelSmall, color = JarvisArcBlue)
                    }
                    Text(
                        text = telemetry.deviceModel,
                        style = MaterialTheme.typography.titleMedium,
                        color = JarvisTextPrimary
                    )
                    Text(
                        text = "${telemetry.androidVersion} • RAM ${telemetry.availableRamGb}/${telemetry.totalRamGb}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextSecondary
                    )
                }
            }
        }

        // 2. Reminders & Alarms Card
        GlassmorphicHudCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorderColor = JarvisAmberGold
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AddAlert,
                    contentDescription = null,
                    tint = JarvisAmberGold,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "REMINDERS & SYSTEM ALARMS",
                    style = MaterialTheme.typography.titleLarge,
                    color = JarvisAmberGold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = reminderTitle,
                    onValueChange = { reminderTitle = it },
                    label = { Text("Reminder Directive") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisAmberGold,
                        unfocusedBorderColor = JarvisGlassBorder,
                        focusedTextColor = JarvisTextPrimary,
                        unfocusedTextColor = JarvisTextPrimary
                    ),
                    modifier = Modifier
                        .weight(1.6f)
                        .testTag("reminder_title_input")
                )

                OutlinedTextField(
                    value = reminderTime,
                    onValueChange = { reminderTime = it },
                    label = { Text("HH:MM") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisAmberGold,
                        unfocusedBorderColor = JarvisGlassBorder,
                        focusedTextColor = JarvisTextPrimary,
                        unfocusedTextColor = JarvisTextPrimary
                    ),
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("reminder_time_input")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = triggerAlarmClock,
                        onCheckedChange = { triggerAlarmClock = it },
                        colors = CheckboxDefaults.colors(checkedColor = JarvisAmberGold)
                    )
                    Text(
                        text = "Also set Android System Clock Alarm",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextSecondary
                    )
                }

                Button(
                    onClick = {
                        if (reminderTitle.isNotBlank()) {
                            onAddReminder(reminderTitle, reminderTime, triggerAlarmClock)
                            reminderTitle = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisAmberGold,
                        contentColor = JarvisBlack
                    ),
                    modifier = Modifier.testTag("add_reminder_button")
                ) {
                    Text("SCHEDULE", fontWeight = FontWeight.Bold)
                }
            }

            val reminders = (remindersState as? DataUiState.Success)?.data ?: emptyList()
            if (reminders.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    reminders.take(5).forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(JarvisBlack.copy(alpha = 0.65f))
                                .border(1.dp, JarvisGlassBorder, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onToggleReminder(item) }
                            ) {
                                Icon(
                                    imageVector = if (item.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = "Toggle Reminder",
                                    tint = if (item.completed) JarvisEmeraldOnline else JarvisAmberGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (item.completed) JarvisTextMuted else JarvisTextPrimary,
                                        textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                    Text(
                                        text = "Time: ${item.scheduledTimeText}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = JarvisAmberGold
                                    )
                                }
                            }
                            IconButton(onClick = { onDeleteReminder(item.id) }) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete Reminder",
                                    tint = JarvisTextMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Call with Confirmation & Website Launcher
        GlassmorphicHudCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorderColor = JarvisEmeraldOnline
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = null,
                    tint = JarvisEmeraldOnline,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "VOICE CALL WITH CONFIRMATION",
                    style = MaterialTheme.typography.titleLarge,
                    color = JarvisEmeraldOnline
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = callName,
                    onValueChange = { callName = it },
                    label = { Text("Contact Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = callNumber,
                    onValueChange = { callNumber = it },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = { onRequestCallWithConfirmation(callName, callNumber) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = JarvisEmeraldOnline,
                    contentColor = JarvisBlack
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("initiate_call_button")
            ) {
                Text("INITIATE CALL (REQUIRES CONFIRMATION)", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = null,
                    tint = JarvisNeonCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "WEB PORTAL LAUNCHER",
                    style = MaterialTheme.typography.titleMedium,
                    color = JarvisNeonCyan
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = websiteInput,
                    onValueChange = { websiteInput = it },
                    label = { Text("Website URL or Search") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("website_url_input")
                )
                Button(
                    onClick = { onOpenWebsite(websiteInput) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisNeonCyan,
                        contentColor = JarvisBlack
                    ),
                    modifier = Modifier.testTag("open_website_button")
                ) {
                    Text("OPEN", fontWeight = FontWeight.Bold)
                }
            }
        }

        // 4. Installed Applications Launcher
        GlassmorphicHudCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorderColor = JarvisArcBlue
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Apps,
                    contentDescription = null,
                    tint = JarvisArcBlue,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "INSTALLED APPLICATIONS (${installedApps.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = JarvisArcBlue
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = appSearchQuery,
                    onValueChange = { appSearchQuery = it },
                    label = { Text("App Name (e.g. Settings, YouTube, Chrome)") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_app_query_input")
                )
                Button(
                    onClick = {
                        if (appSearchQuery.isNotBlank()) {
                            onOpenAppByQuery(appSearchQuery)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisArcBlue,
                        contentColor = JarvisBlack
                    ),
                    modifier = Modifier.testTag("open_app_query_button")
                ) {
                    Text("LAUNCH", fontWeight = FontWeight.Bold)
                }
            }

            if (installedApps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                val filtered = installedApps.filter {
                    appSearchQuery.isBlank() || it.appName.contains(appSearchQuery, ignoreCase = true)
                }.take(8)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    filtered.forEach { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(JarvisBlack.copy(alpha = 0.6f))
                                .border(1.dp, JarvisGlassBorder, RoundedCornerShape(10.dp))
                                .clickable { onLaunchApp(app) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = JarvisTextPrimary
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = JarvisTextMuted
                                )
                            }
                            Text(
                                text = "OPEN →",
                                style = MaterialTheme.typography.labelLarge,
                                color = JarvisNeonCyan
                            )
                        }
                    }
                }
            }
        }

        // 5. Notification Reader Panel
        GlassmorphicHudCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorderColor = JarvisNeonCyan
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = JarvisNeonCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "NOTIFICATION READER",
                        style = MaterialTheme.typography.titleLarge,
                        color = JarvisNeonCyan
                    )
                }

                if (!isNotificationAccessGranted) {
                    Button(
                        onClick = onOpenNotificationSettings,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = JarvisNeonCyan,
                            contentColor = JarvisBlack
                        ),
                        modifier = Modifier.testTag("grant_notification_access_button")
                    ) {
                        Text("GRANT ACCESS", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (!isNotificationAccessGranted) {
                Text(
                    text = "Grant Notification Listener permission so JARVIS can read incoming alerts aloud when you say \"Read my notifications\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JarvisTextSecondary
                )
            } else if (capturedNotifications.isEmpty()) {
                Text(
                    text = "Notification Listener is ACTIVE. No unread notifications in the status bar queue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JarvisEmeraldOnline
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    capturedNotifications.take(5).forEach { notif ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(JarvisBlack.copy(alpha = 0.6f))
                                .border(1.dp, JarvisGlassBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "${notif.appName} • ${notif.title}",
                                style = MaterialTheme.typography.titleMedium,
                                color = JarvisNeonCyan
                            )
                            if (notif.text.isNotBlank()) {
                                Text(
                                    text = notif.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = JarvisTextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
