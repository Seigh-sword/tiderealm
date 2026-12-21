package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.multiplayer.BtMatchMode
import com.example.multiplayer.BtPeerDevice
import com.example.multiplayer.BtRules
import com.example.multiplayer.BtStatusState
import com.example.ui.components.PixelButton
import com.example.ui.components.PixelChip
import com.example.ui.components.PixelDivider
import com.example.ui.components.PixelInk
import com.example.ui.components.PixelPanel
import com.example.ui.components.PixelSpriteIcon
import com.example.ui.components.PixelText
import com.example.ui.components.pixelFrame
import com.example.ui.theme.LocalTiderPalette
import com.example.ui.theme.PixelFont

@Composable
fun MultiplayerScreen(
    btState: BtStatusState,
    requiredPermissions: Array<String>,
    onRefresh: () -> Unit,
    onHost: () -> Unit,
    onConnect: (BtPeerDevice) -> Unit,
    onDisconnect: () -> Unit,
    onUpdateRules: ((BtRules) -> BtRules) -> Unit,
    onStartDuel: (Int) -> Unit,
    onResetScore: () -> Unit,
    onSendChat: (String) -> Unit,
    onSendEmote: (String) -> Unit,
    onSendGift: (kind: String, itemId: String, qty: Int) -> Unit,
    onSendHeal: () -> Unit,
    onPingHere: () -> Unit,
    onPingCamp: () -> Unit,
    onPingBoss: () -> Unit,
    onWarpToPeer: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val p = LocalTiderPalette.current
    var tab by remember { mutableIntStateOf(0) }
    var permNote by remember { mutableStateOf("") }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var chatDraft by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { onRefresh() }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        val action = pendingAction
        pendingAction = null
        if (res.values.all { it }) {
            permNote = ""
            onRefresh()
            action?.invoke()
        } else {
            permNote = "Bluetooth permission required for offline multiplayer."
        }
    }

    fun requestPermsThen(action: () -> Unit) {
        if (btState.hasPermissions || requiredPermissions.isEmpty()) {
            permNote = ""
            action()
        } else {
            pendingAction = action
            permLauncher.launch(requiredPermissions)
        }
    }

    val connected = btState.mode == "CONNECTED"
    val modeChipColor = when (btState.mode) {
        "CONNECTED" -> p.good
        "HOSTING", "CONNECTING" -> p.gold
        else -> p.primary
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .safeDrawingPadding()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top Header + Tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PixelButton(
                "< BACK",
                onClick = onBack,
                fill = Color(0xFF1F2F52),
                fontSize = 7.5.sp,
                minHeight = 48.dp,
                modifier = Modifier.width(96.dp).testTag("bt_back_button")
            )
            PixelButton(
                "LOBBY",
                sprite = "crown",
                fill = if (tab == 0) p.gold else p.card,
                textColor = if (tab == 0) PixelInk else p.text,
                fontSize = 7.sp,
                minHeight = 48.dp,
                onClick = { tab = 0 },
                modifier = Modifier.weight(1f).testTag("bt_tab_lobby")
            )
            PixelButton(
                "PVP & RULES",
                sprite = "sword",
                fill = if (tab == 1) Color(0xFFE83A4A) else p.card,
                textColor = if (tab == 1) Color.White else p.text,
                fontSize = 7.sp,
                minHeight = 48.dp,
                onClick = { tab = 1 },
                modifier = Modifier.weight(1.1f).testTag("bt_tab_rules")
            )
            PixelButton(
                "TRADE & COMMS",
                sprite = "gift".let { "chestGold" },
                fill = if (tab == 2) p.secondary else p.card,
                textColor = if (tab == 2) PixelInk else p.text,
                fontSize = 7.sp,
                minHeight = 48.dp,
                onClick = { tab = 2 },
                modifier = Modifier.weight(1.2f).testTag("bt_tab_trade")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (connected && btState.rttMs >= 0) {
                    PixelChip("${btState.rttMs}ms", color = if (btState.rttMs < 90) p.good else p.gold, fontSize = 6.sp)
                }
                PixelChip(btState.mode, color = modeChipColor, fontSize = 6.sp)
            }
        }

        when (tab) {
            0 -> LobbyTab(
                btState = btState,
                connected = connected,
                permNote = permNote,
                onHost = { requestPermsThen(onHost) },
                onRefresh = { requestPermsThen(onRefresh) },
                onConnect = { dev -> requestPermsThen { onConnect(dev) } },
                onDisconnect = onDisconnect
            )
            1 -> RulesAndPvpTab(
                btState = btState,
                connected = connected,
                onUpdateRules = onUpdateRules,
                onStartDuel = onStartDuel,
                onResetScore = onResetScore
            )
            else -> TradeAndCommsTab(
                btState = btState,
                connected = connected,
                chatDraft = chatDraft,
                onChatDraftChange = { if (it.length <= 72) chatDraft = it },
                onSendChat = {
                    if (chatDraft.isNotBlank()) { onSendChat(chatDraft); chatDraft = "" }
                },
                onQuickChat = onSendChat,
                onSendEmote = onSendEmote,
                onSendGift = onSendGift,
                onSendHeal = onSendHeal,
                onPingHere = onPingHere,
                onPingCamp = onPingCamp,
                onPingBoss = onPingBoss,
                onWarpToPeer = onWarpToPeer
            )
        }
    }
}

