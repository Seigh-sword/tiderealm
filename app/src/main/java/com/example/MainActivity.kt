package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.launcher.LauncherNotifier
import com.example.ui.screens.CharacterStudioScreen
import com.example.ui.screens.CutsceneOverlay
import com.example.ui.screens.GameScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MultiplayerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TiderelealmsLauncherScreen
import com.example.ui.screens.WorldsScreen
import com.example.ui.theme.TiderTheme

class MainActivity : ComponentActivity() {
    private val vm: TiderViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleLauncherIntent(intent)

        setContent {
            val settings by vm.settings.collectAsState()
            val screen by vm.screen.collectAsState()
            val worlds by vm.worlds.collectAsState()
            val hud by vm.hud.collectAsState()
            val toast by vm.toast.collectAsState()
            val dialog by vm.activeDialog.collectAsState()
            val panelOpen by vm.panelOpen.collectAsState()
            val panelTab by vm.panelTab.collectAsState()
            val uiVersion by vm.uiVersion.collectAsState()
            val btState by vm.bt.status.collectAsState()
            val isSpeaking by vm.voice.isSpeaking.collectAsState()
            val offlineVoiceAvail by vm.voice.availableOffline.collectAsState()
            val launcherState by vm.launcher.state.collectAsState()
            var studioReturn by remember { mutableStateOf(AppScreen.LAUNCHER) }

            TiderTheme(themeId = settings.theme) {
                Box(modifier = Modifier.fillMaxSize()) {
                    when (screen) {
                        AppScreen.LAUNCHER -> {
                            val _v = uiVersion
                            TiderelealmsLauncherScreen(
                                state = launcherState,
                                hud = hud,
                                settings = settings,
                                ttsReady = offlineVoiceAvail,
                                ttsStatus = when {
                                    isSpeaking -> "Speaking"
                                    offlineVoiceAvail -> "Offline Ready"
                                    else -> "Checking device TTS"
                                },
                                appearance = vm.engine.state.appearance,
                                worlds = worlds,
                                onQuickAppearance = { vm.saveAppearance(it) },
                                onOpenStudio = { studioReturn = AppScreen.LAUNCHER; vm.navigate(AppScreen.STUDIO) },
                                onLaunchProfile = { vm.launcher.startLaunchSequence(it) },
                                onSelectProfile = { vm.launcher.selectProfile(it) },
                                onRequestCreateProfile = { vm.launcher.requestCreateProfile(it) },
                                onConfirmTrust = { vm.launcher.confirmTrustPrompt() },
                                onDismissTrust = { vm.launcher.dismissTrustPrompt() },
                                onTogglePin = { vm.launcher.togglePinProfile(it) },
                                onDuplicateProfile = { vm.launcher.duplicateProfile(it) },
                                onDeleteProfile = { vm.launcher.deleteProfile(it) },
                                onUpdateProfileRepo = { pid, r -> vm.launcher.updateProfileRepo(pid, r) },
                                onUpdateProfileVersionTag = { pid, tag -> vm.launcher.updateProfileVersionTag(pid, tag) },
                                onToggleProfilePrereleases = { vm.launcher.updateProfilePrereleases(it) },
                                onUpdateProfileLaunchOpts = { pid, fps, eco -> vm.launcher.updateProfileLaunchOptions(pid, fps, eco) },
                                onRevokeTrust = { vm.launcher.revokeProfileTrust(it) },
                                onCheckProfileUpdates = { vm.launcher.checkProfileUpdates(it, false) },
                                onDownloadRelease = { pid, rel -> vm.launcher.downloadRelease(pid, rel) },
                                onCancelDownload = { vm.launcher.cancelDownload() },
                                onInstallRelease = { pid, rel -> vm.launcher.installRelease(pid, rel) },
                                onVerifyRelease = { pid, rel -> vm.launcher.verifyReleaseIntegrity(pid, rel) },
                                onOpenInstallSettings = { vm.launcher.openInstallPermissionSettings() },
                                onDeleteReleaseApk = { pid, rel -> vm.launcher.deleteReleaseApk(pid, rel) },
                                onOpenReleaseBrowser = { vm.launcher.openReleaseBrowser(it) },
                                onToggleNotifications = { vm.launcher.toggleNotificationsSheet(it) },
                                onMarkAllRead = { vm.launcher.markAllNotificationsRead() },
                                onClearNotifications = { vm.launcher.clearNotifications() },
                                onDismissNotification = { vm.launcher.dismissNotification(it) },
                                onUpdateSettings = { vm.updateSettings(it) },
                                onTestVoice = { sp, line -> vm.voice.speak(sp, line, force = true) },
                                onToggleAutoCheck = { vm.launcher.toggleAutoCheck() },
                                onSetOfflineMode = { vm.launcher.setOfflineMode(it) },
                                onToggleOsNotifications = { vm.launcher.toggleOsNotifications(it) },
                                onToggleLoadingTips = { vm.launcher.toggleLoadingTips() },
                                onResetLauncherDefaults = { vm.launcher.resetLauncherDefaults() },
                                onClearApkCache = { vm.launcher.clearApkAndReleaseCache() },
                                onExportBinary = { vm.launcher.exportBinaryBackup() },
                                onImportBinary = { vm.launcher.importBinaryBackup(it) },
                                onExportJson = { vm.launcher.exportJsonBackup() },
                                onImportJson = { vm.launcher.importJsonBackup(it) },
                                onOpenLatestChangelog = { vm.launcher.openLatestChangelog() },
                                onOpenChangelog = { pid, rel -> vm.launcher.openChangelog(pid, rel) },
                                onCloseChangelog = { vm.launcher.closeChangelog() },
                                onSendTestNotification = { vm.launcher.sendTestNotification() }
                            )
                        }
                        AppScreen.MENU -> {
                            val _v = uiVersion
                            MainMenuScreen(
                                hud = hud,
                                appearance = vm.engine.state.appearance,
                                onContinue = { vm.navigate(AppScreen.GAME) },
                                onWorlds = { vm.navigate(AppScreen.WORLDS) },
                                onMultiplayer = { vm.navigate(AppScreen.MULTIPLAYER) },
                                onSettings = { vm.navigate(AppScreen.SETTINGS) },
                                onStudio = { studioReturn = AppScreen.MENU; vm.navigate(AppScreen.STUDIO) },
                                onLauncher = { vm.navigate(AppScreen.LAUNCHER) },
                                onAppearanceChange = { o, s, h -> vm.updateAppearance(o, s, h) }
                            )
                        }
                        AppScreen.STUDIO -> {
                            val _v = uiVersion
                            CharacterStudioScreen(
                                initial = vm.engine.state.appearance,
                                onSave = { vm.saveAppearance(it) },
                                onBack = {
                                    if (vm.engine.paused) vm.navigate(AppScreen.GAME)
                                    else vm.navigate(studioReturn)
                                }
                            )
                        }
                        AppScreen.WORLDS -> WorldsScreen(
                            worlds = worlds,
                            currentWorldId = vm.engine.state.worldId,
                            onSelect = { vm.selectAndPlayWorld(it) },
                            onCreate = { vm.createAndPlayWorld(it) },
                            onDelete = { vm.deleteWorld(it) },
                            onBack = { vm.navigate(AppScreen.MENU) }
                        )
                        AppScreen.SETTINGS -> SettingsScreen(
                            settings = settings,
                            ttsReady = offlineVoiceAvail,
                            ttsStatus = when {
                                isSpeaking -> "Speaking"
                                offlineVoiceAvail -> "Offline Ready"
                                else -> "Checking device TTS"
                            },
                            onUpdate = { vm.updateSettings(it) },
                            onTestVoice = { sp, line -> vm.voice.speak(sp, line, force = true) },
                            onBack = {
                                if (panelOpen) vm.navigate(AppScreen.GAME)
                                else vm.navigate(AppScreen.MENU)
                            }
                        )
                        AppScreen.MULTIPLAYER -> MultiplayerScreen(
                            btState = btState,
                            requiredPermissions = vm.bt.requiredPermissions(),
                            onRefresh = { vm.bt.refreshState() },
                            onHost = { vm.hostBt() },
                            onConnect = { vm.connectBt(it) },
                            onDisconnect = { vm.bt.disconnect(true) },
                            onUpdateRules = { vm.updateBtRules(it) },
                            onStartDuel = { vm.startBtDuel(it) },
                            onResetScore = { vm.resetBtScore() },
                            onSendChat = { vm.bt.sendChat(it) },
                            onSendEmote = { vm.sendBtEmote(it) },
                            onSendGift = { k, id, q -> vm.sendBtGift(k, id, q) },
                            onSendHeal = { vm.sendBtHealPulse() },
                            onPingHere = { vm.sendBtPingHere() },
                            onPingCamp = { vm.sendBtPingCamp() },
                            onPingBoss = { vm.sendBtPingBoss() },
                            onWarpToPeer = { vm.warpToBtPeer() },
                            onBack = { vm.navigate(AppScreen.MENU) }
                        )
                        AppScreen.GAME -> GameScreen(
                            vm = vm,
                            hud = hud,
                            settings = settings,
                            toast = toast,
                            panelOpen = panelOpen,
                            panelTab = panelTab,
                            uiVersion = uiVersion,
                            onMenu = { vm.navigate(AppScreen.MENU) },
                            onSettings = { vm.navigate(AppScreen.SETTINGS) },
                            onMultiplayer = { vm.navigate(AppScreen.MULTIPLAYER) },
                            onStudio = { vm.engine.paused = true; vm.navigate(AppScreen.STUDIO) }
                        )
                    }

                    // Branching story cutscene / NPC dialogue overlay
                    dialog?.let { dlg ->
                        CutsceneOverlay(
                            dialog = dlg,
                            ttsEnabled = settings.ttsEnabled,
                            onToggleTts = { vm.updateSettings { it.copy(ttsEnabled = !it.ttsEnabled) } },
                            onReplayVoice = { vm.speakCurrentPanel(dlg, force = true) },
                            onAdvance = { vm.advanceDialog() },
                            onChoice = { vm.pickDialogChoice(it) },
                            onClose = { vm.closeDialog() }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLauncherIntent(intent)
    }

    private fun handleLauncherIntent(intent: Intent?) {
        if (intent == null) return
        val changelogTag = intent.getStringExtra(LauncherNotifier.EXTRA_OPEN_CHANGELOG_TAG)
        val profileId = intent.getStringExtra(LauncherNotifier.EXTRA_OPEN_PROFILE_ID)
        val openNotifs = intent.getBooleanExtra(LauncherNotifier.EXTRA_OPEN_NOTIFICATIONS, false)

        if (!changelogTag.isNullOrBlank()) {
            intent.removeExtra(LauncherNotifier.EXTRA_OPEN_CHANGELOG_TAG)
            intent.removeExtra(LauncherNotifier.EXTRA_OPEN_PROFILE_ID)
            vm.navigate(AppScreen.LAUNCHER)
            vm.launcher.openChangelogByTag(profileId, changelogTag)
        } else if (openNotifs) {
            intent.removeExtra(LauncherNotifier.EXTRA_OPEN_NOTIFICATIONS)
            vm.navigate(AppScreen.LAUNCHER)
            vm.launcher.toggleNotificationsSheet(true)
        }
    }

    override fun onPause() {
        super.onPause()
        vm.onPause()
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }
}
