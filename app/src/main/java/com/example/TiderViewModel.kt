package com.example

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.MusicManager
import com.example.audio.OfflineVoiceEngine
import com.example.audio.SfxEngine
import com.example.game.ActiveDialog
import com.example.game.Appearance
import com.example.game.CoreData
import com.example.game.CraftDef
import com.example.game.DimensionId
import com.example.game.ExtendedData
import com.example.game.ForgeEntry
import com.example.game.GameEngine
import com.example.game.GameMath
import com.example.game.SettingsRepository
import com.example.game.SettingsState
import com.example.game.SpritePack
import com.example.game.StoryChoice
import com.example.game.ToolMode
import com.example.game.WorldGen
import com.example.game.WorldMeta
import com.example.game.WorldSaveStore
import com.example.game.allocStat
import com.example.game.applyEnchantStone
import com.example.game.brewPotion
import com.example.game.brewSimple
import com.example.game.brewTonic
import com.example.game.buyMiraItem
import com.example.game.buySolaceItem
import com.example.game.buyWithGems
import com.example.game.claimBounty
import com.example.game.claimJob
import com.example.game.cycleBlock
import com.example.game.cycleMinimapRange
import com.example.game.dailyWorkout
import com.example.game.demolishNearest
import com.example.game.depositCrateMats
import com.example.game.depositCratePantry
import com.example.game.doEmote
import com.example.game.eatDish
import com.example.game.enchantEquipped
import com.example.game.festivalName
import com.example.game.giftNpc
import com.example.game.isBloodMoon
import com.example.game.millSugar
import com.example.game.nearestTamable
import com.example.game.newRealmPlus
import com.example.game.placeStructure
import com.example.game.playFlute
import com.example.game.readBook
import com.example.game.refillWateringCan
import com.example.game.refillWaterskin
import com.example.game.restAtCamp
import com.example.game.sellAllPantry
import com.example.game.sellMaterial
import com.example.game.setPetMode
import com.example.game.sleepAction
import com.example.game.startBellTrial
import com.example.game.startBossRush
import com.example.game.startRiftDelve
import com.example.game.stopArenaMode
import com.example.game.tameNearestAnimal
import com.example.game.useBandage
import com.example.game.useElixir
import com.example.game.useHomeCharm
import com.example.game.useTreasureMap
import com.example.game.withdrawCrateAll
import com.example.launcher.LaunchProfile
import com.example.launcher.LauncherController
import com.example.launcher.LauncherVersion
import com.example.multiplayer.BluetoothCoopManager
import com.example.multiplayer.BtGameEvent
import com.example.multiplayer.BtMatchMode
import com.example.multiplayer.BtPeerDevice
import com.example.multiplayer.BtRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AppScreen { LAUNCHER, MENU, GAME, SETTINGS, WORLDS, MULTIPLAYER, STUDIO }

data class HudSnapshot(
    val level: Int = 1,
    val xp: Long = 0,
    val xpNext: Long = 55,
    val hp: Float = 120f,
    val maxHp: Float = 120f,
    val hunger: Float = 100f,
    val thirst: Float = 100f,
    val gold: Long = 45,
    val gems: Int = 0,
    val potions: Int = 3,
    val food: Int = 4,
    val meat: Int = 2,
    val fish: Int = 0,
    val meals: Int = 0,
    val seeds: Int = 4,
    val points: Int = 0,
    val depth: Int = 1,
    val meters: Int = 0,
    val biomeName: String = "Emerald Plains",
    val dimLabel: String = "OVERWORLD",
    val weather: String = "clear",
    val dayCount: Int = 1,
    val season: String = "SPRING",
    val tempC: Float = 19f,
    val swimming: Boolean = false,
    val waterCold: Boolean = false,
    val toolMode: ToolMode = ToolMode.SWORD,
    val auto: Boolean = false,
    val bossName: String? = null,
    val bossNum: Int = 0,
    val bossHp: Float = 0f,
    val bossMaxHp: Float = 1f,
    val fps: Int = 60,
    val dashReady: Boolean = true,
    val worldName: String = "Verdant Home",
    val isNight: Boolean = false,
    val bloodMoon: Boolean = false,
    val festival: String? = null,
    val defeatedBosses: Int = 0,
    val selBlock: String = "blockWood",
    val blockCount: Int = 0,
    val tamableNear: Boolean = false,
    val guideLabel: String = "",
    val arenaLabel: String? = null,
    val mmRange: Float = 2600f,
    val paused: Boolean = false,
    val photoMode: Boolean = false,
    val badgeBag: Boolean = false,
    val badgeForge: Boolean = false,
    val badgeQuest: Boolean = false,
    val badgeBoss: Boolean = false,
    val btConnected: Boolean = false,
    val btPeerName: String = "",
    val btPeerHpFrac: Float = 1f,
    val btPeerDowned: Boolean = false,
    val btPeerDist: Int = 0,
    val btRttMs: Int = -1,
    val btPvp: Boolean = false,
    val btFf: Boolean = false,
    val btModeLabel: String = "CO-OP",
    val btScoreText: String = "",
    val localDowned: Boolean = false,
    val localDownedSec: Int = 0
)

