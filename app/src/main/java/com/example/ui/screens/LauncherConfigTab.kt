package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.AppThemeId
import com.example.game.DayLength
import com.example.game.FpsMode
import com.example.game.QualityLevel
import com.example.game.SettingsState
import com.example.launcher.LauncherUiState
import com.example.launcher.LauncherVersion
import com.example.ui.components.PixelBar
import com.example.ui.components.PixelButton
import com.example.ui.components.PixelChip
import com.example.ui.components.PixelDivider
import com.example.ui.components.PixelInk
import com.example.ui.components.PixelLauncherIcon
import com.example.ui.components.PixelPanel
import com.example.ui.components.PixelText
import com.example.ui.components.PxIcon
import com.example.ui.theme.LocalTiderPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Unified CONFIG tab replacing old SETTINGS and JSON DATA tabs.
 * Hosts Game/Theme/Audio/Offline-TTS Config, Launcher/Notifications/Offline Config,
 * TDRB Binary Compression Engine telemetry, Storage Manager, and dual .TDRB/.JSON backups.
 */
@Composable
fun LauncherConfigTab(
    state: LauncherUiState,
    settings: SettingsState,
    ttsReady: Boolean,
    ttsStatus: String,
    onUpdateSettings: ((SettingsState) -> SettingsState) -> Unit,
    onTestVoice: (String, String) -> Unit,
    onToggleAutoCheck: () -> Unit,
    onSetOfflineMode: (Boolean) -> Unit,
    onToggleOsNotifications: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit,
    onToggleLoadingTips: () -> Unit,
    onResetLauncherDefaults: () -> Unit,
    onClearApkCache: () -> Unit,
    onExportBinary: () -> ByteArray,
    onImportBinary: (ByteArray) -> Unit,
    onExportJson: () -> String,
    onImportJson: (String) -> Unit
) {
    val p = LocalTiderPalette.current
    val context = LocalContext.current
    val stats = state.binaryStats
    var pendingTestAlert by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onToggleOsNotifications(granted)
        if (granted && pendingTestAlert) {
            onSendTestNotification()
        }
        pendingTestAlert = false
    }

    val exportTdrb = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(onExportBinary()) } }
        }
    }
    val importTdrb = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }
                .getOrNull()?.let(onImportBinary)
        }
    }
    val exportJson = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(onExportJson().toByteArray(Charsets.UTF_8)) } }
        }
    }
    val importJson = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } }
                .getOrNull()?.let(onImportJson)
        }
    }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Left Column: Theme, Performance, Audio, Offline NPC TTS, Gameplay Auto
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelPanel(fill = p.surface, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PixelText("THEME & DISPLAY", color = p.primary, size = 7.8.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        AppThemeId.entries.take(2).forEach { id ->
                            val sel = settings.theme == id
                            PixelButton(
                                text = id.label.uppercase(),
                                fill = if (sel) p.gold else p.card,
                                textColor = if (sel) PixelInk else p.text,
                                fontSize = 6.sp,
                                minHeight = 48.dp,
                                onClick = { onUpdateSettings { it.copy(theme = id) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        AppThemeId.entries.drop(2).forEach { id ->
                            val sel = settings.theme == id
                            PixelButton(
                                text = id.label.uppercase(),
                                fill = if (sel) p.gold else p.card,
                                textColor = if (sel) PixelInk else p.text,
                                fontSize = 6.sp,
                                minHeight = 48.dp,
                                onClick = { onUpdateSettings { it.copy(theme = id) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        FpsMode.entries.forEach { m ->
                            val sel = settings.fpsMode == m
                            PixelButton(
                                text = m.label.uppercase(),
                                fill = if (sel) p.good else p.card,
                                textColor = if (sel) PixelInk else p.text,
                                fontSize = 5.8.sp,
                                minHeight = 48.dp,
                                onClick = { onUpdateSettings { it.copy(fpsMode = m) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        QualityLevel.entries.forEach { q ->
                            val sel = settings.quality == q
                            PixelButton(
                                text = "GFX:${q.label.uppercase()}",
                                fill = if (sel) p.secondary else p.card,
                                textColor = if (sel) PixelInk else p.text,
                                fontSize = 5.6.sp,
                                minHeight = 48.dp,
                                onClick = { onUpdateSettings { it.copy(quality = q, particles = q) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            PixelPanel(fill = p.surface, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    PixelText("AUDIO & OFFLINE NPC VOICE", color = p.primary, size = 7.8.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ConfigToggle("SFX", settings.sound, Modifier.weight(1f)) { onUpdateSettings { it.copy(sound = !it.sound) } }
                        ConfigToggle("MUSIC", settings.music, Modifier.weight(1f)) { onUpdateSettings { it.copy(music = !it.music) } }
                    }
                    PixelText("SFX ${(settings.sfxVolume * 100).toInt()}%  ·  MUSIC ${(settings.musicVolume * 100).toInt()}%", color = p.textMuted, size = 5.6.sp)
                    Slider(value = settings.sfxVolume, onValueChange = { v -> onUpdateSettings { it.copy(sfxVolume = v) } }, colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.primary))
                    Slider(value = settings.musicVolume, onValueChange = { v -> onUpdateSettings { it.copy(musicVolume = v) } }, colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.secondary))
                    PixelDivider()
                    ConfigToggle(
                        label = if (settings.ttsEnabled) "NPC VOICE (TTS): ON" else "NPC VOICE (TTS): OFF",
                        checked = settings.ttsEnabled,
                        modifier = Modifier.fillMaxWidth().testTag("config_tts_toggle")
                    ) { onUpdateSettings { it.copy(ttsEnabled = !it.ttsEnabled) } }
                    PixelText("Local device TTS (off by default) · ${if (ttsReady) "READY" else ttsStatus.uppercase()}", color = p.textMuted, size = 5.3.sp)
                    if (settings.ttsEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                            PixelButton("MIRA", onClick = { onTestVoice("MIRA", "Fine wares and bright bells!") }, fill = Color(0xFF4A3573), fontSize = 5.8.sp, minHeight = 48.dp, modifier = Modifier.weight(1f))
                            PixelButton("WREN", onClick = { onTestVoice("WREN", "Listen closely. The ninth bell hums.") }, fill = Color(0xFF1F5D6B), fontSize = 5.8.sp, minHeight = 48.dp, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            PixelPanel(fill = p.surface, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PixelText("GAMEPLAY & ACCESSIBILITY", color = p.primary, size = 7.8.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        DayLength.entries.forEach { d ->
                            val sel = settings.dayLength == d
                            PixelButton(
                                text = "DAY:${d.label.uppercase()}",
                                fill = if (sel) p.gold else p.card,
                                textColor = if (sel) PixelInk else p.text,
                                fontSize = 5.5.sp,
                                minHeight = 48.dp,
                                onClick = { onUpdateSettings { it.copy(dayLength = d) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ConfigToggle("AUTO FIGHT", settings.autoFight, Modifier.weight(1f)) { onUpdateSettings { it.copy(autoFight = !it.autoFight) } }
                        ConfigToggle("AUTO MINE", settings.autoMine, Modifier.weight(1f)) { onUpdateSettings { it.copy(autoMine = !it.autoMine) } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ConfigToggle("SHAKE", settings.shake, Modifier.weight(1f)) { onUpdateSettings { it.copy(shake = !it.shake) } }
                        ConfigToggle("SHOW FPS", settings.showFps, Modifier.weight(1f)) { onUpdateSettings { it.copy(showFps = !it.showFps) } }
                    }
                }
            }
        }

        // Right Column: Launcher Config, Notifications, TDRB Binary Engine Stats, Dual Backups (.TDRB & .JSON)
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelPanel(fill = p.surface, border = p.primary, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelLauncherIcon(PxIcon.BINARY, size = 18.dp)
                        PixelText("TDRB BINARY STORAGE", color = p.primary, size = 7.8.sp)
                    }
                    PixelText(
                        "All launcher config, profiles, tags & notifications are stored in compressed binary files using a frequency-sorted char map + Deflate + CRC32.",
                        color = p.textMuted,
                        size = 5.4.sp,
                        maxLines = 3
                    )
                    val ratio = if (stats.rawBytes > 0) (stats.compressedBytes.toFloat() / stats.rawBytes.toFloat()).coerceIn(0.05f, 1f) else 0.5f
                    PixelBar(
                        fraction = ratio,
                        fillColor = p.good,
                        label = "${LauncherVersion.formatBytes(stats.compressedBytes.toLong())} / ${LauncherVersion.formatBytes(stats.rawBytes.toLong())} (${stats.savedPercent}% SAVED)",
                        height = 16.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelChip("${stats.charMapSize} CHAR MAP", color = p.secondary, fontSize = 5.3.sp)
                        PixelChip("CRC ${stats.crc32Hex}", color = p.good, fontSize = 5.3.sp)
                        PixelChip("${stats.fileCount} .TDRB", color = p.primary, fontSize = 5.3.sp)
                    }
                    PixelDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        PixelText("APKS: ${LauncherVersion.formatBytes(stats.totalApkBytes)}", color = p.textMuted, size = 5.5.sp)
                        PixelText("WORLDS: ${LauncherVersion.formatBytes(stats.totalWorldBytes)}", color = p.textMuted, size = 5.5.sp)
                    }
                }
            }

            // Dual Backup Export/Import (.TDRB Binary & .JSON Config)
            PixelPanel(fill = p.surface, border = p.gold, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelLauncherIcon(PxIcon.JSON_DOC, size = 18.dp)
                        PixelText("CONFIG & DATA BACKUPS", color = p.gold, size = 7.8.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        PixelButton(
                            text = "EXPORT .TDRB",
                            fill = p.gold,
                            textColor = PixelInk,
                            fontSize = 6.sp,
                            minHeight = 48.dp,
                            onClick = {
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                exportTdrb.launch("tiderelealms_$stamp.tdrb")
                            },
                            modifier = Modifier.weight(1f).testTag("export_tdrb_button")
                        )
                        PixelButton(
                            text = "IMPORT .TDRB",
                            fill = Color(0xFF233863),
                            fontSize = 6.sp,
                            minHeight = 48.dp,
                            onClick = { importTdrb.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f).testTag("import_tdrb_button")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        PixelButton(
                            text = "EXPORT .JSON",
                            fill = p.primary,
                            textColor = PixelInk,
                            fontSize = 6.sp,
                            minHeight = 48.dp,
                            onClick = {
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                exportJson.launch("tiderelealms_config_$stamp.json")
                            },
                            modifier = Modifier.weight(1f).testTag("export_json_config_button")
                        )
                        PixelButton(
                            text = "IMPORT .JSON",
                            fill = Color(0xFF1F473D),
                            fontSize = 6.sp,
                            minHeight = 48.dp,
                            onClick = { importJson.launch(arrayOf("application/json", "text/plain")) },
                            modifier = Modifier.weight(1f).testTag("import_json_config_button")
                        )
                    }
                }
            }

            // Launcher Behavior, Notifications & Maintenance
            PixelPanel(fill = p.surface, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PixelText("LAUNCHER & ALERTS", color = p.primary, size = 7.8.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ConfigToggle("AUTO CHECK", state.config.autoCheckOnStart, Modifier.weight(1f)) { onToggleAutoCheck() }
                        ConfigToggle("OFFLINE MODE", state.config.offlineMode, Modifier.weight(1f)) { onSetOfflineMode(!state.config.offlineMode) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ConfigToggle("OS ALERTS", state.config.osNotificationsEnabled, Modifier.weight(1f)) {
                            if (!state.config.osNotificationsEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onToggleOsNotifications(!state.config.osNotificationsEnabled)
                            }
                        }
                        ConfigToggle("LAUNCH TIPS", state.config.showLoadingTips, Modifier.weight(1f)) { onToggleLoadingTips() }
                    }
                    PixelDivider()
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        PixelButton(
                            text = "TEST ALERT",
                            fill = Color(0xFF1F475C),
                            fontSize = 5.6.sp,
                            minHeight = 48.dp,
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    pendingTestAlert = true
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onSendTestNotification()
                                }
                            },
                            modifier = Modifier.weight(1.05f).testTag("config_test_alert_button")
                        )
                        PixelButton("CLEAR APKS", fill = Color(0xFF6B1E2A), fontSize = 5.6.sp, minHeight = 48.dp, onClick = onClearApkCache, modifier = Modifier.weight(1f))
                        PixelButton("RESET CFG", fill = Color(0xFF4A311D), fontSize = 5.6.sp, minHeight = 48.dp, onClick = onResetLauncherDefaults, modifier = Modifier.weight(0.95f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfigToggle(label: String, checked: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalTiderPalette.current
    PixelButton(
        text = label,
        sprite = if (checked) "check" else null,
        fill = if (checked) Color(0xFF1F6E4A) else Color(0xFF202B45),
        textColor = if (checked) Color(0xFFE6FFEF) else p.textMuted,
        fontSize = 5.8.sp,
        minHeight = 48.dp,
        onClick = onClick,
        modifier = modifier
    )
}
