package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.game.WorldMeta
import com.example.launcher.GitHubRelease
import com.example.launcher.LaunchProfile
import com.example.launcher.LauncherConfig
import com.example.launcher.LauncherUiState
import com.example.launcher.LauncherVersion
import com.example.launcher.PendingProfileCreate
import com.example.ui.components.PixelBar
import com.example.ui.components.PixelButton
import com.example.ui.components.PixelChip
import com.example.ui.components.PixelDivider
import com.example.ui.components.PixelInk
import com.example.ui.components.PixelLauncherIcon
import com.example.ui.components.PixelPanel
import com.example.ui.components.PixelText
import com.example.ui.components.PxIcon
import com.example.ui.components.pixelFrame
import com.example.ui.theme.BodyFont
import com.example.ui.theme.LocalTiderPalette
import com.example.ui.theme.PixelFont
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LauncherProfilesTab(
    state: LauncherUiState,
    worlds: List<WorldMeta>,
    onSelectProfile: (String) -> Unit,
    onRequestCreateProfile: (PendingProfileCreate) -> Unit,
    onTogglePin: (String) -> Unit,
    onDuplicateProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onUpdateProfileRepo: (String, String) -> Unit,
    onUpdateProfileVersionTag: (String, String) -> Unit,
    onToggleProfilePrereleases: (String) -> Unit,
    onUpdateProfileLaunchOpts: (String, Int, Boolean) -> Unit,
    onRevokeTrust: (String) -> Unit,
    onCheckProfileUpdates: (String) -> Unit,
    onDownloadRelease: (String, GitHubRelease) -> Unit,
    onCancelDownload: () -> Unit,
    onInstallRelease: (String, GitHubRelease) -> Unit,
    onVerifyRelease: (String, GitHubRelease) -> Unit,
    onDeleteReleaseApk: (String, GitHubRelease) -> Unit,
    onOpenReleaseBrowser: (GitHubRelease) -> Unit,
    onOpenChangelog: (String, GitHubRelease) -> Unit,
    onLaunchProfile: (LaunchProfile) -> Unit
) {
    val p = LocalTiderPalette.current
    var search by remember { mutableStateOf("") }
    var filterMode by remember { mutableIntStateOf(0) } // 0=ALL, 1=PINNED, 2=CUSTOM, 3=UPDATES
    var showCreateForm by remember { mutableStateOf(false) }

    val filteredProfiles = remember(state.profiles, state.releasesByProfile, search, filterMode, state.currentVersionTag) {
        state.profiles.filter { prof ->
            val q = search.trim()
            val matchesSearch = q.isEmpty() || prof.name.contains(q, ignoreCase = true) || prof.repo.contains(q, ignoreCase = true)
            val hasUpdate = state.releasesByProfile[prof.id].orEmpty().any {
                LauncherVersion.compare(it.tagName, state.currentVersionTag) > 0
            }
            val matchesFilter = when (filterMode) {
                1 -> prof.pinned
                2 -> !prof.isBuiltIn
                3 -> hasUpdate
                else -> true
            }
            matchesSearch && matchesFilter
        }
    }

    val selected = state.selectedProfile

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Left column: Search, filter pills, +NEW, and scrollable profile list
        Column(modifier = Modifier.weight(0.86f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .pixelFrame(fill = Color(0xFF0A1120), border = p.border, shadowOffset = 0.dp, showShadow = false)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PixelLauncherIcon(PxIcon.SEARCH, size = 14.dp)
                    Box(modifier = Modifier.weight(1f)) {
                        if (search.isEmpty()) {
                            Text("Search profiles...", style = TextStyle(fontFamily = PixelFont, fontSize = 6.sp, color = Color(0xFF6B7FA6)))
                        }
                        BasicTextField(
                            value = search,
                            onValueChange = { if (it.length <= 24) search = it },
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = PixelFont, fontSize = 6.5.sp, color = Color.White),
                            cursorBrush = SolidColor(p.gold),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                PixelButton(
                    text = if (showCreateForm) "CLOSE" else "+NEW",
                    fill = if (showCreateForm) Color(0xFF6B1E2A) else p.gold,
                    textColor = if (showCreateForm) Color.White else PixelInk,
                    fontSize = 6.5.sp,
                    minHeight = 48.dp,
                    onClick = { showCreateForm = !showCreateForm },
                    modifier = Modifier.width(82.dp).testTag("toggle_new_profile_button")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("ALL", "PINNED", "CUSTOM", "UPDATES").forEachIndexed { idx, lbl ->
                    val sel = filterMode == idx
                    PixelButton(
                        text = lbl,
                        fill = if (sel) p.primary else p.card,
                        textColor = if (sel) PixelInk else p.textMuted,
                        fontSize = 5.4.sp,
                        minHeight = 48.dp,
                        onClick = { filterMode = idx },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(filteredProfiles, key = { it.id }) { prof ->
                    val isSel = prof.id == selected?.id
                    val accent = Color(prof.accentColor)
                    val tagLabel = if (prof.isAutoLatest) {
                        "AUTO·${prof.resolvedVersionTag.ifBlank { state.currentVersionTag }}"
                    } else prof.versionTag

                    PixelPanel(
                        fill = if (isSel) Color(0xFF1E3259) else p.card,
                        border = if (isSel) accent else PixelInk,
                        borderWidth = if (isSel) 2.5.dp else 1.5.dp,
                        shadowOffset = 0.dp,
                        contentPadding = PaddingValues(8.dp),
                        modifier = Modifier.fillMaxWidth().clickable {
                            showCreateForm = false
                            onSelectProfile(prof.id)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(modifier = Modifier.width(5.dp).height(38.dp).background(accent))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    PixelLauncherIcon(
                                        if (prof.isBuiltIn || prof.trustedRepo) PxIcon.SHIELD_OK else PxIcon.SHIELD_WARN,
                                        size = 12.dp
                                    )
                                    PixelText(
                                        prof.name.uppercase(),
                                        color = if (isSel) p.gold else p.text,
                                        size = 6.6.sp,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (prof.pinned) PixelLauncherIcon(PxIcon.PIN, size = 11.dp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    PixelChip(tagLabel, color = p.primary, fontSize = 5.sp)
                                    if (prof.isBuiltIn) PixelChip("OFFICIAL", color = p.good, fontSize = 5.sp)
                                    else PixelChip("${prof.launchCount}x", color = p.textMuted, fontSize = 5.sp)
                                }
                                PixelText(prof.repo, color = p.textMuted, size = 5.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Right column: Either New Profile Wizard OR Selected Profile Details + Integrated Versions Manager
        Box(modifier = Modifier.weight(1.14f).fillMaxHeight()) {
            if (showCreateForm) {
                NewProfileWizardCard(
                    worlds = worlds,
                    currentVersionTag = state.currentVersionTag,
                    onCancel = { showCreateForm = false },
                    onCreate = { params ->
                        onRequestCreateProfile(params)
                        showCreateForm = false
                    }
                )
            } else if (selected != null) {
                ProfileVersionsDetailCard(
                    profile = selected,
                    releases = state.releasesByProfile[selected.id].orEmpty(),
                    worlds = worlds,
                    currentVersionTag = state.currentVersionTag,
                    isChecking = state.isCheckingProfileId == selected.id,
                    offlineMode = state.config.offlineMode,
                    activeDownload = state.activeDownload?.takeIf { it.profileId == selected.id },
                    onTogglePin = { onTogglePin(selected.id) },
                    onDuplicate = { onDuplicateProfile(selected.id) },
                    onDelete = { onDeleteProfile(selected.id) },
                    onUpdateRepo = { onUpdateProfileRepo(selected.id, it) },
                    onSelectTag = { onUpdateProfileVersionTag(selected.id, it) },
                    onTogglePrereleases = { onToggleProfilePrereleases(selected.id) },
                    onUpdateLaunchOpts = { fps, lowBat -> onUpdateProfileLaunchOpts(selected.id, fps, lowBat) },
                    onRevokeTrust = { onRevokeTrust(selected.id) },
                    onFetchTags = { onCheckProfileUpdates(selected.id) },
                    onDownloadRelease = { onDownloadRelease(selected.id, it) },
                    onCancelDownload = onCancelDownload,
                    onInstallRelease = { onInstallRelease(selected.id, it) },
                    onVerifyRelease = { onVerifyRelease(selected.id, it) },
                    onDeleteApk = { onDeleteReleaseApk(selected.id, it) },
                    onOpenBrowser = onOpenReleaseBrowser,
                    onOpenChangelog = { onOpenChangelog(selected.id, it) },
                    onLaunch = { onLaunchProfile(selected) }
                )
            }
        }
    }
}

@Composable
private fun NewProfileWizardCard(
    worlds: List<WorldMeta>,
    currentVersionTag: String,
    onCancel: () -> Unit,
    onCreate: (PendingProfileCreate) -> Unit
) {
    val p = LocalTiderPalette.current
    var name by remember { mutableStateOf("") }
    var repo by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var createNewWorld by remember { mutableStateOf(true) }
    var selectedWorldId by remember(worlds) { mutableStateOf(worlds.firstOrNull()?.id ?: "") }
    var includePre by remember { mutableStateOf(false) }
    var lowBat by remember { mutableStateOf(false) }
    var fpsOverride by remember { mutableIntStateOf(0) }
    var accent by remember { mutableLongStateOf(LauncherVersion.PROFILE_ACCENTS[1]) }

    PixelPanel(fill = p.surface, border = p.gold, borderWidth = 2.5.dp, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PixelLauncherIcon(PxIcon.PLUS, size = 16.dp)
                    PixelText("CREATE PROFILE", color = p.gold, size = 8.5.sp)
                }
                PixelChip("AUTO LATEST", color = p.good, fontSize = 5.4.sp)
            }

            PixelTextField("Profile name...", name, { if (it.length <= 24) name = it }, "new_profile_name_input")

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                PixelText("GITHUB REPOSITORY", color = p.primary, size = 6.sp)
                PixelText("Enter any GitHub user/repo for custom version sources.", color = p.textMuted, size = 5.3.sp, maxLines = 2)
                PixelTextField(
                    placeholder = "owner/repo or GitHub URL",
                    value = repo,
                    onValueChange = { if (it.length <= 120) repo = it },
                    tag = "new_profile_repo_input"
                )
            }

            PixelTextField("Notes / description (optional)...", notes, { if (it.length <= 80) notes = it }, "new_profile_notes_input")

            // Accent color picker
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelText("BADGE:", color = p.textMuted, size = 5.5.sp)
                LauncherVersion.PROFILE_ACCENTS.forEach { col ->
                    val sel = accent == col
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .pixelFrame(fill = Color(col), border = if (sel) Color.White else PixelInk, borderWidth = if (sel) 2.5.dp else 1.dp, shadowOffset = 0.dp, showShadow = false)
                            .clickable { accent = col }
                    )
                }
            }

            // World link + Channel + Launch options
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                PixelButton(
                    text = if (createNewWorld) "WORLD: NEW" else "WORLD: SAVE",
                    fill = if (createNewWorld) p.good else Color(0xFF233863),
                    textColor = if (createNewWorld) PixelInk else p.text,
                    fontSize = 5.6.sp,
                    minHeight = 48.dp,
                    onClick = { if (worlds.isNotEmpty()) createNewWorld = !createNewWorld },
                    modifier = Modifier.weight(1f)
                )
                PixelButton(
                    text = if (includePre) "PRE: ON" else "STABLE",
                    fill = if (includePre) Color(0xFF5D3C7A) else p.card,
                    fontSize = 5.6.sp,
                    minHeight = 48.dp,
                    onClick = { includePre = !includePre },
                    modifier = Modifier.weight(1f)
                )
                PixelButton(
                    text = if (fpsOverride == 0) "FPS:DEF" else "FPS:$fpsOverride",
                    fill = p.card,
                    fontSize = 5.6.sp,
                    minHeight = 48.dp,
                    onClick = {
                        fpsOverride = when (fpsOverride) {
                            0 -> 30; 30 -> 60; 60 -> 90; 90 -> 120; else -> 0
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                PixelButton("CANCEL", fill = Color(0xFF28324D), fontSize = 6.5.sp, minHeight = 48.dp, onClick = onCancel, modifier = Modifier.weight(0.8f))
                PixelButton(
                    text = "ADD & FETCH TAGS",
                    fill = p.gold,
                    textColor = PixelInk,
                    fontSize = 6.5.sp,
                    minHeight = 48.dp,
                    onClick = {
                        onCreate(
                            PendingProfileCreate(
                                name = name.trim(),
                                repo = repo.trim().ifBlank { LauncherConfig.DEFAULT_GITHUB_REPO },
                                versionTag = LauncherConfig.AUTO_LATEST_TAG,
                                worldId = selectedWorldId,
                                createNewWorld = createNewWorld,
                                includePrereleases = includePre,
                                accentColor = accent,
                                notes = notes.trim(),
                                fpsOverride = fpsOverride,
                                lowBatteryMode = lowBat
                            )
                        )
                    },
                    modifier = Modifier.weight(1.4f).testTag("confirm_create_profile_button")
                )
            }
            PixelText("Default engine fallback: $currentVersionTag", color = p.textMuted, size = 5.sp)
        }
    }
}

@Composable
private fun ProfileVersionsDetailCard(
    profile: LaunchProfile,
    releases: List<GitHubRelease>,
    worlds: List<WorldMeta>,
    currentVersionTag: String,
    isChecking: Boolean,
    offlineMode: Boolean,
    activeDownload: com.example.launcher.DownloadProgress?,
    onTogglePin: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onUpdateRepo: (String) -> Unit,
    onSelectTag: (String) -> Unit,
    onTogglePrereleases: () -> Unit,
    onUpdateLaunchOpts: (Int, Boolean) -> Unit,
    onRevokeTrust: () -> Unit,
    onFetchTags: () -> Unit,
    onDownloadRelease: (GitHubRelease) -> Unit,
    onCancelDownload: () -> Unit,
    onInstallRelease: (GitHubRelease) -> Unit,
    onVerifyRelease: (GitHubRelease) -> Unit,
    onDeleteApk: (GitHubRelease) -> Unit,
    onOpenBrowser: (GitHubRelease) -> Unit,
    onOpenChangelog: (GitHubRelease) -> Unit,
    onLaunch: () -> Unit
) {
    val p = LocalTiderPalette.current
    var repoDraft by remember(profile.id, profile.repo) { mutableStateOf(profile.repo) }
    var showNotes by remember(profile.id) { mutableStateOf(false) }

    val activeTag = if (profile.isAutoLatest) {
        releases.maxWithOrNull { a, b -> LauncherVersion.compare(a.tagName, b.tagName) }?.tagName
            ?: profile.resolvedVersionTag.ifBlank { currentVersionTag }
    } else profile.versionTag
    val selectedRelease = releases.firstOrNull { LauncherVersion.compare(it.tagName, activeTag) == 0 }
    val world = worlds.firstOrNull { it.id == profile.worldId }

    PixelPanel(
        fill = p.surface,
        border = Color(profile.accentColor),
        borderWidth = 2.5.dp,
        contentPadding = PaddingValues(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Header with quick actions (Pin, Clone, Launch, Delete)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PixelLauncherIcon(if (profile.isBuiltIn || profile.trustedRepo) PxIcon.SHIELD_OK else PxIcon.SHIELD_WARN, size = 18.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    PixelText(profile.name.uppercase(), color = p.gold, size = 8.sp, maxLines = 1)
                    PixelText(
                        "${world?.name ?: "Auto World"} · ${profile.launchCount} launches · ${if (profile.isBuiltIn) "OFFICIAL" else "CUSTOM"}",
                        color = p.textMuted,
                        size = 5.3.sp,
                        maxLines = 1
                    )
                }
                if (!profile.isBuiltIn) {
                    SmallIconBtn(PxIcon.PIN, "Pin") { onTogglePin() }
                }
                SmallIconBtn(PxIcon.COPY, "Clone") { onDuplicate() }
                if (!profile.isBuiltIn) {
                    SmallIconBtn(PxIcon.TRASH, "Delete", tint = p.danger) { onDelete() }
                }
            }

            if (profile.notes.isNotBlank()) {
                PixelText(profile.notes, color = p.textMuted, size = 5.5.sp, maxLines = 2)
            }

            // Repo source bar (locked for default official profile)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (profile.isBuiltIn) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .pixelFrame(fill = Color(0xFF0A1120), border = p.good.copy(alpha = 0.6f), shadowOffset = 0.dp, showShadow = false)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PixelLauncherIcon(PxIcon.LOCK, size = 14.dp)
                        PixelText(LauncherConfig.DEFAULT_GITHUB_REPO, color = p.good, size = 6.2.sp, maxLines = 1)
                    }
                } else {
                    Box(modifier = Modifier.weight(1f)) {
                        PixelTextField("owner/repo", repoDraft, { if (it.length <= 120) repoDraft = it }, "edit_profile_repo_input")
                    }
                    if (!repoDraft.trim().equals(profile.repo, ignoreCase = true)) {
                        PixelButton("SET", fill = p.secondary, textColor = PixelInk, fontSize = 6.sp, minHeight = 48.dp, onClick = { onUpdateRepo(repoDraft) }, modifier = Modifier.width(58.dp))
                    }
                }
                PixelButton(
                    text = if (isChecking) "..." else "SYNC",
                    fill = p.primary,
                    textColor = PixelInk,
                    fontSize = 6.sp,
                    minHeight = 48.dp,
                    enabled = !isChecking && !offlineMode,
                    onClick = onFetchTags,
                    modifier = Modifier.width(74.dp).testTag("profile_fetch_tags_button")
                )
            }

            if (!profile.isBuiltIn && !profile.isDefaultRepo) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    PixelText(
                        if (profile.trustedRepo) "External source trusted by you" else "Source unverified — confirm to fetch",
                        color = if (profile.trustedRepo) p.good else p.danger,
                        size = 5.2.sp
                    )
                    if (profile.trustedRepo) {
                        PixelText("REVOKE", color = p.danger, size = 5.2.sp, modifier = Modifier.clickable { onRevokeTrust() })
                    }
                }
            }

            PixelDivider()

            // Integrated Version Tag Picker inside the profile!
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                PixelText("VERSION TAG (${releases.size} FOUND)", color = p.primary, size = 6.2.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    PixelChip(
                        if (profile.includePrereleases) "PRE:ON" else "STABLE",
                        color = if (profile.includePrereleases) p.secondary else p.textMuted,
                        fontSize = 5.sp,
                        modifier = Modifier.clickable { onTogglePrereleases() }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val autoSel = profile.isAutoLatest
                PixelButton(
                    text = "AUTO LATEST",
                    fill = if (autoSel) p.good else p.card,
                    textColor = if (autoSel) PixelInk else p.text,
                    fontSize = 5.8.sp,
                    minHeight = 48.dp,
                    onClick = { onSelectTag(LauncherConfig.AUTO_LATEST_TAG) },
                    modifier = Modifier.width(114.dp)
                )
                val builtSel = profile.versionTag == currentVersionTag
                PixelButton(
                    text = "$currentVersionTag (APP)",
                    fill = if (builtSel) p.primary else p.card,
                    textColor = if (builtSel) PixelInk else p.text,
                    fontSize = 5.8.sp,
                    minHeight = 48.dp,
                    onClick = { onSelectTag(currentVersionTag) },
                    modifier = Modifier.width(108.dp)
                )
                releases.forEach { rel ->
                    val sel = !profile.isAutoLatest && profile.versionTag == rel.tagName
                    PixelButton(
                        text = if (rel.isDownloaded) "✓ ${rel.tagName}" else rel.tagName,
                        fill = if (sel) p.gold else Color(0xFF1D2D4D),
                        textColor = if (sel) PixelInk else if (rel.isDownloaded) p.good else p.text,
                        fontSize = 5.8.sp,
                        minHeight = 48.dp,
                        onClick = { onSelectTag(rel.tagName) },
                        modifier = Modifier.width(96.dp)
                    )
                }
            }

            // Selected Release Actions / Download / Verify / Install / Notes
            if (selectedRelease != null) {
                val isNewer = LauncherVersion.compare(selectedRelease.tagName, currentVersionTag) > 0
                PixelPanel(
                    fill = Color(0xFF0E172B),
                    border = if (isNewer) p.gold else p.border,
                    borderWidth = 1.5.dp,
                    shadowOffset = 0.dp,
                    contentPadding = PaddingValues(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            PixelText("${selectedRelease.tagName} · ${LauncherVersion.formatShortDate(selectedRelease.publishedAt)}", color = if (isNewer) p.gold else p.text, size = 6.2.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (isNewer) PixelChip("UPDATE", color = p.gold, fontSize = 5.sp)
                                if (selectedRelease.prerelease) PixelChip("PRE", color = p.secondary, fontSize = 5.sp)
                                if (selectedRelease.isDownloaded) PixelChip("SAVED", color = p.good, fontSize = 5.sp)
                            }
                        }
                        PixelText(
                            "${selectedRelease.name} · ${if (selectedRelease.hasApk) LauncherVersion.formatBytes(selectedRelease.apkSizeBytes) else "No APK asset"}",
                            color = p.textMuted,
                            size = 5.4.sp,
                            maxLines = 1
                        )

                        if (activeDownload != null && activeDownload.tagName == selectedRelease.tagName) {
                            val pct = (activeDownload.fraction * 100f).toInt()
                            PixelBar(
                                fraction = if (activeDownload.totalBytes > 0L) activeDownload.fraction else 0.5f,
                                fillColor = p.primary,
                                label = "${LauncherVersion.formatBytes(activeDownload.downloadedBytes)} / ${LauncherVersion.formatBytes(activeDownload.totalBytes)} ($pct%)",
                                height = 16.dp,
                                modifier = Modifier.fillMaxWidth()
                            )
                            PixelButton("CANCEL DOWNLOAD", fill = Color(0xFF6B1E2A), fontSize = 6.sp, minHeight = 48.dp, onClick = onCancelDownload, modifier = Modifier.fillMaxWidth())
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                                when {
                                    selectedRelease.isDownloaded -> {
                                        PixelButton("INSTALL", fill = p.gold, textColor = PixelInk, fontSize = 6.sp, minHeight = 48.dp, onClick = { onInstallRelease(selectedRelease) }, modifier = Modifier.weight(1f))
                                        PixelButton("VERIFY", fill = Color(0xFF1F4D3F), fontSize = 5.8.sp, minHeight = 48.dp, onClick = { onVerifyRelease(selectedRelease) }, modifier = Modifier.weight(0.8f))
                                        PixelButton("DEL APK", fill = Color(0xFF6B1E2A), fontSize = 5.5.sp, minHeight = 48.dp, onClick = { onDeleteApk(selectedRelease) }, modifier = Modifier.weight(0.8f))
                                    }
                                    selectedRelease.hasApk -> {
                                        PixelButton("GET APK", fill = p.primary, textColor = PixelInk, fontSize = 6.2.sp, minHeight = 48.dp, enabled = !offlineMode, onClick = { onDownloadRelease(selectedRelease) }, modifier = Modifier.weight(1.2f))
                                    }
                                    selectedRelease.htmlUrl.isNotBlank() -> {
                                        PixelButton("OPEN WEB", fill = Color(0xFF27406B), fontSize = 6.sp, minHeight = 48.dp, onClick = { onOpenBrowser(selectedRelease) }, modifier = Modifier.weight(1f))
                                    }
                                }
                                PixelButton(
                                    text = "CHANGELOG",
                                    fill = Color(0xFF233252),
                                    fontSize = 5.4.sp,
                                    minHeight = 48.dp,
                                    onClick = { onOpenChangelog(selectedRelease) },
                                    modifier = Modifier.width(86.dp).testTag("profile_changelog_button")
                                )
                            }
                        }

                        if (showNotes && selectedRelease.body.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pixelFrame(fill = Color(0xFF070C17), border = p.border, shadowOffset = 0.dp, showShadow = false)
                                    .padding(7.dp)
                            ) {
                                Text(selectedRelease.body, style = TextStyle(fontFamily = BodyFont, fontSize = 10.5.sp, lineHeight = 14.sp, color = p.text))
                            }
                        }
                    }
                }
            } else {
                PixelText(
                    if (profile.lastCheckedAt == 0L) "Tap SYNC to pull release tags from ${profile.repo}."
                    else "Built-in $currentVersionTag ready. No matching external APK cached.",
                    color = p.textMuted,
                    size = 5.6.sp,
                    maxLines = 2
                )
            }

            // Per-profile engine launch options + Launch
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                PixelButton(
                    text = if (profile.fpsOverride == 0) "FPS: CONFIG" else "FPS: ${profile.fpsOverride}",
                    fill = Color(0xFF1F2F4F),
                    fontSize = 5.6.sp,
                    minHeight = 48.dp,
                    onClick = {
                        val next = when (profile.fpsOverride) {
                            0 -> 30; 30 -> 60; 60 -> 90; 90 -> 120; else -> 0
                        }
                        onUpdateLaunchOpts(next, profile.lowBatteryMode)
                    },
                    modifier = Modifier.weight(1f)
                )
                PixelButton(
                    text = if (profile.lowBatteryMode) "ECO: ON" else "ECO: OFF",
                    fill = if (profile.lowBatteryMode) Color(0xFF1F6E4A) else Color(0xFF1F2F4F),
                    fontSize = 5.6.sp,
                    minHeight = 48.dp,
                    onClick = { onUpdateLaunchOpts(profile.fpsOverride, !profile.lowBatteryMode) },
                    modifier = Modifier.weight(0.9f)
                )
                PixelButton(
                    text = "LAUNCH",
                    sprite = "play",
                    fill = p.gold,
                    textColor = PixelInk,
                    fontSize = 6.8.sp,
                    minHeight = 48.dp,
                    onClick = onLaunch,
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}

@Composable
private fun PixelTextField(placeholder: String, value: String, onValueChange: (String) -> Unit, tag: String) {
    val p = LocalTiderPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .pixelFrame(fill = Color(0xFF0A1120), border = p.border, shadowOffset = 0.dp, showShadow = false)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(placeholder, style = TextStyle(fontFamily = PixelFont, fontSize = 6.sp, color = Color(0xFF6B7FA6)))
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(fontFamily = PixelFont, fontSize = 6.4.sp, color = Color.White),
            cursorBrush = SolidColor(p.gold),
            modifier = Modifier.fillMaxWidth().testTag(tag)
        )
    }
}

@Composable
private fun SmallIconBtn(icon: PxIcon, desc: String, tint: Color? = null, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .pixelFrame(fill = Color(0xFF1E2D4D), border = PixelInk, borderWidth = 1.5.dp, shadowOffset = 0.dp, showShadow = false)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (tint != null) PixelLauncherIcon(icon, size = 16.dp, tint = tint, contentDescription = desc)
        else PixelLauncherIcon(icon, size = 16.dp, contentDescription = desc)
    }
}
