package com.example.multiplayer

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.game.Appearance
import com.example.game.PeerAvatar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.util.UUID

data class BtPeerDevice(val name: String, val address: String)

enum class BtMatchMode(val id: String, val label: String) {
    COOP("COOP", "CO-OP"),
    DUEL("DUEL", "DUEL"),
    KING("KING", "KING"),
    BOSS("BOSS", "BOSS");

    companion object {
        fun fromId(id: String): BtMatchMode = entries.firstOrNull { it.id == id } ?: COOP
    }
}

data class BtRules(
    val pvpEnabled: Boolean = false,
    val friendlyFire: Boolean = false,
    val ffScale: Float = 0.5f,          // 0.25f, 0.5f, 1.0f
    val sharedRewards: Boolean = true,
    val reviveEnabled: Boolean = true,
    val matchMode: BtMatchMode = BtMatchMode.COOP,
    val scoreLimit: Int = 3
)

data class BtScore(
    val myKills: Int = 0,
    val myDeaths: Int = 0,
    val peerKills: Int = 0,
    val peerDeaths: Int = 0,
    val myDuelsWon: Int = 0,
    val peerDuelsWon: Int = 0,
    val duelActive: Boolean = false,
    val duelWinner: String = "",
    val kingTicksMe: Int = 0,
    val kingTicksPeer: Int = 0
)

data class BtPingBeacon(
    val x: Float,
    val y: Float,
    val dim: String,
    val label: String,
    val fromName: String,
    val isMine: Boolean,
    val untilMs: Long
)

data class BtChatEntry(
    val sender: String,
    val text: String,
    val isMine: Boolean,
    val isSystem: Boolean = false,
    val tsMs: Long = System.currentTimeMillis()
)

sealed interface BtGameEvent {
    data class PeerHit(
        val dmg: Float,
        val crit: Boolean,
        val burn: Boolean,
        val kbX: Float,
        val kbY: Float,
        val friendlyFire: Boolean,
        val attackerName: String
    ) : BtGameEvent

    data class PeerHeal(val amount: Float, val fromName: String) : BtGameEvent
    data class PeerRevive(val fromName: String) : BtGameEvent
    data class PeerGift(val kind: String, val itemId: String, val qty: Int, val fromName: String) : BtGameEvent
    data class PeerBossKill(val bossNum: Int, val bossName: String, val goldBonus: Long, val xpBonus: Long, val fromName: String) : BtGameEvent
    data class PeerBossSummon(val bossNum: Int, val bossName: String, val x: Float, val y: Float, val dim: String, val fromName: String) : BtGameEvent
    data class PeerKo(val killerName: String, val victimName: String) : BtGameEvent
    data class DuelNotice(val action: String, val detail: String) : BtGameEvent
    data class PeerPing(val beacon: BtPingBeacon) : BtGameEvent
    data class PeerEmote(val text: String, val fromName: String) : BtGameEvent
    data class PeerChat(val fromName: String, val text: String) : BtGameEvent
}

data class BtStatusState(
    val supported: Boolean = true,
    val btEnabled: Boolean = false,
    val hasPermissions: Boolean = false,
    val mode: String = "IDLE", // IDLE, HOSTING, CONNECTING, CONNECTED
    val isHost: Boolean = false,
    val peerName: String = "",
    val myName: String = "Hero",
    val statusText: String = "Offline · Ready for Bluetooth co-op",
    val rttMs: Int = -1,
    val rules: BtRules = BtRules(),
    val score: BtScore = BtScore(),
    val activePing: BtPingBeacon? = null,
    val pairedDevices: List<BtPeerDevice> = emptyList(),
    val chat: List<BtChatEntry> = emptyList(),
    val log: List<String> = emptyList()
)

/**
 * Real offline Bluetooth Classic RFCOMM peer-to-peer multiplayer transport.
 * Supports Co-op, PvP Duels, Friendly Fire (with damage scaling), Shared Boss Loot,
 * Downed/Revive, Real Item Gifting, Map Pings, World Emotes, Chat, and Live RTT Ping.
 */
