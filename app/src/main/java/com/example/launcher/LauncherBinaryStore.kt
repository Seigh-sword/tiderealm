package com.example.launcher

import android.content.Context
import com.example.game.AppThemeId
import com.example.game.DayLength
import com.example.game.FpsMode
import com.example.game.QualityLevel
import com.example.game.SettingsState
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Primary Tiderelealms Launcher binary persistence store.
 *
 * Every config, profile, release cache, notification log, and settings mirror is encoded with
 * [TiderBinaryCodec] into compressed `.tdrb` binary files (frequency-sorted character map +
 * XOR scramble + Deflate BEST_COMPRESSION + CRC32). No raw plaintext JSON files remain in the
 * launcher UI; `.tdrb` and optional `.json` config export/import are exposed inside Config.
 */
class LauncherBinaryStore(context: Context) {
    val launcherDir: File = File(context.filesDir, "launcher").apply { mkdirs() }
    val binDir: File = File(launcherDir, "bin").apply { mkdirs() }
    val apksDir: File = File(launcherDir, "apks").apply { mkdirs() }
    private val worldsDir: File = File(context.filesDir, "worlds").apply { mkdirs() }

    private val configFile = File(binDir, "config.tdrb")
    private val profilesFile = File(binDir, "profiles.tdrb")
    private val releasesFile = File(binDir, "releases.tdrb")
    private val notificationsFile = File(binDir, "notifications.tdrb")
    private val settingsMirrorFile = File(binDir, "settings.tdrb")

    // Legacy plaintext JSON paths (auto-migrated into .tdrb on first run)
    private val legacyConfigJson = File(launcherDir, "launcher_config.json")
    private val legacyProfilesJson = File(launcherDir, "profiles.json")
    private val legacyReleasesJson = File(launcherDir, "releases_cache.json")
    private val legacySettingsJson = File(launcherDir, "settings.json")

    private var lastRawTotal = 0
    private var lastCompressedTotal = 0
    private var lastCharMapSize = 0
    private var lastCrcHex = "00000000"

