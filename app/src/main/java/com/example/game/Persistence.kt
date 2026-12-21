package com.example.game

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

private val Context.tiderPrefs by preferencesDataStore(name = "tiderealms_settings")

/**
 * Offline DataStore repository for user settings.
 * IMPORTANT: TTS (`ttsEnabled`) strictly defaults to FALSE on first launch.
 */
class SettingsRepository(private val context: Context) {
    private object Keys {
        val SOUND = booleanPreferencesKey("sound")
        val MUSIC = booleanPreferencesKey("music")
        val SFX_VOL = floatPreferencesKey("sfx_vol")
        val MUSIC_VOL = floatPreferencesKey("music_vol")
        val SHAKE = booleanPreferencesKey("shake")
        val SHAKE_AMT = floatPreferencesKey("shake_amt")
        val HURT_FLASH = booleanPreferencesKey("hurt_flash")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val REDUCE_FLASH = booleanPreferencesKey("reduce_flash")
        val SHOW_TEMP = booleanPreferencesKey("show_temp")
        val SHOW_FPS = booleanPreferencesKey("show_fps")
        val AUTO_DEFAULT = booleanPreferencesKey("auto_default")
        val PEACEFUL_DEFAULT = booleanPreferencesKey("peaceful_default")
        val AUTO_FIGHT = booleanPreferencesKey("auto_fight")
        val AUTO_MINE = booleanPreferencesKey("auto_mine")
        val AUTO_EAT = booleanPreferencesKey("auto_eat")
        val AUTO_DRINK = booleanPreferencesKey("auto_drink")
        val FPS_MODE = stringPreferencesKey("fps_mode")
        val QUALITY = stringPreferencesKey("quality")
        val PARTICLES = stringPreferencesKey("particles")
        val DAY_LEN = stringPreferencesKey("day_len")
        val THEME = stringPreferencesKey("theme")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val TTS_OFFLINE = booleanPreferencesKey("tts_offline_only")
        val TTS_RATE = floatPreferencesKey("tts_rate")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")
    }

    val settingsFlow: Flow<SettingsState> = context.tiderPrefs.data.map { p ->
        SettingsState(
            sound = p[Keys.SOUND] ?: true,
            music = p[Keys.MUSIC] ?: true,
            sfxVolume = p[Keys.SFX_VOL] ?: 0.75f,
            musicVolume = p[Keys.MUSIC_VOL] ?: 0.45f,
            shake = p[Keys.SHAKE] ?: true,
            shakeAmount = p[Keys.SHAKE_AMT] ?: 1f,
            hurtFlash = p[Keys.HURT_FLASH] ?: true,
            reduceMotion = p[Keys.REDUCE_MOTION] ?: false,
            reduceFlash = p[Keys.REDUCE_FLASH] ?: false,
            showTemp = p[Keys.SHOW_TEMP] ?: true,
            showFps = p[Keys.SHOW_FPS] ?: false,
            autoDefault = p[Keys.AUTO_DEFAULT] ?: false,
            peacefulDefault = p[Keys.PEACEFUL_DEFAULT] ?: false,
            autoFight = p[Keys.AUTO_FIGHT] ?: true,
            autoMine = p[Keys.AUTO_MINE] ?: true,
            autoEat = p[Keys.AUTO_EAT] ?: true,
            autoDrink = p[Keys.AUTO_DRINK] ?: true,
            fpsMode = FpsMode.fromId(p[Keys.FPS_MODE] ?: FpsMode.SMOOTH_60.id),
            quality = QualityLevel.fromId(p[Keys.QUALITY] ?: QualityLevel.HIGH.id),
            particles = QualityLevel.fromId(p[Keys.PARTICLES] ?: QualityLevel.HIGH.id),
            dayLength = DayLength.fromId(p[Keys.DAY_LEN] ?: DayLength.NORMAL.id),
            theme = AppThemeId.fromId(p[Keys.THEME] ?: AppThemeId.TIDE_DUSK.id),
            ttsEnabled = p[Keys.TTS_ENABLED] ?: false,
            ttsOfflineOnly = p[Keys.TTS_OFFLINE] ?: true,
            ttsRate = p[Keys.TTS_RATE] ?: 1.0f,
            ttsPitchOffset = p[Keys.TTS_PITCH] ?: 0.0f
        )
    }