class TiderViewModel(app: Application) : AndroidViewModel(app) {
    private val settingsRepo = SettingsRepository(app)
    val saveStore = WorldSaveStore(app)
    val music = MusicManager(app)
    val sfx = SfxEngine()
    val voice = OfflineVoiceEngine(app)
    val bt = BluetoothCoopManager(app)
    val launcher = LauncherController(
        context = app,
        scope = viewModelScope,
        defaultWorldIdProvider = { _worlds.value.firstOrNull()?.id ?: engine.state.worldId },
        onCreateWorld = { name ->
            val fresh = saveStore.createWorld(name, _settings.value)
            _worlds.value = saveStore.listWorlds()
            fresh.worldId
        },
        onSettingsImported = { imported ->
            _settings.value = imported
            engine.settings = imported
            sfx.enabled = imported.sound
            sfx.volume = imported.sfxVolume
            music.updateSettings(imported)
            voice.applySettings(imported)
            viewModelScope.launch { settingsRepo.save(imported) }
        },
        onWorldsChanged = {
            val refreshed = saveStore.listWorlds()
            _worlds.value = refreshed
            refreshed.firstOrNull()?.let { saveStore.loadWorld(it.id) }?.let { engine.loadNewState(it) }
            refreshHud()
        },
        onOpenGameMenu = { profile -> launchProfile(profile) }
    )

    private val _screen = MutableStateFlow(AppScreen.LAUNCHER)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _settings = MutableStateFlow(SettingsState())
    val settings: StateFlow<SettingsState> = _settings.asStateFlow()

    private val _worlds = MutableStateFlow<List<WorldMeta>>(emptyList())
    val worlds: StateFlow<List<WorldMeta>> = _worlds.asStateFlow()

    private val _hud = MutableStateFlow(HudSnapshot())
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    private val _toast = MutableStateFlow<Pair<String, Boolean>?>(null)
    val toast: StateFlow<Pair<String, Boolean>?> = _toast.asStateFlow()

    private val _activeDialog = MutableStateFlow<ActiveDialog?>(null)
    val activeDialog: StateFlow<ActiveDialog?> = _activeDialog.asStateFlow()

    private val _panelOpen = MutableStateFlow(false)
    val panelOpen: StateFlow<Boolean> = _panelOpen.asStateFlow()

    private val _panelTab = MutableStateFlow(0)
    val panelTab: StateFlow<Int> = _panelTab.asStateFlow()

    private val _mapOpen = MutableStateFlow(false)
    val mapOpen: StateFlow<Boolean> = _mapOpen.asStateFlow()

    private val _uiVersion = MutableStateFlow(0)
    val uiVersion: StateFlow<Int> = _uiVersion.asStateFlow()

    val engine: GameEngine