    fun migrateLegacyJsonIfPresent() {
        runCatching {
            if (!configFile.exists() && legacyConfigJson.exists()) {
                val o = JSONObject(legacyConfigJson.readText())
                val cfg = LauncherConfig(
                    defaultRepo = o.optString("githubRepo", LauncherConfig.DEFAULT_GITHUB_REPO)
                        .ifBlank { LauncherConfig.DEFAULT_GITHUB_REPO },
                    autoCheckOnStart = o.optBoolean("autoCheckOnStart", true),
                    selectedProfileId = o.optString("selectedProfileId", LauncherConfig.BUILT_IN_PROFILE_ID),
                    lastCheckedAt = o.optLong("lastCheckedAt", 0L),
                    lastStatus = o.optString("lastStatus", "Migrated to TDRB binary format.")
                )
                saveConfig(cfg)
            }
            if (!profilesFile.exists() && legacyProfilesJson.exists()) {
                val arr = JSONArray(legacyProfilesJson.readText())
                val migrated = mutableListOf<LaunchProfile>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val isBuilt = o.optBoolean("isBuiltIn", false)
                    migrated += LaunchProfile(
                        id = o.optString("id", "p_${UUID.randomUUID().toString().take(8)}"),
                        name = o.optString("name", "Tiderealms"),
                        repo = LauncherConfig.DEFAULT_GITHUB_REPO,
                        versionTag = if (isBuilt) LauncherConfig.AUTO_LATEST_TAG else o.optString("versionTag", LauncherConfig.AUTO_LATEST_TAG),
                        worldId = o.optString("worldId", ""),
                        isBuiltIn = isBuilt,
                        trustedRepo = true,
                        notes = o.optString("notes", ""),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        lastLaunchedAt = o.optLong("lastLaunchedAt", 0L)
                    )
                }
                if (migrated.isNotEmpty()) saveProfiles(migrated)
            }
            if (!releasesFile.exists() && legacyReleasesJson.exists()) {
                val arr = JSONArray(legacyReleasesJson.readText())
                val list = mutableListOf<GitHubRelease>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list += decodeReleaseObj(o)
                }
                if (list.isNotEmpty()) saveReleasesByProfile(mapOf(LauncherConfig.BUILT_IN_PROFILE_ID to list))
            }
            // Remove legacy plaintext launcher files after safe migration
            legacyConfigJson.delete()
            legacyProfilesJson.delete()
            legacyReleasesJson.delete()
            legacySettingsJson.delete()
        }
    }

    fun loadConfig(): LauncherConfig {
        val raw = readBinaryString(configFile) ?: return LauncherConfig().also { saveConfig(it) }
        return runCatching {
            val o = JSONObject(raw)
            LauncherConfig(
                defaultRepo = LauncherConfig.DEFAULT_GITHUB_REPO,
                autoCheckOnStart = o.optBoolean("autoCheckOnStart", true),
                offlineMode = o.optBoolean("offlineMode", false),
                osNotificationsEnabled = o.optBoolean("osNotificationsEnabled", true),
                showLoadingTips = o.optBoolean("showLoadingTips", true),
                compactProfiles = o.optBoolean("compactProfiles", false),
                selectedProfileId = o.optString("selectedProfileId", LauncherConfig.BUILT_IN_PROFILE_ID),
                lastCheckedAt = o.optLong("lastCheckedAt", 0L),
                lastNotifiedTag = o.optString("lastNotifiedTag", ""),
                lastStatus = o.optString("lastStatus", "Ready — tracking ${LauncherConfig.DEFAULT_GITHUB_REPO}")
            )
        }.getOrDefault(LauncherConfig())
    }

    fun saveConfig(cfg: LauncherConfig) {
        val o = JSONObject().apply {
            put("defaultRepo", LauncherConfig.DEFAULT_GITHUB_REPO)
            put("autoCheckOnStart", cfg.autoCheckOnStart)
            put("offlineMode", cfg.offlineMode)
            put("osNotificationsEnabled", cfg.osNotificationsEnabled)
            put("showLoadingTips", cfg.showLoadingTips)
            put("compactProfiles", cfg.compactProfiles)
            put("selectedProfileId", cfg.selectedProfileId)
            put("lastCheckedAt", cfg.lastCheckedAt)
            put("lastNotifiedTag", cfg.lastNotifiedTag)
            put("lastStatus", cfg.lastStatus)
        }
        writeBinaryString(configFile, o.toString())
    }

    fun loadProfiles(builtInVersion: String, defaultWorldId: String): List<LaunchProfile> {
        val raw = readBinaryString(profilesFile)
        val parsed = if (raw.isNullOrBlank()) emptyList() else {
            runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    val isBuiltIn = o.optBoolean("isBuiltIn", false)
                    val repo = if (isBuiltIn) {
                        LauncherConfig.DEFAULT_GITHUB_REPO
                    } else {
                        o.optString("repo", LauncherConfig.DEFAULT_GITHUB_REPO).ifBlank { LauncherConfig.DEFAULT_GITHUB_REPO }
                    }
                    LaunchProfile(
                        id = o.optString("id", "p_${UUID.randomUUID().toString().take(8)}"),
                        name = o.optString("name", "Tiderealms"),
                        repo = repo,
                        versionTag = o.optString("versionTag", LauncherConfig.AUTO_LATEST_TAG),
                        resolvedVersionTag = o.optString("resolvedVersionTag", builtInVersion),
                        worldId = o.optString("worldId", defaultWorldId),
                        isBuiltIn = isBuiltIn,
                        trustedRepo = isBuiltIn || repo.equals(LauncherConfig.DEFAULT_GITHUB_REPO, ignoreCase = true) || o.optBoolean("trustedRepo", false),
                        includePrereleases = o.optBoolean("includePrereleases", false),
                        pinned = isBuiltIn || o.optBoolean("pinned", false),
                        accentColor = o.optLong("accentColor", 0xFFFFD94D),
                        notes = o.optString("notes", ""),
                        fpsOverride = o.optInt("fpsOverride", 0),
                        lowBatteryMode = o.optBoolean("lowBatteryMode", false),
                        launchCount = o.optInt("launchCount", 0),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        lastLaunchedAt = o.optLong("lastLaunchedAt", 0L),
                        lastCheckedAt = o.optLong("lastCheckedAt", 0L)
                    )
                }
            }.getOrDefault(emptyList())
        }

        val hasBuiltIn = parsed.any { it.id == LauncherConfig.BUILT_IN_PROFILE_ID }
        if (hasBuiltIn) {
            return sortProfiles(parsed.map {
                if (it.id == LauncherConfig.BUILT_IN_PROFILE_ID) {
                    it.copy(
                        repo = LauncherConfig.DEFAULT_GITHUB_REPO,
                        isBuiltIn = true,
                        trustedRepo = true,
                        worldId = it.worldId.ifBlank { defaultWorldId }
                    )
                } else it
            })
        }

        val builtIn = LaunchProfile(
            id = LauncherConfig.BUILT_IN_PROFILE_ID,
            name = "Tiderealms (Official)",
            repo = LauncherConfig.DEFAULT_GITHUB_REPO,
            versionTag = LauncherConfig.AUTO_LATEST_TAG,
            resolvedVersionTag = builtInVersion,
            worldId = defaultWorldId,
            isBuiltIn = true,
            trustedRepo = true,
            pinned = true,
            accentColor = 0xFFFFD94D,
            notes = "Default profile locked to ${LauncherConfig.DEFAULT_GITHUB_REPO} with Auto-Latest tracking."
        )
        val merged = sortProfiles(listOf(builtIn) + parsed)
        saveProfiles(merged)
        return merged
    }

    fun saveProfiles(list: List<LaunchProfile>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("repo", if (p.isBuiltIn) LauncherConfig.DEFAULT_GITHUB_REPO else p.repo)
                put("versionTag", p.versionTag)
                put("resolvedVersionTag", p.resolvedVersionTag)
                put("worldId", p.worldId)
                put("isBuiltIn", p.isBuiltIn)
                put("trustedRepo", p.trustedRepo)
                put("includePrereleases", p.includePrereleases)
                put("pinned", p.pinned)
                put("accentColor", p.accentColor)
                put("notes", p.notes)
                put("fpsOverride", p.fpsOverride)
                put("lowBatteryMode", p.lowBatteryMode)
                put("launchCount", p.launchCount)
                put("createdAt", p.createdAt)
                put("lastLaunchedAt", p.lastLaunchedAt)
                put("lastCheckedAt", p.lastCheckedAt)
            })
        }
        writeBinaryString(profilesFile, arr.toString())
    }

    fun loadReleasesByProfile(): Map<String, List<GitHubRelease>> {
        val raw = readBinaryString(releasesFile) ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, List<GitHubRelease>>()
            root.keys().forEach { profId ->
                val arr = root.optJSONArray(profId) ?: return@forEach
                val list = mutableListOf<GitHubRelease>()
                for (i in 0 until arr.length()) {
                    val r = decodeReleaseObj(arr.getJSONObject(i))
                    if (r.tagName.isNotBlank()) list += r
                }
                result[profId] = list
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun saveReleasesByProfile(map: Map<String, List<GitHubRelease>>) {
        val root = JSONObject()
        map.forEach { (profId, list) ->
            val arr = JSONArray()
            list.forEach { r ->
                arr.put(JSONObject().apply {
                    put("tagName", r.tagName)
                    put("name", r.name)
                    put("body", r.body)
                    put("publishedAt", r.publishedAt)
                    put("prerelease", r.prerelease)
                    put("htmlUrl", r.htmlUrl)
                    put("sourceRepo", r.sourceRepo)
                    put("apkName", r.apkName)
                    put("apkDownloadUrl", r.apkDownloadUrl)
                    put("apkSizeBytes", r.apkSizeBytes)
                    put("expectedSha256", r.expectedSha256)
                    put("localSha256", r.localSha256)
                    put("localApkPath", r.localApkPath)
                })
            }
            root.put(profId, arr)
        }
        writeBinaryString(releasesFile, root.toString())
    }

    fun loadNotifications(): List<LauncherNotification> {
        val raw = readBinaryString(notificationsFile) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                LauncherNotification(
                    id = o.optString("id", UUID.randomUUID().toString().take(8)),
                    title = o.optString("title", "Update"),
                    body = o.optString("body", ""),
                    kind = o.optString("kind", "info"),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                    read = o.optBoolean("read", false)
                )
            }.sortedByDescending { it.timestamp }.take(40)
        }.getOrDefault(emptyList())
    }

    fun saveNotifications(list: List<LauncherNotification>) {
        val arr = JSONArray()
        list.take(40).forEach { n ->
            arr.put(JSONObject().apply {
                put("id", n.id)
                put("title", n.title)
                put("body", n.body)
                put("kind", n.kind)
                put("timestamp", n.timestamp)
                put("read", n.read)
            })
        }
        writeBinaryString(notificationsFile, arr.toString())
    }

    fun saveSettingsMirror(s: SettingsState) {
        val o = encodeSettings(s)
        writeBinaryString(settingsMirrorFile, o.toString())
    }

    fun computeBinaryStats(): BinaryStats {
        var rawTotal = 0
        var compTotal = 0
        var mapCount = 0
        var crcHex = lastCrcHex
        var fileCount = 0
        binDir.listFiles { f -> f.isFile && f.name.endsWith(".tdrb") }?.forEach { f ->
            fileCount++
            val bytes = runCatching { f.readBytes() }.getOrNull() ?: return@forEach
            val hdr = TiderBinaryCodec.inspectHeader(bytes)
            if (hdr != null) {
                rawTotal += hdr.rawBytes
                compTotal += hdr.compressedBytes
                crcHex = hdr.crc32Hex
            }
            if (f == profilesFile || f == configFile) {
                val decoded = TiderBinaryCodec.decodeToString(bytes)
                if (decoded != null) {
                    mapCount = maxOf(mapCount, decoded.toSet().size)
                }
            }
        }
        val apkBytes = apksDir.listFiles()?.sumOf { it.length() } ?: 0L
        val worldBytes = worldsDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }?.sumOf { it.length() } ?: 0L
        return BinaryStats(
            rawBytes = if (rawTotal > 0) rawTotal else lastRawTotal,
            compressedBytes = if (compTotal > 0) compTotal else lastCompressedTotal,
            charMapSize = if (mapCount > 0) mapCount else lastCharMapSize,
            crc32Hex = crcHex,
            version = 1,
            fileCount = fileCount,
            totalApkBytes = apkBytes,
            totalWorldBytes = worldBytes
        )
    }

    fun exportBinaryBundle(): ByteArray {
        val json = buildBundleJsonString()
        return TiderBinaryCodec.encodeString(json).bytes
    }

    fun exportJsonBundle(): String {
        return JSONObject(buildBundleJsonString()).toString(2)
    }

    data class ImportResult(
        val success: Boolean,
        val summary: String,
        val importedSettings: SettingsState? = null
    )

    fun importBinaryBundle(bytes: ByteArray): ImportResult {
        val decoded = TiderBinaryCodec.decodeToString(bytes)
            ?: return ImportResult(false, "Invalid or corrupted .TDRB binary archive (CRC mismatch).")
        return importJsonBundle(decoded, label = "TDRB binary backup")
    }

    fun importJsonBundle(rawJson: String, label: String = "JSON config backup"): ImportResult {
        return runCatching {
            val root = JSONObject(rawJson)
            var restored = 0
            root.optJSONObject("launcher_config")?.let {
                writeBinaryString(configFile, it.toString())
                restored++
            }
            root.optJSONArray("profiles")?.let {
                writeBinaryString(profilesFile, it.toString())
                restored++
            }
            root.optJSONObject("releases_by_profile")?.let {
                writeBinaryString(releasesFile, it.toString())
                restored++
            }
            root.optJSONArray("notifications")?.let {
                writeBinaryString(notificationsFile, it.toString())
                restored++
            }
            var parsedSettings: SettingsState? = null
            root.optJSONObject("settings")?.let { s ->
                writeBinaryString(settingsMirrorFile, s.toString())
                parsedSettings = decodeSettings(s)
                restored++
            }
            root.optJSONObject("worlds")?.let { worldsObj ->
                worldsObj.keys().forEach { name ->
                    val safeName = LauncherVersion.sanitizeFileName(name, "")
                    if (safeName.endsWith(".json") && !safeName.contains("..")) {
                        val target = File(worldsDir, safeName)
                        if (target.canonicalFile.parentFile == worldsDir.canonicalFile) {
                            val valAny = worldsObj.opt(name)
                            val serialized = when (valAny) {
                                is JSONObject -> valAny.toString()
                                is JSONArray -> valAny.toString()
                                else -> null
                            }
                            if (serialized != null) {
                                writeAtomicBytes(target, serialized.toByteArray(Charsets.UTF_8))
                                restored++
                            }
                        }
                    }
                }
            }
            if (restored == 0) {
                ImportResult(false, "No valid launcher sections found in $label.")
            } else {
                ImportResult(true, "Restored $restored section(s) from $label!", parsedSettings)
            }
        }.getOrElse {
            ImportResult(false, "Import failed: ${it.message ?: "invalid format"}")
        }
    }

    fun apkFileFor(profileId: String, tagName: String, assetName: String): File {
        val safeProf = LauncherVersion.sanitizeFileName(profileId, "prof").take(20)
        val base = LauncherVersion.sanitizeFileName(
            assetName.ifBlank { "tiderelealms_${safeProf}_$tagName.apk" },
            "tiderelealms.apk"
        )
        val ensured = if (base.endsWith(".apk", ignoreCase = true)) base else "$base.apk"
        return File(apksDir, "${safeProf}_$ensured")
    }

    fun deleteApkFile(path: String): Boolean {
        if (!isInsideApksDir(path)) return false
        return File(path).delete()
    }

    fun clearAllApksAndReleaseCache(): Int {
        var removed = 0
        apksDir.listFiles()?.forEach { f -> if (f.delete()) removed++ }
        saveReleasesByProfile(emptyMap())
        return removed
    }

    fun sortProfiles(list: List<LaunchProfile>): List<LaunchProfile> {
        return list.sortedWith(
            compareByDescending<LaunchProfile> { it.isBuiltIn }
                .thenByDescending { it.pinned }
                .thenByDescending { it.lastLaunchedAt }
                .thenBy { it.name.lowercase() }
        )
    }

    private fun buildBundleJsonString(): String {
        val root = JSONObject()
        root.put("format", "tiderelealms_launcher_tdrb_v1")
        root.put("exportedAt", System.currentTimeMillis())
        readBinaryString(configFile)?.let { root.put("launcher_config", runCatching { JSONObject(it) }.getOrNull()) }
        readBinaryString(profilesFile)?.let { root.put("profiles", runCatching { JSONArray(it) }.getOrNull()) }
        readBinaryString(releasesFile)?.let { root.put("releases_by_profile", runCatching { JSONObject(it) }.getOrNull()) }
        readBinaryString(notificationsFile)?.let { root.put("notifications", runCatching { JSONArray(it) }.getOrNull()) }
        readBinaryString(settingsMirrorFile)?.let { root.put("settings", runCatching { JSONObject(it) }.getOrNull()) }
        val worldsObj = JSONObject()
        worldsDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }?.forEach { f ->
            runCatching {
                val txt = f.readText().trim()
                if (txt.startsWith("[")) worldsObj.put(f.name, JSONArray(txt))
                else worldsObj.put(f.name, JSONObject(txt))
            }
        }
        root.put("worlds", worldsObj)
        return root.toString()
    }

    private fun decodeReleaseObj(o: JSONObject): GitHubRelease {
        val localPath = o.optString("localApkPath", "")
        val validLocal = if (localPath.isNotBlank() && isInsideApksDir(localPath) && File(localPath).exists()) localPath else ""
        return GitHubRelease(
            tagName = o.optString("tagName", ""),
            name = o.optString("name", ""),
            body = o.optString("body", ""),
            publishedAt = o.optString("publishedAt", ""),
            prerelease = o.optBoolean("prerelease", false),
            htmlUrl = o.optString("htmlUrl", ""),
            sourceRepo = o.optString("sourceRepo", LauncherConfig.DEFAULT_GITHUB_REPO),
            apkName = o.optString("apkName", ""),
            apkDownloadUrl = o.optString("apkDownloadUrl", ""),
            apkSizeBytes = o.optLong("apkSizeBytes", 0L),
            expectedSha256 = o.optString("expectedSha256", ""),
            localSha256 = if (validLocal.isNotBlank()) o.optString("localSha256", "") else "",
            localApkPath = validLocal
        )
    }

    private fun encodeSettings(s: SettingsState): JSONObject = JSONObject().apply {
        put("sound", s.sound); put("music", s.music)
        put("sfxVolume", s.sfxVolume.toDouble()); put("musicVolume", s.musicVolume.toDouble())
        put("shake", s.shake); put("shakeAmount", s.shakeAmount.toDouble())
        put("hurtFlash", s.hurtFlash); put("reduceMotion", s.reduceMotion); put("reduceFlash", s.reduceFlash)
        put("showTemp", s.showTemp); put("showFps", s.showFps)
        put("autoDefault", s.autoDefault); put("peacefulDefault", s.peacefulDefault)
        put("autoFight", s.autoFight); put("autoMine", s.autoMine)
        put("autoEat", s.autoEat); put("autoDrink", s.autoDrink)
        put("fpsMode", s.fpsMode.id); put("quality", s.quality.id); put("particles", s.particles.id)
        put("dayLength", s.dayLength.id); put("theme", s.theme.id)
        put("ttsEnabled", s.ttsEnabled); put("ttsOfflineOnly", s.ttsOfflineOnly)
        put("ttsRate", s.ttsRate.toDouble()); put("ttsPitchOffset", s.ttsPitchOffset.toDouble())
    }

    private fun decodeSettings(s: JSONObject): SettingsState = SettingsState(
        sound = s.optBoolean("sound", true),
        music = s.optBoolean("music", true),
        sfxVolume = s.optDouble("sfxVolume", 0.75).toFloat().coerceIn(0f, 1f),
        musicVolume = s.optDouble("musicVolume", 0.45).toFloat().coerceIn(0f, 1f),
        shake = s.optBoolean("shake", true),
        shakeAmount = s.optDouble("shakeAmount", 1.0).toFloat().coerceIn(0f, 2f),
        hurtFlash = s.optBoolean("hurtFlash", true),
        reduceMotion = s.optBoolean("reduceMotion", false),
        reduceFlash = s.optBoolean("reduceFlash", false),
        showTemp = s.optBoolean("showTemp", true),
        showFps = s.optBoolean("showFps", false),
        autoDefault = s.optBoolean("autoDefault", false),
        peacefulDefault = s.optBoolean("peacefulDefault", false),
        autoFight = s.optBoolean("autoFight", true),
        autoMine = s.optBoolean("autoMine", true),
        autoEat = s.optBoolean("autoEat", true),
        autoDrink = s.optBoolean("autoDrink", true),
        fpsMode = FpsMode.fromId(s.optString("fpsMode", FpsMode.SMOOTH_60.id)),
        quality = QualityLevel.fromId(s.optString("quality", QualityLevel.HIGH.id)),
        particles = QualityLevel.fromId(s.optString("particles", QualityLevel.HIGH.id)),
        dayLength = DayLength.fromId(s.optString("dayLength", DayLength.NORMAL.id)),
        theme = AppThemeId.fromId(s.optString("theme", AppThemeId.TIDE_DUSK.id)),
        ttsEnabled = s.optBoolean("ttsEnabled", false),
        ttsOfflineOnly = s.optBoolean("ttsOfflineOnly", true),
        ttsRate = s.optDouble("ttsRate", 1.0).toFloat().coerceIn(0.6f, 1.6f),
        ttsPitchOffset = s.optDouble("ttsPitchOffset", 0.0).toFloat().coerceIn(-0.4f, 0.4f)
    )

    private fun writeBinaryString(target: File, raw: String) {
        val enc = TiderBinaryCodec.encodeString(raw)
        lastRawTotal = enc.rawSize
        lastCompressedTotal = enc.bytes.size
        lastCharMapSize = enc.charMapSize
        lastCrcHex = enc.crc32Hex
        writeAtomicBytes(target, enc.bytes)
    }

    private fun readBinaryString(target: File): String? {
        if (!target.exists()) return null
        return runCatching { TiderBinaryCodec.decodeToString(target.readBytes()) }.getOrNull()
    }

    private fun writeAtomicBytes(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            target.writeBytes(bytes)
            tmp.delete()
        }
    }

    private fun isInsideApksDir(path: String): Boolean = runCatching {
        val f = File(path).canonicalFile
        f.path.startsWith(apksDir.canonicalPath + File.separator)
    }.getOrDefault(false)
}