    suspend fun loadOnce(): SettingsState = settingsFlow.first()

    suspend fun save(s: SettingsState) {
        context.tiderPrefs.edit { p ->
            p[Keys.SOUND] = s.sound
            p[Keys.MUSIC] = s.music
            p[Keys.SFX_VOL] = s.sfxVolume
            p[Keys.MUSIC_VOL] = s.musicVolume
            p[Keys.SHAKE] = s.shake
            p[Keys.SHAKE_AMT] = s.shakeAmount
            p[Keys.HURT_FLASH] = s.hurtFlash
            p[Keys.REDUCE_MOTION] = s.reduceMotion
            p[Keys.REDUCE_FLASH] = s.reduceFlash
            p[Keys.SHOW_TEMP] = s.showTemp
            p[Keys.SHOW_FPS] = s.showFps
            p[Keys.AUTO_DEFAULT] = s.autoDefault
            p[Keys.PEACEFUL_DEFAULT] = s.peacefulDefault
            p[Keys.AUTO_FIGHT] = s.autoFight
            p[Keys.AUTO_MINE] = s.autoMine
            p[Keys.AUTO_EAT] = s.autoEat
            p[Keys.AUTO_DRINK] = s.autoDrink
            p[Keys.FPS_MODE] = s.fpsMode.id
            p[Keys.QUALITY] = s.quality.id
            p[Keys.PARTICLES] = s.particles.id
            p[Keys.DAY_LEN] = s.dayLength.id
            p[Keys.THEME] = s.theme.id
            p[Keys.TTS_ENABLED] = s.ttsEnabled
            p[Keys.TTS_OFFLINE] = s.ttsOfflineOnly
            p[Keys.TTS_RATE] = s.ttsRate
            p[Keys.TTS_PITCH] = s.ttsPitchOffset
        }
    }
}

/**
 * Multi-world offline JSON persistence stored atomically inside app-private filesDir.
 */
class WorldSaveStore(context: Context) {
    private val worldsDir = File(context.filesDir, "worlds").apply { mkdirs() }
    private val indexFile = File(worldsDir, "index.json")

    fun listWorlds(): List<WorldMeta> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(indexFile.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                WorldMeta(
                    id = o.getString("id"),
                    name = o.optString("name", "Realm"),
                    seed = o.optInt("seed", 42197),
                    level = o.optInt("level", 1),
                    depth = o.optInt("depth", 1),
                    bosses = o.optInt("bosses", 0),
                    gold = o.optLong("gold", 0L),
                    playSeconds = o.optDouble("playSeconds", 0.0),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }.sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
    }

    private fun saveIndex(list: List<WorldMeta>) {
        val arr = JSONArray()
        list.forEach { w ->
            arr.put(JSONObject().apply {
                put("id", w.id)
                put("name", w.name)
                put("seed", w.seed)
                put("level", w.level)
                put("depth", w.depth)
                put("bosses", w.bosses)
                put("gold", w.gold)
                put("playSeconds", w.playSeconds)
                put("updatedAt", w.updatedAt)
            })
        }
        writeAtomic(indexFile, arr.toString())
    }

    fun createWorld(name: String, settings: SettingsState): GameState {
        val id = "w_${UUID.randomUUID().toString().take(8)}"
        val seed = (System.currentTimeMillis() xor id.hashCode().toLong()).toInt() and 0x7FFFFFFF
        val state = GameState(
            worldId = id,
            worldName = name.ifBlank { "Realm ${listWorlds().size + 1}" },
            seed = seed,
            auto = settings.autoDefault,
            noAutoBoss = settings.peacefulDefault
        )
        saveWorld(state)
        return state
    }

    fun deleteWorld(id: String) {
        File(worldsDir, "$id.json").delete()
        saveIndex(listWorlds().filterNot { it.id == id })
    }