    init {
        SpritePack.ensureLoaded(app)
        val loadedWorlds = saveStore.listWorlds()
        _worlds.value = loadedWorlds
        val initialState = loadedWorlds.firstOrNull()?.let { saveStore.loadWorld(it.id) }
            ?: saveStore.createWorld("Verdant Home", SettingsState())
        _worlds.value = saveStore.listWorlds()

        engine = GameEngine(
            state = initialState,
            settings = _settings.value,
            onSfx = { sfx.play(it) },
            onToast = { msg, good -> showToast(msg, good) },
            onOpenDialog = { dlg -> openDialog(dlg) },
            onSaveRequest = { persistCurrentWorld() }
        )
        engine.onMoodChange = { mood ->
            if (_screen.value == AppScreen.GAME) music.playMood(mood)
        }

        engine.onPeerHit = { dmg, crit, burn, kbX, kbY, isFf ->
            bt.notifyLocalHitPeer(dmg, crit, burn, kbX, kbY, isFf)
        }
        engine.onLocalDeathByPeer = { bt.notifyLocalDeathByPeer() }
        engine.onBossKilledShared = { num, name, gold, xp -> bt.notifyBossKill(num, name, gold, xp) }
        engine.onBossSummonedShared = { num, name, bx, by, dim -> bt.notifyBossSummon(num, name, bx, by, dim) }

        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { s ->
                _settings.value = s
                engine.settings = s
                sfx.enabled = s.sound
                sfx.volume = s.sfxVolume
                music.updateSettings(s)
                voice.applySettings(s)
                launcher.mirrorSettings(s)
            }
        }
        viewModelScope.launch { bt.peer.collect { peer -> engine.peerAvatar = peer } }
        viewModelScope.launch {
            bt.status.collect { st ->
                engine.pvpEnabled = st.rules.pvpEnabled
                engine.friendlyFire = st.rules.friendlyFire
                engine.ffScale = st.rules.ffScale
                engine.reviveEnabled = st.rules.reviveEnabled
                if (st.mode == "CONNECTED") bt.sendAppearance(engine.state.appearance)
                st.activePing?.let { ping ->
                    engine.btPingX = ping.x
                    engine.btPingY = ping.y
                    engine.btPingDim = ping.dim
                    engine.btPingLabel = ping.label
                    engine.btPingUntilMs = ping.untilMs
                    engine.btPingMine = ping.isMine
                }
            }
        }
        viewModelScope.launch {
            bt.events.collect { ev ->
                when (ev) {
                    is BtGameEvent.PeerHit -> engine.receivePeerHit(ev.dmg, ev.crit, ev.burn, ev.kbX, ev.kbY, ev.friendlyFire, ev.attackerName)
                    is BtGameEvent.PeerHeal -> engine.receivePeerHeal(ev.amount, ev.fromName)
                    is BtGameEvent.PeerRevive -> engine.receivePeerRevive(ev.fromName)
                    is BtGameEvent.PeerGift -> engine.receivePeerGift(ev.kind, ev.itemId, ev.qty, ev.fromName)
                    is BtGameEvent.PeerBossKill -> engine.receiveBossKillShare(ev.bossNum, ev.bossName, ev.goldBonus, ev.xpBonus, ev.fromName)
                    is BtGameEvent.PeerBossSummon -> {
                        bt.sendPing(ev.x, ev.y, ev.dim, "BOSS #${ev.bossNum}")
                        showToast("${ev.fromName} summoned ${ev.bossName}!", true)
                    }
                    is BtGameEvent.PeerKo -> {
                        showToast("KO! You defeated ${ev.victimName}!", true)
                        sfx.play("level")
                    }
                    is BtGameEvent.DuelNotice -> {
                        showToast("DUEL: ${ev.detail}", true)
                        sfx.play("boss")
                    }
                    is BtGameEvent.PeerPing -> showToast("PING from ${ev.beacon.fromName}: ${ev.beacon.label}", true)
                    is BtGameEvent.PeerEmote -> showToast("${ev.fromName}: ${ev.text}", true)
                    is BtGameEvent.PeerChat -> showToast("${ev.fromName}: ${ev.text}", true)
                }
                bump()
            }
        }
        music.playMood("menu")
        launcher.initialize(_settings.value)
        refreshHud()
    }

    private fun bump() { refreshHud(); _uiVersion.value++ }

    fun navigate(target: AppScreen) {
        _screen.value = target
        when (target) {
            AppScreen.LAUNCHER -> {
                _panelOpen.value = false; _mapOpen.value = false
                launcher.refreshStats()
                music.playMood("menu")
            }
            AppScreen.MENU, AppScreen.WORLDS -> {
                _panelOpen.value = false; _mapOpen.value = false
                music.playMood("menu")
            }
            AppScreen.GAME -> {
                engine.paused = false
                music.playMood(if (engine.boss != null) "boss" else if (engine.swimming) "sea" else "day")
                if (!engine.state.storySeen.contains("intro") && _activeDialog.value == null) {
                    engine.playStory("intro")
                }
            }
            AppScreen.MULTIPLAYER -> bt.refreshState()
            AppScreen.SETTINGS, AppScreen.STUDIO -> {}
        }
        sfx.play("click")
    }

    fun launchProfile(profile: LaunchProfile) {
        persistCurrentWorld()
        val loaded = saveStore.loadWorld(profile.worldId)
            ?: _worlds.value.firstOrNull()?.let { saveStore.loadWorld(it.id) }
            ?: saveStore.createWorld(profile.name.ifBlank { "Verdant Home" }, _settings.value)
        engine.loadNewState(loaded)
        _worlds.value = saveStore.listWorlds()
        // Apply per-profile FPS / low-battery overrides when set
        if (profile.fpsOverride > 0 || profile.lowBatteryMode) {
            val overridden = _settings.value.copy(
                fpsMode = when {
                    profile.lowBatteryMode || profile.fpsOverride in 1..30 -> com.example.game.FpsMode.BATTERY_30
                    profile.fpsOverride in 31..45 -> com.example.game.FpsMode.ADAPTIVE
                    else -> com.example.game.FpsMode.SMOOTH_60
                },
                quality = if (profile.lowBatteryMode) com.example.game.QualityLevel.LOW else _settings.value.quality
            )
            engine.settings = overridden
        }
        refreshHud()
        // Minecraft-style: launching opens the game's Main Menu first.
        navigate(AppScreen.MENU)
    }

    fun createAndPlayWorld(name: String) {
        persistCurrentWorld()
        val fresh = saveStore.createWorld(name.ifBlank { "Realm ${_worlds.value.size + 1}" }, _settings.value)
        engine.loadNewState(fresh)
        _worlds.value = saveStore.listWorlds()
        refreshHud()
        navigate(AppScreen.GAME)
    }

    fun selectAndPlayWorld(id: String) {
        persistCurrentWorld()
        val loaded = saveStore.loadWorld(id) ?: return
        engine.loadNewState(loaded)
        refreshHud()
        navigate(AppScreen.GAME)
    }

    fun deleteWorld(id: String) {
        saveStore.deleteWorld(id)
        val remaining = saveStore.listWorlds()
        _worlds.value = remaining
        if (engine.state.worldId == id) {
            val next = remaining.firstOrNull()?.let { saveStore.loadWorld(it.id) }
                ?: saveStore.createWorld("Verdant Home", _settings.value)
            engine.loadNewState(next)
            _worlds.value = saveStore.listWorlds()
        }
        refreshHud()
    }

    fun persistCurrentWorld() {
        saveStore.saveWorld(engine.state)
        _worlds.value = saveStore.listWorlds()
    }

    fun updateSettings(transform: (SettingsState) -> SettingsState) {
        val updated = transform(_settings.value)
        _settings.value = updated
        engine.settings = updated
        sfx.enabled = updated.sound
        sfx.volume = updated.sfxVolume
        music.updateSettings(updated)
        voice.applySettings(updated)
        viewModelScope.launch { settingsRepo.save(updated) }
    }

    fun updateAppearance(outfit: Int = engine.state.appearance.outfit, skin: Int = engine.state.appearance.skin, hat: Int = engine.state.appearance.hat) {
        saveAppearance(engine.state.appearance.copy(outfit = outfit, skin = skin, hat = hat, outfitColor = 0, skinColor = 0))
    }

    fun saveAppearance(ap: Appearance) {
        engine.state.appearance = ap
        bt.sendAppearance(ap)
        persistCurrentWorld()
        _uiVersion.value++
    }

    fun openPanel(tab: Int) { _panelTab.value = tab; _panelOpen.value = true; _mapOpen.value = false; _uiVersion.value++; sfx.play("click") }
    fun closePanel() { _panelOpen.value = false; sfx.play("click") }
    fun openBigMap() { _mapOpen.value = true; _panelOpen.value = false; sfx.play("click") }
    fun closeBigMap() { _mapOpen.value = false; sfx.play("click") }
    fun togglePause() { engine.paused = !engine.paused; bump(); sfx.play("click") }
    fun togglePhoto() {
        engine.photoMode = !engine.photoMode
        if (engine.photoMode) { engine.state.stats.photos++; showToast("Photo mode! Tap screen to exit.", true) }
        bump()
    }
    fun toggleSoundQuick() = updateSettings { it.copy(sound = !it.sound, music = !it.music) }

    fun setTool(mode: ToolMode) { engine.state.toolMode = mode.id; engine.calcPlayer(); refreshHud(); sfx.play("click") }
    fun toggleAuto() { engine.toggleAuto(); refreshHud() }
    fun cycleBlock() { engine.cycleBlock(); bump() }
    fun cycleMinimap() { engine.cycleMinimapRange(); bump() }
    fun triggerDash() = engine.tryDash()
    fun tameNearest() { engine.tameNearestAnimal(); bump() }

    // Core survival / inventory actions
    fun usePotion() { engine.usePotion(); bump() }
    fun useFood() { engine.useFood(); bump() }
    fun drinkWaterskin() { engine.drinkWaterskin(); bump() }
    fun eatMeal() { engine.eatMeal(); bump() }
    fun eatDish(id: String) { engine.eatDish(id); bump() }
    fun useBandage() { engine.useBandage(); bump() }
    fun useElixir() { engine.useElixir(); bump() }
    fun useHomeCharm() { engine.useHomeCharm(); closePanel(); bump() }
    fun refillWaterskin() { engine.refillWaterskin(); bump() }
    fun refillWateringCan() { engine.refillWateringCan(); bump() }
    fun readBook() { engine.readBook(); bump() }
    fun useTreasureMap() { engine.useTreasureMap(); bump() }
    fun buyPotion() { engine.buyPotion(); bump() }
    fun brewPotion() { engine.brewPotion(); bump() }
    fun sellAllMats() { engine.sellAllMats(); bump() }
    fun sellMat(id: String, qty: Int) { engine.sellMaterial(id, qty); bump() }
    fun sellAllPantry() { engine.sellAllPantry(); bump() }
    fun millSugar() { engine.millSugar(); bump() }
    fun allocStat(stat: String) { engine.allocStat(stat); bump() }

    // Forge / Gear / Enchant
    fun upgradeEquip(slot: String) { engine.upgradeEquip(slot); bump() }
    fun craft(def: CraftDef) { engine.craftItem(def); bump() }
    fun forge(entry: ForgeEntry) { engine.forgeCatalogItem(entry); bump() }
    fun equipGear(i: Int) { engine.equipGear(i); bump() }
    fun salvageGear(i: Int) { engine.salvageGear(i); bump() }
    fun enchantEquipped(slot: String, trait: String) { engine.enchantEquipped(slot, trait); bump() }
    fun applyStone(gearIdx: Int, trait: String) { engine.applyEnchantStone(gearIdx, trait); bump() }

    // Life / Camp / Farming / Pets / Arenas
    fun cook(cook: com.example.game.CookDef) { engine.cookDish(cook); bump() }
    fun plant(cropId: String) { engine.state.selCrop = cropId; engine.plantCrop(cropId); bump() }
    fun selectCrop(cropId: String) { engine.state.selCrop = cropId; bump() }
    fun placeStructure(type: String) { engine.placeStructure(type); bump() }
    fun demolishNearest() { engine.demolishNearest(); bump() }
    fun spendSkill(id: String) { engine.spendSkill(id); bump() }
    fun warpHome() { engine.warpHome(); closePanel(); bump() }
    fun restAtCamp() { engine.restAtCamp(); bump() }
    fun sleepAction() { engine.sleepAction(); bump() }
    fun dailyWorkout() { engine.dailyWorkout(); bump() }
    fun travelDim(dim: DimensionId) { engine.travelDimension(dim); closePanel(); bump() }
    fun ascend() { engine.ascendNow(); bump() }
    fun buyRelic(id: String) { engine.buyRelic(id); bump() }
    fun setPetMode(id: String, mode: String) { engine.setPetMode(id, mode); bump() }
    fun playFlute() { engine.playFlute(); bump() }
    fun doEmote() { engine.doEmote(); bump() }
    fun brewTonic(id: String) { engine.brewTonic(id); bump() }
    fun brewSimple(kind: String) { engine.brewSimple(kind); bump() }
    fun depositCrateMats() { engine.depositCrateMats(); bump() }
    fun depositCratePantry() { engine.depositCratePantry(); bump() }
    fun withdrawCrateAll() { engine.withdrawCrateAll(); bump() }
    fun buyMira(id: String) { engine.buyMiraItem(id); bump() }
    fun buySolace(id: String) { engine.buySolaceItem(id); bump() }
    fun buyWithGems(id: String) { engine.buyWithGems(id); bump() }
    fun giftNpc(id: String) { engine.giftNpc(id); bump() }
    fun startDelve() { engine.startRiftDelve(); closePanel(); bump() }
    fun startRush() { engine.startBossRush(); closePanel(); bump() }
    fun startTrial() { engine.startBellTrial(); closePanel(); bump() }
    fun stopArena() { engine.stopArenaMode(); bump() }
    fun newRealmPlus() { engine.newRealmPlus(); closePanel(); bump() }

    // Quests / Boss / Story
    fun claimDailyGift() { engine.claimDailyGift(); bump() }
    fun claimBounty() { engine.claimBounty(); bump() }
    fun claimJob(i: Int) { engine.claimJob(i); bump() }
    fun readTidePage() { engine.readTidePage(); bump() }
    fun summonBoss() { if (engine.spawnBoss(false)) closePanel(); bump() }
    fun togglePeaceful() { engine.togglePeaceful(); bump() }
    fun claimQuest(i: Int) { engine.claimQuest(i); bump() }
    fun talkNpc(npcId: String) { closePanel(); engine.talkNpc(npcId) }
    fun replayStory(id: String) {
        closePanel()
        if (id == "realmplus") {
            openDialog(ActiveDialog("realmplus", ExtendedData.REALMPLUS_SCENE.title, ExtendedData.REALMPLUS_SCENE.panels.toMutableList(), 0, true))
        } else {
            engine.playStory(id, true)
        }
    }

    fun openDialog(dialog: ActiveDialog) {
        _activeDialog.value = dialog
        speakCurrentPanel(dialog)
    }

    fun speakCurrentPanel(dialog: ActiveDialog? = _activeDialog.value, force: Boolean = false) {
        val dlg = dialog ?: return
        val panel = dlg.panels.getOrNull(dlg.idx) ?: return
        voice.speak(panel.sp, panel.text, force = force)
    }

    fun advanceDialog() {
        val dlg = _activeDialog.value ?: return
        val cur = dlg.panels.getOrNull(dlg.idx)
        if (cur?.choices != null && cur.choices.isNotEmpty()) return
        if (dlg.idx >= dlg.panels.lastIndex) closeDialog() else {
            val next = dlg.copy(idx = dlg.idx + 1)
            _activeDialog.value = next
            speakCurrentPanel(next)
        }
    }

    fun pickDialogChoice(choice: StoryChoice) {
        val dlg = _activeDialog.value ?: return
        engine.applyChoiceEffects(choice)
        val newPanels = dlg.panels.toMutableList()
        if (choice.reply.isNotEmpty()) newPanels.addAll(dlg.idx + 1, choice.reply)
        val nextIdx = dlg.idx + 1
        if (nextIdx >= newPanels.size) closeDialog() else {
            val next = dlg.copy(panels = newPanels, idx = nextIdx)
            _activeDialog.value = next
            speakCurrentPanel(next)
        }
        bump()
    }

    fun closeDialog() {
        val dlg = _activeDialog.value
        voice.stop()
        _activeDialog.value = null
        if (dlg != null) engine.markStoryComplete(dlg.sceneId)
    }

    fun connectBt(device: BtPeerDevice) = bt.connectTo(device, engine.state.worldName.take(12))
    fun hostBt() = bt.startHost(engine.state.worldName.take(12))
    fun updateBtRules(transform: (BtRules) -> BtRules) { bt.updateRules(transform); bump() }
    fun startBtDuel(limit: Int) { bt.startDuel(limit); bump() }
    fun resetBtScore() { bt.resetScore(); bump() }
    fun sendBtHealPulse() {
        val st = bt.status.value
        if (st.mode != "CONNECTED") { showToast("Connect to a friend first!", false); return }
        val peer = engine.peerAvatar
        if (peer != null && peer.downed) {
            bt.sendRevive()
            showToast("Revive pulse sent to ${peer.name}!", true)
            sfx.play("level")
        } else if (engine.state.potions > 0) {
            engine.state.potions--
            bt.sendHeal(65f)
            showToast("Used 1 Potion to heal ally (+65 HP)!", true)
            sfx.play("level")
        } else {
            bt.sendHeal(25f)
            showToast("Sent warm heal pulse (+25 HP)!", true)
        }
        bump()
    }
    fun sendBtGift(kind: String, itemId: String, qty: Int) {
        if (bt.status.value.mode != "CONNECTED") { showToast("Connect to a friend first!", false); return }
        if (engine.consumeGift(kind, itemId, qty)) {
            bt.sendGift(kind, itemId, qty)
            persistCurrentWorld()
            bump()
        }
    }
    fun sendBtPingHere(label: String = "HERE") {
        bt.sendPing(engine.state.x, engine.state.y, engine.state.dim, label)
        showToast("Pinged $label!", true)
        sfx.play("click")
    }
    fun sendBtPingCamp() {
        bt.sendPing(0f, 0f, "overworld", "CAMP")
        showToast("Pinged CAMP!", true)
    }
    fun sendBtPingBoss() {
        val b = engine.boss
        if (b != null) {
            bt.sendPing(b.x, b.y, engine.state.dim, "BOSS #${b.bossNum}")
            showToast("Pinged BOSS #${b.bossNum}!", true)
        } else sendBtPingHere("BOSS?")
    }
    fun sendBtEmote(txt: String) { bt.sendEmote(txt); engine.emoteText = txt; engine.emoteTimer = 3.2f; sfx.play("click") }
    fun warpToBtPeer() { engine.warpToPeer(); bump() }
    fun respawnFromDowned() { engine.forceRespawnFromDowned(); bump() }

    fun onFrameAdvanced() {
        bt.clearExpiredPing()
        refreshHud()
        bt.sendPlayerState(
            x = engine.state.x, y = engine.state.y, face = engine.state.face,
            level = engine.state.level, outfit = engine.state.appearance.outfit,
            skin = engine.state.appearance.skin, hat = engine.state.appearance.hat,
            dim = engine.state.dim, hp = engine.state.hp, maxHp = engine.playerStats.maxHp,
            swinging = engine.swingT > 0.04f, downed = engine.downed
        )
    }

    fun refreshHud() {
        val s = engine.state
        val ps = engine.playerStats
        val b = engine.boss
        val activeQ = s.quests.firstOrNull { !it.done } ?: s.quests.firstOrNull()
        val gLabel = if (!s.guideDone) {
            val st = ExtendedData.GUIDE_STEPS.getOrNull(s.guideStep)
            if (st != null) "GUIDE ${s.guideStep + 1}/${ExtendedData.GUIDE_STEPS.size}: ${st.title}" else ""
        } else if (activeQ != null) {
            if (activeQ.done) "CLAIM: ${activeQ.label}" else "${activeQ.label} (${activeQ.progress.coerceAtMost(activeQ.target)}/${activeQ.target})"
        } else ""
        val arena = engine.arenaMode?.let { m ->
            when (m) {
                "trial" -> "TRIAL W${engine.arenaWave}/5 · ${engine.arenaTimer.toInt()}s"
                "rush" -> "BOSS RUSH #${engine.arenaWave}"
                else -> "DELVE WAVE ${engine.arenaWave}"
            }
        }
        val canUpgrade = listOf("weapon", "pick", "armor", "boots", "amulet").any { s.gold >= engine.equipCost(it) }
        _hud.value = HudSnapshot(
            level = s.level,
            xp = s.xp,
            xpNext = GameMath.xpNextFor(s.level),
            hp = s.hp,
            maxHp = ps.maxHp,
            hunger = s.hunger,
            thirst = s.thirst,
            gold = s.gold,
            gems = s.gems,
            potions = s.potions,
            food = s.food,
            meat = s.meat,
            fish = s.fish,
            meals = s.meals,
            seeds = s.seeds,
            points = s.points,
            depth = GameMath.depthAt(s.x, s.y),
            meters = GameMath.metersAt(s.x, s.y),
            biomeName = engine.currentBiome().name,
            dimLabel = DimensionId.fromId(s.dim).label,
            weather = s.weather,
            dayCount = s.dayCount,
            season = WorldGen.seasonName(s.dayCount),
            tempC = engine.ambientTemp,
            swimming = engine.swimming,
            waterCold = engine.waterCold,
            toolMode = ToolMode.fromId(s.toolMode),
            auto = s.auto,
            bossName = b?.name,
            bossNum = b?.bossNum ?: 0,
            bossHp = b?.hp ?: 0f,
            bossMaxHp = b?.maxHp ?: 1f,
            fps = engine.fps,
            dashReady = engine.dashCd <= 0f,
            worldName = s.worldName,
            isNight = engine.isNight(),
            bloodMoon = engine.isBloodMoon(),
            festival = engine.festivalName(),
            defeatedBosses = s.defeatedBosses,
            selBlock = s.selBlock,
            blockCount = s.stock[s.selBlock] ?: 0,
            tamableNear = engine.nearestTamable() != null,
            guideLabel = gLabel,
            arenaLabel = arena,
            mmRange = engine.mmRange,
            paused = engine.paused,
            photoMode = engine.photoMode,
            badgeBag = s.points > 0,
            badgeForge = canUpgrade,
            badgeQuest = s.quests.any { it.done },
            badgeBoss = b != null,
            btConnected = bt.status.value.mode == "CONNECTED",
            btPeerName = engine.peerAvatar?.name ?: bt.status.value.peerName,
            btPeerHpFrac = engine.peerAvatar?.hpFrac ?: 1f,
            btPeerDowned = engine.peerAvatar?.downed == true,
            btPeerDist = engine.peerAvatar?.let { (kotlin.math.hypot((it.x - s.x).toDouble(), (it.y - s.y).toDouble()) / GameMath.DIST_SCALE).toInt() } ?: 0,
            btRttMs = bt.status.value.rttMs,
            btPvp = bt.status.value.rules.pvpEnabled,
            btFf = bt.status.value.rules.friendlyFire,
            btModeLabel = bt.status.value.rules.matchMode.label,
            btScoreText = if (bt.status.value.score.myKills + bt.status.value.score.peerKills > 0 || bt.status.value.score.duelActive)
                "${bt.status.value.score.myKills}-${bt.status.value.score.peerKills}" else "",
            localDowned = engine.downed,
            localDownedSec = engine.downedTimer.toInt().coerceAtLeast(0)
        )
    }

    private fun showToast(msg: String, good: Boolean) { _toast.value = msg to good }
    fun clearToast() { _toast.value = null }
    fun onPause() { persistCurrentWorld(); music.pause(); voice.stop() }
    fun onResume() { music.resume(); launcher.onResume() }

    override fun onCleared() {
        persistCurrentWorld()
        music.release()
        voice.shutdown()
        bt.disconnect(false)
        super.onCleared()
    }
}
