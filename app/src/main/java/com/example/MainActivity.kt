package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.ui.screens.CharacterStudioScreen
import com.example.ui.screens.CutsceneOverlay
import com.example.ui.screens.GameScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MultiplayerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WorldsScreen
import com.example.ui.theme.TiderTheme

class MainActivity : ComponentActivity() {
    private val vm: TiderViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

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

            TiderTheme(themeId = settings.theme) {
                Box(modifier = Modifier.fillMaxSize()) {
                    when (screen) {
                        AppScreen.MENU -> {
                            val _v = uiVersion
                            MainMenuScreen(
                                hud = hud,
                                appearance = vm.engine.state.appearance,
                                onContinue = { vm.navigate(AppScreen.GAME) },
                                onWorlds = { vm.navigate(AppScreen.WORLDS) },
                                onMultiplayer = { vm.navigate(AppScreen.MULTIPLAYER) },
                                onSettings = { vm.navigate(AppScreen.SETTINGS) },
                                onStudio = { vm.navigate(AppScreen.STUDIO) },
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
                                    else vm.navigate(AppScreen.MENU)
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

    override fun onPause() {
        super.onPause()
        vm.onPause()
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }
}