class BluetoothCoopManager(private val context: Context) {
    private val serviceUuid: UUID = UUID.fromString("8f3b2e90-7c4d-4c88-9b7a-5e2a1f9c8811")
    private val serviceName = "TiderealmsCoop"

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var serverSocket: BluetoothServerSocket? = null
    private var socket: BluetoothSocket? = null
    private var writer: PrintWriter? = null
    private var ioJob: Job? = null
    private var heartbeatJob: Job? = null

    private val _status = MutableStateFlow(BtStatusState())
    val status: StateFlow<BtStatusState> = _status.asStateFlow()

    private val _peer = MutableStateFlow<PeerAvatar?>(null)
    val peer: StateFlow<PeerAvatar?> = _peer.asStateFlow()

    private val _events = MutableSharedFlow<BtGameEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<BtGameEvent> = _events.asSharedFlow()

    private val _incomingChat = MutableStateFlow<String?>(null)
    val incomingChat: StateFlow<String?> = _incomingChat.asStateFlow()

    private var lastSendMs = 0L

    private fun adapter(): BluetoothAdapter? {
        val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return mgr?.adapter
    }

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                android.Manifest.permission.BLUETOOTH_CONNECT,
                android.Manifest.permission.BLUETOOTH_SCAN,
                android.Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            arrayOf(
                android.Manifest.permission.BLUETOOTH,
                android.Manifest.permission.BLUETOOTH_ADMIN
            )
        }
    }

    fun hasPermissions(): Boolean = requiredPermissions().all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun refreshState() {
        val bt = adapter()
        val perm = hasPermissions()
        val paired = if (bt != null && bt.isEnabled && perm) {
            runCatching {
                bt.bondedDevices.map { d -> BtPeerDevice(d.name ?: "Unnamed Device", d.address) }
                    .sortedBy { it.name.lowercase() }
            }.getOrDefault(emptyList())
        } else emptyList()
        val cur = _status.value
        _status.value = cur.copy(
            supported = bt != null,
            btEnabled = bt?.isEnabled == true,
            hasPermissions = perm,
            pairedDevices = paired,
            statusText = when {
                bt == null -> "Bluetooth not available on this device"
                !perm -> "Grant Bluetooth permissions to host or join"
                !bt.isEnabled -> "Turn on Bluetooth in system settings"
                cur.mode == "IDLE" -> "Ready · ${paired.size} paired device(s)"
                else -> cur.statusText
            }
        )
    }

    private fun logLine(msg: String) {
        val cur = _status.value
        _status.value = cur.copy(log = (listOf(msg) + cur.log).take(12))
    }

    private fun addChat(entry: BtChatEntry) {
        val cur = _status.value
        _status.value = cur.copy(chat = (cur.chat + entry).takeLast(30))
    }

    private fun clean(s: String, max: Int = 60): String =
        s.replace("|", "").replace("\n", " ").trim().take(max)

    @SuppressLint("MissingPermission")
    fun startHost(myName: String) {
        if (!hasPermissions()) { refreshState(); return }
        val bt = adapter() ?: return
        if (!bt.isEnabled) { refreshState(); return }
        disconnect(resetStatus = false)
        val safeName = clean(myName, 16).ifBlank { "Host" }
        _status.value = _status.value.copy(
            mode = "HOSTING",
            isHost = true,
            myName = safeName,
            statusText = "Hosting · Waiting for nearby friend..."
        )
        logLine("Opened RFCOMM host socket")
        addChat(BtChatEntry("SYS", "Hosting lobby. Waiting for ally...", false, isSystem = true))
        ioJob = scope.launch {
            runCatching {
                val srv = bt.listenUsingRfcommWithServiceRecord(serviceName, serviceUuid)
                serverSocket = srv
                val client = srv.accept()
                srv.close()
                serverSocket = null
                attachSocket(client, safeName, hosted = true)
            }.onFailure { err ->
                if (_status.value.mode == "HOSTING") {
                    _status.value = _status.value.copy(mode = "IDLE", isHost = false, statusText = "Host stopped: ${err.message}")
                    logLine("Host failed: ${err.message}")
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectTo(device: BtPeerDevice, myName: String) {
        if (!hasPermissions()) { refreshState(); return }
        val bt = adapter() ?: return
        if (!bt.isEnabled) { refreshState(); return }
        disconnect(resetStatus = false)
        val safeName = clean(myName, 16).ifBlank { "Hero" }
        _status.value = _status.value.copy(
            mode = "CONNECTING",
            isHost = false,
            myName = safeName,
            peerName = device.name,
            statusText = "Connecting to ${device.name}..."
        )
        logLine("Dialing ${device.name}...")
        ioJob = scope.launch {
            runCatching {
                val remote: BluetoothDevice = bt.getRemoteDevice(device.address)
                bt.cancelDiscovery()
                val sock = remote.createRfcommSocketToServiceRecord(serviceUuid)
                sock.connect()
                attachSocket(sock, safeName, hosted = false)
            }.onFailure { err ->
                _status.value = _status.value.copy(mode = "IDLE", statusText = "Could not connect: ${err.message}")
                logLine("Connect failed: ${err.message}")
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun attachSocket(sock: BluetoothSocket, myName: String, hosted: Boolean) {
        socket = sock
        writer = PrintWriter(sock.outputStream, true)
        val pName = runCatching { sock.remoteDevice.name }.getOrNull() ?: "Co-op Hero"
        _status.value = _status.value.copy(
            mode = "CONNECTED",
            isHost = hosted,
            myName = myName,
            peerName = pName,
            rttMs = -1,
            statusText = "Linked with $pName"
        )
        logLine("Connected to $pName")
        addChat(BtChatEntry("SYS", "Linked with $pName!", false, isSystem = true))
        sendRaw("HELLO|${clean(myName, 16)}")
        if (hosted) sendRules()

        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (_status.value.mode == "CONNECTED") {
                sendRaw("RTT_PING|${System.currentTimeMillis()}")
                delay(2500L)
            }
        }

        runCatching {
            val reader = BufferedReader(InputStreamReader(sock.inputStream))
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                handlePacket(line ?: continue, pName)
            }
        }
        logLine("Peer disconnected")
        addChat(BtChatEntry("SYS", "Peer disconnected.", false, isSystem = true))
        disconnect(resetStatus = true)
    }

    private fun handlePacket(packet: String, fallbackName: String) {
        val parts = packet.split("|")
        when (parts.firstOrNull()) {
            "HELLO" -> {
                val nm = parts.getOrNull(1)?.take(18).orEmpty().ifBlank { fallbackName }
                _status.value = _status.value.copy(peerName = nm, statusText = "Linked with $nm")
                logLine("$nm joined the realm!")
                if (_status.value.isHost) sendRules()
            }
            "RTT_PING" -> {
                val ts = parts.getOrNull(1) ?: return
                sendRaw("RTT_PONG|$ts")
            }
            "RTT_PONG" -> {
                val ts = parts.getOrNull(1)?.toLongOrNull() ?: return
                val rtt = (System.currentTimeMillis() - ts).toInt().coerceIn(0, 9999)
                _status.value = _status.value.copy(rttMs = rtt)
            }
            "POS" -> {
                if (parts.size >= 8) {
                    val now = System.currentTimeMillis()
                    val prev = _peer.value
                    val x = parts[1].toFloatOrNull() ?: 0f
                    val y = parts[2].toFloatOrNull() ?: 0f
                    val face = parts[3].toFloatOrNull() ?: 0f
                    val lvl = parts[4].toIntOrNull() ?: 1
                    val outfit = parts[5].toIntOrNull() ?: 0
                    val dim = parts[6]
                    val hpFrac = (parts[7].toFloatOrNull() ?: 1f).coerceIn(0f, 1f)
                    val skin = parts.getOrNull(8)?.toIntOrNull() ?: prev?.skin ?: 0
                    val hat = parts.getOrNull(9)?.toIntOrNull() ?: prev?.hat ?: 0
                    val hp = parts.getOrNull(10)?.toFloatOrNull() ?: (hpFrac * 100f)
                    val maxHp = parts.getOrNull(11)?.toFloatOrNull() ?: 100f
                    val swinging = parts.getOrNull(12) == "1"
                    val downed = parts.getOrNull(13) == "1"
                    _peer.value = PeerAvatar(
                        name = prev?.customAppearance?.heroName?.takeIf { it.isNotBlank() }
                            ?: _status.value.peerName.ifBlank { fallbackName },
                        x = x, y = y, face = face, level = lvl,
                        outfit = outfit, skin = skin, hat = hat,
                        dim = dim, hpFrac = hpFrac, hp = hp, maxHp = maxHp,
                        swinging = swinging, downed = downed,
                        emoteText = if (prev != null && now < prev.emoteUntilMs) prev.emoteText else "",
                        emoteUntilMs = prev?.emoteUntilMs ?: 0L,
                        hurtFlashUntilMs = prev?.hurtFlashUntilMs ?: 0L,
                        customAppearance = prev?.customAppearance,
                        lastSeenMs = now
                    )
                }
            }
            "LOOK" -> {
                if (parts.size >= 17) {
                    val ap = Appearance(
                        heroName = parts[1].take(16),
                        title = parts[2].take(16),
                        outfit = parts[3].toIntOrNull() ?: 0,
                        skin = parts[4].toIntOrNull() ?: 1,
                        hat = parts[5].toIntOrNull() ?: 0,
                        outfitColor = parts[6].toIntOrNull() ?: 0,
                        skinColor = parts[7].toIntOrNull() ?: 0,
                        hairColor = parts[8].toIntOrNull() ?: 0,
                        accentColor = parts[9].toIntOrNull() ?: 0,
                        trimColor = parts[10].toIntOrNull() ?: 0,
                        bootColor = parts[11].toIntOrNull() ?: 0,
                        eyeColor = parts[12].toIntOrNull() ?: 0,
                        hatColor = parts[13].toIntOrNull() ?: 0,
                        capeStyle = parts[14].toIntOrNull() ?: 0,
                        capeColor = parts[15].toIntOrNull() ?: 0,
                        auraStyle = parts[16].toIntOrNull() ?: 0,
                        weaponGlow = parts.getOrNull(17)?.toIntOrNull() ?: 0,
                        heightScale = (parts.getOrNull(18)?.toFloatOrNull() ?: 1f).coerceIn(0.8f, 1.25f),
                        widthScale = (parts.getOrNull(19)?.toFloatOrNull() ?: 1f).coerceIn(0.8f, 1.25f)
                    )
                    val prev = _peer.value
                    val nm = ap.heroName.ifBlank { _status.value.peerName.ifBlank { fallbackName } }
                    _status.value = _status.value.copy(peerName = nm)
                    if (prev != null) {
                        _peer.value = prev.copy(name = nm, outfit = ap.outfit, skin = ap.skin, hat = ap.hat, customAppearance = ap)
                    }
                }
            }
            "RULE" -> {
                if (parts.size >= 8) {
                    val r = BtRules(
                        pvpEnabled = parts[1] == "1",
                        friendlyFire = parts[2] == "1",
                        ffScale = parts[3].toFloatOrNull()?.coerceIn(0.1f, 1.5f) ?: 0.5f,
                        sharedRewards = parts[4] == "1",
                        reviveEnabled = parts[5] == "1",
                        matchMode = BtMatchMode.fromId(parts[6]),
                        scoreLimit = (parts[7].toIntOrNull() ?: 3).coerceIn(1, 20)
                    )
                    _status.value = _status.value.copy(rules = r)
                    val modeText = "${r.matchMode.label} · PvP:${if (r.pvpEnabled) "ON" else "OFF"} · FF:${if (r.friendlyFire) "${(r.ffScale * 100).toInt()}%" else "OFF"}"
                    logLine("Rules: $modeText")
                    addChat(BtChatEntry("SYS", "Rules updated: $modeText", false, isSystem = true))
                }
            }
            "HIT" -> {
                if (parts.size >= 7) {
                    val dmg = parts[1].toFloatOrNull() ?: 10f
                    val crit = parts[2] == "1"
                    val burn = parts[3] == "1"
                    val kbX = parts[4].toFloatOrNull() ?: 0f
                    val kbY = parts[5].toFloatOrNull() ?: 0f
                    val isFf = parts[6] == "1"
                    val attacker = parts.getOrNull(7).orEmpty().ifBlank { _status.value.peerName }
                    _events.tryEmit(BtGameEvent.PeerHit(dmg, crit, burn, kbX, kbY, isFf, attacker))
                }
            }
            "KO" -> {
                val victim = parts.getOrNull(1).orEmpty().ifBlank { _status.value.peerName }
                val killer = parts.getOrNull(2).orEmpty().ifBlank { _status.value.myName }
                recordKill(iScoredKill = true, victimName = victim, killerName = killer)
                _events.tryEmit(BtGameEvent.PeerKo(killer, victim))
            }
            "DUEL" -> {
                val action = parts.getOrNull(1).orEmpty()
                val detail = parts.getOrNull(2).orEmpty()
                when (action) {
                    "START" -> {
                        val lim = detail.toIntOrNull() ?: _status.value.rules.scoreLimit
                        _status.value = _status.value.copy(
                            rules = _status.value.rules.copy(matchMode = BtMatchMode.DUEL, pvpEnabled = true, scoreLimit = lim),
                            score = _status.value.score.copy(myKills = 0, peerKills = 0, myDeaths = 0, peerDeaths = 0, duelActive = true, duelWinner = "")
                        )
                        addChat(BtChatEntry("SYS", "DUEL STARTED! First to $lim KOs wins!", false, isSystem = true))
                        _events.tryEmit(BtGameEvent.DuelNotice("START", "First to $lim KOs!"))
                    }
                    "RESET" -> {
                        _status.value = _status.value.copy(
                            score = BtScore(myDuelsWon = _status.value.score.myDuelsWon, peerDuelsWon = _status.value.score.peerDuelsWon)
                        )
                        addChat(BtChatEntry("SYS", "Scoreboard reset.", false, isSystem = true))
                        _events.tryEmit(BtGameEvent.DuelNotice("RESET", "Scores reset!"))
                    }
                }
            }
            "HEAL" -> {
                val amt = parts.getOrNull(1)?.toFloatOrNull() ?: 35f
                val from = parts.getOrNull(2).orEmpty().ifBlank { _status.value.peerName }
                _events.tryEmit(BtGameEvent.PeerHeal(amt, from))
            }
            "REVIVE" -> {
                val from = parts.getOrNull(1).orEmpty().ifBlank { _status.value.peerName }
                _events.tryEmit(BtGameEvent.PeerRevive(from))
            }
            "GIFT" -> {
                if (parts.size >= 5) {
                    val kind = parts[1]
                    val itemId = parts[2]
                    val qty = (parts[3].toIntOrNull() ?: 1).coerceIn(1, 500)
                    val from = parts[4].ifBlank { _status.value.peerName }
                    addChat(BtChatEntry("SYS", "$from sent you $qty $itemId!", false, isSystem = true))
                    _events.tryEmit(BtGameEvent.PeerGift(kind, itemId, qty, from))
                }
            }
            "PING" -> {
                if (parts.size >= 6) {
                    val x = parts[1].toFloatOrNull() ?: 0f
                    val y = parts[2].toFloatOrNull() ?: 0f
                    val dim = parts[3]
                    val label = parts[4].ifBlank { "PING" }
                    val from = parts[5].ifBlank { _status.value.peerName }
                    val beacon = BtPingBeacon(x, y, dim, label, from, isMine = false, untilMs = System.currentTimeMillis() + 14_000L)
                    _status.value = _status.value.copy(activePing = beacon)
                    _events.tryEmit(BtGameEvent.PeerPing(beacon))
                }
            }
            "EMOTE" -> {
                val txt = parts.getOrNull(1).orEmpty().take(24)
                val from = parts.getOrNull(2).orEmpty().ifBlank { _status.value.peerName }
                if (txt.isNotBlank()) {
                    val prev = _peer.value
                    if (prev != null) {
                        _peer.value = prev.copy(emoteText = txt, emoteUntilMs = System.currentTimeMillis() + 4000L)
                    }
                    _events.tryEmit(BtGameEvent.PeerEmote(txt, from))
                }
            }
            "BOSS_KILL" -> {
                if (parts.size >= 6) {
                    val bNum = parts[1].toIntOrNull() ?: 1
                    val bName = parts[2]
                    val gold = parts[3].toLongOrNull() ?: 50L
                    val xp = parts[4].toLongOrNull() ?: 50L
                    val from = parts[5].ifBlank { _status.value.peerName }
                    _events.tryEmit(BtGameEvent.PeerBossKill(bNum, bName, gold, xp, from))
                }
            }
            "BOSS_SUMMON" -> {
                if (parts.size >= 6) {
                    val bNum = parts[1].toIntOrNull() ?: 1
                    val bName = parts[2]
                    val x = parts[3].toFloatOrNull() ?: 0f
                    val y = parts[4].toFloatOrNull() ?: 0f
                    val dim = parts[5]
                    val from = parts.getOrNull(6).orEmpty().ifBlank { _status.value.peerName }
                    _events.tryEmit(BtGameEvent.PeerBossSummon(bNum, bName, x, y, dim, from))
                }
            }
            "CHAT" -> {
                val msg = parts.drop(1).joinToString(" ").take(90)
                if (msg.isNotBlank()) {
                    val sender = _status.value.peerName.ifBlank { fallbackName }
                    _incomingChat.value = msg
                    addChat(BtChatEntry(sender, msg, isMine = false))
                    logLine("$sender: $msg")
                    _events.tryEmit(BtGameEvent.PeerChat(sender, msg))
                }
            }
        }
    }

    fun updateRules(transform: (BtRules) -> BtRules) {
        val next = transform(_status.value.rules)
        _status.value = _status.value.copy(rules = next)
        sendRules()
        addChat(BtChatEntry("SYS", "You set ${next.matchMode.label} · PvP:${if (next.pvpEnabled) "ON" else "OFF"} · FF:${if (next.friendlyFire) "${(next.ffScale * 100).toInt()}%" else "OFF"}", true, isSystem = true))
    }

    fun sendRules() {
        val r = _status.value.rules
        sendRaw(
            "RULE|${if (r.pvpEnabled) 1 else 0}|${if (r.friendlyFire) 1 else 0}|${"%.2f".format(r.ffScale)}|" +
                "${if (r.sharedRewards) 1 else 0}|${if (r.reviveEnabled) 1 else 0}|${r.matchMode.id}|${r.scoreLimit}"
        )
    }

    fun startDuel(limit: Int = _status.value.rules.scoreLimit) {
        val r = _status.value.rules.copy(matchMode = BtMatchMode.DUEL, pvpEnabled = true, scoreLimit = limit)
        _status.value = _status.value.copy(
            rules = r,
            score = _status.value.score.copy(myKills = 0, peerKills = 0, myDeaths = 0, peerDeaths = 0, duelActive = true, duelWinner = "")
        )
        sendRules()
        sendRaw("DUEL|START|$limit")
        addChat(BtChatEntry("SYS", "DUEL STARTED! First to $limit KOs!", true, isSystem = true))
    }

    fun resetScore() {
        val s = _status.value.score
        _status.value = _status.value.copy(score = BtScore(myDuelsWon = s.myDuelsWon, peerDuelsWon = s.peerDuelsWon))
        sendRaw("DUEL|RESET|0")
        addChat(BtChatEntry("SYS", "Scoreboard reset.", true, isSystem = true))
    }

    fun notifyLocalHitPeer(dmg: Float, crit: Boolean, burn: Boolean, kbX: Float, kbY: Float, friendlyFire: Boolean) {
        if (_status.value.mode != "CONNECTED") return
        _peer.value?.let { prev ->
            _peer.value = prev.copy(hurtFlashUntilMs = System.currentTimeMillis() + 260L)
        }
        sendRaw("HIT|${"%.1f".format(dmg)}|${if (crit) 1 else 0}|${if (burn) 1 else 0}|${"%.1f".format(kbX)}|${"%.1f".format(kbY)}|${if (friendlyFire) 1 else 0}|${clean(_status.value.myName, 16)}")
    }

    fun notifyLocalDeathByPeer() {
        if (_status.value.mode != "CONNECTED") return
        val me = clean(_status.value.myName, 16)
        val killer = clean(_status.value.peerName.ifBlank { "Ally" }, 16)
        recordKill(iScoredKill = false, victimName = me, killerName = killer)
        sendRaw("KO|$me|$killer")
    }

    private fun recordKill(iScoredKill: Boolean, victimName: String, killerName: String) {
        val cur = _status.value
        val s = cur.score
        val limit = cur.rules.scoreLimit
        var myK = s.myKills
        var myD = s.myDeaths
        var pK = s.peerKills
        var pD = s.peerDeaths
        var myW = s.myDuelsWon
        var pW = s.peerDuelsWon
        var active = s.duelActive
        var winner = s.duelWinner
        if (iScoredKill) {
            myK++
            pD++
            logLine("KO! You defeated $victimName ($myK-$pK)")
            addChat(BtChatEntry("SYS", "KO! You beat $victimName! ($myK-$pK)", true, isSystem = true))
            if (active && myK >= limit) {
                myW++
                active = false
                winner = cur.myName
                addChat(BtChatEntry("SYS", "VICTORY! You won the Duel ($myK-$pK)!", true, isSystem = true))
            }
        } else {
            pK++
            myD++
            logLine("$killerName KO'd you ($myK-$pK)")
            addChat(BtChatEntry("SYS", "$killerName KO'd you! ($myK-$pK)", false, isSystem = true))
            if (active && pK >= limit) {
                pW++
                active = false
                winner = cur.peerName
                addChat(BtChatEntry("SYS", "$killerName won the Duel ($myK-$pK)!", false, isSystem = true))
            }
        }
        _status.value = cur.copy(
            score = s.copy(
                myKills = myK, myDeaths = myD, peerKills = pK, peerDeaths = pD,
                myDuelsWon = myW, peerDuelsWon = pW, duelActive = active, duelWinner = winner
            )
        )
    }

    fun sendHeal(amount: Float) {
        if (_status.value.mode != "CONNECTED") return
        sendRaw("HEAL|${"%.0f".format(amount)}|${clean(_status.value.myName, 16)}")
        addChat(BtChatEntry("SYS", "Sent heal pulse (+${amount.toInt()} HP)!", true, isSystem = true))
    }

    fun sendRevive() {
        if (_status.value.mode != "CONNECTED") return
        sendRaw("REVIVE|${clean(_status.value.myName, 16)}")
        addChat(BtChatEntry("SYS", "Revived your fallen ally!", true, isSystem = true))
    }

    fun sendGift(kind: String, itemId: String, qty: Int) {
        if (_status.value.mode != "CONNECTED") return
        sendRaw("GIFT|${clean(kind, 12)}|${clean(itemId, 20)}|$qty|${clean(_status.value.myName, 16)}")
        addChat(BtChatEntry("SYS", "Sent $qty $itemId to ally!", true, isSystem = true))
    }

    fun sendPing(x: Float, y: Float, dim: String, label: String) {
        val beacon = BtPingBeacon(x, y, dim, clean(label, 14), _status.value.myName, isMine = true, untilMs = System.currentTimeMillis() + 14_000L)
        _status.value = _status.value.copy(activePing = beacon)
        if (_status.value.mode == "CONNECTED") {
            sendRaw("PING|${"%.0f".format(x)}|${"%.0f".format(y)}|$dim|${clean(label, 14)}|${clean(_status.value.myName, 16)}")
        }
    }

    fun sendEmote(text: String) {
        if (_status.value.mode != "CONNECTED") return
        val t = clean(text, 22)
        if (t.isBlank()) return
        sendRaw("EMOTE|$t|${clean(_status.value.myName, 16)}")
        addChat(BtChatEntry(_status.value.myName, "*$t*", isMine = true))
    }

    fun notifyBossKill(bossNum: Int, bossName: String, goldBonus: Long, xpBonus: Long) {
        if (_status.value.mode != "CONNECTED" || !_status.value.rules.sharedRewards) return
        sendRaw("BOSS_KILL|$bossNum|${clean(bossName, 24)}|$goldBonus|$xpBonus|${clean(_status.value.myName, 16)}")
    }

    fun notifyBossSummon(bossNum: Int, bossName: String, x: Float, y: Float, dim: String) {
        if (_status.value.mode != "CONNECTED") return
        sendRaw("BOSS_SUMMON|$bossNum|${clean(bossName, 24)}|${"%.0f".format(x)}|${"%.0f".format(y)}|$dim|${clean(_status.value.myName, 16)}")
    }

    fun sendPlayerState(
        x: Float,
        y: Float,
        face: Float,
        level: Int,
        outfit: Int,
        skin: Int,
        hat: Int,
        dim: String,
        hp: Float,
        maxHp: Float,
        swinging: Boolean,
        downed: Boolean
    ) {
        if (_status.value.mode != "CONNECTED") return
        val now = System.currentTimeMillis()
        if (now - lastSendMs < 80L) return // ~12.5 Hz smooth, battery-friendly sync
        lastSendMs = now
        val hpFrac = (hp / maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
        sendRaw(
            "POS|${"%.1f".format(x)}|${"%.1f".format(y)}|${"%.2f".format(face)}|$level|$outfit|$dim|" +
                "${"%.2f".format(hpFrac)}|$skin|$hat|${"%.0f".format(hp)}|${"%.0f".format(maxHp)}|" +
                "${if (swinging) 1 else 0}|${if (downed) 1 else 0}"
        )
    }

    fun sendAppearance(ap: Appearance) {
        if (_status.value.mode != "CONNECTED") return
        sendRaw(
            "LOOK|${clean(ap.heroName, 16)}|${clean(ap.title, 16)}|${ap.outfit}|${ap.skin}|${ap.hat}|" +
                "${ap.outfitColor}|${ap.skinColor}|${ap.hairColor}|${ap.accentColor}|${ap.trimColor}|" +
                "${ap.bootColor}|${ap.eyeColor}|${ap.hatColor}|${ap.capeStyle}|${ap.capeColor}|" +
                "${ap.auraStyle}|${ap.weaponGlow}|${"%.2f".format(ap.heightScale)}|${"%.2f".format(ap.widthScale)}"
        )
    }

    fun sendChat(msg: String) {
        if (_status.value.mode != "CONNECTED") return
        val t = clean(msg, 80)
        if (t.isBlank()) return
        sendRaw("CHAT|$t")
        addChat(BtChatEntry(_status.value.myName, t, isMine = true))
        logLine("You: $t")
    }

    fun consumeChat() {
        _incomingChat.value = null
    }

    fun clearExpiredPing() {
        val p = _status.value.activePing ?: return
        if (System.currentTimeMillis() > p.untilMs) {
            _status.value = _status.value.copy(activePing = null)
        }
    }

    private fun sendRaw(line: String) {
        scope.launch {
            runCatching { writer?.println(line) }
        }
    }

    fun disconnect(resetStatus: Boolean = true) {
        heartbeatJob?.cancel()
        heartbeatJob = null
        ioJob?.cancel()
        ioJob = null
        runCatching { serverSocket?.close() }
        runCatching { socket?.close() }
        serverSocket = null
        socket = null
        writer = null
        _peer.value = null
        if (resetStatus) {
            _status.value = _status.value.copy(
                mode = "IDLE",
                isHost = false,
                rttMs = -1,
                activePing = null,
                statusText = "Offline · Ready for Bluetooth co-op"
            )
        }
    }
}