@Composable
private fun LobbyTab(
    btState: BtStatusState,
    connected: Boolean,
    permNote: String,
    onHost: () -> Unit,
    onRefresh: () -> Unit,
    onConnect: (BtPeerDevice) -> Unit,
    onDisconnect: () -> Unit
) {
    val p = LocalTiderPalette.current
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PixelPanel(
            fill = p.surface,
            contentPadding = PaddingValues(10.dp),
            modifier = Modifier.weight(0.95f).fillMaxHeight()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                PixelText("OFFLINE BLUETOOTH MULTIPLAYER", color = p.primary, size = 8.5.sp)
                PixelText(btState.statusText, color = p.gold, size = 6.5.sp, maxLines = 2)
                if (connected && btState.peerName.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        PixelSpriteIcon("player", size = 22.dp)
                        PixelText(
                            "${if (btState.rules.pvpEnabled) "RIVAL" else "ALLY"}: ${btState.peerName.uppercase()}",
                            color = if (btState.rules.pvpEnabled) p.danger else p.good,
                            size = 7.sp
                        )
                        if (btState.isHost) PixelChip("HOST", color = p.gold, fontSize = 5.5.sp)
                    }
                }
                PixelText(
                    "Pair two phones in Android Bluetooth Settings, then HOST on one phone and JOIN from the other. Zero internet needed!",
                    color = p.textMuted,
                    size = 6.sp,
                    maxLines = 3
                )
                if (permNote.isNotEmpty()) PixelText(permNote, color = p.danger, size = 6.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PixelButton(
                        "HOST LOBBY",
                        sprite = "crown",
                        fill = p.gold,
                        textColor = PixelInk,
                        fontSize = 7.5.sp,
                        minHeight = 48.dp,
                        onClick = onHost,
                        modifier = Modifier.weight(1f).testTag("bt_host_button")
                    )
                    PixelButton(
                        "REFRESH",
                        sprite = "arrows",
                        fill = Color(0xFF21365F),
                        fontSize = 7.5.sp,
                        minHeight = 48.dp,
                        onClick = onRefresh,
                        modifier = Modifier.weight(1f).testTag("bt_refresh_button")
                    )
                }
                if (btState.mode != "IDLE") {
                    PixelButton(
                        "DISCONNECT",
                        fill = Color(0xFF6E1F2A),
                        fontSize = 7.5.sp,
                        minHeight = 48.dp,
                        onClick = onDisconnect,
                        modifier = Modifier.fillMaxWidth().testTag("bt_disconnect_button")
                    )
                }
                if (btState.log.isNotEmpty()) {
                    PixelDivider()
                    PixelText("ACTIVITY LOG", color = p.textMuted, size = 6.sp)
                    btState.log.take(5).forEach { line ->
                        PixelText("> $line", color = p.text, size = 5.5.sp, maxLines = 1)
                    }
                }
            }
        }

        PixelPanel(
            fill = p.surface,
            contentPadding = PaddingValues(10.dp),
            modifier = Modifier.weight(1.05f).fillMaxHeight()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PixelText("PAIRED DEVICES (${btState.pairedDevices.size})", color = p.primary, size = 8.5.sp)
                if (btState.pairedDevices.isEmpty()) {
                    PixelText(
                        if (!btState.supported) "Bluetooth is not available on this device."
                        else if (!btState.hasPermissions) "Tap REFRESH to grant Bluetooth permissions."
                        else if (!btState.btEnabled) "Turn on Bluetooth in system settings, then tap REFRESH."
                        else "No paired Bluetooth devices found. Pair in phone Settings first or tap REFRESH.",
                        color = p.textMuted,
                        size = 7.sp,
                        maxLines = 4
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(btState.pairedDevices, key = { it.address }) { dev ->
                            PixelPanel(fill = p.card, contentPadding = PaddingValues(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PixelSpriteIcon("player", size = 28.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        PixelText(dev.name.uppercase(), color = p.text, size = 8.sp, maxLines = 1)
                                        PixelText(dev.address, color = p.textMuted, size = 6.sp)
                                    }
                                    PixelButton(
                                        "JOIN",
                                        fill = p.good,
                                        textColor = PixelInk,
                                        fontSize = 7.5.sp,
                                        minHeight = 48.dp,
                                        onClick = { onConnect(dev) },
                                        modifier = Modifier.width(80.dp).testTag("bt_join_${dev.address}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RulesAndPvpTab(
    btState: BtStatusState,
    connected: Boolean,
    onUpdateRules: ((BtRules) -> BtRules) -> Unit,
    onStartDuel: (Int) -> Unit,
    onResetScore: () -> Unit
) {
    val p = LocalTiderPalette.current
    val r = btState.rules
    val sc = btState.score

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Left: Match mode + PvP + Friendly Fire toggles
        PixelPanel(
            fill = p.surface,
            contentPadding = PaddingValues(10.dp),
            modifier = Modifier.weight(1.15f).fillMaxHeight()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                PixelText("MATCH MODE & COMBAT RULES", color = p.gold, size = 8.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                    BtMatchMode.entries.forEach { m ->
                        val sel = r.matchMode == m
                        PixelButton(
                            m.label,
                            fill = if (sel) p.gold else p.card,
                            textColor = if (sel) PixelInk else p.text,
                            fontSize = 6.5.sp,
                            minHeight = 48.dp,
                            onClick = {
                                onUpdateRules {
                                    it.copy(
                                        matchMode = m,
                                        pvpEnabled = if (m == BtMatchMode.DUEL || m == BtMatchMode.KING) true else it.pvpEnabled
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("bt_mode_${m.id}")
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    PixelButton(
                        text = if (r.pvpEnabled) "PVP: ON" else "PVP: OFF",
                        sprite = if (r.pvpEnabled) "sword" else "shield",
                        fill = if (r.pvpEnabled) Color(0xFFB4233C) else Color(0xFF1F2F52),
                        fontSize = 7.sp,
                        minHeight = 48.dp,
                        onClick = { onUpdateRules { it.copy(pvpEnabled = !it.pvpEnabled) } },
                        modifier = Modifier.weight(1f).testTag("bt_pvp_toggle")
                    )
                    PixelButton(
                        text = if (r.friendlyFire) "FF: ON" else "FF: OFF",
                        sprite = if (r.friendlyFire) "fire1" else "check",
                        fill = if (r.friendlyFire) Color(0xFFD97706) else Color(0xFF1F2F52),
                        fontSize = 7.sp,
                        minHeight = 48.dp,
                        onClick = { onUpdateRules { it.copy(friendlyFire = !it.friendlyFire) } },
                        modifier = Modifier.weight(1f).testTag("bt_ff_toggle")
                    )
                }

                if (r.friendlyFire) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        PixelText("FF DMG:", color = Color(0xFFFFB86B), size = 6.5.sp)
                        listOf(0.25f to "25%", 0.5f to "50%", 1.0f to "100%").forEach { (scale, lbl) ->
                            val sel = kotlin.math.abs(r.ffScale - scale) < 0.05f
                            PixelButton(
                                lbl,
                                fill = if (sel) Color(0xFFD97706) else p.card,
                                textColor = if (sel) PixelInk else p.text,
                                fontSize = 6.5.sp,
                                minHeight = 48.dp,
                                onClick = { onUpdateRules { it.copy(ffScale = scale) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    PixelButton(
                        text = if (r.sharedRewards) "LOOT SHARE: ON" else "LOOT SHARE: OFF",
                        sprite = "coin",
                        fill = if (r.sharedRewards) Color(0xFF1F6E4A) else Color(0xFF202B45),
                        fontSize = 6.sp,
                        minHeight = 48.dp,
                        onClick = { onUpdateRules { it.copy(sharedRewards = !it.sharedRewards) } },
                        modifier = Modifier.weight(1f).testTag("bt_shared_toggle")
                    )
                    PixelButton(
                        text = if (r.reviveEnabled) "REVIVE: ON" else "REVIVE: OFF",
                        sprite = "heart",
                        fill = if (r.reviveEnabled) Color(0xFF1D6278) else Color(0xFF202B45),
                        fontSize = 6.sp,
                        minHeight = 48.dp,
                        onClick = { onUpdateRules { it.copy(reviveEnabled = !it.reviveEnabled) } },
                        modifier = Modifier.weight(1f).testTag("bt_revive_toggle")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelText("KO LIMIT:", color = p.textMuted, size = 6.5.sp)
                    listOf(3, 5, 10).forEach { lim ->
                        val sel = r.scoreLimit == lim
                        PixelButton(
                            "FT$lim",
                            fill = if (sel) p.primary else p.card,
                            textColor = if (sel) PixelInk else p.text,
                            fontSize = 6.5.sp,
                            minHeight = 48.dp,
                            onClick = { onUpdateRules { it.copy(scoreLimit = lim) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Right: Live VS Scoreboard & Duel launcher
        PixelPanel(
            fill = p.surface,
            border = if (sc.duelActive) p.danger else PixelInk,
            borderWidth = 2.5.dp,
            contentPadding = PaddingValues(10.dp),
            modifier = Modifier.weight(0.85f).fillMaxHeight()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            ) {
                PixelText(if (sc.duelActive) "DUEL IN PROGRESS!" else "VS SCOREBOARD", color = if (sc.duelActive) p.danger else p.gold, size = 8.5.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        PixelText(btState.myName.take(8).uppercase(), color = p.primary, size = 6.5.sp)
                        PixelText("${sc.myKills}", color = Color.White, size = 18.sp)
                        PixelText("W:${sc.myDuelsWon} D:${sc.myDeaths}", color = p.textMuted, size = 5.5.sp)
                    }
                    PixelText("VS", color = p.gold, size = 11.sp)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        PixelText(btState.peerName.ifBlank { "ALLY" }.take(8).uppercase(), color = p.danger, size = 6.5.sp)
                        PixelText("${sc.peerKills}", color = Color.White, size = 18.sp)
                        PixelText("W:${sc.peerDuelsWon} D:${sc.peerDeaths}", color = p.textMuted, size = 5.5.sp)
                    }
                }
                if (sc.duelWinner.isNotBlank()) {
                    PixelChip("CHAMPION: ${sc.duelWinner.uppercase()}", color = p.gold, sprite = "crown", fontSize = 6.sp)
                }
                PixelDivider()
                PixelButton(
                    text = "START DUEL (FT${r.scoreLimit})",
                    sprite = "sword",
                    fill = Color(0xFFE83A4A),
                    fontSize = 7.5.sp,
                    minHeight = 48.dp,
                    onClick = { onStartDuel(r.scoreLimit) },
                    modifier = Modifier.fillMaxWidth().testTag("bt_start_duel")
                )
                PixelButton(
                    text = "RESET SCORE",
                    fill = Color(0xFF283554),
                    fontSize = 7.sp,
                    minHeight = 48.dp,
                    onClick = onResetScore,
                    modifier = Modifier.fillMaxWidth().testTag("bt_reset_score")
                )
                if (!connected) {
                    PixelText("Rules sync automatically once linked via Bluetooth.", color = p.textMuted, size = 5.5.sp, maxLines = 2)
                }
            }
        }
    }
}

@Composable
private fun TradeAndCommsTab(
    btState: BtStatusState,
    connected: Boolean,
    chatDraft: String,
    onChatDraftChange: (String) -> Unit,
    onSendChat: () -> Unit,
    onQuickChat: (String) -> Unit,
    onSendEmote: (String) -> Unit,
    onSendGift: (kind: String, itemId: String, qty: Int) -> Unit,
    onSendHeal: () -> Unit,
    onPingHere: () -> Unit,
    onPingCamp: () -> Unit,
    onPingBoss: () -> Unit,
    onWarpToPeer: () -> Unit
) {
    val p = LocalTiderPalette.current
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Left: Gifts, Support, Pings, Warp
        PixelPanel(
            fill = p.surface,
            contentPadding = PaddingValues(10.dp),
            modifier = Modifier.weight(1.05f).fillMaxHeight()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                PixelText("CO-OP SUPPORT & PING", color = p.gold, size = 7.5.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                    PixelButton("HEAL/REV", sprite = "heart", fill = Color(0xFF1F6E4A), fontSize = 6.sp, minHeight = 48.dp, onClick = onSendHeal, modifier = Modifier.weight(1f).testTag("bt_heal_btn"))
                    PixelButton("WARP ALLY", sprite = "warppad", fill = Color(0xFF1E5D7A), fontSize = 6.sp, minHeight = 48.dp, onClick = onWarpToPeer, modifier = Modifier.weight(1f).testTag("bt_warp_btn"))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                    PixelButton("PING HERE", sprite = "star", fill = Color(0xFF3E4D75), fontSize = 5.5.sp, minHeight = 48.dp, onClick = onPingHere, modifier = Modifier.weight(1f))
                    PixelButton("PING CAMP", sprite = "tent", fill = Color(0xFF4D4226), fontSize = 5.5.sp, minHeight = 48.dp, onClick = onPingCamp, modifier = Modifier.weight(1f))
                    PixelButton("PING BOSS", sprite = "skull", fill = Color(0xFF5A2030), fontSize = 5.5.sp, minHeight = 48.dp, onClick = onPingBoss, modifier = Modifier.weight(1f))
                }
                PixelDivider()
                PixelText("SEND REAL GIFT TO ALLY", color = p.primary, size = 7.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    PixelButton("50G", sprite = "coin", fill = Color(0xFF5C471B), fontSize = 6.5.sp, minHeight = 48.dp, onClick = { onSendGift("gold", "gold", 50) }, modifier = Modifier.weight(1f))
                    PixelButton("1 POT", sprite = "potion", fill = Color(0xFF5A1F2C), fontSize = 6.5.sp, minHeight = 48.dp, onClick = { onSendGift("potion", "potion", 1) }, modifier = Modifier.weight(1f))
                    PixelButton("2 FOOD", sprite = "apple", fill = Color(0xFF28522E), fontSize = 6.5.sp, minHeight = 48.dp, onClick = { onSendGift("food", "food", 2) }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    PixelButton("1 GEM", sprite = "gem", fill = Color(0xFF3A2963), fontSize = 6.5.sp, minHeight = 48.dp, onClick = { onSendGift("gems", "gem", 1) }, modifier = Modifier.weight(1f))
                    PixelButton("5 WOOD", sprite = "log", fill = Color(0xFF4A3622), fontSize = 6.sp, minHeight = 48.dp, onClick = { onSendGift("mat", "wood", 5) }, modifier = Modifier.weight(1f))
                    PixelButton("5 IRON", sprite = "rock", fill = Color(0xFF334155), fontSize = 6.sp, minHeight = 48.dp, onClick = { onSendGift("mat", "iron", 5) }, modifier = Modifier.weight(1f))
                }
                if (!connected) {
                    PixelText("Connect via Lobby to trade, heal, or ping.", color = p.textMuted, size = 5.5.sp)
                }
            }
        }

        // Right: Emotes + Live Chat Feed + Input
        PixelPanel(
            fill = p.surface,
            contentPadding = PaddingValues(10.dp),
            modifier = Modifier.weight(0.95f).fillMaxHeight()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
                PixelText("EMOTES & LIVE CHAT", color = p.gold, size = 7.5.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("GG!", "NICE!", "HELP!", "DUEL?").forEach { em ->
                        PixelButton(em, fill = Color(0xFF2B3F6B), fontSize = 6.sp, minHeight = 48.dp, onClick = { onSendEmote(em) }, modifier = Modifier.weight(1f))
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pixelFrame(fill = Color(0xFF0A101E), border = PixelInk, shadowOffset = 0.dp, showShadow = false)
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (btState.chat.isEmpty()) {
                        item { PixelText("No messages yet.", color = p.textMuted, size = 6.sp) }
                    } else {
                        items(btState.chat) { entry ->
                            val col = when {
                                entry.isSystem -> p.gold
                                entry.isMine -> p.primary
                                else -> p.good
                            }
                            PixelText(
                                if (entry.isSystem) "* ${entry.text}" else "${entry.sender.take(8)}: ${entry.text}",
                                color = col,
                                size = 6.sp,
                                maxLines = 2
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .pixelFrame(fill = Color(0xFF0A101E), border = p.border, shadowOffset = 0.dp, showShadow = false)
                            .padding(horizontal = 8.dp, vertical = 12.dp)
                    ) {
                        if (chatDraft.isEmpty()) {
                            Text("Type message...", style = TextStyle(fontFamily = PixelFont, fontSize = 6.5.sp, color = Color(0xFF64748B)))
                        }
                        BasicTextField(
                            value = chatDraft,
                            onValueChange = onChatDraftChange,
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = PixelFont, fontSize = 7.sp, color = Color.White),
                            cursorBrush = SolidColor(p.gold),
                            modifier = Modifier.fillMaxWidth().testTag("bt_chat_input")
                        )
                    }
                    PixelButton(
                        "SEND",
                        fill = p.gold,
                        textColor = PixelInk,
                        fontSize = 7.sp,
                        minHeight = 48.dp,
                        onClick = onSendChat,
                        modifier = Modifier.width(74.dp).testTag("bt_chat_send")
                    )
                }
                Spacer(Modifier.width(0.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PixelButton("CAMP!", fill = Color(0xFF233657), fontSize = 5.5.sp, minHeight = 48.dp, onClick = { onQuickChat("Meet at camp!") }, modifier = Modifier.weight(1f))
                    PixelButton("BOSS!", fill = Color(0xFF5A2030), fontSize = 5.5.sp, minHeight = 48.dp, onClick = { onQuickChat("Help with Boss!") }, modifier = Modifier.weight(1f))
                    PixelButton("WAIT!", fill = Color(0xFF233657), fontSize = 5.5.sp, minHeight = 48.dp, onClick = { onQuickChat("Wait for me!") }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
