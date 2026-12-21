package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.TiderViewModel
import com.example.game.CoreData
import com.example.game.ExtendedData
import com.example.game.GameMath
import com.example.game.rankTitle
import com.example.ui.components.PixelBar
import com.example.ui.components.PixelButton
import com.example.ui.components.PixelChip
import com.example.ui.components.PixelInk
import com.example.ui.components.PixelPanel
import com.example.ui.components.PixelSpriteIcon
import com.example.ui.components.PixelText
import com.example.ui.theme.LocalTiderPalette

@Composable
fun GamePanelOverlay(
    vm: TiderViewModel,
    selectedTab: Int,
    uiVersion: Int,
    onSelectTab: (Int) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val p = LocalTiderPalette.current
    val _v = uiVersion

    val tabs = listOf(
        Triple("BAG", "bag", Color(0xFF1A2847)),
        Triple("FORGE", "hammer", Color(0xFF3A2520)),
        Triple("QUEST", "scroll", Color(0xFF213040)),
        Triple("BOSS", "skull", Color(0xFF3D1B2A)),
        Triple("LIFE", "heart", Color(0xFF1D382B))
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA04060D))
            .safeDrawingPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        PixelPanel(
            fill = p.surface,
            border = p.gold,
            borderWidth = 3.dp,
            contentPadding = PaddingValues(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Top chunky tab header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { idx, (label, spr, col) ->
                        val sel = selectedTab == idx
                        PixelButton(
                            text = label,
                            sprite = spr,
                            spriteSize = 14.dp,
                            fill = if (sel) p.gold else col,
                            textColor = if (sel) PixelInk else Color.White,
                            fontSize = 7.sp,
                            minHeight = 44.dp,
                            onClick = { onSelectTab(idx) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    PixelButton(
                        text = "X",
                        fill = Color(0xFF6B1E2A),
                        fontSize = 8.sp,
                        minHeight = 44.dp,
                        onClick = onClose,
                        modifier = Modifier.width(56.dp)
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (selectedTab) {
                        0 -> BagTabContent(vm)
                        1 -> ForgeTabContent(vm)
                        2 -> QuestTabContent(vm)
                        3 -> BossTabContent(vm)
                        else -> LifeTabContent(vm)
                    }
                }
            }
        }
    }
}

@Composable
private fun BagTabContent(vm: TiderViewModel) {
    val p = LocalTiderPalette.current
    val s = vm.engine.state
    val ps = vm.engine.playerStats

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Left column: Stats, STR/VIT/AGI alloc, Rank, Consumables
        LazyColumn(modifier = Modifier.weight(0.95f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                PixelPanel(fill = p.card, contentPadding = PaddingValues(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        PixelText("RANK: ${vm.engine.rankTitle()} · REP ${s.townRep}", color = p.gold, size = 6.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            PixelChip("ATK ${ps.dmg.toInt()}", color = Color(0xFFFF8A8A), fontSize = 5.5.sp, modifier = Modifier.weight(1f))
                            PixelChip("PICK ${ps.pickPower.toInt()}", color = Color(0xFF9FE8AE), fontSize = 5.5.sp, modifier = Modifier.weight(1f))
                            PixelChip("DEF ${ps.def.toInt()}", color = Color(0xFF7AD7E8), fontSize = 5.5.sp, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            PixelChip("SPD ${ps.speed.toInt()}", color = p.primary, fontSize = 5.5.sp, modifier = Modifier.weight(1f))
                            PixelChip("CRIT ${(ps.crit * 100).toInt()}%", color = p.gold, fontSize = 5.5.sp, modifier = Modifier.weight(1f))
                            PixelChip("G ${GameMath.fmt(s.gold)}", color = p.gold, fontSize = 5.5.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            // STR / VIT / AGI skill point allocation
            item {
                PixelPanel(fill = p.card, contentPadding = PaddingValues(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PixelText("STAT POINTS: ${s.points} (STR ${s.str} · VIT ${s.vit} · AGI ${s.agi})", color = if (s.points > 0) p.gold else p.textMuted, size = 6.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            PixelButton("+STR", fill = Color(0xFF6B2626), enabled = s.points > 0, fontSize = 6.5.sp, minHeight = 40.dp, onClick = { vm.allocStat("str") }, modifier = Modifier.weight(1f))
                            PixelButton("+VIT", fill = Color(0xFF235935), enabled = s.points > 0, fontSize = 6.5.sp, minHeight = 40.dp, onClick = { vm.allocStat("vit") }, modifier = Modifier.weight(1f))
                            PixelButton("+AGI", fill = Color(0xFF1F4E73), enabled = s.points > 0, fontSize = 6.5.sp, minHeight = 40.dp, onClick = { vm.allocStat("agi") }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            // Consumables
            item {
                PixelPanel(fill = p.card, contentPadding = PaddingValues(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        PixelText("SUPPLIES & CHARMS", color = p.primary, size = 7.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            PixelButton("POT(${s.potions})", sprite = "potion", fill = Color(0xFF5A1A28), fontSize = 5.5.sp, minHeight = 42.dp, onClick = { vm.usePotion() }, modifier = Modifier.weight(1f))
                            PixelButton("FOOD(${s.food})", sprite = "apple", fill = Color(0xFF235935), fontSize = 5.5.sp, minHeight = 42.dp, onClick = { vm.useFood() }, modifier = Modifier.weight(1f))
                            PixelButton("MEAL(${s.meals})", sprite = "meat", fill = Color(0xFF5A3720), fontSize = 5.5.sp, minHeight = 42.dp, onClick = { vm.eatMeal() }, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            PixelButton("BAND(${s.stock["bandage"] ?: 0})", fill = Color(0xFF4F384A), fontSize = 5.5.sp, minHeight = 40.dp, onClick = { vm.useBandage() }, modifier = Modifier.weight(1f))
                            PixelButton("ELIX(${s.stock["elixir"] ?: 0})", fill = Color(0xFF3E2961), fontSize = 5.5.sp, minHeight = 40.dp, onClick = { vm.useElixir() }, modifier = Modifier.weight(1f))
                            PixelButton("HOME", sprite = "house", fill = Color(0xFF1F4E5F), fontSize = 5.5.sp, minHeight = 40.dp, onClick = { vm.useHomeCharm() }, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            PixelButton("BUY POT 50g", fill = Color(0xFF4E2334), fontSize = 5.5.sp, minHeight = 40.dp, onClick = { vm.buyPotion() }, modifier = Modifier.weight(1f))
                            PixelButton("BREW 3F+10g", fill = Color(0xFF2E4D3B), fontSize = 5.5.sp, minHeight = 40.dp, onClick = { vm.brewPotion() }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            // Collection summary & parts
            item {
                PixelPanel(fill = p.card, contentPadding = PaddingValues(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        PixelText("DEX: BOSS ${s.defeatedBosses}/150 · MOB ${s.seenMobs.size} · BIOME ${s.seenBiomes.size}", color = p.primary, size = 5.5.sp)
                        PixelText("FISH ${s.dexFish.size} · CROP ${s.dexCrops.size} · SHINY ${s.shinyFish.size} · BUILT ${s.structures.size}", color = p.textMuted, size = 5.5.sp)
                        PixelText("KILLS ${s.stats.kills} · MINED ${s.stats.mined} · CHESTS ${s.stats.chestsOpened}", color = p.textMuted, size = 5.5.sp)
                    }
                }
            }
        }

        // Right column: Materials (Sell 1/10/ALL) + Named Gear (Equip/Enchant/Sell)
        LazyColumn(modifier = Modifier.weight(1.05f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    PixelText("MATERIALS", color = p.gold, size = 8.sp)
                    PixelButton("SELL ALL", sprite = "coin", fill = Color(0xFF255E3A), fontSize = 6.sp, minHeight = 38.dp, onClick = { vm.sellAllMats() }, modifier = Modifier.width(102.dp))
                }
            }
            items(CoreData.MATERIALS.filter { (s.inv[it.id] ?: 0) > 0 }) { m ->
                val cnt = s.inv[m.id] ?: 0
                PixelPanel(fill = p.card, contentPadding = PaddingValues(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        PixelSpriteIcon(m.sprite, pal = if (m.sprite == "gem") CoreData.gemPalForTier(m.tier) else null, size = 18.dp)
                        PixelText("${m.name} x$cnt", color = p.text, size = 6.5.sp, modifier = Modifier.weight(1f), maxLines = 1)
                        PixelButton("1", fill = Color(0xFF235935), fontSize = 5.5.sp, minHeight = 36.dp, onClick = { vm.sellMat(m.id, 1) }, modifier = Modifier.width(40.dp))
                        PixelButton("10", fill = Color(0xFF235935), fontSize = 5.5.sp, minHeight = 36.dp, onClick = { vm.sellMat(m.id, 10) }, modifier = Modifier.width(44.dp))
                        PixelButton("ALL", fill = p.gold, textColor = PixelInk, fontSize = 5.5.sp, minHeight = 36.dp, onClick = { vm.sellMat(m.id, 0) }, modifier = Modifier.width(50.dp))
                    }
                }
            }
            if (s.gear.isNotEmpty()) {
                item { PixelText("NAMED GEAR (${s.gear.size})", color = p.secondary, size = 8.sp, modifier = Modifier.padding(top = 4.dp)) }
                itemsIndexed(s.gear) { idx, g ->
                    val equipped = s.gearEq[g.slot] == idx
                    val firstStone = s.enchStones.entries.firstOrNull { it.value > 0 }?.key
                    PixelPanel(fill = if (equipped) Color(0xFF1F335C) else p.card, border = if (equipped) p.gold else PixelInk, contentPadding = PaddingValues(6.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                PixelText(g.name, color = when (g.rarity) { 3 -> p.gold; 2 -> p.secondary; 1 -> p.primary; else -> p.text }, size = 6.sp, maxLines = 1)
                                PixelText("${g.slot.uppercase()} T${g.tier}${if (g.ench.isNotEmpty()) " · ${g.ench.uppercase()} Lv${g.enchLvl}" else ""}", color = p.textMuted, size = 5.sp)
                            }
                            if (firstStone != null) {
                                PixelButton("ENCH", fill = Color(0xFF4A3573), fontSize = 5.5.sp, minHeight = 36.dp, onClick = { vm.applyStone(idx, firstStone) }, modifier = Modifier.width(56.dp))
                            }
                            PixelButton(if (equipped) "ON" else "EQ", fill = if (equipped) p.good else Color(0xFF2B416E), textColor = if (equipped) PixelInk else p.text, fontSize = 5.5.sp, minHeight = 36.dp, onClick = { vm.equipGear(idx) }, modifier = Modifier.width(46.dp))
                            PixelButton("$", fill = Color(0xFF6B2626), fontSize = 5.5.sp, minHeight = 36.dp, onClick = { vm.salvageGear(idx) }, modifier = Modifier.width(40.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForgeTabContent(vm: TiderViewModel) {
    val p = LocalTiderPalette.current
    val s = vm.engine.state
    var cat by remember { mutableStateOf("gear") }
    var enchSlot by remember { mutableStateOf(vm.engine.enchSlot) }

    val catalog = remember(cat) {
        ExtendedData.FULL_FORGE_CATALOG.filter { it.cat == cat }.take(45)
    }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Left: 5 Infinite Upgrades + Enchant Bench + Camp Rest
        LazyColumn(modifier = Modifier.weight(0.95f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            item { PixelText("INFINITE UPGRADES", color = p.gold, size = 7.5.sp) }
            items(CoreData.EQUIP_SLOTS) { slot ->
                val lv = s.equip[slot.id] ?: 1
                val cost = vm.engine.equipCost(slot.id)
                PixelPanel(fill = p.card, contentPadding = PaddingValues(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelSpriteIcon(slot.sprite, size = 20.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            PixelText("${slot.name.uppercase()} Lv$lv → ${lv + 1}", color = p.text, size = 6.5.sp)
                            PixelText(slot.desc, color = p.textMuted, size = 5.5.sp)
                        }
                        PixelButton("${GameMath.fmt(cost)}g", fill = if (s.gold >= cost) p.gold else Color(0xFF2B3242), textColor = if (s.gold >= cost) PixelInk else p.textMuted, fontSize = 6.sp, minHeight = 40.dp, onClick = { vm.upgradeEquip(slot.id) }, modifier = Modifier.width(74.dp))
                    }
                }
            }
            // Enchant Bench
            item {
                PixelPanel(fill = p.card, border = p.secondary, contentPadding = PaddingValues(7.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        PixelText("ENCHANT BENCH (LV 1-4)", color = p.secondary, size = 7.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            listOf("weapon", "pick", "armor", "boots", "amulet").forEach { sl ->
                                PixelButton(
                                    sl.take(3).uppercase(),
                                    fill = if (enchSlot == sl) p.secondary else Color(0xFF202B45),
                                    textColor = if (enchSlot == sl) PixelInk else p.text,
                                    fontSize = 5.5.sp,
                                    minHeight = 36.dp,
                                    onClick = { enchSlot = sl; vm.engine.enchSlot = sl },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        CoreData.GEAR_TRAITS.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                row.forEach { tr ->
                                    PixelButton(tr.id.take(6).uppercase(), fill = Color(0xFF3E2961), fontSize = 5.5.sp, minHeight = 36.dp, onClick = { vm.enchantEquipped(enchSlot, tr.id) }, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
            item {
                PixelButton("REST AT CAMP (FULL HEAL · 30g)", sprite = "tent", fill = Color(0xFF255E3A), fontSize = 6.5.sp, minHeight = 44.dp, onClick = { vm.restAtCamp() }, modifier = Modifier.fillMaxWidth())
            }
        }

        // Right: Full 400+ Forge Catalog with Category Tabs
        Column(modifier = Modifier.weight(1.05f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("gear" to "GEAR", "charms" to "CHARMS", "building" to "BUILD", "stones" to "STONES", "supplies" to "SUPP").forEach { (id, lbl) ->
                    PixelButton(
                        lbl,
                        fill = if (cat == id) p.gold else Color(0xFF202B45),
                        textColor = if (cat == id) PixelInk else p.text,
                        fontSize = 6.sp,
                        minHeight = 38.dp,
                        onClick = { cat = id },
                        modifier = Modifier.width(72.dp)
                    )
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(catalog, key = { it.id }) { e ->
                    PixelPanel(fill = p.card, contentPadding = PaddingValues(6.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                PixelText(e.name.uppercase(), color = p.text, size = 6.5.sp, maxLines = 1)
                                PixelText(e.desc, color = p.textMuted, size = 5.5.sp, maxLines = 1)
                            }
                            PixelButton("FORGE", fill = Color(0xFF8A4B22), fontSize = 6.sp, minHeight = 38.dp, onClick = { vm.forge(e) }, modifier = Modifier.width(68.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestTabContent(vm: TiderViewModel) {
    val p = LocalTiderPalette.current
    val s = vm.engine.state
    val stage = CoreData.QUESTLINE_STAGES.getOrNull(s.questlineStage)

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Left: Tidekeeper banner + Daily Gift + Bounty + Living Story
        LazyColumn(modifier = Modifier.weight(0.95f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                PixelPanel(fill = p.card, border = p.primary, contentPadding = PaddingValues(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(modifier = Modifier.fillMaxWidth().height(86.dp)) {
                            Image(painter = painterResource(R.drawable.img_tidekeeper), contentDescription = "Tidekeeper", contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                        }
                        PixelText(stage?.title ?: "NINTH BELL RESTORED", color = p.gold, size = 8.sp)
                        PixelText(stage?.desc ?: "Your legend echoes across the seas.", color = p.textMuted, size = 6.sp, maxLines = 2)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            PixelButton("READ PAGE (${s.tidePages}/8)", sprite = "scroll", fill = Color(0xFF1F4E5F), fontSize = 5.5.sp, minHeight = 38.dp, onClick = { vm.readTidePage() }, modifier = Modifier.weight(1f))
                            PixelChip("FRAGS ${s.stats.bellFragments}/2", color = p.gold, fontSize = 5.5.sp)
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    PixelButton("DAILY GIFT", sprite = "coin", fill = Color(0xFF5E481F), fontSize = 6.sp, minHeight = 42.dp, onClick = { vm.claimDailyGift() }, modifier = Modifier.weight(1f))
                    PixelButton("CLAIM BOUNTY", sprite = "sword", fill = Color(0xFF5C1E2E), fontSize = 6.sp, minHeight = 42.dp, onClick = { vm.claimBounty() }, modifier = Modifier.weight(1f))
                }
            }
            item {
                PixelPanel(fill = p.card, contentPadding = PaddingValues(7.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PixelText("LIVING STORY · STREAK ${s.streakCount}D", color = p.secondary, size = 6.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            listOf("intro", "boss1", "dimensions", "tidekeeper", "realmplus").forEach { id ->
                                PixelButton(id.uppercase().take(7), fill = Color(0xFF283254), fontSize = 5.5.sp, minHeight = 36.dp, onClick = { vm.replayStory(id) }, modifier = Modifier.width(74.dp))
                            }
                        }
                    }
                }
            }
        }

        // Right: Active Quests + Town Board Daily Jobs + Realm Dex Milestones
        LazyColumn(modifier = Modifier.weight(1.05f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            item { PixelText("ACTIVE QUESTS", color = p.gold, size = 7.5.sp) }
            itemsIndexed(s.quests) { idx, q ->
                PixelPanel(fill = p.card, contentPadding = PaddingValues(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            PixelText(q.label, color = if (q.done) p.good else p.text, size = 6.5.sp, maxLines = 1)
                            PixelBar(q.progress.toFloat() / q.target.coerceAtLeast(1), if (q.done) p.good else p.primary, label = "${q.progress.coerceAtMost(q.target)}/${q.target}", height = 10.dp, labelSize = 5.sp, modifier = Modifier.fillMaxWidth())
                        }
                        if (q.done) {
                            PixelButton("CLAIM", fill = p.gold, textColor = PixelInk, fontSize = 6.sp, minHeight = 38.dp, onClick = { vm.claimQuest(idx) }, modifier = Modifier.width(68.dp))
                        }
                    }
                }
            }
            item { PixelText("TOWN BOARD · DAILY JOBS", color = p.primary, size = 7.5.sp, modifier = Modifier.padding(top = 4.dp)) }
            itemsIndexed(s.jobs) { idx, j ->
                PixelPanel(fill = p.card, contentPadding = PaddingValues(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            PixelText(j.label, color = if (j.claimed) p.textMuted else p.text, size = 6.sp, maxLines = 1)
                            PixelText("+${j.gold}g · +5 REP", color = p.gold, size = 5.5.sp)
                        }
                        if (!j.claimed) {
                            PixelButton("CLAIM", fill = Color(0xFF235935), fontSize = 6.sp, minHeight = 36.dp, onClick = { vm.claimJob(idx) }, modifier = Modifier.width(64.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BossTabContent(vm: TiderViewModel) {
    val p = LocalTiderPalette.current
    val s = vm.engine.state
    val next = CoreData.bossRosterFor(s.bossNum)
    val (gCost, mCost) = vm.engine.bossSummonCost()

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Left: Next Boss preview + Summon / Peaceful / NG+
        Column(modifier = Modifier.weight(0.95f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelPanel(fill = Color(0xFF24101A), border = Color(0xFFE83A4A), contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PixelSpriteIcon(CoreData.BOSS_SPRITE_PLANS[next.first.sprIdx % 4], pal = next.first.pal, size = 64.dp)
                    PixelText("BOSS #${s.bossNum}", color = p.gold, size = 8.sp)
                    PixelText(CoreData.bossNameFor(s.bossNum).uppercase(), color = Color(0xFFFFA8B8), size = 7.sp, maxLines = 2)
                    PixelText("SUMMON: ${GameMath.fmt(gCost)}g + ${mCost.second} ${mCost.first.uppercase()}", color = p.textMuted, size = 5.5.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        PixelButton("SUMMON", sprite = "skull", fill = Color(0xFF9E2638), fontSize = 7.sp, onClick = { vm.summonBoss() }, modifier = Modifier.weight(1f))
                        PixelButton(if (s.noAutoBoss) "PEACE:ON" else "PEACE:OFF", fill = if (s.noAutoBoss) Color(0xFF1F6E4A) else Color(0xFF2B3242), fontSize = 6.5.sp, onClick = { vm.togglePeaceful() }, modifier = Modifier.weight(1f))
                    }
                    if (s.defeatedBosses >= 150) {
                        PixelButton("NEW REALM+${s.ngPlus + 1}", sprite = "star", fill = p.gold, textColor = PixelInk, fontSize = 7.sp, onClick = { vm.newRealmPlus() }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        // Right: Bossdex
        Column(modifier = Modifier.weight(1.05f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            PixelText("BOSSDEX (${s.defeatedBosses}/150 SLAIN)", color = p.gold, size = 8.sp)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(s.bossLog.reversed()) { entry ->
                    PixelPanel(fill = p.card, contentPadding = PaddingValues(6.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PixelSpriteIcon(CoreData.BOSS_SPRITE_PLANS[entry.sprIdx % 4], size = 24.dp)
                            PixelText("#${entry.num} ${entry.name}", color = p.text, size = 6.5.sp, maxLines = 1)
                        }
                    }
                }
                if (s.bossLog.isEmpty()) {
                    item {
                        PixelText("No guardians defeated yet. Walk far from camp or summon Boss #1!", color = p.textMuted, size = 6.5.sp, maxLines = 3)
                    }
                }
            }
        }
    }
}
