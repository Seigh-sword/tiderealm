package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.example.game.DimensionId
import com.example.game.ExtendedData
import com.example.game.nearStructure
import com.example.ui.components.PixelBar
import com.example.ui.components.PixelButton
import com.example.ui.components.PixelChip
import com.example.ui.components.PixelInk
import com.example.ui.components.PixelPanel
import com.example.ui.components.PixelSpriteIcon
import com.example.ui.components.PixelText
import com.example.ui.theme.LocalTiderPalette

@Composable
fun LifeTabContent(vm: TiderViewModel) {
    val p = LocalTiderPalette.current
    val s = vm.engine.state
    var cropFam by remember { mutableStateOf("all") }
    var lifeSection by remember { mutableStateOf("camp") }
    var ascendArmed by remember { mutableStateOf(false) }

    val filteredCrops = remember(cropFam) {
        if (cropFam == "all") ExtendedData.FULL_CROPS.take(40)
        else ExtendedData.FULL_CROPS.filter { it.fam == cropFam }.take(40)
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Section filter bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                listOf(
                    "camp" to "CAMP",
                    "build" to "BUILD",
                    "cook" to "COOK",
                    "farm" to "FARM(310)",
                    "craft" to "CRAFT",
                    "skills" to "SKILLS",
                    "arena" to "ARENAS",
                    "shrine" to "ASCEND",
                    "shop" to "SHOPS",
                    "dex" to "TROPHIES"
                ).forEach { (id, lbl) ->
                    val sel = lifeSection == id
                    PixelButton(
                        text = lbl,
                        fill = if (sel) p.gold else p.card,
                        textColor = if (sel) PixelInk else p.text,
                        fontSize = 6.5.sp,
                        minHeight = 42.dp,
                        onClick = { lifeSection = id },
                        modifier = Modifier.width(if (lbl.length > 7) 104.dp else 82.dp)
                    )
                }
            }
        }

        when (lifeSection) {
            "camp" -> {
                // Kingdom & Dimensions
                item {
                    val ks = vm.engine.kingdomScore()
                    val nextGoal = CoreData.KINGDOM_LEVELS.firstOrNull { it.first > ks }?.first ?: 32
                    PixelPanel(fill = p.card, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                PixelText("KINGDOM: ${vm.engine.kingdomLevelName()} ($ks)", color = p.gold, size = 8.5.sp)
                                PixelChip("DIM: ${s.dim.uppercase()}", color = p.primary, fontSize = 6.sp)
                            }
                            PixelBar(ks.toFloat() / nextGoal.coerceAtLeast(1), p.gold, label = "$ks/$nextGoal", height = 12.dp, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                                DimensionId.entries.forEach { d ->
                                    val unlocked = s.defeatedBosses >= d.unlockBosses
                                    PixelButton(
                                        text = d.label.take(6),
                                        fill = if (s.dim == d.id) p.primary else if (unlocked) Color(0xFF21365F) else Color(0xFF1A1F2C),
                                        textColor = if (s.dim == d.id) PixelInk else p.text,
                                        fontSize = 6.sp,
                                        minHeight = 40.dp,
                                        onClick = { vm.travelDim(d) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
                // Survival & Actions
                item {
                    PixelPanel(fill = p.card, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PixelText("SURVIVAL & CAMP", color = p.primary, size = 8.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                PixelButton("MEAL(${s.meals})", sprite = "meat", fill = Color(0xFF5A3720), fontSize = 6.sp, minHeight = 42.dp, onClick = { vm.eatMeal() }, modifier = Modifier.weight(1f))
                                PixelButton("FOOD(${s.food})", sprite = "apple", fill = Color(0xFF235935), fontSize = 6.sp, minHeight = 42.dp, onClick = { vm.useFood() }, modifier = Modifier.weight(1f))
                                PixelButton("DRINK(${s.waterskinCharges})", sprite = "wateringCan", fill = Color(0xFF1A4F73), fontSize = 6.sp, minHeight = 42.dp, onClick = { vm.drinkWaterskin() }, modifier = Modifier.weight(1f))
                                PixelButton("REFILL", fill = Color(0xFF1E3B5C), fontSize = 6.sp, minHeight = 42.dp, onClick = { vm.refillWaterskin(); vm.refillWateringCan() }, modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                PixelButton("SLEEP", sprite = "tent", fill = Color(0xFF2A325C), fontSize = 6.sp, minHeight = 42.dp, onClick = { vm.sleepAction() }, modifier = Modifier.weight(1f))
                                PixelButton("WORKOUT", sprite = "sword", fill = Color(0xFF593822), fontSize = 6.sp, minHeight = 42.dp, onClick = { vm.dailyWorkout() }, modifier = Modifier.weight(1f))
                                PixelButton("FLUTE", sprite = "star", fill = Color(0xFF264F5E), fontSize = 6.sp, minHeight = 42.dp, onClick = { vm.playFlute() }, modifier = Modifier.weight(1f))
                                PixelButton("EMOTE", fill = Color(0xFF4F2B5E), fontSize = 6.sp, minHeight = 42.dp, onClick = { vm.doEmote() }, modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                PixelButton("HOME", sprite = "house", fill = Color(0xFF1F4E5F), fontSize = 6.sp, minHeight = 42.dp, onClick = { vm.warpHome() }, modifier = Modifier.weight(1f))
                                PixelButton("BOOK(${s.books})", sprite = "scroll", fill = Color(0xFF3E2961), fontSize = 6.sp, minHeight = 42.dp, onClick = { vm.readBook() }, modifier = Modifier.weight(1f))
                                PixelButton("MAP(${s.maps})", sprite = "map", fill = Color(0xFF5E481F), fontSize = 6.sp, minHeight = 42.dp, onClick = { vm.useTreasureMap() }, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                // Friends at Camp
                item {
                    PixelPanel(fill = p.card, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PixelText("FRIENDS AT CAMP", color = p.gold, size = 8.sp)
                            CoreData.NPCS.forEach { npc ->
                                val f = s.friendship[npc.id] ?: 0
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PixelSpriteIcon("humanoid", pal = npc.pal, size = 24.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        PixelText("${npc.name} · ${npc.role}", color = Color(npc.color), size = 7.sp, maxLines = 1)
                                        PixelText("FRIENDSHIP $f/100", color = p.textMuted, size = 6.sp)
                                    }
                                    PixelButton("GIFT", sprite = "apple", fill = Color(0xFF6B2D4E), fontSize = 6.sp, minHeight = 40.dp, onClick = { vm.giftNpc(npc.id) }, modifier = Modifier.width(74.dp))
                                    PixelButton("TALK", sprite = "scroll", fill = Color(0xFF21365F), fontSize = 6.sp, minHeight = 40.dp, onClick = { vm.talkNpc(npc.id) }, modifier = Modifier.width(74.dp))
                                }
                            }
                        }
                    }
                }
                // Pets
                if (s.pets.isNotEmpty()) {
                    item {
                        PixelPanel(fill = p.card, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                PixelText("COMPANIONS (${s.pets.size})", color = Color(0xFFFF8FAB), size = 8.sp)
                                s.pets.forEach { pet ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        PixelText("${pet.name} Lv${pet.lvl}", color = p.text, size = 7.sp, modifier = Modifier.weight(1f))
                                        listOf("follow", "stay", "guard").forEach { m ->
                                            PixelButton(
                                                m.uppercase().take(4),
                                                fill = if (pet.mode == m) p.good else Color(0xFF24304A),
                                                textColor = if (pet.mode == m) PixelInk else p.text,
                                                fontSize = 5.5.sp,
                                                minHeight = 38.dp,
                                                onClick = { vm.setPetMode(pet.id, m) },
                                                modifier = Modifier.width(62.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                // Storage Crate & Alchemy Cauldron
                item {
                    val hasCrate = vm.engine.nearStructure("crate", 220f) != null
                    val hasCauldron = vm.engine.nearStructure("cauldron", 220f) != null
                    PixelPanel(fill = p.card, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PixelText("STATIONS: ${if (hasCrate) "CRATE ✓" else "NO CRATE"} · ${if (hasCauldron) "CAULDRON ✓" else "NO CAULDRON"}", color = p.primary, size = 7.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                PixelButton("DEP MATS", fill = Color(0xFF3E3122), fontSize = 6.sp, minHeight = 40.dp, onClick = { vm.depositCrateMats() }, modifier = Modifier.weight(1f))
                                PixelButton("DEP FOOD", fill = Color(0xFF3E3122), fontSize = 6.sp, minHeight = 40.dp, onClick = { vm.depositCratePantry() }, modifier = Modifier.weight(1f))
                                PixelButton("TAKE ALL", fill = Color(0xFF254D3E), fontSize = 6.sp, minHeight = 40.dp, onClick = { vm.withdrawCrateAll() }, modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                ExtendedData.TONICS.take(2).forEach { t ->
                                    PixelButton(t.name.take(11), fill = Color(0xFF3D2159), fontSize = 5.5.sp, minHeight = 40.dp, onClick = { vm.brewTonic(t.id) }, modifier = Modifier.weight(1f))
                                }
                                ExtendedData.TONICS.drop(2).forEach { t ->
                                    PixelButton(t.name.take(11), fill = Color(0xFF3D2159), fontSize = 5.5.sp, minHeight = 40.dp, onClick = { vm.brewTonic(t.id) }, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            "build" -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        PixelButton("PICK UP NEAR", sprite = "pick", fill = Color(0xFF6B2A2A), fontSize = 6.5.sp, minHeight = 42.dp, onClick = { vm.demolishNearest() }, modifier = Modifier.weight(1f))
                        PixelChip("BUILT: ${s.structures.size}", color = p.gold, fontSize = 6.5.sp)
                    }
                }
                items(ExtendedData.BUILDABLE_TYPES.chunked(2)) { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { bt ->
                            val cnt = s.stock[bt] ?: 0
                            PixelPanel(fill = p.card, contentPadding = PaddingValues(6.dp), modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PixelSpriteIcon(if (bt.startsWith("block")) "rock" else bt, size = 22.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        PixelText(bt.removePrefix("block").uppercase(), color = p.text, size = 6.5.sp, maxLines = 1)
                                        PixelText("STOCK: $cnt", color = if (cnt > 0) p.good else p.textMuted, size = 5.5.sp)
                                    }
                                    PixelButton("BUILD", fill = if (cnt > 0) p.gold else Color(0xFF283044), textColor = if (cnt > 0) PixelInk else p.textMuted, fontSize = 6.sp, minHeight = 40.dp, onClick = { vm.placeStructure(bt) }, modifier = Modifier.width(66.dp))
                                }
                            }
                        }
                    }
                }
            }

            "cook" -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelButton("MILL SUGAR (2 CANE)", fill = Color(0xFF615223), fontSize = 6.sp, minHeight = 42.dp, onClick = { vm.millSugar() }, modifier = Modifier.weight(1f))
                        PixelButton("SELL PANTRY", sprite = "coin", fill = Color(0xFF255E3A), fontSize = 6.sp, minHeight = 42.dp, onClick = { vm.sellAllPantry() }, modifier = Modifier.weight(1f))
                    }
                }
                // Owned seasoned dishes to eat
                val ownedDishes = ExtendedData.FULL_DISHES.filter { (s.pantry[it.id] ?: 0) > 0 }
                if (ownedDishes.isNotEmpty()) {
                    item {
                        PixelPanel(fill = Color(0xFF1E3325), contentPadding = PaddingValues(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                PixelText("EAT SEASONED DISHES:", color = p.good, size = 7.sp)
                                ownedDishes.forEach { d ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        PixelText("${d.name} x${s.pantry[d.id]}", color = p.text, size = 6.5.sp, modifier = Modifier.weight(1f))
                                        PixelButton("EAT", fill = p.good, textColor = PixelInk, fontSize = 6.sp, minHeight = 38.dp, onClick = { vm.eatDish(d.id) }, modifier = Modifier.width(64.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        ExtendedData.BREWS.forEach { b ->
                            PixelButton(b.name.take(10), fill = Color(0xFF3E2961), fontSize = 5.5.sp, minHeight = 40.dp, onClick = { vm.brewSimple(b.kind) }, modifier = Modifier.weight(1f))
                        }
                    }
                }
                items(ExtendedData.FULL_COOKS) { ck ->
                    PixelPanel(fill = p.card, contentPadding = PaddingValues(7.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PixelSpriteIcon("meat", size = 20.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                PixelText(ck.name, color = p.text, size = 6.8.sp, maxLines = 1)
                                PixelText(ck.need.entries.joinToString(" ") { "${it.key}:${it.value}" }, color = p.textMuted, size = 5.5.sp)
                            }
                            PixelButton("COOK", fill = Color(0xFF8A4B22), fontSize = 6.sp, minHeight = 40.dp, onClick = { vm.cook(ck) }, modifier = Modifier.width(66.dp))
                        }
                    }
                }
            }

            "farm" -> {
                item {
                    PixelPanel(fill = p.card, contentPadding = PaddingValues(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                PixelText("CROP ALMANAC (${ExtendedData.FULL_CROPS.size})", color = p.good, size = 7.5.sp)
                                PixelChip("SEEDS:${s.seeds} · CAN:${s.canCharges}", color = p.primary, fontSize = 6.sp)
                            }
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                ExtendedData.CROP_FAMS.forEach { fam ->
                                    PixelButton(
                                        fam.uppercase(),
                                        fill = if (cropFam == fam) p.gold else Color(0xFF202B45),
                                        textColor = if (cropFam == fam) PixelInk else p.text,
                                        fontSize = 5.5.sp,
                                        minHeight = 38.dp,
                                        onClick = { cropFam = fam },
                                        modifier = Modifier.width(68.dp)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                PixelButton("PLANT: ${s.selCrop.uppercase().take(10)}", sprite = "seed", fill = p.good, textColor = PixelInk, fontSize = 6.sp, minHeight = 40.dp, onClick = { vm.plant(s.selCrop) }, modifier = Modifier.weight(1f))
                                PixelButton("REFILL CAN", sprite = "wateringCan", fill = Color(0xFF1A4F73), fontSize = 6.sp, minHeight = 40.dp, onClick = { vm.refillWateringCan() }, modifier = Modifier.width(104.dp))
                            }
                        }
                    }
                }
                items(filteredCrops.chunked(2)) { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { crop ->
                            val sel = s.selCrop == crop.id
                            PixelPanel(fill = if (sel) Color(0xFF1D3B2C) else p.card, border = if (sel) p.good else PixelInk, contentPadding = PaddingValues(6.dp), modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        PixelText(crop.name.uppercase(), color = Color(crop.color), size = 6.sp, maxLines = 1)
                                        PixelText("${crop.fam.uppercase()} · x${crop.speed}", color = p.textMuted, size = 5.sp)
                                    }
                                    PixelButton("PLANT", fill = Color(0xFF235935), fontSize = 5.5.sp, minHeight = 38.dp, onClick = { vm.plant(crop.id) }, modifier = Modifier.width(60.dp))
                                }
                            }
                        }
                    }
                }
            }

            "craft" -> {
                items(ExtendedData.FULL_CRAFTS) { c ->
                    val owned = c.unique && s.owned[c.id] == true
                    PixelPanel(fill = p.card, contentPadding = PaddingValues(7.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PixelSpriteIcon(if (c.rodGrade >= 0) "rodIcon" else if (c.category == "build") "house" else "hammer", size = 22.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                PixelText(c.name, color = if (owned) p.good else p.text, size = 7.sp, maxLines = 1)
                                PixelText(c.desc, color = p.textMuted, size = 5.5.sp, maxLines = 2)
                                val costTxt = buildString {
                                    if (c.cost.gold > 0) append("${c.cost.gold}g ")
                                    c.cost.mats.forEach { (k, v) -> append("$k:$v ") }
                                    c.cost.items.forEach { (k, v) -> append("$k:$v ") }
                                }
                                PixelText(costTxt, color = p.gold, size = 5.5.sp)
                            }
                            PixelButton(
                                text = if (owned) "OWNED" else "CRAFT",
                                fill = if (owned) Color(0xFF254D3E) else p.gold,
                                textColor = if (owned) p.good else PixelInk,
                                enabled = !owned,
                                fontSize = 6.sp,
                                minHeight = 40.dp,
                                onClick = { vm.craft(c) },
                                modifier = Modifier.width(74.dp)
                            )
                        }
                    }
                }
            }

            "skills" -> {
                item {
                    PixelChip("SKILL POINTS: ${s.points}  ·  COOK Lv${1 + s.stats.cooked / 15}  ·  FISH Lv${1 + s.stats.fishCaught / 20}  ·  FARM Lv${1 + s.stats.harvested / 25}", color = p.gold, fontSize = 6.sp)
                }
                items(ExtendedData.FULL_SKILLS) { sk ->
                    val r = s.skills[sk.id] ?: 0
                    PixelPanel(fill = p.card, contentPadding = PaddingValues(7.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PixelChip(sk.tree.take(4), color = p.primary, fontSize = 5.5.sp)
                            Column(modifier = Modifier.weight(1f)) {
                                PixelText("${sk.name} ($r/${sk.max})", color = p.text, size = 7.sp)
                                PixelText(sk.desc, color = p.textMuted, size = 5.5.sp)
                            }
                            PixelButton(
                                text = if (r >= sk.max) "MAX" else "+1",
                                fill = if (r >= sk.max) Color(0xFF254D3E) else Color(0xFF2D4C85),
                                enabled = r < sk.max && s.points > 0,
                                fontSize = 6.5.sp,
                                minHeight = 40.dp,
                                onClick = { vm.spendSkill(sk.id) },
                                modifier = Modifier.width(64.dp)
                            )
                        }
                    }
                }
            }

            "arena" -> {
                item {
                    PixelPanel(fill = p.card, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PixelText("ENDLESS ARENAS", color = p.gold, size = 9.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PixelButton("RIFT DELVE\nBEST W${s.delveBest}", fill = Color(0xFF3E2961), fontSize = 6.5.sp, minHeight = 56.dp, onClick = { vm.startDelve() }, modifier = Modifier.weight(1f))
                                PixelButton("BOSS RUSH\nBEST #${s.rushBest}", fill = Color(0xFF5C1E2E), fontSize = 6.5.sp, minHeight = 56.dp, onClick = { vm.startRush() }, modifier = Modifier.weight(1f))
                                PixelButton("BELL TRIAL\n${s.trialMedals.size}/3 MEDALS", fill = Color(0xFF1F4E5F), fontSize = 6.5.sp, minHeight = 56.dp, onClick = { vm.startTrial() }, modifier = Modifier.weight(1f))
                            }
                            if (vm.engine.arenaMode != null) {
                                PixelButton("LEAVE ARENA", fill = Color(0xFF6B1E2A), onClick = { vm.stopArena() }, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }

            "shrine" -> {
                item {
                    PixelPanel(fill = p.card, border = p.gold, contentPadding = PaddingValues(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.fillMaxWidth().height(92.dp)) {
                                Image(painter = painterResource(R.drawable.img_shrine), contentDescription = "Bell Shrine", contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                            }
                            PixelText("ASCENSION #${s.ascensions}  ·  ECHOES: ${s.echoes}", color = p.gold, size = 8.5.sp)
                            PixelText("At Level 12+, Ascend to reset levels & gear for permanent Echo Relics.", color = p.textMuted, size = 6.sp, maxLines = 2)
                            PixelButton(
                                text = if (ascendArmed) "CONFIRM ASCEND!" else "ASCEND (LV 12+)",
                                fill = if (ascendArmed) Color(0xFFD63E4A) else p.gold,
                                textColor = if (ascendArmed) Color.White else PixelInk,
                                fontSize = 7.5.sp,
                                onClick = { if (ascendArmed) { ascendArmed = false; vm.ascend() } else ascendArmed = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                items(ExtendedData.FULL_ECHO_RELICS) { rel ->
                    val lv = s.relics[rel.id] ?: 0
                    val cost = rel.cost * (lv + 1)
                    PixelPanel(fill = p.card, contentPadding = PaddingValues(7.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PixelSpriteIcon("star", size = 20.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                PixelText("${rel.name} ($lv/${rel.max})", color = p.gold, size = 7.sp)
                                PixelText(rel.desc, color = p.textMuted, size = 5.5.sp)
                            }
                            PixelButton("${cost}E", enabled = lv < rel.max && s.echoes >= cost, fill = Color(0xFF3E2961), fontSize = 6.5.sp, minHeight = 40.dp, onClick = { vm.buyRelic(rel.id) }, modifier = Modifier.width(66.dp))
                        }
                    }
                }
            }

            "shop" -> {
                item {
                    PixelPanel(fill = p.card, contentPadding = PaddingValues(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PixelText("MIRA'S HARBOR SHOP", color = p.secondary, size = 8.sp)
                            ExtendedData.MIRA_SHOP.chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    pair.forEach { m ->
                                        PixelButton("${m.name}\n${m.price}g", sprite = m.sprite, fill = Color(0xFF352852), fontSize = 5.5.sp, minHeight = 48.dp, onClick = { vm.buyMira(m.id) }, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    PixelPanel(fill = p.card, contentPadding = PaddingValues(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PixelText("GEM & KEY EXCHANGE (${s.gems} GEMS · ${s.keys} KEYS)", color = p.gold, size = 7.5.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                PixelButton("KEY\n3G", fill = Color(0xFF5E481F), fontSize = 5.5.sp, minHeight = 46.dp, onClick = { vm.buyWithGems("key") }, modifier = Modifier.weight(1f))
                                PixelButton("3 POT\n5G", fill = Color(0xFF5A1A28), fontSize = 5.5.sp, minHeight = 46.dp, onClick = { vm.buyWithGems("potions") }, modifier = Modifier.weight(1f))
                                PixelButton("BUFFS\n8G", fill = Color(0xFF2B416E), fontSize = 5.5.sp, minHeight = 46.dp, onClick = { vm.buyWithGems("enchant") }, modifier = Modifier.weight(1f))
                                PixelButton("LEGEND\n10G", fill = Color(0xFF3E2961), fontSize = 5.5.sp, minHeight = 46.dp, onClick = { vm.buyWithGems("gear") }, modifier = Modifier.weight(1f))
                                PixelButton("SELL 1\n+40g", fill = Color(0xFF1F5E3A), fontSize = 5.5.sp, minHeight = 46.dp, onClick = { vm.buyWithGems("sell") }, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                if (vm.engine.merchant.active) {
                    item {
                        PixelPanel(fill = Color(0xFF2B2314), border = p.gold, contentPadding = PaddingValues(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                PixelText("SOLACE THE WANDERING TRADER", color = p.gold, size = 7.5.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    ExtendedData.SOLACE_SHOP.forEach { si ->
                                        PixelButton("${si.name.take(9)}\n${si.price}g", fill = Color(0xFF5E421B), fontSize = 5.5.sp, minHeight = 46.dp, onClick = { vm.buySolace(si.id) }, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "dex" -> {
                item {
                    PixelChip("ACHIEVEMENTS: ${s.achievements.size}/${ExtendedData.ACH_DEFS.size}", color = p.gold, sprite = "crown", fontSize = 7.sp)
                }
                items(ExtendedData.ACH_DEFS.chunked(2)) { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { a ->
                            val done = s.achievements.contains(a.id)
                            PixelPanel(fill = if (done) Color(0xFF1B3A29) else p.card, border = if (done) p.good else PixelInk, contentPadding = PaddingValues(6.dp), modifier = Modifier.weight(1f)) {
                                Column {
                                    PixelText(a.label, color = if (done) p.good else p.textMuted, size = 6.sp, maxLines = 1)
                                    PixelText(if (done) "UNLOCKED" else "+${a.reward}g", color = if (done) p.gold else p.textMuted, size = 5.5.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