    fun loadWorld(id: String): GameState? {
        val f = File(worldsDir, "$id.json")
        if (!f.exists()) return null
        return runCatching { decodeState(JSONObject(f.readText())) }.getOrNull()
    }

    fun saveWorld(s: GameState) {
        runCatching {
            val f = File(worldsDir, "${s.worldId}.json")
            writeAtomic(f, encodeState(s).toString())
            val meta = WorldMeta(
                id = s.worldId,
                name = s.worldName,
                seed = s.seed,
                level = s.level,
                depth = GameMath.depthAt(s.x, s.y),
                bosses = s.defeatedBosses,
                gold = s.gold,
                playSeconds = s.stats.playTime,
                updatedAt = System.currentTimeMillis()
            )
            val rest = listWorlds().filterNot { it.id == s.worldId }
            saveIndex(listOf(meta) + rest)
        }
    }

    private fun writeAtomic(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content)
        if (tmp.exists()) {
            if (!tmp.renameTo(target)) {
                target.writeText(content)
                tmp.delete()
            }
        }
    }

    private fun encodeMapInt(m: Map<String, Int>): JSONObject = JSONObject().apply { m.forEach { (k, v) -> put(k, v) } }
    private fun encodeMapBool(m: Map<String, Boolean>): JSONObject = JSONObject().apply { m.forEach { (k, v) -> put(k, v) } }
    private fun encodeMapStr(m: Map<String, String>): JSONObject = JSONObject().apply { m.forEach { (k, v) -> put(k, v) } }
    private fun encodeSetStr(s: Set<String>): JSONArray = JSONArray().apply { s.forEach { put(it) } }

    private fun decodeMapInt(o: JSONObject?, into: MutableMap<String, Int>) {
        if (o == null) return
        o.keys().forEach { k -> into[k] = o.optInt(k, 0) }
    }
    private fun decodeMapBool(o: JSONObject?, into: MutableMap<String, Boolean>) {
        if (o == null) return
        o.keys().forEach { k -> into[k] = o.optBoolean(k, false) }
    }
    private fun decodeMapStr(o: JSONObject?, into: MutableMap<String, String>) {
        if (o == null) return
        o.keys().forEach { k -> into[k] = o.optString(k, "") }
    }
    private fun decodeSetStr(a: JSONArray?, into: MutableSet<String>) {
        if (a == null) return
        for (i in 0 until a.length()) into.add(a.getString(i))
    }

    private fun encodeState(s: GameState): JSONObject = JSONObject().apply {
        put("worldId", s.worldId)
        put("worldName", s.worldName)
        put("seed", s.seed)
        put("x", s.x.toDouble())
        put("y", s.y.toDouble())
        put("dim", s.dim)
        put("level", s.level)
        put("xp", s.xp)
        put("points", s.points)
        put("str", s.str); put("vit", s.vit); put("agi", s.agi)
        put("hp", s.hp.toDouble()); put("hunger", s.hunger.toDouble()); put("thirst", s.thirst.toDouble())
        put("gold", s.gold); put("gems", s.gems); put("keys", s.keys)
        put("potions", s.potions); put("food", s.food); put("meals", s.meals)
        put("meat", s.meat); put("fish", s.fish); put("seeds", s.seeds)
        put("waterskinCharges", s.waterskinCharges); put("canCharges", s.canCharges)
        put("toolMode", s.toolMode); put("selBlock", s.selBlock)
        put("auto", s.auto); put("noAutoBoss", s.noAutoBoss)
        put("rodGrade", s.rodGrade); put("bossNum", s.bossNum)
        put("defeatedBosses", s.defeatedBosses); put("nextBossAt", s.nextBossAt.toDouble())
        put("ascensions", s.ascensions); put("echoes", s.echoes); put("ngPlus", s.ngPlus)
        put("townRep", s.townRep); put("tidePages", s.tidePages)
        put("questlineStage", s.questlineStage); put("questlineDone", s.questlineDone)
        put("dayCount", s.dayCount); put("timeOfDay", s.timeOfDay.toDouble())
        put("weather", s.weather)
        put("dailyGiftDay", s.dailyGiftDay); put("streakLastDay", s.streakLastDay)
        put("streakCount", s.streakCount); put("streakBest", s.streakBest)
        put("guideStep", s.guideStep)
        put("guideDone", s.guideDone)
        put("books", s.books); put("maps", s.maps)
        put("hasTreasure", s.hasTreasure); put("treasureX", s.treasureX.toDouble()); put("treasureY", s.treasureY.toDouble())
        put("lastWorkoutDay", s.lastWorkoutDay); put("selCrop", s.selCrop); put("rankShown", s.rankShown)
        put("bountyDay", s.bountyDay); put("bountyBase", s.bountyBase); put("bountyTarget", s.bountyTarget); put("bountyClaimed", s.bountyClaimed)
        put("delveBest", s.delveBest); put("rushBest", s.rushBest); put("bellTrialBest", s.bellTrialBest)
        put("appearance", JSONObject().apply {
            val a = s.appearance
            put("outfit", a.outfit); put("skin", a.skin); put("hat", a.hat)
            put("heroName", a.heroName); put("title", a.title)
            put("outfitColor", a.outfitColor); put("skinColor", a.skinColor)
            put("hairColor", a.hairColor); put("accentColor", a.accentColor)
            put("trimColor", a.trimColor); put("bootColor", a.bootColor)
            put("eyeColor", a.eyeColor); put("hatColor", a.hatColor)
            put("capeStyle", a.capeStyle); put("capeColor", a.capeColor)
            put("auraStyle", a.auraStyle); put("weaponGlow", a.weaponGlow)
            put("heightScale", a.heightScale.toDouble()); put("widthScale", a.widthScale.toDouble())
        })
        put("equip", encodeMapInt(s.equip))
        put("inv", encodeMapInt(s.inv))
        put("items", encodeMapInt(s.items))
        put("pantry", encodeMapInt(s.pantry))
        put("stock", encodeMapInt(s.stock))
        put("storageMats", encodeMapInt(s.storageMats))
        put("storagePantry", encodeMapInt(s.storagePantry))
        put("parts", encodeMapInt(s.parts))
        put("enchStones", encodeMapInt(s.enchStones))
        put("skills", encodeMapInt(s.skills))
        put("owned", encodeMapBool(s.owned))
        put("charmLvl", encodeMapInt(s.charmLvl))
        put("relics", encodeMapInt(s.relics))
        put("friendship", encodeMapInt(s.friendship))
        put("gearEq", encodeMapInt(s.gearEq))
        put("storyFlags", encodeMapStr(s.storyFlags))
        put("seenBiomes", encodeSetStr(s.seenBiomes))
        put("seenMobs", encodeSetStr(s.seenMobs))
        put("dexFish", encodeSetStr(s.dexFish))
        put("dexCrops", encodeSetStr(s.dexCrops))
        put("dimsVisited", encodeSetStr(s.dimsVisited))
        put("storySeen", encodeSetStr(s.storySeen))
        put("seenChunks", encodeSetStr(s.seenChunks))
        put("shinyFish", encodeSetStr(s.shinyFish))
        put("trialMedals", encodeSetStr(s.trialMedals))
        put("dexMile", encodeSetStr(s.dexMile))
        put("achievements", encodeSetStr(s.achievements))
        put("storyLog", JSONArray().apply { s.storyLog.forEach { put(it) } })
        put("pagesRead", JSONArray().apply { s.pagesRead.forEach { put(it) } })
        put("gear", JSONArray().apply {
            s.gear.forEach { g ->
                put(JSONObject().apply {
                    put("slot", g.slot); put("name", g.name); put("tier", g.tier); put("rarity", g.rarity)
                    put("trait", g.trait); put("setId", g.setId); put("pow", g.pow)
                    put("dmgMul", g.dmgMul.toDouble()); put("pickMul", g.pickMul.toDouble())
                    put("hpBonus", g.hpBonus); put("defBonus", g.defBonus.toDouble())
                    put("spdBonus", g.spdBonus); put("critBonus", g.critBonus.toDouble())
                    put("ench", g.ench); put("enchLvl", g.enchLvl)
                })
            }
        })
        put("structures", JSONArray().apply {
            s.structures.forEach { st ->
                put(JSONObject().apply {
                    put("id", st.id); put("type", st.type); put("x", st.x.toDouble()); put("y", st.y.toDouble())
                    put("dim", st.dim); put("stored", st.stored); put("signIdx", st.signIdx)
                })
            }
        })
        put("crops", JSONArray().apply {
            s.crops.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("kind", c.kind); put("x", c.x.toDouble()); put("y", c.y.toDouble())
                    put("dim", c.dim); put("growth", c.growth.toDouble()); put("moisture", c.moisture.toDouble())
                    put("hoed", c.hoed)
                })
            }
        })
        put("pets", JSONArray().apply {
            s.pets.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("kind", p.kind); put("name", p.name)
                    put("x", p.x.toDouble()); put("y", p.y.toDouble())
                    put("lvl", p.lvl); put("xp", p.xp); put("mode", p.mode)
                })
            }
        })
        put("bossLog", JSONArray().apply {
            s.bossLog.forEach { b ->
                put(JSONObject().apply { put("num", b.num); put("name", b.name); put("sprIdx", b.sprIdx) })
            }
        })
        put("stats", JSONObject().apply {
            put("kills", s.stats.kills); put("mined", s.stats.mined); put("goldEarned", s.stats.goldEarned)
            put("playTime", s.stats.playTime); put("fishCaught", s.stats.fishCaught); put("deepFish", s.stats.deepFish)
            put("shinyCaught", s.stats.shinyCaught); put("cooked", s.stats.cooked)
            put("harvested", s.stats.harvested); put("darkHarvests", s.stats.darkHarvests)
            put("built", s.stats.built); put("forged", s.stats.forged); put("tamed", s.stats.tamed)
            put("nightKills", s.stats.nightKills); put("coldSwims", s.stats.coldSwims.toDouble())
            put("bellFragments", s.stats.bellFragments); put("pagesFound", s.stats.pagesFound)
            put("jobsDone", s.stats.jobsDone); put("huntsDone", s.stats.huntsDone)
            put("questsDone", s.stats.questsDone); put("deaths", s.stats.deaths)
            put("chestsOpened", s.stats.chestsOpened); put("gearFound", s.stats.gearFound)
            put("gemsEarned", s.stats.gemsEarned); put("goldenKills", s.stats.goldenKills)
            put("spicedCooked", s.stats.spicedCooked); put("milled", s.stats.milled)
            put("watered", s.stats.watered); put("slept", s.stats.slept)
            put("rides", s.stats.rides); put("musicPlayed", s.stats.musicPlayed)
            put("photos", s.stats.photos); put("danced", s.stats.danced)
            put("meteorsMined", s.stats.meteorsMined); put("enchanted", s.stats.enchanted)
            put("planted", s.stats.planted)
        })
    }

    private fun decodeState(o: JSONObject): GameState {
        val ap = o.optJSONObject("appearance")
        val s = GameState(
            worldId = o.optString("worldId", "default"),
            worldName = o.optString("worldName", "Verdant Home"),
            seed = o.optInt("seed", 42197),
            x = o.optDouble("x", 0.0).toFloat(),
            y = o.optDouble("y", 72.0).toFloat(),
            dim = o.optString("dim", "overworld"),
            level = o.optInt("level", 1),
            xp = o.optLong("xp", 0L),
            points = o.optInt("points", 0),
            str = o.optInt("str", 0), vit = o.optInt("vit", 0), agi = o.optInt("agi", 0),
            hp = o.optDouble("hp", 120.0).toFloat(),
            hunger = o.optDouble("hunger", 100.0).toFloat(),
            thirst = o.optDouble("thirst", 100.0).toFloat(),
            gold = o.optLong("gold", 45L),
            gems = o.optInt("gems", 0), keys = o.optInt("keys", 0),
            potions = o.optInt("potions", 2), food = o.optInt("food", 3), meals = o.optInt("meals", 0),
            meat = o.optInt("meat", 0), fish = o.optInt("fish", 0), seeds = o.optInt("seeds", 2),
            waterskinCharges = o.optInt("waterskinCharges", 5),
            canCharges = o.optInt("canCharges", 6),
            toolMode = o.optString("toolMode", "sword"),
            selBlock = o.optString("selBlock", "blockWood"),
            auto = o.optBoolean("auto", false),
            noAutoBoss = o.optBoolean("noAutoBoss", false),
            appearance = Appearance(
                outfit = ap?.optInt("outfit", 0) ?: 0,
                skin = ap?.optInt("skin", 1) ?: 1,
                hat = ap?.optInt("hat", 0) ?: 0,
                heroName = ap?.optString("heroName", "") ?: "",
                title = ap?.optString("title", "") ?: "",
                outfitColor = ap?.optInt("outfitColor", 0) ?: 0,
                skinColor = ap?.optInt("skinColor", 0) ?: 0,
                hairColor = ap?.optInt("hairColor", 0) ?: 0,
                accentColor = ap?.optInt("accentColor", 0) ?: 0,
                trimColor = ap?.optInt("trimColor", 0) ?: 0,
                bootColor = ap?.optInt("bootColor", 0) ?: 0,
                eyeColor = ap?.optInt("eyeColor", 0) ?: 0,
                hatColor = ap?.optInt("hatColor", 0) ?: 0,
                capeStyle = ap?.optInt("capeStyle", 0) ?: 0,
                capeColor = ap?.optInt("capeColor", 0) ?: 0,
                auraStyle = ap?.optInt("auraStyle", 0) ?: 0,
                weaponGlow = ap?.optInt("weaponGlow", 0) ?: 0,
                heightScale = (ap?.optDouble("heightScale", 1.0) ?: 1.0).toFloat().coerceIn(0.8f, 1.25f),
                widthScale = (ap?.optDouble("widthScale", 1.0) ?: 1.0).toFloat().coerceIn(0.8f, 1.25f)
            ),
            rodGrade = o.optInt("rodGrade", -1),
            bossNum = o.optInt("bossNum", 1),
            defeatedBosses = o.optInt("defeatedBosses", 0),
            nextBossAt = o.optDouble("nextBossAt", 1350.0).toFloat(),
            ascensions = o.optInt("ascensions", 0),
            echoes = o.optInt("echoes", 0),
            ngPlus = o.optInt("ngPlus", 0),
            townRep = o.optInt("townRep", 0),
            tidePages = o.optInt("tidePages", 0),
            questlineStage = o.optInt("questlineStage", 0),
            questlineDone = o.optBoolean("questlineDone", false),
            dayCount = o.optInt("dayCount", 1),
            timeOfDay = o.optDouble("timeOfDay", 0.25).toFloat(),
            weather = o.optString("weather", "clear"),
            dailyGiftDay = o.optInt("dailyGiftDay", 0),
            streakLastDay = o.optString("streakLastDay", ""),
            streakCount = o.optInt("streakCount", 0),
            streakBest = o.optInt("streakBest", 0),
            guideStep = o.optInt("guideStep", 0),
            guideDone = o.optBoolean("guideDone", false),
            books = o.optInt("books", 0),
            maps = o.optInt("maps", 0),
            hasTreasure = o.optBoolean("hasTreasure", false),
            treasureX = o.optDouble("treasureX", 0.0).toFloat(),
            treasureY = o.optDouble("treasureY", 0.0).toFloat(),
            lastWorkoutDay = o.optInt("lastWorkoutDay", 0),
            selCrop = o.optString("selCrop", "wheat"),
            rankShown = o.optInt("rankShown", 0),
            bountyDay = o.optInt("bountyDay", 0),
            bountyBase = o.optInt("bountyBase", 0),
            bountyTarget = o.optInt("bountyTarget", 10),
            bountyClaimed = o.optBoolean("bountyClaimed", false),
            delveBest = o.optInt("delveBest", 0),
            rushBest = o.optInt("rushBest", 0),
            bellTrialBest = o.optInt("bellTrialBest", 0)
        )
        decodeMapInt(o.optJSONObject("equip"), s.equip)
        decodeMapInt(o.optJSONObject("inv"), s.inv)
        decodeMapInt(o.optJSONObject("items"), s.items)
        decodeMapInt(o.optJSONObject("pantry"), s.pantry)
        decodeMapInt(o.optJSONObject("stock"), s.stock)
        decodeMapInt(o.optJSONObject("storageMats"), s.storageMats)
        decodeMapInt(o.optJSONObject("storagePantry"), s.storagePantry)
        decodeMapInt(o.optJSONObject("parts"), s.parts)
        decodeMapInt(o.optJSONObject("enchStones"), s.enchStones)
        decodeMapInt(o.optJSONObject("skills"), s.skills)
        decodeMapBool(o.optJSONObject("owned"), s.owned)
        decodeMapInt(o.optJSONObject("charmLvl"), s.charmLvl)
        decodeMapInt(o.optJSONObject("relics"), s.relics)
        decodeMapInt(o.optJSONObject("friendship"), s.friendship)
        decodeMapInt(o.optJSONObject("gearEq"), s.gearEq)
        decodeMapStr(o.optJSONObject("storyFlags"), s.storyFlags)
        decodeSetStr(o.optJSONArray("seenBiomes"), s.seenBiomes)
        decodeSetStr(o.optJSONArray("seenMobs"), s.seenMobs)
        decodeSetStr(o.optJSONArray("dexFish"), s.dexFish)
        decodeSetStr(o.optJSONArray("dexCrops"), s.dexCrops)
        decodeSetStr(o.optJSONArray("dimsVisited"), s.dimsVisited)
        decodeSetStr(o.optJSONArray("storySeen"), s.storySeen)
        decodeSetStr(o.optJSONArray("seenChunks"), s.seenChunks)
        decodeSetStr(o.optJSONArray("shinyFish"), s.shinyFish)
        decodeSetStr(o.optJSONArray("trialMedals"), s.trialMedals)
        decodeSetStr(o.optJSONArray("dexMile"), s.dexMile)
        decodeSetStr(o.optJSONArray("achievements"), s.achievements)
        o.optJSONArray("storyLog")?.let { for (i in 0 until it.length()) s.storyLog.add(it.getString(i)) }
        o.optJSONArray("pagesRead")?.let { for (i in 0 until it.length()) s.pagesRead.add(it.getInt(i)) }
        o.optJSONArray("gear")?.let { arr ->
            for (i in 0 until arr.length()) {
                val g = arr.getJSONObject(i)
                s.gear.add(GearItem(
                    slot = g.getString("slot"), name = g.getString("name"), tier = g.optInt("tier", 1),
                    rarity = g.optInt("rarity", 0), trait = g.optString("trait", "none"), setId = g.optString("setId", ""),
                    pow = g.optInt("pow", 10), dmgMul = g.optDouble("dmgMul", 0.0).toFloat(),
                    pickMul = g.optDouble("pickMul", 0.0).toFloat(), hpBonus = g.optInt("hpBonus", 0),
                    defBonus = g.optDouble("defBonus", 0.0).toFloat(), spdBonus = g.optInt("spdBonus", 0),
                    critBonus = g.optDouble("critBonus", 0.0).toFloat(), ench = g.optString("ench", ""),
                    enchLvl = g.optInt("enchLvl", 0)
                ))
            }
        }
        o.optJSONArray("structures")?.let { arr ->
            for (i in 0 until arr.length()) {
                val st = arr.getJSONObject(i)
                s.structures.add(StructureEntity(
                    id = st.optString("id", UUID.randomUUID().toString().take(8)),
                    type = st.getString("type"), x = st.optDouble("x", 0.0).toFloat(), y = st.optDouble("y", 0.0).toFloat(),
                    dim = st.optString("dim", "overworld"), stored = st.optInt("stored", 0), signIdx = st.optInt("signIdx", 0)
                ))
            }
        }
        o.optJSONArray("crops")?.let { arr ->
            for (i in 0 until arr.length()) {
                val c = arr.getJSONObject(i)
                s.crops.add(CropEntity(
                    id = c.optString("id", UUID.randomUUID().toString().take(8)),
                    kind = c.getString("kind"), x = c.optDouble("x", 0.0).toFloat(), y = c.optDouble("y", 0.0).toFloat(),
                    dim = c.optString("dim", "overworld"), growth = c.optDouble("growth", 0.0).toFloat(),
                    moisture = c.optDouble("moisture", 70.0).toFloat(), hoed = c.optBoolean("hoed", false)
                ))
            }
        }
        o.optJSONArray("pets")?.let { arr ->
            for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                s.pets.add(PetEntity(
                    id = p.optString("id", UUID.randomUUID().toString().take(8)),
                    kind = p.getString("kind"), name = p.optString("name", "Buddy"),
                    x = p.optDouble("x", 0.0).toFloat(), y = p.optDouble("y", 0.0).toFloat(),
                    lvl = p.optInt("lvl", 1), xp = p.optInt("xp", 0), mode = p.optString("mode", "follow")
                ))
            }
        }
        o.optJSONArray("bossLog")?.let { arr ->
            for (i in 0 until arr.length()) {
                val b = arr.getJSONObject(i)
                s.bossLog.add(BossLogEntry(b.optInt("num", 1), b.optString("name", "Boss"), b.optInt("sprIdx", 0)))
            }
        }
        o.optJSONObject("stats")?.let { st ->
            s.stats.kills = st.optInt("kills", 0)
            s.stats.mined = st.optInt("mined", 0)
            s.stats.goldEarned = st.optLong("goldEarned", 0L)
            s.stats.playTime = st.optDouble("playTime", 0.0)
            s.stats.fishCaught = st.optInt("fishCaught", 0)
            s.stats.deepFish = st.optInt("deepFish", 0)
            s.stats.shinyCaught = st.optInt("shinyCaught", 0)
            s.stats.cooked = st.optInt("cooked", 0)
            s.stats.harvested = st.optInt("harvested", 0)
            s.stats.darkHarvests = st.optInt("darkHarvests", 0)
            s.stats.built = st.optInt("built", 0)
            s.stats.forged = st.optInt("forged", 0)
            s.stats.tamed = st.optInt("tamed", 0)
            s.stats.nightKills = st.optInt("nightKills", 0)
            s.stats.coldSwims = st.optDouble("coldSwims", 0.0).toFloat()
            s.stats.bellFragments = st.optInt("bellFragments", 0)
            s.stats.pagesFound = st.optInt("pagesFound", 0)
            s.stats.jobsDone = st.optInt("jobsDone", 0)
            s.stats.huntsDone = st.optInt("huntsDone", 0)
            s.stats.questsDone = st.optInt("questsDone", 0)
            s.stats.deaths = st.optInt("deaths", 0)
            s.stats.chestsOpened = st.optInt("chestsOpened", 0)
            s.stats.gearFound = st.optInt("gearFound", 0)
            s.stats.gemsEarned = st.optInt("gemsEarned", 0)
            s.stats.goldenKills = st.optInt("goldenKills", 0)
            s.stats.spicedCooked = st.optInt("spicedCooked", 0)
            s.stats.milled = st.optInt("milled", 0)
            s.stats.watered = st.optInt("watered", 0)
            s.stats.slept = st.optInt("slept", 0)
            s.stats.rides = st.optInt("rides", 0)
            s.stats.musicPlayed = st.optInt("musicPlayed", 0)
            s.stats.photos = st.optInt("photos", 0)
            s.stats.danced = st.optInt("danced", 0)
            s.stats.meteorsMined = st.optInt("meteorsMined", 0)
            s.stats.enchanted = st.optInt("enchanted", 0)
            s.stats.planted = st.optInt("planted", 0)
        }
        return s
    }
}
