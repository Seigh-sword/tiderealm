function lifeHTML() {
  const dis = function (c) { return c ? '' : 'disabled'; };
  let h = '';
  // KINGDOM + DIMENSIONS cards first: your realm, your rules
  const ki = kingdomInfo();
  const dimCount = (S.structures || []).filter(function (st) { return (st.dim || 'overworld') === curDimKey(); }).length;
  const dimCrops = (S.crops || []).filter(function (c) { return (c.dim || 'overworld') === curDimKey(); }).length;
  h += '<div class="card" style="border-color:#ffd94d"><h4>YOUR KINGDOM - ' + ki.name + '</h4><p>Kingdom score <b>' + ki.score + '</b>' + (ki.nextNeed ? ' - next: <b>' + ki.nextName + ' at ' + ki.nextNeed + '</b>' : ' - the CAPITAL stands!') + '. Grow it with kingdom buildings (house, barn, windmill, market, tower), standing crops, pets and friendships.</p>';
  h += '<div class="bar" style="height:13px;margin:6px 0"><div class="fill" style="width:' + Math.round(ki.prog * 100) + '%;background:linear-gradient(90deg,#f2b234,#ffd94d)"></div></div>';
  h += '<p>Perks now: farm space <b>' + cropCapNow() + ' crops</b> in this dimension · crops grow +' + (ki.level * 8) + '% · Mira shop -' + (ki.level * 5) + '% prices. Buildings here: ' + dimCount + ' · crops here: ' + dimCrops + '/' + cropCapNow() + '.</p></div>';
  h += '<div class="card" style="border-color:#c9a8ff"><h4>DIMENSIONS - TRAVEL THE RIFTS</h4><p>You are in <b>' + dimOf().name + '</b>. Each dimension has its own biomes, richer loot deeper down, and keeps its OWN buildings and farms - your overworld base waits untouched at home. People only live in the overworld; dimensions are wild.</p>';
  const dimKeys = ['overworld', 'deep', 'skyward', 'umbral'];
  for (const dk of dimKeys) {
    const dd = DIMENSIONS[dk];
    const here = dk === curDimKey();
    const unl = dimUnlocked(dk);
    const noun = here ? 'YOU ARE HERE' : (unl ? 'TRAVEL' : 'LOCKED');
    h += '<div class="rowBtn" style="margin:5px 0"><div style="flex:1"><b>' + dd.name + '</b><p>' + dd.desc + (unl ? '' : ' - ' + dimBlockReason(dk)) + '</p></div><button class="ghostBtn" data-act="travelDim" data-arg="' + dk + '" ' + (here || !unl ? 'disabled' : '') + '>' + noun + '</button></div>';
  }
  h += '</div>';
  h += '<div class="card"><h4>BUILD YOUR BASE</h4><p>Structures built: <b>' + (S.stats.built || 0) + '</b> · standing in ' + dimOf().name + ': ' + dimCount + '/120 per dimension. Craft pieces in CRAFTING below, then BUILD HERE to place them in front of you. KINGDOM buildings (house/barn/windmill/market/tower) raise your kingdom score above. Walls, fences and furniture are solid — raise a real house! Hold HIT/MINE next to a structure (with nothing to fight or mine) to DEMOLISH it.</p>';
  const buildTypes = ['blockWood', 'blockStone', 'blockIron', 'blockGold', 'blockCrystal', 'blockVoid', 'wall', 'floor', 'house', 'barn', 'windmill', 'market', 'tower', 'campfire', 'tent', 'fence', 'lamp', 'torch', 'bench', 'table', 'barrel', 'flower', 'scarecrow', 'sign', 'sprinkler', 'beehive', 'crate', 'warppad', 'cauldron', 'totem', 'bellshrine'];
  for (const t of buildTypes) {
    const nstock = (S.stock && S.stock[t]) || 0;
    h += '<div class="rowBtn" style="margin:5px 0"><div style="flex:1"><b>' + t.toUpperCase() + '</b><p>ready x' + nstock + '</p></div><button class="ghostBtn" data-act="place" data-arg="' + t + '" ' + dis(nstock > 0) + '>BUILD HERE</button></div>';
  }
  h += '</div>';
  h += '<div class="card"><h4>SURVIVAL</h4><p>FOOD ' + Math.round(S.hunger == null ? 100 : S.hunger) + '/100 - WATER ' + Math.round(S.thirst == null ? 100 : S.thirst) + '/100. Empty bars drain HP. Drink at ponds, in rain, at camp, or from your waterskin.</p>';
  h += '<div class="rowBtn" style="flex-wrap:wrap;margin-top:6px">';
  h += '<button class="ghostBtn" data-act="eatMeal" ' + dis((S.meals || 0) > 0) + '>EAT MEAL (' + (S.meals || 0) + ')</button>';
  h += '<button class="ghostBtn" data-act="useFood" ' + dis(S.food > 0) + '>EAT FOOD (' + S.food + ')</button>';
  h += '<button class="ghostBtn" data-act="drink" ' + dis(S.owned && S.owned.waterskin && S.waterskinCharges > 0) + '>DRINK (' + (S.waterskinCharges || 0) + ')</button>';
  h += '<button class="ghostBtn" data-act="refill" ' + dis(S.owned && S.owned.waterskin) + '>REFILL SKIN</button>';
  h += '<button class="ghostBtn" data-act="useBandage" ' + dis(S.stock && S.stock.bandage > 0) + '>USE BANDAGE (' + ((S.stock && S.stock.bandage) || 0) + ')</button>';
  h += '</div></div>';
  const fire = nearFire();
  h += '<div class="card"><h4>COOKING ' + (fire ? '- CAMPFIRE READY' : '- NEED CAMPFIRE') + '</h4>';
  h += '<p>Plain meals feed you. <b>Seasoned dishes</b> - made with farmed SUGAR, PEPPER, CHILLI and other produce - restore far more and grant bonus buffs (damage / armor / speed). Farm sugarcane for sugar, pepper and chilli for spice!</p>';
  for (const r of COOKS) {
    const ok = (r.mill || fire) && canPay({ gold: 0, mats: {}, items: r.need });
    let desc;
    if (r.mill) desc = r.desc + ' - ' + costText({ gold: 0, mats: {}, items: r.need });
    else if (r.seasoned && DISHES[r.dish]) {
      const dd = DISHES[r.dish];
      const bn = dd.buff === 'w' ? 'DAMAGE' : (dd.buff === 'a' ? 'ARMOR' : 'SPEED');
      desc = 'SEASONED DISH: +' + dd.hunger + ' food, heal ' + Math.round(dd.heal * 100) + '% HP' + (dd.thirst ? ', +' + dd.thirst + ' water' : '') + ', ' + bn + ' +' + Math.round(dd.secs / 60) + ' min - ' + costText({ gold: 0, mats: {}, items: r.need });
    } else desc = costText({ gold: 0, mats: {}, items: r.need }) + ' - restores lots of food + HP';
    h += '<div class="rowBtn" style="margin:6px 0"><div style="flex:1"><b>' + r.name + '</b><p>' + desc + '</p></div><button class="ghostBtn" data-act="cook" data-arg="' + r.id + '" ' + dis(ok) + '>' + (r.mill ? 'MILL' : 'COOK') + '</button></div>';
  }
  const ownedDishes = Object.keys(DISHES).filter(function (k) { return itemCount(k) > 0; });
  if (ownedDishes.length) {
    h += '<div class="rowBtn" style="flex-wrap:wrap;margin-top:6px"><b style="width:100%">SEASONED DISHES READY TO EAT:</b>';
    for (const dk of ownedDishes) h += '<button class="ghostBtn" data-act="eatDish" data-arg="' + dk + '">EAT ' + DISHES[dk].name + ' (x' + itemCount(dk) + ')</button>';
    h += '</div>';
  }
  h += '</div>';
  h += '<div class="card"><h4>CRAFTING</h4>';
  for (const c of CRAFTS) {
    const owned = c.rodGrade != null ? (rodGradeOf() >= c.rodGrade) : (c.unique && S.owned && S.owned[c.id]);
    const ok = !owned && canPay(c.cost);
    h += '<div class="rowBtn" style="margin:6px 0"><div style="flex:1"><b>' + c.name + '</b><p>' + c.desc + ' - ' + costText(c.cost) + '</p></div><button class="ghostBtn" data-act="craft" data-arg="' + c.id + '" ' + dis(ok) + '>' + (owned ? (c.rodGrade != null ? 'BEST ROD' : 'OWNED') : 'CRAFT') + '</button></div>';
  }
  h += '</div>';
  h += '<div class="card"><h4>FARMING, FISHING & SLEEP</h4>';
  h += '<p>SEEDS x' + (S.seeds || 0) + ' - crops growing here: ' + dimCrops + '/' + cropCapNow() + ' (kingdom farms) - FISH x' + (S.fish || 0) + ' - ROD: ' + (rodGradeOf() >= 0 ? rodDisplayName() + ' - hold MINE at a pond or blue water' : 'none yet - craft a BAMBOO ROD below') + '</p>';
  const hasHoe = !!(S.owned && S.owned.hoe), hasCan = !!(S.owned && S.owned.wateringCan);
  h += '<p>FARM TOOLS: HOE ' + (hasHoe ? '<b>ready</b> - select the HOE tool (bottom bar / key 4) and hold by a crop to TILL it (+30% growth, +1 harvest)' : 'not crafted yet - craft the HOE in CRAFTING above') + ' · WATERING CAN ' + (hasCan ? '<b>' + (S.canCharges || 0) + '/6 waters</b> - hold HAND by a dry crop to water it' : 'not crafted yet - craft it in CRAFTING above') + '. Dry soil grows at 35% speed - watered soil at 115%! Rain waters everything free.</p>';
  const pantryKeys = Object.keys(S.pantry || {}).filter(function (k) { return (S.pantry[k] || 0) > 0; }).sort();
  h += '<p>PANTRY: ' + (pantryKeys.length ? pantryKeys.map(function (k) { return pantryName(k).toUpperCase() + ' x' + S.pantry[k]; }).join(' · ') : 'empty - harvest crops to stock sugar, spices, produce and dishes') + '</p>';
  h += '<div class="rowBtn" style="flex-wrap:wrap;margin-top:6px">';
  h += '<button class="ghostBtn" data-act="plant" data-arg="wheat" ' + dis((S.seeds || 0) > 0) + '>PLANT WHEAT (fast)</button>';
  h += '<button class="ghostBtn" data-act="plant" data-arg="berry" ' + dis((S.seeds || 0) > 0) + '>PLANT BERRY</button>';
  h += '<button class="ghostBtn" data-act="plant" data-arg="herb" ' + dis((S.seeds || 0) > 0) + '>PLANT HERB</button>';
  h += '<button class="ghostBtn" data-act="plant" data-arg="pumpkin" ' + dis((S.seeds || 0) > 0) + '>PLANT PUMPKIN (slow, +meal)</button>';
  h += '<button class="ghostBtn" data-act="plantSel" ' + dis((S.seeds || 0) > 0) + '>PLANT SELECTED CROP BELOW</button>';
  h += '<button class="ghostBtn" data-act="refillCan" ' + dis(hasCan) + '>REFILL WATERING CAN (' + (S.canCharges || 0) + '/6)</button>';
  h += '<button class="ghostBtn" data-act="sellPantry" ' + dis(pantryKeys.length > 0) + '>SELL ALL PANTRY GOODS</button>';
  h += '<button class="ghostBtn" data-act="sleep" ' + dis(canSleepHere()) + '>SLEEP</button>';
  h += '<button class="ghostBtn" data-act="workout" ' + dis(nearCamp(320) && S.lastWorkoutDay !== S.dayCount) + '>WORK OUT AT CAMP</button>';
  h += '</div>';
  // --- 250+ crop picker ---
  const selDef = cropDef(S.selCrop) || CROPS[0];
  const farmCat = RT.farmCat || 'all';
  h += '<div class="sectionLbl">CROP ALMANAC - ' + CROPS.length + ' CROPS - TAP ONE, THEN PLANT SELECTED</div>';
  h += '<p>Selected: <b>' + selDef.name.toUpperCase() + '</b> (' + selDef.fam.toUpperCase() + ') - growth speed x' + selDef.speed + ' - harvests ' + (cropYieldText(selDef) || 'produce') + (selDef.tall ? ' - TALL crop' : '') + ' - loves ' + (selDef.prefs || []).join('/').toUpperCase() + ' lands. Every crop uses 1 generic SEED and most return seeds when harvested.</p>';
  h += '<div class="rowBtn" style="flex-wrap:wrap;margin-top:4px">';
  for (const fc of CROP_FAMS) h += '<button class="ghostBtn" data-act="farmCat" data-arg="' + fc + '" ' + (farmCat === fc ? 'style="border-color:#ffd94d;color:#ffd94d"' : '') + '>' + fc.toUpperCase() + '</button>';
  h += '</div><div style="display:flex;flex-wrap:wrap;gap:4px;margin-top:6px;max-height:230px;overflow-y:auto;padding-right:2px">';
  for (const cd of CROPS) {
    if (farmCat !== 'all' && cd.fam !== farmCat) continue;
    const isSel = S.selCrop === cd.id;
    h += '<button class="ghostBtn" data-act="selCrop" data-arg="' + cd.id + '" style="padding:4px 6px;font-size:9px;' + (isSel ? 'border-color:#ffd94d;color:#ffd94d' : '') + '" title="' + cd.name + ' x' + cd.speed + ' - ' + cropYieldText(cd) + '">' + cd.name.toUpperCase() + ' x' + cd.speed + '</button>';
  }
  h += '</div></div>';
  {
    h += '<div class="card" style="border-color:#ffd94d"><h4>HERO SKILLS - spend your points</h4>';
    h += '<p>SKILL POINTS: <b>' + (S.points || 0) + '</b> (level-ups + daily workout at camp). Mastery: COOK Lv' + cookMastery() + ' - FISH Lv' + fishMastery() + ' - FARM Lv' + farmMastery() + ' (grows with practice).</p>';
    const trees = ['WARRIOR', 'ROAMER', 'HOMESTEADER'];
    for (const tr of trees) {
      h += '<div class="sectionLbl">' + tr + '</div>';
      for (const sk of SKILL_DEFS.filter(function (s) { return s.tree === tr; })) {
        const rk = (S.skills && S.skills[sk.id]) || 0;
        h += '<div class="rowBtn" style="margin:4px 0"><div style="flex:1"><b>' + sk.name + ' RANK ' + rk + '/' + sk.max + '</b><p>' + sk.desc + '</p></div><button class="ghostBtn" data-act="skill" data-arg="' + sk.id + '" ' + dis((S.points || 0) > 0 && rk < sk.max) + '>' + (rk >= sk.max ? 'MAX' : 'TRAIN') + '</button></div>';
      }
    }
    h += '</div>';
  }
  {
    const dv = RT.delve && RT.delve.active;
    const ru = RT.rush && RT.rush.active;
    h += '<div class="card" style="border-color:#c9a8ff"><h4>RIFT DELVE &amp; BOSS RUSH - the long game</h4>';
    h += '<div class="rowBtn" style="margin:5px 0"><div style="flex:1"><b>RIFT DELVE</b><p>Endless waves in a pocket rift - guardian boss every 5 waves, gems+gear caches. Best wave: ' + (S.delveBest || 0) + (dv ? ' - NOW wave ' + RT.delve.wave : '') + '. Death keeps loot, ends the run.</p></div><button class="ghostBtn" data-act="delve">' + (dv ? 'EXIT DELVE' : 'ENTER DELVE') + '</button></div>';
    h += '<div class="rowBtn" style="margin:5px 0"><div style="flex:1"><b>BOSS RUSH</b><p>Bosses back-to-back, +25% HP per win, gems every 5. Best streak: ' + (S.rushBest || 0) + (ru ? ' - NOW ' + RT.rush.wins + ' wins' : '') + '. Roster number untouched.</p></div><button class="ghostBtn" data-act="rush">' + (ru ? 'END RUSH' : 'START RUSH') + '</button></div>';
    h += '<div class="rowBtn" style="margin:5px 0"><div style="flex:1"><b>BELL TRIAL</b><p>Timed delve: clear 5 waves fast for BRONZE (<200s) / SILVER (<130s) / GOLD (<75s) medals + one-time prizes. Best time: ' + (S.trialBest ? S.trialBest + 's' : 'none yet') + (dv && RT.delve.trial ? ' - RUNNING!' : '') + '.</p></div><button class="ghostBtn" data-act="trial">' + (dv && RT.delve.trial ? 'ABANDON TRIAL' : 'START TRIAL') + '</button></div></div>';
  }
  {
    // ASCENSION - the endless prestige loop
    const ascGain = echoGainFor();
    const ascOk = canAscendNow();
    const ascArmed = RT.ascArm && (RT.time - RT.ascArm < 3);
    h += '<div class="card" style="border-color:#ffd94d"><h4>ASCENSION - ring the bell, begin anew, grow stronger forever</h4>';
    h += '<img src="src/images/shrine.jpg" alt="The Bell Shrine" style="width:100%;max-width:420px;display:block;margin:6px auto;border:3px solid #05070f">';
    h += '<p>Ascended <b>x' + (S.ascensions || 0) + '</b> - Echoes held: <b>' + (S.echoes || 0) + '</b>. At LEVEL 12+, stand at a BELL SHRINE and ASCEND: level, gold and gear reset, but your world, buildings, crops, pets and dex remain - and monsters + bosses AND rewards scale up every Ascension (+35% boss power, +25% rewards). Spend Echoes on permanent relics below. This loop never ends.</p>';
    h += '<div class="rowBtn" style="margin:6px 0"><div style="flex:1"><b>ASCEND now</b><p>' + (ascOk.ok ? 'Ring the bell and gain <b>+' + ascGain + ' ECHOES</b>. Level/gold/gear reset to fresh - EVERYTHING else stays yours.' : ascOk.why + ' (would gain +' + ascGain + ' echoes)') + '</p></div><button class="ghostBtn" data-act="ascend" ' + dis(ascOk.ok) + '>' + (ascArmed ? 'TAP AGAIN TO ASCEND!' : 'ASCEND') + '</button></div>';
    for (const r of ECHO_RELICS) {
      const lvl = (S.relics && S.relics[r.id]) || 0;
      const cost = r.cost * (lvl + 1);
      h += '<div class="rowBtn" style="margin:4px 0"><div style="flex:1"><b>' + r.name + ' Lv' + lvl + '/' + r.max + '</b><p>' + r.desc + (lvl >= r.max ? '' : ' - next level: ' + cost + ' echoes') + '</p></div><button class="ghostBtn" data-act="relic" data-arg="' + r.id + '" ' + dis(lvl < r.max && (S.echoes || 0) >= cost) + '>' + (lvl >= r.max ? 'MAX' : 'ATTUNE ' + cost) + '</button></div>';
    }
    h += '</div>';
  }
  if (nearStructure('cauldron', 190)) {
    h += '<div class="card" style="border-color:#7dff9a"><h4>ALCHEMY CAULDRON - brew tonics</h4>';
    for (const t of TONICS) h += '<div class="rowBtn" style="margin:4px 0"><div style="flex:1"><b>' + t.name + '</b><p>' + t.desc + ' - ' + costText(t.cost) + '</p></div><button class="ghostBtn" data-act="brew" data-arg="' + t.id + '" ' + dis(canPay(t.cost)) + '>BREW</button></div>';
    h += '</div>';
  }
  if (nearStructure('crate', 190)) {
    let mc = 0; for (const k in ((S.storage && S.storage.mats) || {})) mc += S.storage.mats[k];
    let pc = 0; for (const k in ((S.storage && S.storage.pantry) || {})) pc += S.storage.pantry[k];
    h += '<div class="card" style="border-color:#d0a061"><h4>STORAGE CRATE</h4><p>Stored: ' + mc + ' materials, ' + pc + ' pantry goods.</p><div class="rowBtn" style="flex-wrap:wrap;margin-top:6px"><button class="ghostBtn" data-act="crateM">DEPOSIT ALL MATERIALS</button><button class="ghostBtn" data-act="crateP">DEPOSIT ALL PANTRY</button><button class="ghostBtn" data-act="crateW">WITHDRAW EVERYTHING</button></div></div>';
  }
  if (RT.merchant && Math.hypot(S.x - RT.merchant.x, S.y - RT.merchant.y) < 320) {
    h += '<div class="card" style="border-color:#ffd94d"><h4>SOLACE THE WANDERER - departs in ' + Math.max(0, RT.merchant.t) + 's</h4>';
    RT.merchant.stock.forEach(function (it, i) { h += '<div class="rowBtn" style="margin:4px 0"><div style="flex:1"><b>' + it.label + '</b><p>' + fmt(it.cost) + ' gold</p></div><button class="ghostBtn" data-act="buyMerchant" data-arg="' + i + '" ' + dis(!it.sold && S.gold >= it.cost) + '>' + (it.sold ? 'SOLD' : 'BUY') + '</button></div>'; });
    h += '</div>';
  }
  h += '<div class="card"><h4>COMPANIONS & MAGIC</h4>';
  h += '<p>MEAT x' + (S.meat || 0) + ' - PETS: ' + ((RT.pets && RT.pets.length) ? RT.pets.map(function (p) { return p.name; }).join(', ') : 'none. Feed meat to a wild wolf and press TAME.') + '</p>';
  const ec = enchantCost();
  const ench = [['w', 'ENCHANT WEAPON +30% DMG'], ['a', 'ENCHANT ARMOR -30% DMG TAKEN'], ['b', 'ENCHANT BOOTS +25% SPEED']];
  h += '<p style="margin-top:6px">Enchant (100 gold + 3 rare material): ' + costText(ec) + '</p><div class="rowBtn" style="flex-wrap:wrap">';
  for (const e of ench) h += '<button class="ghostBtn" data-act="enchant" data-arg="' + e[0] + '" ' + dis(canPay(ec)) + '>' + e[1] + '</button>';
  h += '</div>';
  for (const b of BREWS) h += '<div class="rowBtn" style="margin:5px 0"><div style="flex:1"><b>' + b.name + '</b><p>' + b.desc + ' - ' + costText(b.cost) + '</p></div><button class="ghostBtn" data-act="brew" data-arg="' + b.kind + '" ' + dis(canPay(b.cost)) + '>BREW</button></div>';
  if (S.owned && S.owned.flute) h += '<div class="rowBtn" style="margin-top:6px"><button class="bigBtn" data-act="flute">PLAY FLUTE (calms animals - tap again for another tune)</button></div>';
  h += '<div class="rowBtn" style="flex-wrap:wrap;margin-top:6px">';
  h += '<button class="ghostBtn" data-act="petMode" ' + dis((RT.pets && RT.pets.length) > 0) + '>PET MODE: ' + (S.petMode || 'follow').toUpperCase() + ' (follow/stay/guard)</button>';
  h += '<button class="ghostBtn" data-act="petName" ' + dis((RT.pets && RT.pets.length) > 0) + '>RENAME PET</button>';
  h += '<button class="ghostBtn" data-act="emote">WAVE / DANCE / JUMP</button>';
  h += '<button class="ghostBtn" data-act="photo">PHOTO MODE (hide UI)</button>';
  h += '</div>';
  h += '</div>';
  h += '<div class="card"><h4>FRIENDS AT CAMP</h4><p>Walk up to people and press HIT/MINE to talk. Gift FOOD for friendship. Milestones pay rewards.</p>';
  for (const npc of NPCS) {
    h += '<div class="rowBtn" style="margin:6px 0"><div style="flex:1"><b style="color:' + npc.color + '">' + npc.name + '</b><p>FRIENDSHIP ' + (S.friendship[npc.id] || 0) + '/100</p></div><button class="ghostBtn" data-act="gift" data-arg="' + npc.id + '" ' + dis(S.food > 0) + '>GIFT FOOD</button></div>';
  }
  h += '<div class="sectionLbl">MIRA SHOP - AT CAMP</div>';
  const shop = [['food', 'FOOD', 15], ['seeds', 'SEED', 10], ['cloth', 'CLOTH x2', 40], ['meat', 'MEAT', 25], ['rod', 'FISHING ROD', 100], ['charm', 'PET CHARM', 200]];
  for (const it of shop) h += '<div class="rowBtn" style="margin:5px 0"><div style="flex:1"><b>' + it[1] + '</b></div><button class="ghostBtn" data-act="buyShop" data-arg="' + it[0] + '" ' + dis(nearCamp(320) && S.gold >= it[2]) + '>BUY ' + it[2] + ' GOLD</button></div>';
  h += '</div>';
  h += '<div class="card"><h4>GEMS & GOLD KEYS</h4><p>GEMS x' + fmt(S.gems || 0) + ' · KEYS x' + fmt(S.keys || 0) + '. Gems drop from chests, elites and bosses. Keys open GOLD chests. Mira trades gems at camp:</p>';
  const gemShop = [['key', 'GOLD KEY (opens gold chests)', 3], ['potions', '3 POTIONS', 5], ['enchant', 'ENCHANT ALL (3 min)', 8], ['gear', 'MYSTERY LEGENDARY GEAR', 10], ['sell', 'SELL 1 GEM (+40 GOLD)', 0]];
  for (const git of gemShop) {
    const need = git[0] === 'sell' ? (S.gems || 0) >= 1 : (S.gems || 0) >= git[2];
    h += '<div class="rowBtn" style="margin:5px 0"><div style="flex:1"><b>' + git[1] + '</b></div><button class="ghostBtn" data-act="buyGem" data-arg="' + git[0] + '" ' + dis(nearCamp(320) && need) + '>' + (git[0] === 'sell' ? 'SELL' : git[2] + ' GEMS') + '</button></div>';
  }
  h += '</div>';
  h += '<div class="card"><h4>BOOKS, MAPS & TROPHIES</h4>';
  h += '<p>BOOKS x' + (S.books || 0) + ' - MAPS x' + (S.maps || 0) + (S.treasure ? ' - TREASURE MARKED: FOLLOW THE GOLD ARROW' : '') + '</p>';
  h += '<div class="rowBtn" style="flex-wrap:wrap;margin-top:6px">';
  h += '<button class="ghostBtn" data-act="readPage" ' + dis((S.tidePages || 0) > 0) + '>READ TIDE PAGE (' + (S.tidePages || 0) + '/8)</button>';
  h += '<button class="ghostBtn" data-act="readBook" ' + dis((S.books || 0) > 0) + '>READ A BOOK</button>';
  h += '<button class="ghostBtn" data-act="useMap" ' + dis((S.maps || 0) > 0 && !S.treasure) + '>USE TREASURE MAP</button>';
  h += '</div>';
  const unlocked = ACH_DEFS.filter(function (a) { return (S.achievements || []).indexOf(a.id) >= 0; }).map(function (a) { return a.label; });
  h += '<p style="margin-top:8px">ACHIEVEMENTS ' + unlocked.length + '/' + ACH_DEFS.length + '</p>';
  h += '<p>' + (unlocked.length ? unlocked.join(' - ') : 'No trophies yet. Fish, cook, build, tame, explore...') + '</p>';
  h += '</div>';
  return h;
}

/* ---------------- panels ---------------- */
function openPanel(tab) {
  RT.panelOpen = true;
  RT.panelTab = tab || RT.panelTab || 'bag';
  $id('panel').classList.add('open');
  renderPanel();
}
function closePanel() {
  RT.panelOpen = false;
  $id('panel').classList.remove('open');
}
const PANEL_TITLES = { bag: 'BAG AND HERO', forge: 'FORGE - INFINITE UPGRADES', quest: 'QUESTS AND BOUNTIES', boss: 'BOSSES - ENDLESS', life: 'LIFE - EAT, BUILD, EXPLORE' };
function renderPanel() {
  const tab = RT.panelTab;
  $id('panelTitle').textContent = PANEL_TITLES[tab];
  document.querySelectorAll('.ptab').forEach(t => t.classList.toggle('active', t.dataset.tab === tab));
  const body = $id('panelBody');
  const rawHtml = tab === 'bag' ? bagHTML() : tab === 'forge' ? forgeHTML() : tab === 'quest' ? questHTML() : tab === 'life' ? lifeHTML() : bossHTML();
  body.innerHTML = PixelSprites.iconizeHTML(rawHtml);
}
function allocHTML() {
  if (S.points <= 0) return '';
  return '<div class="card" style="border-color:#ffd666;background:rgba(255,180,0,0.12)">' +
    '<h4>⭐ ' + S.points + ' skill points — tap to spend!</h4>' +
    '<div class="rowBtn" style="flex-wrap:wrap">' +
    '<button class="ghostBtn" data-act="alloc" data-arg="str">💪 STR +dmg (' + S.str + ')</button>' +
    '<button class="ghostBtn" data-act="alloc" data-arg="vit">❤️ VIT +HP (' + S.vit + ')</button>' +
    '<button class="ghostBtn" data-act="alloc" data-arg="agi">💨 AGI +spd/crit (' + S.agi + ')</button>' +
    '</div></div>';
}
function bagHTML() {
  let h = '';
  h += '<div class="statGrid">' +
    '<div class="statBox"><div class="v">' + fmt(Math.round(P.dmg)) + '</div><div class="k">ATTACK</div></div>' +
    '<div class="statBox"><div class="v">' + fmt(Math.round(P.pick)) + '</div><div class="k">PICK POWER</div></div>' +
    '<div class="statBox"><div class="v">' + Math.round(P.reduction * 100) + '%</div><div class="k">DEFENSE</div></div>' +
    '<div class="statBox"><div class="v">' + Math.round(P.speed) + '</div><div class="k">SPEED</div></div>' +
    '<div class="statBox"><div class="v">' + Math.round(P.crit * 100) + '%</div><div class="k">CRIT</div></div>' +
    '<div class="statBox"><div class="v">🪙 ' + fmt(S.gold) + '</div><div class="k">GOLD</div></div>' +
    '<div class="statBox"><div class="v">' + fmt(S.gems || 0) + '</div><div class="k">GEMS</div></div>' +
    '<div class="statBox"><div class="v">' + (RT.swimming ? cachedWaterInfo(S.x, S.y).temp : ambientTempAt(S.x, S.y)) + 'C</div><div class="k">TEMP</div></div>' +
    '</div>';
  h += allocHTML();
  h += '<p style="margin:2px 2px 6px">EXPLORER RANK: <b>' + RANKS[rankIdx()].t + '</b> (score ' + rankScore() + ') - TOWN REP ' + (S.townRep || 0) + ((S.ascensions || 0) > 0 ? ' - ASCENDED x' + S.ascensions + ' (' + (S.echoes || 0) + ' echoes)' : '') + '</p>';
  {
    const sc = gearSetCounts();
    const setParts = [];
    for (const sid in sc) { if (sc[sid] >= 2) { const sd = GEAR_SETS.find(function (s2) { return s2.id === sid; }); if (sd) setParts.push(sd.name + ' x' + sc[sid] + (sc[sid] >= 4 ? ' FULL!' : '')); } }
    if (setParts.length) h += '<p style="margin:2px 2px 6px">GEAR SETS ACTIVE: <b>' + setParts.join(' · ') + '</b> (2pc bonus, 4pc doubles - see BAG gear lines)</p>';
  }
  h += '<div class="sectionLbl">INVENTORY - EVERYTHING YOU CARRY</div><div class="gridRes">';
  const invCells = [['🧪', 'POTIONS', S.potions], ['🍎', 'FOOD', S.food], ['🍲', 'MEALS', S.meals || 0], ['🥩', 'MEAT', S.meat || 0], ['🐟', 'FISH', S.fish || 0], ['🌱', 'SEEDS', S.seeds || 0], ['💎', 'GEMS', S.gems || 0], ['🗝️', 'KEYS', S.keys || 0], ['📖', 'BOOKS', S.books || 0], ['🗺️', 'MAPS', S.maps || 0]];
  for (const m of MATERIALS) invCells.push([m.icon, m.name, S.inv[m.id] || 0]);
  const pantryKeysBag = Object.keys(S.pantry || {}).filter(function (k) { return (S.pantry[k] || 0) > 0; }).sort();
  for (const k of pantryKeysBag) invCells.push([typeof DISHES !== 'undefined' && DISHES[k] ? '🍲' : '🌿', pantryName(k).toUpperCase(), S.pantry[k]]);
  let invAny = false;
  for (const c of invCells) if (c[2] > 0) { invAny = true; h += '<div class="resCell"><div class="resTop"><span>' + c[0] + ' ' + c[1] + '</span><span class="cnt">x' + fmt(c[2]) + '</span></div></div>'; }
  if (!invAny) h += '<div class="resCell"><div class="resTop"><span>EMPTY HANDED - GO GATHER!</span></div></div>';
  h += '</div>';
  h += '<div class="card"><h4>🧪🌿 Consumables</h4>' +
    '<p>🧪 Potions: <b>' + S.potions + '</b> (heal 55% HP) · 🍎 Food: <b>' + S.food + '</b> (heal 30% HP)</p>' +
    '<div class="rowBtn" style="margin-top:7px;flex-wrap:wrap">' +
    '<button class="ghostBtn" data-act="usePotion" ' + (S.potions > 0 ? '' : 'disabled') + '>🧪 Drink potion</button>' +
    '<button class="ghostBtn" data-act="useFood" ' + (S.food > 0 ? '' : 'disabled') + '>🍎 Eat food</button>' +
    '<button class="ghostBtn" data-act="eatMeal" ' + ((S.meals || 0) > 0 ? '' : 'disabled') + '>🍎 Eat meal x' + (S.meals || 0) + '</button>' +
    '<button class="ghostBtn" data-act="useBandage" ' + ((S.stock && S.stock.bandage > 0) ? '' : 'disabled') + '>Bandage x' + ((S.stock && S.stock.bandage) || 0) + ' (35% HP)</button>' +
    '<button class="ghostBtn" data-act="useElixir" ' + ((S.stock && S.stock.elixir > 0) ? '' : 'disabled') + '>Elixir x' + ((S.stock && S.stock.elixir) || 0) + ' (60% HP)</button>' +
    (S.owned && S.owned.homeCharm ? '<button class="ghostBtn" data-act="homeCharm" ' + ((S.homeCharmCd || 0) > 0 ? 'disabled' : '') + '>Homeward charm' + ((S.homeCharmCd || 0) > 0 ? ' (cooldown)' : ' - teleport to camp') + '</button>' : '') +
    '<button class="ghostBtn" data-act="drink" ' + ((S.owned && S.owned.waterskin && S.waterskinCharges > 0) ? '' : 'disabled') + '>💧 Drink x' + (S.waterskinCharges || 0) + '</button>' +
    (((S.books || 0) > 0) ? '<button class="ghostBtn" data-act="readBook">📖 Read book x' + S.books + '</button>' : '') +
    '<button class="ghostBtn" data-act="buyPotion">🛒 Buy potion · 50🪙</button>' +
    '<button class="ghostBtn" data-act="craftPotion" ' + (S.food >= 3 && S.gold >= 10 ? '' : 'disabled') + '>⚗️ Brew potion (3🍎+10🪙)</button>' +
    '</div></div>';
  h += '<div class="sectionLbl">Resources — sell for gold, spend in the Forge</div><div class="gridRes">';
  for (const m of MATERIALS) {
    const cnt = S.inv[m.id] || 0;
    h += '<div class="resCell"><div class="resTop"><span>' + m.icon + ' ' + m.name + '</span><span class="cnt">×' + fmt(cnt) + '</span></div>' +
      '<div class="sub">Sell ' + fmt(m.value) + '🪙 each</div>' +
      '<div class="sellRow">' +
      '<button data-act="sell" data-arg="' + m.id + ':1" ' + (cnt >= 1 ? '' : 'disabled') + '>Sell 1</button>' +
      '<button data-act="sell" data-arg="' + m.id + ':10" ' + (cnt >= 10 ? '' : 'disabled') + '>Sell 10</button>' +
      '<button data-act="sellAll" data-arg="' + m.id + '" ' + (cnt >= 1 ? '' : 'disabled') + '>Sell ALL (' + fmt(cnt * m.value) + '🪙)</button>' +
      '</div></div>';
  }
  h += '</div>';
  h += '<div class="card"><h4>COLLECTION DEX</h4>';
  const partKinds = Object.values(PARTS_BY_PLAN);
  const partsTotal = partKinds.reduce(function (a, p) { return a + ((S.parts && S.parts[p.id]) || 0); }, 0);
  const partsOwned = partKinds.filter(function (p) { return (S.parts && S.parts[p.id]) > 0; }).length;
  h += '<p>👑 Roster bosses defeated in Bossdex: <b>' + ((S.bossDex || []).length) + '/150</b> (total bosses slain ' + fmt(S.defeatedBosses || 0) + ')<br>' +
    '🐺 Monster types encountered: <b>' + ((S.seenMobs || []).length) + '/204</b><br>' +
    '⚔️ Named gear discovered: <b>' + ((S.gearDex || []).length) + '</b> names (990+ name combos — thousands more with tiers, rarities and traits)<br>' +
    '🐄 Animal friends met: <b>' + ((S.animalDex || []).length) + '/15</b><br>' +
    '🧩 Monster part kinds: <b>' + partsOwned + '/8</b> (' + fmt(partsTotal) + ' parts — craft charms & elixirs in LIFE)<br>' +
    '🏠 Structures built all-time: <b>' + fmt(S.stats.built || 0) + '</b> · 🎁 Chests opened: <b>' + fmt(S.stats.chestsOpened || 0) + '</b></p>';
  h += '<p style="margin-top:6px">' + partKinds.map(function (p) { return p.label + ' x' + ((S.parts && S.parts[p.id]) || 0); }).join(' · ') + '</p></div>';
  h += '<div class="card"><h4>GEAR - named swords, tools &amp; trinkets</h4>';
  h += '<p>GEMS <b>' + fmt(S.gems || 0) + '</b> · GOLD KEYS <b>' + fmt(S.keys || 0) + '</b> · BANDAGES <b>' + ((S.stock && S.stock.bandage) || 0) + '</b> (craft in LIFE tab). Better gear auto-equips; EQUIP overrides.</p>';
  if (!S.gear || !S.gear.length) h += '<p>No named gear yet. Elites, bosses and treasure chests drop it!</p>';
  else {
    const rcol = ['#d7dee8', '#7ad7e8', '#c9a8ff', '#ffd94d'];
    S.gear.forEach(function (it, i) {
      const eq = S.gearEq && S.gearEq[it.slot] === i;
      h += '<div class="rowBtn" style="margin:5px 0"><div style="flex:1"><b style="color:' + rcol[it.rarity] + '">' + GEAR_SLOT_ICON[it.slot] + ' ' + it.name + '</b><p>' + GEAR_RARITY[it.rarity] + ' T' + it.tier + ' ' + it.slot.toUpperCase() + ' · ' + gearStatText(it) + (it.trait !== 'none' ? ' · ' + gearTraitLabel(it.trait) : '') + gearEnchText(it) + '</p></div>' +
        (eq ? '<span class="ghostBtn" style="pointer-events:none">EQUIPPED</span>' : '<button class="ghostBtn" data-act="equipGear" data-arg="' + i + '">EQUIP</button>') +
        '<button class="ghostBtn" data-act="enchantGearPick" data-arg="' + i + '">ENCHANT</button>' +
        '<button class="ghostBtn" data-act="salvageGear" data-arg="' + i + '">SELL</button></div>';
      if (RT.enchPick === i) {
        h += '<div style="margin:1px 0 8px 4px"><p style="font-size:8.5px;color:#c9a8ff">Apply an enchant stone to ' + it.name + ' (forge stones in the FORGE tab):</p><div class="rowBtn" style="flex-wrap:wrap;margin-top:4px">';
        let anyStone = false;
        for (const tr of GEAR_TRAITS) {
          const cnt = (S.enchStones && S.enchStones[tr.id]) || 0;
          if (cnt > 0) { anyStone = true; h += '<button class="ghostBtn" data-act="applyEnch" data-arg="' + i + ':' + tr.id + '">' + tr.id.toUpperCase() + ' x' + cnt + '</button>'; }
        }
        if (!anyStone) h += '<span style="font-size:8.5px">No stones yet — FORGE tab, ENCHANT STONES category.</span>';
        h += '</div></div>';
      }
    });
  }
  h += '</div>';
  h += '<div class="card" style="margin-top:10px"><h4>📊 Lifetime</h4><p>⚔️ Kills ' + fmt(S.stats.kills) + ' · ⛏️ Mined ' + fmt(S.stats.mined) + ' · 👑 Bosses ' + S.defeatedBosses + ' · 🛒 Sold ' + fmt(S.stats.sold) + ' · 🧭 ' + fmt(metersAt(S.x, S.y)) + 'm from camp · Depth ' + depthAt(S.x, S.y) + ' · World ' + worldAt(S.x, S.y) + '</p></div>';
  return h;
}
function equipEffectLine(key, lvl) {
  const e = S.equip;
  if (key === 'weapon') return '⚔️ ' + fmt(Math.round((7.5 + S.level * 2.6 + S.str * 2) * Math.pow(1.21, lvl - 1) * (1 + (e.amulet - 1) * 0.06))) + ' dmg';
  if (key === 'pick') return '⛏️ ' + fmt(Math.round((5 + S.level * 1.1 + lvl * 2.6) * Math.pow(1.18, lvl - 1))) + ' power';
  if (key === 'armor') return '❤️ +' + (lvl * 20) + ' HP · 🛡️ ' + Math.round((lvl * 2.2 + S.level * 0.35 + S.vit * 0.25) / (lvl * 2.2 + S.level * 0.35 + S.vit * 0.25 + 65) * 100) + '% def';
  if (key === 'boots') return '💨 ' + Math.round(clamp(182 + lvl * 5 + S.agi * 2.2, 182, 330)) + ' speed';
  return '✨ +' + ((lvl - 1) * 6) + '% dmg · ❤️ +' + (lvl * 9) + ' HP · 💥 +' + (lvl * 0.6).toFixed(1) + '% crit';
}
function forgeHTML() {
  let h = '<p style="color:#cbd5f5;font-size:13px;line-height:1.5;margin:2px 2px 10px">Every upgrade is <b>forever</b> — levels have no cap. Below them sits the full catalog: <b>' + FORGE_CATALOG.length + ' forgeable items</b> — named gear, charms, blocks, bulk buildings, supplies and enchant stones. Bosses sometimes grant a free upgrade!</p>';
  for (const key of Object.keys(EQUIP)) {
    const eq = EQUIP[key], lvl = S.equip[key], cost = equipCost(key);
    const mat = MATERIALS[cost.matTier];
    const afford = canAfford(cost);
    const goldOk = S.gold >= cost.gold, matOk = (S.inv[mat.id] || 0) >= cost.matAmt;
    h += '<div class="card equipCard"><div class="equipIcon">' + eq.icon + '</div><div class="equipMain">' +
      '<h4>' + eq.name + ' <span class="lvlPips">Lv ' + lvl + ' > ' + (lvl + 1) + '</span></h4>' +
      '<p>' + equipEffectLine(key, lvl) + ' > <b style="color:#86efac">' + equipEffectLine(key, lvl + 1) + '</b></p>' +
      '<div class="costLine">Cost: <span class="' + (goldOk ? '' : 'cant') + '">' + fmt(cost.gold) + '🪙</span> · <span class="' + (matOk ? '' : 'cant') + '">' + cost.matAmt + ' ' + mat.icon + ' ' + mat.name + ' (have ' + fmt(S.inv[mat.id] || 0) + ')</span></div>' +
      '</div><button class="ghostBtn" data-act="buyEquip" data-arg="' + key + '" ' + (afford ? '' : 'disabled') + ' style="min-width:84px">⬆️<br>UPGRADE</button></div>';
  }
  // ---- enchantment bench ----
  RT.enchSlot = RT.enchSlot || 'weapon';
  const eslot = RT.enchSlot;
  const eqIdx = S.gearEq && S.gearEq[eslot];
  const eqIt = (eqIdx != null && eqIdx >= 0 && S.gear) ? S.gear[eqIdx] : null;
  h += '<div class="card"><h4>ENCHANT EQUIPPED GEAR</h4><p>Pick a gear slot, then hit an enchantment. Enchants are permanent and stack to MASTERWORK Lv4. Enchant STONES (catalog below) do the same job from your BAG, on any piece.</p>';
  h += '<div class="rowBtn" style="flex-wrap:wrap;margin:6px 0">';
  for (const s2 of GEAR_SLOTS) h += '<button class="ghostBtn" data-act="enchSlot" data-arg="' + s2 + '"' + (s2 === eslot ? ' style="background:#f2b234;color:#332000"' : '') + '>' + s2.toUpperCase() + '</button>';
  h += '</div>';
  h += '<p>Equipped ' + eslot.toUpperCase() + ': <b>' + (eqIt ? eqIt.name + (eqIt.ench ? ' — ' + gearEnchText(eqIt) : ' — no enchant yet') : 'NONE (forge gear below!)') + '</b></p>';
  for (const tr of GEAR_TRAITS) {
    const cur = (eqIt && eqIt.ench === tr.id) ? (eqIt.enchLvl || 1) : 0;
    const maxed = cur >= 4;
    const cst = eqIt ? enchCostFor(eqIt, tr.id) : null;
    const parts = tr.label.split(' - ');
    h += '<div class="rowBtn" style="margin:4px 0"><div style="flex:1"><b>' + parts[0] + '</b><p>' + (parts[1] || '') + (cur ? ' · NOW Lv' + cur : '') + (eqIt ? '<br>' + costText(cst) : '') + '</p></div><button class="ghostBtn" data-act="enchantEquipped" data-arg="' + tr.id + '" ' + ((eqIt && !maxed && canPay(cst)) ? '' : 'disabled') + '>' + (maxed ? 'MASTERWORK Lv4' : 'ENCHANT') + '</button></div>';
  }
  h += '<p style="margin-top:6px">Enchant stones owned: ' + GEAR_TRAITS.map(function (t) { return t.id.toUpperCase() + ' x' + ((S.enchStones && S.enchStones[t.id]) || 0); }).join(' · ') + '</p>';
  h += '</div>';
  // ---- forgeable catalog ----
  RT.forgeCat = RT.forgeCat || 'gear';
  h += '<div class="card"><h4>FORGEABLE ITEMS — ' + FORGE_CATALOG.length + ' RECIPES</h4><p>Gear by material × core, charms, blocks, bulk buildings, supplies and enchant stones. Deeper materials forge stronger gear.</p>';
  const cats = [['gear', 'GEAR'], ['charms', 'CHARMS'], ['building', 'BUILDING'], ['stones', 'ENCHANT STONES'], ['supplies', 'SUPPLIES']];
  h += '<div class="rowBtn" style="flex-wrap:wrap;margin:6px 0">';
  for (const c of cats) h += '<button class="ghostBtn" data-act="forgeCat" data-arg="' + c[0] + '"' + (RT.forgeCat === c[0] ? ' style="background:#f2b234;color:#332000"' : '') + '>' + c[1] + '</button>';
  h += '</div>';
  let shown = 0;
  for (const rec of FORGE_CATALOG) {
    if (rec.cat !== RT.forgeCat) continue;
    shown++;
    const cost = forgeCost(rec);
    const ok = canPay(cost);
    let extra = '';
    if (rec.cat === 'charms') extra = ' · Lv' + ((S.charmLvl && S.charmLvl[rec.charm]) || 0) + '/5';
    if (rec.trait) extra = ' · owned x' + ((S.enchStones && S.enchStones[rec.trait]) || 0);
    if (rec.block) extra = ' · stock x' + ((S.stock && S.stock[rec.block]) || 0);
    if (rec.struct) extra = ' · stock x' + ((S.stock && S.stock[rec.struct]) || 0);
    h += '<div class="rowBtn" style="margin:4px 0"><div style="flex:1"><b>' + rec.name + '</b><p>' + rec.desc + extra + '<br>' + costText(cost) + '</p></div><button class="ghostBtn" data-act="forgeItem" data-arg="' + rec.id + '" ' + (ok ? '' : 'disabled') + '>FORGE</button></div>';
  }
  h += '<p style="margin-top:6px">' + shown + ' recipes shown · ' + FORGE_CATALOG.length + ' total forgeable items · forged so far: ' + fmt(S.stats.forged || 0) + '</p>';
  h += '</div>';
  h += '<div class="card"><h4>🏕️ Rest at camp (full heal)</h4><p>Costs 30🪙. Or slowly regenerate while exploring.</p>' +
    '<div class="rowBtn" style="margin-top:6px"><button class="bigBtn" data-act="healFull" ' + (S.gold >= 30 && S.hp < P.maxHp ? '' : 'disabled') + '>💤 Rest &amp; heal full · 30🪙</button></div></div>';
  return h;
}
function questHTML() {
  ensureQuests();
  let h = '';
  const bounty = ensureBounty();
  h += '<div class="card" style="border-color:#ffd94d"><h4>DAILY GIFTS &amp; BOUNTY BOARD</h4>';
  h += '<div class="rowBtn" style="margin:5px 0"><div style="flex:1"><b>DAILY GIFT</b><p>Free gold every day (+gems weekly, potions often).</p></div><button class="ghostBtn" data-act="daily" ' + (S.lastDailyDay === S.dayCount ? 'disabled' : '') + '>' + (S.lastDailyDay === S.dayCount ? 'CLAIMED TODAY' : 'CLAIM DAILY GIFT') + '</button></div>';
  h += '<div class="rowBtn" style="margin:5px 0"><div style="flex:1"><b>BOUNTY: slay ' + bounty.target + ' monsters today</b><p>Progress: ' + (bounty.target - bounty.left) + ' / ' + bounty.target + ' - Reward: ' + fmt(bounty.rewardGold) + ' gold + ' + bounty.rewardGems + ' gems</p></div><button class="ghostBtn" data-act="bounty" ' + (bounty.left > 0 || bounty.claimed ? 'disabled' : '') + '>' + (bounty.claimed ? 'CLAIMED' : bounty.left > 0 ? 'IN PROGRESS' : 'CLAIM BOUNTY') + '</button></div></div>';
  {
    const ql = S.questline || { stage: 0, done: false };
    h += '<div class="card" style="border-color:#7ad7e8"><h4>THE TIDEKEEPER - THE NINTH BELL (lore questline)</h4>';
    h += '<img src="src/images/tidekeeper.jpg" alt="The Tidekeeper" style="width:100%;max-width:360px;display:block;margin:6px auto;border:3px solid #05070f">';
    if (ql.done) h += '<p><b>COMPLETE.</b> The bell rings again. You carry the BELL RELIC forever (+damage, +HP, +armor). Pages found: ' + (S.tidePages || 0) + '/8, read: ' + ((S.pagesRead || []).length) + '.</p>';
    else {
      const st = QUESTLINE_DEFS[ql.stage];
      if (st) {
        h += '<p>Stage ' + (ql.stage + 1) + '/' + QUESTLINE_DEFS.length + ': <b>' + st.title + '</b> - ' + st.desc + '</p>';
        h += '<p style="margin-top:4px">' + st.prog() + '</p>';
        h += '<p style="margin-top:4px;font-size:9px;color:#93a5d8;font-style:italic">' + st.lore + '</p>';
      }
      h += '<p style="margin-top:4px">Pages found: ' + (S.tidePages || 0) + '/8 - bell fragments: ' + ((S.stats.bellFragments || 0)) + '/2</p>';
    }
    h += '<div class="rowBtn" style="margin-top:6px"><button class="ghostBtn" data-act="readPage" ' + ((S.tidePages || 0) > 0 ? '' : 'disabled') + '>READ TIDE PAGE (' + (S.tidePages || 0) + '/8)</button></div></div>';
  }
  {
    if (!S.jobs || S.jobs.day !== S.dayCount) genJobs();
    h += '<div class="card" style="border-color:#9fe8ae"><h4>TOWN BOARD - DAILY JOBS (rep ' + (S.townRep || 0) + ')</h4><p>Three jobs posted daily. Rewards grow with your town reputation.</p>';
    S.jobs.list.forEach(function (j, i) {
      const done = jobProgress(j) >= j.amt;
      h += '<div class="rowBtn" style="margin:5px 0"><div style="flex:1"><b>' + j.label + '</b><p>' + Math.min(jobProgress(j), j.amt) + '/' + j.amt + ' - +' + fmt(Math.round(j.gold * (1 + (S.townRep || 0) * 0.02))) + ' gold, +reputation</p></div><button class="ghostBtn" data-act="jobClaim" data-arg="' + i + '" ' + (j.claimed ? 'disabled' : '') + '>' + (j.claimed ? 'DONE' : done ? 'CLAIM' : 'IN PROGRESS') + '</button></div>';
    });
    h += '</div>';
  }
  {
    const dexRows = [['Monsters seen', (S.seenMobs || []).length, 204], ['Fish caught', (S.dexFish || []).length, 12], ['Crops harvested', (S.dexCrops || []).length, CROPS.length], ['Biomes visited', (S.dexBiomes || []).length, BIOMES.length]];
    h += '<div class="card" style="border-color:#c9a8ff"><h4>REALM DEX - COMPLETION</h4>';
    for (const r of dexRows) { const pct = r[2] ? Math.round(r[1] / r[2] * 100) : 0; h += '<div class="rowBtn" style="margin:4px 0"><div style="flex:1"><b>' + r[0] + '</b><div class="bar progBar"><div class="fill" style="width:' + pct + '%"></div></div></div><span>' + r[1] + '/' + r[2] + ' (' + pct + '%)</span></div>'; }
    h += '<p style="margin-top:4px">25/50/75/100% milestones pay gold (and gems at 100%).</p></div>';
  }
  {
    if (!S.hunt) genHunt();
    const st = S.streak || { last: '', count: 0, best: 0 };
    const claimedToday = st.last === new Date().toDateString();
    h += '<div class="card" style="border-color:#f2b234"><h4>DAILY STREAK &amp; MONSTER HUNT</h4>';
    h += '<div class="rowBtn" style="margin:5px 0"><div style="flex:1"><b>' + (st.count ? ('DAY ' + st.count + ' STREAK') : 'NO STREAK YET') + '</b><p>Return daily: gold grows with your streak (+3 gems every 7th day, a potion every 3rd). Best streak: ' + (st.best || 0) + ' days.</p></div><button class="ghostBtn" data-act="streak" ' + (claimedToday ? 'disabled' : '') + '>' + (claimedToday ? 'CLAIMED TODAY' : 'CLAIM STREAK REWARD') + '</button></div>';
    if (S.hunt) {
      const hp2 = huntProgress();
      const huntDone = hp2 >= S.hunt.need;
      h += '<div class="rowBtn" style="margin:5px 0"><div style="flex:1"><b>HUNT: ' + S.hunt.species + ' x' + S.hunt.need + '</b><p>Progress: ' + Math.min(hp2, S.hunt.need) + '/' + S.hunt.need + ' - reward +' + fmt(300 + S.hunt.need * 25 + (S.ascensions || 0) * 100) + ' gold +2 gems. Hunts completed: ' + (S.stats.huntsDone || 0) + '. Walk deeper to find them!</p></div><button class="ghostBtn" data-act="huntClaim" ' + (huntDone ? '' : 'disabled') + '>' + (huntDone ? 'CLAIM HUNT' : 'IN PROGRESS') + '</button></div>';
    }
    h += '<div class="rowBtn" style="margin:5px 0"><div style="flex:1"><b>SHINY COLLECTION</b><p>Shiny fish caught: ' + (S.stats.shinyCaught || 0) + ' (' + ((S.shinyFish || []).length) + ' kinds) - 5% of catches sparkle. Golden monsters slain: ' + (S.stats.goldenKills || 0) + '.</p></div></div></div>';
  }
  h += '<div class="card" style="border-color:#7ad7e8"><h4>THE STORY OF TIDEREALM - YOUR CHOICES WRITE IT</h4><p>This story is DYNAMIC: choices at campfires and boss fights set flags the realm remembers. Your path, your mercies, your seas, your kingdom and your dimensions all change later chapters - and there are multiple endings at Boss #150. Chapters unlock as you live them; replay any chapter you have seen (replaying a choice chapter lets you CHOOSE AGAIN and rewrite your path).</p>';
  const f = S.storyFlags || {};
  const pathNames = { warrior: 'WARRIOR', builder: 'BUILDER', sailor: 'SAILOR' };
  h += '<p style="margin-top:6px">YOUR PATH: <b>' + (pathNames[f.path] || 'UNWRITTEN - play the intro choice') + '</b>' + (f.spared1 ? ' · SPARED ZARATHOK' : '') + (f.crown1 ? ' · TOOK THE FIRST CROWN' : '') + (f.deepSea ? ' · COLD-MIDDLE SWIMMER' : '') + '</p>';
  for (const sc of STORY_SCENES) {
    const seen = seenStory(sc.id);
    h += '<div class="rowBtn" style="margin:5px 0"><div style="flex:1"><b>' + sc.title + '</b><p>' + (seen ? 'SEEN - replay it any time' : 'Not reached yet - keep exploring') + '</p></div><button class="ghostBtn" data-act="playStory" data-arg="' + sc.id + '" ' + (seen ? '' : 'disabled') + '>WATCH</button></div>';
  }
  h += '<div class="sectionLbl">THE REALM REMEMBERS (your living story log)</div>';
  const slog = (S.storyLog || []).slice(-14);
  h += slog.length ? '<p>' + slog.map(function (t) { return '· ' + t; }).join('<br>') + '</p>' : '<p>No deeds remembered yet. Choose, swim, build, spare, sail - the realm is writing it all down.</p>';
  h += '</div>';
  if (!S.guideDone) {
    const gst = GUIDE_STEPS[S.guideStep || 0];
    h += '<div class="card" style="border-color:#f2b234"><h4>GUIDE ' + ((S.guideStep || 0) + 1) + '/' + GUIDE_STEPS.length + (gst ? ': ' + gst.title : '') + '</h4><p>' + (gst ? gst.text : '') + '</p><p style="margin-top:6px;font-size:8.5px;color:#93a5d8">' + GUIDE_STEPS.map(function (s, i) { return (i < (S.guideStep || 0) ? 'DONE ' : (i === S.guideStep ? 'NOW ' : '')) + (i + 1) + '. ' + s.title; }).join(' · ') + '</p></div>';
  } else {
    h += '<div class="card"><h4>GUIDE COMPLETE</h4><p>You know the realm now: tools by hand (SWORD/PICK/HAND/HOE), 400+ forge recipes, enchantments, blocks, 123 biomes, great seas, three extra dimensions, your kingdom, 150 bosses and beyond. The gold line top-left now tracks bounties.</p></div>';
  }
  h += '<p style="color:#cbd5f5;font-size:13px;margin:2px 2px 10px">Complete bounties for gold, materials &amp; potions. New quests scale forever with your depth and quest count.</p>';
  S.quests.forEach((q, i) => {
    const pct = clamp(q.progress / q.target, 0, 1);
    let reward = '🪙 ' + fmt(q.rewardGold);
    if (q.rewardMat >= 0) reward += ' · ' + q.rewardMatAmt + ' ' + MATERIALS[q.rewardMat].icon + ' ' + MATERIALS[q.rewardMat].name;
    if (q.rewardPotions) reward += ' · 🧪×' + q.rewardPotions;
    h += '<div class="card questCard"><h4>' + (q.done ? '✅' : '📜') + ' ' + q.label + '</h4>' +
      '<div class="bar progBar"><div class="fill" style="width:' + (pct * 100).toFixed(0) + '%;background:linear-gradient(90deg,#38bdf8,#818cf8)"></div></div>' +
      '<p>' + Math.min(q.progress, q.target) + ' / ' + q.target + ' · Reward: ' + reward + '</p>' +
      (q.done ? '<button class="bigBtn" data-act="claimQuest" data-arg="' + i + '">🎁 CLAIM REWARD</button>' : '') +
      '</div>';
  });
  return h;
}
function bossHTML() {
  const n = S.bossNum;
  const depth = depthAt(S.x, S.y);
  const st = bossStatsFor(n, depth);
  const cost = bossSummonCost();
  const mat = MATERIALS[cost.matTier];
  const goldOk = S.gold >= cost.gold, matOk = (S.inv[mat.id] || 0) >= cost.matAmt;
  let h = '';
  if (RT.boss) {
    h += '<div class="card" style="border-color:#f87171"><h4>⚔️ Fighting now: #' + RT.boss.bossNum + ' ' + RT.boss.name.split(' ').slice(0, 2).join(' ') + '</h4>' +
      '<p>❤️ ' + fmt(Math.max(0, Math.ceil(RT.boss.hp))) + ' / ' + fmt(RT.boss.maxHp) + ' · Lv ' + RT.boss.lvl + '</p>' +
      '<div class="bar" style="height:14px"><div class="fill" style="width:' + (clamp(RT.boss.hp / RT.boss.maxHp, 0, 1) * 100).toFixed(1) + '%;background:linear-gradient(90deg,#dc2626,#f97316)"></div></div></div>';
  } else {
    const distU = Math.sqrt(S.x * S.x + S.y * S.y);
    const etaM = Math.max(0, Math.round((S.nextBossAt - distU) / DIST_SCALE));
    h += '<div class="card"><h4>👑 Next Boss: #' + n + ' — ' + bossNameFor(n) + '</h4>' +
      '<p>❤️ ~' + fmt(st.hp) + ' HP · ⚔️ ~' + fmt(st.dmg) + ' dmg · Lv ' + st.lvl + ' at your current depth</p>' +
      '<p>🧭 A boss also awaits <b>' + fmt(etaM) + 'm farther out</b> — walk outward until the 👑 arrow appears!</p>' +
      '<div class="rowBtn" style="margin-top:8px;flex-wrap:wrap">' +
      '<button class="bigBtn" data-act="summonBoss" ' + (goldOk && matOk ? '' : 'disabled') + '>👹 SUMMON BOSS #' + n + '<br><span style="font-size:11px">' + fmt(cost.gold) + '🪙 + ' + cost.matAmt + ' ' + mat.icon + ' ' + mat.name + '</span></button>' +
      '</div>' +
      '<p style="margin-top:6px">Rewards: ~' + fmt(st.xp) + ' XP · ~' + fmt(st.gold) + '🪙 · rare materials · 🧪 · a <b>free random Forge upgrade</b>!</p></div>';
    h += '<div class="card"><h4>🔮 The roster, the endings, and peace</h4><p>Bosses are numbered forever, but the <b>150-name roster has endings</b>: defeat <b>Boss #150</b> (the roster-final boss, 2.2x HP) and YOUR story decides the ending - Sailor of the Cold Sea, Founder of the Kingdom, the Merciful Name, the Crowned Slayer, or Champion of 150 Names - then keep going endless into Ascended cycles, or start a tougher <b>Realm+</b> with your gear intact.</p><p style="margin-top:6px"><b>Tired of fighting?</b> Peaceful summons ON means bosses never ambush you while exploring — summon them yourself here, any time. Build, farm and fish in peace.</p><div class="rowBtn" style="margin-top:8px"><button class="ghostBtn" data-act="togglePeaceful">' + (S.noAutoBoss ? 'PEACEFUL SUMMONS: ON (no ambushes)' : 'PEACEFUL SUMMONS: OFF (bosses ambush)') + '</button></div></div>';
  }
  h += '<div class="sectionLbl">👑 Bossdex — ' + S.defeatedBosses + ' defeated</div>';
  if (!S.bossLog.length) h += '<div class="emptyNote">No bosses defeated yet.<br>Walk farther from camp (or summon one above) to meet Boss #1!</div>';
  else {
    S.bossLog.slice(0, 14).forEach(b => {
      h += '<div class="bossDexRow">' + PixelSprites.pxIcon(b.icon) + '<div style="flex:1"><b>Boss #' + b.num + '</b> — ' + b.name + '</div>' + PixelSprites.pxIcon('crown') + '</div>';
    });
    if (S.bossLog.length > 14) h += '<div class="emptyNote">…and ' + (S.defeatedBosses - 14) + ' more in the deep past ♾️</div>';
  }
  return h;
}

/* panel actions (event delegation) */
function crateTransfer(which) {
  initAudio();
  if (!nearStructure('crate', 200)) { toast('Stand by your STORAGE CRATE to use it', 'bad'); return; }
  S.storage = S.storage || { mats: {}, pantry: {} };
  S.storage.mats = S.storage.mats || {}; S.storage.pantry = S.storage.pantry || {};
  if (which === 'm') { let n = 0; for (const id in S.inv) { if (S.inv[id] > 0) { S.storage.mats[id] = (S.storage.mats[id] || 0) + S.inv[id]; n += S.inv[id]; S.inv[id] = 0; } } toast(n > 0 ? ('Deposited ' + n + ' materials into the crate') : 'Nothing to deposit', n > 0 ? 'good' : 'bad'); }
  else if (which === 'p') { let n = 0; for (const id in (S.pantry || {})) { if (S.pantry[id] > 0) { S.storage.pantry[id] = (S.storage.pantry[id] || 0) + S.pantry[id]; n += S.pantry[id]; S.pantry[id] = 0; } } toast(n > 0 ? ('Deposited ' + n + ' pantry goods into the crate') : 'Pantry empty', n > 0 ? 'good' : 'bad'); }
  else { let n = 0; for (const id in S.storage.mats) { S.inv[id] = (S.inv[id] || 0) + S.storage.mats[id]; n += S.storage.mats[id]; } for (const id in S.storage.pantry) { addPantry(id, S.storage.pantry[id]); n += S.storage.pantry[id]; } S.storage.mats = {}; S.storage.pantry = {}; toast(n > 0 ? ('Withdrew ' + n + ' items from the crate') : 'Crate is empty', n > 0 ? 'good' : 'bad'); }
  sfx('pickup');
  save();
}
function panelAction(act, arg) {
  initAudio();
  if (act === 'usePotion') { if (usePotion()) { renderPanel(); save(); } updateHud(true); }
  else if (act === 'useFood') { if (useFood()) { renderPanel(); save(); } updateHud(true); }
  else if (act === 'buyPotion') {
    if (S.gold >= 50) { S.gold -= 50; S.potions++; sfx('buy'); toast('🧪 +1 Potion', 'good'); }
    else toast('Need 50🪙 for a potion', 'bad');
    renderPanel(); updateHud(true); refreshBadges(); save();
  } else if (act === 'craftPotion') {
    if (S.food >= 3 && S.gold >= 10) { S.food -= 3; S.gold -= 10; S.potions++; sfx('buy'); toast('⚗️ Brewed a potion!', 'good'); }
    renderPanel(); updateHud(true); refreshBadges(); save();
  } else if (act === 'alloc') {
    if (S.points > 0) {
      S[arg]++; S.points--; calcPlayer();
      if (arg === 'vit') S.hp = Math.min(P.maxHp, S.hp + 11);
      sfx('buy'); burst(S.x, S.y, '#ffd666', 14, 140, 4, 0.5);
      toast('⭐ ' + arg.toUpperCase() + ' increased! (' + S[arg] + ')', 'good');
    }
    renderPanel(); updateHud(true); refreshBadges(); save();
  } else if (act === 'sell' || act === 'sellAll') {
    const [matId, amtStr] = (arg || '').split(':');
    const cnt = S.inv[matId] || 0;
    let amt = act === 'sellAll' ? cnt : parseInt(amtStr || '1', 10);
    amt = Math.min(amt, cnt);
    if (amt <= 0) return;
    const m = MAT[matId];
    S.inv[matId] -= amt;
    const g = amt * m.value;
    S.gold += g; S.stats.sold += amt;
    sfx('coin');
    toast('🪙 +' + fmt(g) + ' gold', 'good');
    questEvent('sell', amt);
    renderPanel(); updateHud(true); refreshBadges(); save();
  } else if (act === 'buyEquip') {
    const cost = equipCost(arg);
    if (!canAfford(cost)) { toast('Cannot afford that upgrade yet', 'bad'); return; }
    S.gold -= cost.gold;
    S.inv[MATERIALS[cost.matTier].id] -= cost.matAmt;
    S.equip[arg]++;
    calcPlayer();
    if (arg === 'armor' || arg === 'amulet') S.hp = Math.min(P.maxHp, S.hp + 20);
    sfx('buy');
    burst(S.x, S.y, '#ffd666', 26, 200, 5, 0.7);
    toast(EQUIP[arg].icon + ' ' + EQUIP[arg].name + ' upgraded to Lv ' + S.equip[arg] + '!', 'good');
    guideEvent('forge');
    floater(S.x, S.y - 20, EQUIP[arg].icon + ' Lv ' + S.equip[arg] + '!', '#ffd666', 18);
    renderPanel(); updateHud(true); refreshBadges(); save();
  } else if (act === 'healFull') {
    if (S.gold >= 30) { S.gold -= 30; S.hp = P.maxHp; sfx('heal'); toast('💤 Fully rested!', 'good'); burst(S.x, S.y, '#4ade80', 20, 140, 4, 0.6); }
    renderPanel(); updateHud(true); save();
  } else if (act === 'claimQuest') {
    const i = parseInt(arg, 10);
    const q = S.quests[i];
    if (!q || !q.done) return;
    S.gold += q.rewardGold;
    if (q.rewardGems) gainGems(q.rewardGems);
    if (q.rewardMat >= 0) { const id = MATERIALS[q.rewardMat].id; S.inv[id] = (S.inv[id] || 0) + q.rewardMatAmt; }
    if (q.rewardPotions) S.potions += q.rewardPotions;
    sfx('quest');
    toast('🎁 +' + fmt(q.rewardGold) + '🪙' + (q.rewardGems ? ' · +' + q.rewardGems + ' GEMS' : '') + (q.rewardMat >= 0 ? ' · +' + q.rewardMatAmt + ' ' + MATERIALS[q.rewardMat].icon : ''), 'good');
    S.quests.splice(i, 1);
    ensureQuests();
    updateQuestTracker();
    renderPanel(); updateHud(true); refreshBadges(); save();
  } else if (act === 'craft') { craftItem(arg); afterLife(); }
  else if (act === 'cook') { cookRecipe(arg); afterLife(); }
  else if (act === 'place') { placeStructure(arg); afterLife(); }
  else if (act === 'plant') { plantCrop(arg); afterLife(); }
  else if (act === 'plantSel') { plantCrop(S.selCrop); afterLife(); }
  else if (act === 'selCrop') { if (cropDef(arg)) { S.selCrop = arg; renderPanel(); save(); } }
  else if (act === 'farmCat') { RT.farmCat = arg; renderPanel(); }
  else if (act === 'eatDish') { eatDish(arg); afterLife(); }
  else if (act === 'sellPantry') { sellPantry(); afterLife(); }
  else if (act === 'refillCan') { refillCan(); afterLife(); }
  else if (act === 'togglePeaceful') { S.noAutoBoss = !S.noAutoBoss; toast(S.noAutoBoss ? 'PEACEFUL: bosses will not ambush you. Summon them here when ready.' : 'PEACEFUL OFF: milestone bosses will ambush you again', 'good'); renderPanel(); save(); }
  else if (act === 'useElixir') { useElixir(); renderPanel(); updateHud(true); save(); }
  else if (act === 'equipGear') { equipGearAt(parseInt(arg, 10)); renderPanel(); updateHud(true); save(); }
  else if (act === 'salvageGear') { salvageGearAt(parseInt(arg, 10)); renderPanel(); updateHud(true); refreshBadges(); save(); }
  else if (act === 'forgeItem') { forgeItem(arg); renderPanel(); updateHud(true); refreshBadges(); save(); }
  else if (act === 'forgeCat') { RT.forgeCat = arg; renderPanel(); }
  else if (act === 'enchSlot') { RT.enchSlot = arg; renderPanel(); }
  else if (act === 'enchantEquipped') { enchantEquipped(arg); renderPanel(); updateHud(true); save(); }
  else if (act === 'enchantGearPick') { const gi = parseInt(arg, 10); RT.enchPick = (RT.enchPick === gi) ? null : gi; renderPanel(); }
  else if (act === 'applyEnch') { const pp = (arg || '').split(':'); applyStone(parseInt(pp[0], 10), pp[1]); RT.enchPick = null; renderPanel(); updateHud(true); save(); }
  else if (act === 'useBandage') { useBandage(); renderPanel(); updateHud(true); save(); }
  else if (act === 'buyGem') { buyWithGems(arg); afterLife(); }
  else if (act === 'sleep') { sleepNow(); updateHud(true); save(); }
  else if (act === 'workout') { workout(); afterLife(); }
  else if (act === 'flute') { playFlute(); }
  else if (act === 'skill') { spendSkill(arg); renderPanel(); }
  else if (act === 'delve') { enterDelve(); renderPanel(); }
  else if (act === 'trial') { if (RT.delve && RT.delve.active) { exitDelve(true); } else { enterDelve(true); } renderPanel(); }
  else if (act === 'ascend') {
    if (RT.ascArm && RT.time - RT.ascArm < 3) { RT.ascArm = 0; ascendNow(); }
    else { RT.ascArm = RT.time; toast('ASCEND? Level, gold and gear reset - world, buildings, pets and Echoes stay. Tap ASCEND again within 3s to ring the bell!', 'bad'); }
    renderPanel();
  }
  else if (act === 'relic') { buyRelic(arg); renderPanel(); }
  else if (act === 'streak') { claimStreak(); renderPanel(); }
  else if (act === 'huntClaim') { claimHunt(); renderPanel(); }
  else if (act === 'rush') { rushStart(); renderPanel(); }
  else if (act === 'brew') { brewTonic(arg); renderPanel(); }
  else if (act === 'crateM') { crateTransfer('m'); renderPanel(); }
  else if (act === 'crateP') { crateTransfer('p'); renderPanel(); }
  else if (act === 'crateW') { crateTransfer('w'); renderPanel(); }
  else if (act === 'jobClaim') { claimJob(parseInt(arg, 10)); renderPanel(); }
  else if (act === 'buyMerchant') { buyMerchant(parseInt(arg, 10)); renderPanel(); updateHud(true); }
  else if (act === 'readPage') { readTidePage(); renderPanel(); }
  else if (act === 'daily') { claimDaily(); afterLife(); }
  else if (act === 'bounty') { claimBounty(); afterLife(); }
  else if (act === 'homeCharm') { useHomeCharm(); renderPanel(); save(); }
  else if (act === 'emote') { doEmote(); }
  else if (act === 'photo') { togglePhotoMode(); closePanel(); }
  else if (act === 'petMode') {
    const modes = ['follow', 'stay', 'guard'];
    S.petMode = modes[((modes.indexOf(S.petMode || 'follow') + 1) % 3 + 3) % 3];
    if (RT.pets) for (const p of RT.pets) { p.ax = p.x; p.ay = p.y; }
    toast('Pet mode: ' + S.petMode.toUpperCase() + (S.petMode === 'follow' ? ' - pets follow you' : S.petMode === 'stay' ? ' - pets stay put here' : ' - pets guard this spot'));
    afterLife();
  }
  else if (act === 'petName') {
    if (RT.pets && RT.pets.length) { RT.pets[0].name = PET_NAMES[Math.floor(Math.random() * PET_NAMES.length)]; toast('Your pet is now ' + RT.pets[0].name + '!', 'good'); }
    afterLife();
  }
  else if (act === 'enchant') { enchantItem(arg); afterLife(); }
  else if (act === 'brew') { brewItem(arg); afterLife(); }
  else if (act === 'readBook') { readBook(); afterLife(); }
  else if (act === 'useMap') { useTreasureMap(); afterLife(); }
  else if (act === 'buyShop') { buyShop(arg); afterLife(); }
  else if (act === 'gift') { giftNPC(arg); afterLife(); }
  else if (act === 'eatMeal') { eatMeal(); afterLife(); }
  else if (act === 'drink') { if (!didDrink()) toast('Waterskin empty - refill at a pond or camp', 'bad'); updateHud(true); save(); }
  else if (act === 'refill') { refillWaterskin(); updateHud(true); save(); }
  else if (act === 'travelDim') { if (travelToDimension(arg)) { closePanel(); updateHud(true); } }
  else if (act === 'playStory') { closePanel(); setTimeout(function () { playStory(arg, true); }, 80); }
  else if (act === 'summonBoss') {
    summonBossPaid();
    renderPanel(); updateHud(true);
  }
}

/* ---------------- input ---------------- */
function bindHold(el, onDown, onUp) {
  const start = (e) => { e.preventDefault(); initAudio(); onDown && onDown(e); el.classList.add('held'); };
  const end = (e) => { if (e) e.preventDefault(); onUp && onUp(); el.classList.remove('held'); };
  el.addEventListener('pointerdown', start);
  el.addEventListener('pointerup', end);
  el.addEventListener('pointercancel', end);
  el.addEventListener('pointerleave', end);
  el.addEventListener('contextmenu', (e) => e.preventDefault());
}
/* ---------------- tool bar (sword / pick / hand) ---------------- */
function blockDisplayName(t) { return String(t).replace(/([a-z])([A-Z])/g, '$1 $2').toUpperCase(); }
function updateToolUI() {
  const mode = currentTool();
  const map = { sword: ['toolSwordBtn', 'sword', 'FIGHT'], pick: ['toolPickBtn', 'pick', 'MINE'], hand: ['toolHandBtn', 'hammer', 'BUILD'], hoe: ['toolHoeBtn', 'hoe', 'HOE'] };
  for (const m in map) { const b = $id(map[m][0]); if (b) b.classList.toggle('active', m === mode); }
  const ic = $id('actionIcon'), lb = $id('actionLbl');
  if (ic) { try { const u = PixelSprites.url(map[mode][1]); if (u) ic.style.backgroundImage = 'url(' + u + ')'; } catch (e) {} }
  if (lb) lb.textContent = map[mode][2];
  const chip = $id('blockChipLbl');
  if (chip) chip.textContent = blockDisplayName(S.selBlock || 'blockWood') + ' x' + ((S.stock && S.stock[S.selBlock]) || 0);
}
function setToolMode(m, quiet) {
  if (m === 'hoe' && !(S.owned && S.owned.hoe)) {
    if (!quiet) toast('You need a HOE first - craft one in the LIFE tab (wood + stone + iron)', 'bad');
    updateToolUI();
    return;
  }
  S.toolMode = (m === 'pick' || m === 'hand' || m === 'hoe') ? m : 'sword';
  updateToolUI();
  if (!quiet) {
    sfx('pickup');
    toast(S.toolMode === 'sword' ? 'SWORD tool - hold the big button to FIGHT (it cannot mine)' : (S.toolMode === 'pick' ? 'PICK tool - hold the big button to MINE (it cannot fight)' : (S.toolMode === 'hoe' ? 'HOE tool - hold the big button by a crop to TILL it: +30% growth, +1 harvest!' : 'HAND tool - hold the big button to BUILD, interact, or WATER dry crops with your watering can.')), 'good');
  }
  save();
}
function cycleTool() {
  const order = ['sword', 'pick', 'hand', 'hoe'];
  let nx = order[(order.indexOf(currentTool()) + 1) % 4];
  if (nx === 'hoe' && !(S.owned && S.owned.hoe)) nx = 'sword';
  setToolMode(nx);
}
function cycleBlock() {
  const types = BLOCK_TYPES.concat(['wall', 'floor', 'fence', 'torch', 'lamp', 'campfire', 'tent', 'table', 'bench', 'barrel', 'flower', 'scarecrow', 'house', 'barn', 'windmill', 'market', 'tower', 'sign', 'sprinkler', 'beehive', 'crate', 'warppad', 'cauldron', 'totem']);
  const have = types.filter(function (t) { return S.stock && S.stock[t] > 0; });
  if (!have.length) { toast('No blocks or structures in stock - forge or craft some first (FORGE tab)', 'bad'); return; }
  let i = have.indexOf(S.selBlock);
  i = ((i < 0 ? -1 : i) + 1) % have.length;
  S.selBlock = have[i];
  updateToolUI();
  sfx('pickup');
  toast('Selected: ' + blockDisplayName(S.selBlock) + ' x' + S.stock[S.selBlock] + ' (HAND tool places it)', 'good');
  save();
}
/* ---------------- full world map ---------------- */
const MAP_VIEWS = [7200, 3600, 1800];
function mapHexMix(a, b, t) {
  const pa = [parseInt(a.slice(1, 3), 16), parseInt(a.slice(3, 5), 16), parseInt(a.slice(5, 7), 16)];
  const pb = [parseInt(b.slice(1, 3), 16), parseInt(b.slice(3, 5), 16), parseInt(b.slice(5, 7), 16)];
  return 'rgb(' + pa.map(function (v, i) { return Math.round(v + (pb[i] - v) * t); }).join(',') + ')';
}
function openBigMap() {
  if (!RT.started || RT.mapOpen) return;
  initAudio();
  RT.mapOpen = true;
  RT.mapCX = S.x; RT.mapCY = S.y;
  if (RT.mapZoomIdx == null) RT.mapZoomIdx = 1;
  const el = $id('bigMap'); if (el) el.classList.remove('hidden');
  drawBigMap();
  sfx('pickup');
}
function closeBigMap() {
  RT.mapOpen = false;
  const el = $id('bigMap'); if (el) el.classList.add('hidden');
}
function toggleBigMap() { if (RT.mapOpen) closeBigMap(); else openBigMap(); }
function drawBigMap() {
  const cv = $id('mapCanvas'); if (!cv) return;
  const ctx = cv.getContext('2d');
  const Wd = cv.width, Hd = cv.height;
  const viewW = MAP_VIEWS[RT.mapZoomIdx || 0] || 3600;
  const viewH = viewW * Hd / Wd;
  const cols = 200, step = viewW / cols, rows = Math.ceil(viewH / step), cellPx = Wd / cols;
  const dk = curDimKey();
  const seen = S.seenChunks || {};
  ctx.fillStyle = '#0d1526'; ctx.fillRect(0, 0, Wd, Hd);
  // sample the terrain (warped biomes = the same organic borders as the world itself)
  const grid = [];
  for (let gy = 0; gy < rows; gy++) {
    grid.push([]);
    for (let gx = 0; gx < cols; gx++) {
      const wx = RT.mapCX - viewW / 2 + (gx + 0.5) * step;
      const wy = RT.mapCY - viewH / 2 + (gy + 0.5) * step;
      const explored = !!seen[dk + ':' + Math.floor(wx / CHUNK) + ',' + Math.floor(wy / CHUNK)];
      grid[gy].push({ wx: wx, wy: wy, b: explored ? biomeAtTile(wx, wy) : null });
    }
  }
  const cellW = function (gx, gy) { return (gx >= 0 && gy >= 0 && gx < cols && gy < rows && grid[gy][gx].b) ? !!grid[gy][gx].b.water : false; };
  for (let gy = 0; gy < rows; gy++) for (let gx = 0; gx < cols; gx++) {
    const c = grid[gy][gx];
    let col;
    if (!c.b) col = ((Math.floor(c.wx / CHUNK) + Math.floor(c.wy / CHUNK)) % 2 === 0) ? '#0d1526' : '#0a1120';
    else if (c.b.water) {
      const deep = cellW(gx - 2, gy) && cellW(gx + 2, gy) && cellW(gx, gy - 2) && cellW(gx, gy + 2);
      const shore = cellW(gx - 1, gy) || cellW(gx + 1, gy) || cellW(gx, gy - 1) || cellW(gx, gy + 1);
      col = deep ? mapHexMix(c.b.ground, '#082c54', 0.45) : shore ? mapHexMix(c.b.ground, '#8fe3ff', 0.32) : c.b.ground;
    } else {
      const shore = cellW(gx - 1, gy) || cellW(gx + 1, gy) || cellW(gx, gy - 1) || cellW(gx, gy + 1);
      col = shore ? mapHexMix(c.b.ground, '#d9c27a', 0.5) : c.b.ground;
    }
    ctx.fillStyle = col;
    ctx.fillRect(gx * cellPx, gy * cellPx, cellPx + 1, cellPx + 1);
  }
  const toM = function (x, y) { return [Wd / 2 + (x - RT.mapCX) / viewW * Wd, Hd / 2 + (y - RT.mapCY) / viewH * Hd]; };
  const inView = function (x, y, m) { const p = toM(x, y); return p[0] > -m && p[0] < Wd + m && p[1] > -m && p[1] < Hd + m; };
  const label = function (txt, x, y, color) {
    ctx.font = 'bold 11px monospace'; ctx.textAlign = 'center';
    ctx.strokeStyle = 'rgba(5,7,15,.92)'; ctx.lineWidth = 3;
    ctx.strokeText(txt, x, y);
    ctx.fillStyle = color || '#ffffff'; ctx.fillText(txt, x, y);
  };
  // camp
  if (inView(0, 60, 50)) {
    const p = toM(0, 60);
    try { PixelSprites.draw(ctx, 'tent', p[0], p[1], 32, 25, null, false); } catch (e) {}
    label('CAMP', p[0], p[1] + 24, '#ffe9b0');
  }
  // your buildings + warp pads
  for (const st of (S.structures || [])) {
    if ((st.dim || 'overworld') !== dk) continue;
    if (!inView(st.x, st.y, 12)) continue;
    const p = toM(st.x, st.y);
    let col = 'rgba(255,255,255,.85)', sz = 5;
    if (st.type === 'warppad') { col = '#22d3ee'; sz = 8; }
    else if (st.type === 'bellshrine') { col = '#f2b234'; sz = 9; }
    else if (['house', 'barn', 'tower', 'windmill', 'market'].indexOf(st.type) >= 0) { col = '#ffd94d'; sz = 9; }
    ctx.fillStyle = col;
    ctx.fillRect(p[0] - sz / 2, p[1] - sz / 2, sz, sz);
  }
  // buried treasure
  if (S.treasure && inView(S.treasure.x, S.treasure.y, 16)) {
    const p = toM(S.treasure.x, S.treasure.y);
    ctx.strokeStyle = '#ffd94d'; ctx.lineWidth = 3;
    ctx.beginPath(); ctx.moveTo(p[0] - 6, p[1] - 6); ctx.lineTo(p[0] + 6, p[1] + 6); ctx.moveTo(p[0] + 6, p[1] - 6); ctx.lineTo(p[0] - 6, p[1] + 6); ctx.stroke();
  }
  // boss
  if (RT.boss && !RT.boss.dead && inView(RT.boss.x, RT.boss.y, 60)) {
    const p = toM(RT.boss.x, RT.boss.y);
    try {
      const bs = PixelSprites.BOSS_SPRITES[RT.boss.sprIdx != null ? RT.boss.sprIdx : (RT.boss.bossNum % PixelSprites.BOSS_SPRITES.length)];
      PixelSprites.draw(ctx, bs.s, p[0], p[1], 30, 30, RT.boss.pal || bs.pal, false);
    } catch (e) { ctx.fillStyle = '#ef4444'; ctx.beginPath(); ctx.arc(p[0], p[1], 8, 0, 7); ctx.fill(); }
    label('BOSS #' + (RT.boss.bossNum || '?'), p[0], p[1] + 26, '#fca5a5');
  }
  // you
  const pp = toM(S.x, S.y);
  if (pp[0] > -20 && pp[0] < Wd + 20 && pp[1] > -20 && pp[1] < Hd + 20) {
    ctx.strokeStyle = 'rgba(255,217,77,.55)'; ctx.lineWidth = 2;
    ctx.beginPath(); ctx.arc(pp[0], pp[1], 13 + 2 * Math.sin(Date.now() / 300), 0, 7); ctx.stroke();
    ctx.save();
    ctx.translate(pp[0], pp[1]); ctx.rotate(S.face + Math.PI / 2);
    ctx.fillStyle = '#ffd94d'; ctx.strokeStyle = '#05070f'; ctx.lineWidth = 2;
    ctx.beginPath(); ctx.moveTo(0, -11); ctx.lineTo(7, 7); ctx.lineTo(0, 3); ctx.lineTo(-7, 7); ctx.closePath();
    ctx.fill(); ctx.stroke();
    ctx.restore();
  }
  label('N ↑', Wd - 26, 22, '#9fd8ff');
  const tt = $id('bigMapTitle'), ti = $id('bigMapInfo');
  if (tt) tt.textContent = (dimOf() ? dimOf().name : 'WORLD MAP');
  if (ti) ti.textContent = 'DEPTH ' + depthAt(RT.mapCX, RT.mapCY) + ' · ' + biomeAtTile(RT.mapCX, RT.mapCY).name + ' · ' + viewW + 'm ACROSS';
}
function wireBigMap() {
  const mb = $id('mapBtn'); if (mb) mb.addEventListener('click', () => { initAudio(); toggleBigMap(); });
  const cl = $id('mapCloseBtn'); if (cl) cl.addEventListener('click', () => closeBigMap());
  const zi = $id('mapZoomInBtn'); if (zi) zi.addEventListener('click', () => { RT.mapZoomIdx = clamp((RT.mapZoomIdx || 1) + 1, 0, 2); drawBigMap(); });
  const zo = $id('mapZoomOutBtn'); if (zo) zo.addEventListener('click', () => { RT.mapZoomIdx = clamp((RT.mapZoomIdx || 1) - 1, 0, 2); drawBigMap(); });
  const fo = $id('mapFollowBtn'); if (fo) fo.addEventListener('click', () => { RT.mapCX = S.x; RT.mapCY = S.y; drawBigMap(); });
  const ca = $id('mapCampBtn'); if (ca) ca.addEventListener('click', () => { RT.mapCX = 0; RT.mapCY = 60; drawBigMap(); });
  const cv = $id('mapCanvas');
  if (cv) {
    let drag = null, pending = false;
    const redrawSoon = () => { if (pending) return; pending = true; setTimeout(() => { pending = false; if (RT.mapOpen) drawBigMap(); }, 90); };
    cv.addEventListener('pointerdown', (e) => { drag = { x: e.clientX, y: e.clientY, cx: RT.mapCX, cy: RT.mapCY }; try { cv.setPointerCapture(e.pointerId); } catch (err) {} });
    cv.addEventListener('pointermove', (e) => {
      if (!drag) return;
      const viewW = MAP_VIEWS[RT.mapZoomIdx || 0] || 3600, viewH = viewW * cv.height / cv.width;
      const r = cv.getBoundingClientRect();
      RT.mapCX = drag.cx - (e.clientX - drag.x) * (viewW / r.width);
      RT.mapCY = drag.cy - (e.clientY - drag.y) * (viewH / r.height);
      redrawSoon();
    });
    const endDrag = () => { drag = null; };
    cv.addEventListener('pointerup', endDrag);
    cv.addEventListener('pointercancel', endDrag);
  }
}
function setupInput() {
  // joystick
  const zone = $id('joyZone'), nub = $id('joyNub'), base = $id('joyBase');
  let joyId = null;
  const joyCenter = () => { const r = base.getBoundingClientRect(); return [r.left + r.width / 2, r.top + r.height / 2, r.width / 2]; };
  const setNub = (dx, dy) => { nub.style.transform = 'translate(calc(-50% + ' + dx + 'px), calc(-50% + ' + dy + 'px))'; };
  zone.addEventListener('pointerdown', (e) => {
    e.preventDefault(); initAudio();
    joyId = e.pointerId;
    try { zone.setPointerCapture(e.pointerId); } catch (err) {}
    RT.joyActive = true;
    moveJoy(e);
  });
  const moveJoy = (e) => {
    if (e.pointerId !== joyId) return;
    const [cx, cy, rad] = joyCenter();
    let dx = e.clientX - cx, dy = e.clientY - cy;
    const d = Math.hypot(dx, dy), max = rad - 8;
    if (d > max) { dx = dx / d * max; dy = dy / d * max; }
    setNub(dx, dy);
    RT.joyVec.x = dx / max; RT.joyVec.y = dy / max;
  };
  const endJoy = (e) => {
    if (e.pointerId !== joyId) return;
    joyId = null; RT.joyActive = false;
    RT.joyVec.x = 0; RT.joyVec.y = 0;
    setNub(0, 0);
  };
  zone.addEventListener('pointermove', moveJoy);
  zone.addEventListener('pointerup', endJoy);
  zone.addEventListener('pointercancel', endJoy);

  // tap/click anywhere on the world: mine, fight, or walk to that point
  const cv = $id('gameCanvas');
  if (cv) cv.addEventListener('pointerdown', (e) => {
    if (!RT.started || RT.panelOpen || RT.cutsceneOpen || RT.settingsOpen) return;
    initAudio();
    const r = cv.getBoundingClientRect();
    const wx = (e.clientX - r.left) - W / 2 + RT.camX;
    const wy = (e.clientY - r.top) - H / 2 + RT.camY;
    setTapTargetFromPoint(wx, wy);
  });
  bindHold($id('actionBtn'), () => { RT.actionHeld = true; RT.pressId = (RT.pressId || 0) + 1; }, () => { RT.actionHeld = false; });
  bindHold($id('dashBtn'), () => { tryDash(); });
  bindHold($id('potionBtn'), () => {
    if (S.hp < P.maxHp * 0.5 && S.potions > 0) usePotion();
    else if ((S.hunger == null ? 100 : S.hunger) < 62 && (S.meals || 0) > 0) eatMeal();
    else if ((S.hunger == null ? 100 : S.hunger) < 45 && S.food > 0) useFood();
    else if ((S.thirst == null ? 100 : S.thirst) < 50 && didDrink()) {}
    else if (S.potions > 0) usePotion();
    else if (S.food > 0) useFood();
    else toast('Nothing to eat or drink! Get food, meals or a waterskin', 'bad');
    updateHud(true); refreshBadges(); save();
  });
  bindHold($id('petBtn'), () => { tryTame(); updateHud(true); save(); });
  $id('toolSwordBtn').addEventListener('click', () => { initAudio(); setToolMode('sword'); });
  $id('toolPickBtn').addEventListener('click', () => { initAudio(); setToolMode('pick'); });
  $id('toolHandBtn').addEventListener('click', () => { initAudio(); setToolMode('hand'); });
  const thb = $id('toolHoeBtn'); if (thb) thb.addEventListener('click', () => { initAudio(); setToolMode('hoe'); });
  $id('blockChip').addEventListener('click', () => { initAudio(); cycleBlock(); });
  $id('guideBtn').addEventListener('click', () => { initAudio(); sfx('pickup'); openPanel('quest'); });
  const hsb = $id('hudSettingsBtn'); if (hsb) hsb.addEventListener('click', () => { initAudio(); openSettings(); });
  const photob = $id('photoBtn'); if (photob) photob.addEventListener('click', () => { initAudio(); togglePhotoMode(); });
  wireBigMap();
  const mmEl = $id('minimap');
  if (mmEl) mmEl.addEventListener('click', () => {
    const ranges = [2600, 1200, 4500];
    const cur = RT.mmRange || 2600;
    RT.mmRange = ranges[(ranges.indexOf(cur) + 1) % ranges.length];
    toast('Minimap range: ' + RT.mmRange + 'm');
    sfx('pickup');
  });

  $id('autoBtn').addEventListener('click', () => {
    initAudio();
    S.auto = !S.auto;
    syncAutoBtn();
    toast(S.auto ? '🤖 AUTO combat/mining ON' : '🎮 AUTO OFF — hold ⚔️ yourself', S.auto ? 'good' : '');
    save();
  });
  $id('soundBtn').addEventListener('click', () => {
    initAudio();
    SETTINGS.sound = !SETTINGS.sound;
    S.muted = !SETTINGS.sound;
    saveSettings();
    PixelSprites.setBtnIcon('soundBtn', S.muted ? 'speakerOff' : 'speaker');
    if (!S.muted) sfx('pickup');
    save();
  });
  $id('pauseBtn').addEventListener('click', () => {
    initAudio();
    RT.paused = !RT.paused;
    PixelSprites.setBtnIcon('pauseBtn', RT.paused ? 'play' : 'pause');
    toast(RT.paused ? '⏸️ Paused' : '▶️ Resumed');
    save();
  });
  // menu buttons
  const tabBtns = { tabBagBtn: 'bag', tabForgeBtn: 'forge', tabQuestBtn: 'quest', tabBossBtn: 'boss', tabBuildBtn: 'life' };
  for (const [id, tab] of Object.entries(tabBtns)) {
    $id(id).addEventListener('click', () => { initAudio(); sfx('pickup'); openPanel(tab); });
  }
  $id('panelClose').addEventListener('click', () => { closePanel(); });
  document.querySelectorAll('.ptab').forEach(t => t.addEventListener('click', () => { initAudio(); RT.panelTab = t.dataset.tab; renderPanel(); sfx('pickup'); }));
  $id('panelBody').addEventListener('click', (e) => {
    const b = e.target.closest('[data-act]');
    if (b) panelAction(b.dataset.act, b.dataset.arg);
  });
  // keyboard
  window.addEventListener('keydown', (e) => {
    const k = e.key.toLowerCase();
    if (['arrowup', 'arrowdown', 'arrowleft', 'arrowright', ' '].includes(k)) e.preventDefault();
    RT.keys.add(k);
    if (k === ' ' && !e.repeat) { RT.actionHeld = true; RT.pressId = (RT.pressId || 0) + 1; }
    if (k === 'shift') tryDash();
    if (k === 'q') { if (S.potions > 0) usePotion(); else useFood(); updateHud(true); }
    if (k === 'escape') { if (RT.mapOpen) closeBigMap(); else if (RT.cutsceneOpen) skipCutscene(); else if (RT.settingsOpen) closeSettings(); else if (RT.panelOpen) closePanel(); }
    if (k === '1') setToolMode('sword', true);
    if (k === '2') setToolMode('pick', true);
    if (k === '3') setToolMode('hand', true);
    if (k === '4') setToolMode('hoe', true);
    if (k === 'p') togglePhotoMode();
    if (k === 'tab') { e.preventDefault(); cycleTool(); }
    if (k === 'm' && !e.repeat) toggleBigMap();
  });
  window.addEventListener('keyup', (e) => {
    const k = e.key.toLowerCase();
    RT.keys.delete(k);
    if (k === ' ') RT.actionHeld = false;
  });
  window.addEventListener('blur', () => { RT.keys.clear(); RT.actionHeld = false; save(); });
  document.addEventListener('visibilitychange', () => { if (document.hidden) save(); });
  window.addEventListener('beforeunload', () => save());
  // prevent scroll/pull-refresh gestures on the game area
  document.addEventListener('touchmove', (e) => { if (RT.started) e.preventDefault(); }, { passive: false });
}
function syncAutoBtn() {
  const b = $id('autoBtn');
  b.classList.toggle('on', !!S.auto);
  b.innerHTML = S.auto ? 'AUTO<br>ON' : 'AUTO<br>OFF';
  $id('actionBtn').classList.toggle('autoOn', !!S.auto);
}

/* ---------------- story + cutscenes ---------------- */
const STORY_SCENES = [
  { id: 'intro', title: 'THE HERO WHO WOKE UP', panels: [
    { sp: 'THE REALM', spr: 'player', text: 'There is no edge to this world. There is no last boss. There is only farther.' },
    { sp: 'WREN', who: 'keeper', text: 'Easy now. You washed up at Camp like every hero before you - no memory, no name worth keeping, just a sword that somehow fits your hand.' },
    { sp: 'MIRA', who: 'merchant', text: 'I sell ropes, hero. Gold becomes gear, gear becomes deeper ore, deeper ore becomes more gold. That is the whole honest bargain.' },
    { sp: 'TILLER', who: 'farmer', text: 'And when you are tired of fighting, grow something. The realm feeds whoever slows down enough to plant a seed.' },
    { sp: 'WREN', who: 'keeper', text: 'One hundred and fifty bosses walk the deep places, numbered by the realm itself, from Zarathok to the very last name. Reach the last of them and the realm will finally say your name out loud.' },
    { sp: 'HERO', spr: 'player', text: 'Then I walk until it does.' },
    { sp: 'WREN', who: 'keeper', text: 'Before you walk - choose what this story will be ABOUT. The realm is listening, and it remembers choices.', choices: [
      { label: 'I WILL FIGHT FOR EVERY NAME', set: { path: 'warrior' }, log: 'You chose the path of the warrior.', reply: [
        { sp: 'WREN', who: 'keeper', text: 'Then let the bosses fear your footsteps. The realm loves a fighter - I can see it already sharpening its teeth.' },
      ] },
      { label: 'I WILL BUILD AND GROW A KINGDOM', set: { path: 'builder' }, log: 'You chose the path of the builder.', reply: [
        { sp: 'TILLER', who: 'farmer', text: 'A kingdom! Then plant deep and build tall - I will save you the best seeds, future founder.' },
      ] },
      { label: 'I WILL SAIL THE COLD SEAS', set: { path: 'sailor' }, log: 'You chose the path of the sailor.', reply: [
        { sp: 'MIRA', who: 'merchant', text: 'A sailor! Then mind the middle of the big water, hero - cold, dark, and full of golden fish. The deep seas remember their sailors.' },
      ] },
    ] },
  ] },
  { id: 'depth2', title: 'PAST THE GREEN', panels: [
    { sp: 'MIRA', who: 'merchant', text: 'Depth 2 already. See the new colours in the ore? Every depth the realm digs its teeth a little deeper - and so do the prices I can pay.' },
    { sp: 'WREN', who: 'keeper', text: 'The blue water out there is honest water now. Swim it, drink from it, fish it. Nothing that lives on land nests in it - and nothing grows in it either.' },
    { sp: 'HERO', spr: 'player', text: 'The realm gets stranger the farther I walk.' },
    { sp: 'MIRA', who: 'merchant', text: 'It always has, hero. It always will. That is the game.' },
  ] },
  { id: 'boss1', title: 'THE FIRST NAME FALLS', panels: [
    { sp: 'HERO', spr: 'player', text: 'Zarathok. The first name on the list. You walked like a mountain and fell like one.' },
    { sp: 'WREN', who: 'keeper', text: 'One hundred forty-nine names remain, hero. But before you walk on - what do you do with a fallen name? The realm offers you two ways to remember this fight.', choices: [
      { label: 'SPARE ITS SPIRIT - LET IT DRIFT FREE', set: { spared1: true }, log: 'You spared the spirit of the first boss.', gems: 2, reply: [
        { sp: 'THE REALM', spr: 'player', text: 'MERCY. A RARE CURRENCY HERE. THE FALLEN NAME DRIFTS UP AND WHISPERS YOURS TO THE SKY. (+2 GEMS)' },
        { sp: 'WREN', who: 'keeper', text: 'You will be surprised where mercy shows up again, hero. It has a long memory in this realm.' },
      ] },
      { label: 'TAKE ITS CROWN - CLAIM THE SPOILS', set: { crown1: true }, log: 'You took the crown of the first boss.', gold: 250, reply: [
        { sp: 'MIRA', who: 'merchant', text: 'Now THAT is a trophy. I will buy the story rights. Spend it well - gear is just courage you can carry. (+250 GOLD)' },
      ] },
    ] },
    { sp: 'MIRA', who: 'merchant', text: 'And the realm paid for that fight in full. Spend it well - gear is just courage you can carry.' },
  ] },
  { id: 'tame', title: 'A FRIEND AMONG THE WILD', panels: [
    { sp: 'WREN', who: 'keeper', text: 'Look at that. It chose you back. A pet is a friend who never leaves - except to chase butterflies.' },
    { sp: 'HERO', spr: 'player', text: 'Then we walk together. Farther is less lonely with you beside me.' },
    { sp: 'TILLER', who: 'farmer', text: 'Feed it well and it will feed your heart. That is farming too, in a way.' },
  ] },
  { id: 'boss10', title: 'THE GRAND GATE', panels: [
    { sp: 'HERO', spr: 'player', text: 'Every tenth boss is Grand. Bigger. Prouder. And now quieter, like the rest.' },
    { sp: 'MIRA', who: 'merchant', text: 'Ten names down. My shop has never been busier - heroes who beat Grand bosses spend gold like weather.' },
    { sp: 'WREN', who: 'keeper', text: 'Halfway marks are not in this realm, hero. There is only the count, and the walking. Keep walking.' },
  ] },
  { id: 'depth5', title: 'THE DEEP REMEMBERS', panels: [
    { sp: 'TILLER', who: 'farmer', text: 'Depth 5. Even the ground forgets what it used to be out here. I have seen plains wearing the colours of the void.' },
    { sp: 'WREN', who: 'keeper', text: 'Every biome was once every other biome. The realm shuffles its memories - and its bosses shuffle with them.' },
    { sp: 'HERO', spr: 'player', text: 'Then nobody here gets to stay the same. Not even the world.' },
  ] },
  { id: 'boss25', title: 'THE LONG COUNT', panels: [
    { sp: 'HERO', spr: 'player', text: 'Twenty-five names down. The realm stretches on - one hundred and twenty-five to go, if the count is honest.' },
    { sp: 'MIRA', who: 'merchant', text: 'Do you know what a long road looks like, hero? It looks like this campfire. Warm. Small. Yours.' },
    { sp: 'WREN', who: 'keeper', text: 'Rest when you must. The bosses are patient. The Last Bell can wait for yours a little longer.', cond: function (f) { return !f.spared1; } },
    { sp: 'WREN', who: 'keeper', text: 'Rest when you must. That spared spirit of Zarathok still drifts somewhere above us. Mercy travels far in this realm.', cond: function (f) { return !!f.spared1; } },
  ] },
  { id: 'finale', title: 'THE LAST NAME', panels: [
    { sp: 'HERO', spr: 'player', text: 'One hundred and fifty names. The last name on the list that nobody was meant to finish.' },
    { sp: 'BOSS #150', boss: 150, text: 'LITTLE WALKER. I HAVE EATEN KINGS, SAILORS, FARMERS AND ONE VERY CONFUSED GOD. WHAT NAME WILL YOU GIVE ME?' },
    { sp: 'HERO', spr: 'player', text: 'None you can keep. This one is mine - and I chose how to walk here.' },
    { sp: 'WREN', who: 'keeper', text: 'Warrior, builder, sailor - whatever you chose at the campfire, hero, the realm remembers the ROAD, not just the ending.', cond: function (f) { return f.path === 'warrior'; } },
    { sp: 'WREN', who: 'keeper', text: 'You chose to build and grow at that first campfire - and look what grew. The realm remembers the ROAD, not just the ending.', cond: function (f) { return f.path === 'builder'; } },
    { sp: 'WREN', who: 'keeper', text: 'You chose the cold seas at that first campfire, and swam to the freezing middle where the golden fish hide. The realm remembers the ROAD, not just the ending.', cond: function (f) { return f.path === 'sailor'; } },
    { sp: 'WREN', who: 'keeper', text: 'Every name from Zarathok to this last one, answered your way. The realm is holding its breath.', cond: function (f) { return !f.path; } },
    { sp: 'THE REALM', spr: 'player', text: 'CHAMPION. THE STORY DOES NOT END HERE - BUT FROM NOW ON, YOU ARE THE ONE TELLING IT.' },
  ] },
  { id: 'realmplus', title: 'REALM+', panels: [
    { sp: 'WREN', who: 'keeper', text: 'New realm, same hero. The bosses start their count again from Zarathok - but the world remembers your strength and pushes back harder.' },
    { sp: 'MIRA', who: 'merchant', text: 'Same shop, same prices, braver discounts. Your gear came with you. Your gold came with you. Only the danger got promoted.' },
    { sp: 'HERO', spr: 'player', text: 'Then let the count start again. I know how this story walks.' },
  ] },
  { id: 'deepsea', title: 'THE COLD MIDDLE', panels: [
    { sp: 'WREN', who: 'keeper', text: 'You swam to the middle of the deep water. Feel that? The sea goes cold out there - and the fish go GOLD.' },
    { sp: 'MIRA', who: 'merchant', text: 'Deep-sea fish pay triple, hero. Freeze a little, earn a lot. That is the honest sailor bargain.' },
    { sp: 'HERO', spr: 'player', text: 'Then the cold middle is exactly where I hunt.' },
  ] },
  { id: 'kingdom', title: 'FOUNDER', panels: [
    { sp: 'TILLER', who: 'farmer', text: 'Look at this place! Houses, a barn, a windmill - this is not a camp anymore. This is a settlement with your name on it.' },
    { sp: 'WREN', who: 'keeper', text: 'A kingdom grows the same way a story does: one choice, one building, one harvest at a time. Keep founding, hero.' },
    { sp: 'HERO', spr: 'player', text: 'Then let us raise a capital the realm cannot ignore.' },
  ] },
  { id: 'dimensions', title: 'THROUGH THE RIFT', panels: [
    { sp: 'WREN', who: 'keeper', text: 'New dimensions! The Deep below, the Skyward Reaches above the clouds, and the Umbral Void beyond the dark. Same hero, stranger skies.' },
    { sp: 'MIRA', who: 'merchant', text: 'Each dimension keeps its own buildings and farms - your overworld base is safe at home. Travel from the LIFE tab DIMENSIONS card.' },
    { sp: 'HERO', spr: 'player', text: 'Three more worlds to walk. The realm was holding out on me.' },
  ] },
  { id: 'boss50go', title: 'THE LAST BELL DOES NOT RING YET', panels: [
    { sp: 'HERO', spr: 'player', text: 'Duskmaul. Devourer of Names. Fifty down... and the list keeps going. One hundred more names wait beyond him.' },
    { sp: 'WREN', who: 'keeper', text: 'The old stories ended here. This one does not. The roster runs to 150 now - and the Last Bell still has not rung.' },
    { sp: 'MIRA', who: 'merchant', text: 'One hundred more bosses to sell tickets for. Hero, you are a gold mine with legs.' },
  ] },
  { id: 'boss75', title: 'HALFWAY TO THE LAST BELL', panels: [
    { sp: 'HERO', spr: 'player', text: 'Seventy-five names. Half of the long count, all of the road behind me, and still the realm stretches on.' },
    { sp: 'WREN', who: 'keeper', text: 'Halfway, hero. Even the realm is impressed. It has started telling OTHER heroes about you.', cond: function (f) { return !f.spared1 && !f.crown1; } },
    { sp: 'WREN', who: 'keeper', text: 'Halfway, hero. That spared spirit still follows you, quietly proud. The realm tells other heroes about mercy now.', cond: function (f) { return !!f.spared1; } },
    { sp: 'WREN', who: 'keeper', text: 'Halfway, hero. The crown of the first boss sits in your bag and the realm still respects the shine of it.', cond: function (f) { return !!f.crown1; } },
  ] },
];
const STORY_BY_ID = {};
STORY_SCENES.forEach(function (sc) { STORY_BY_ID[sc.id] = sc; });
function seenStory(id) { return !!((S.storySeen || []).indexOf(id) >= 0); }
function markStorySeen(id) {
  S.storySeen = S.storySeen || [];
  if (S.storySeen.indexOf(id) < 0) S.storySeen.push(id);
  S.storyLog = S.storyLog || [];
  const sc = STORY_BY_ID[id];
  if (sc && S.storyLog.indexOf(sc.title) < 0) S.storyLog.push(sc.title);
}
function storyPortraitUrl(panel) {
  try {
    if (panel.boss) { const rr = bossRosterFor(panel.boss); const bs = PixelSprites.BOSS_SPRITES[rr.sprIdx]; return PixelSprites.url(bs.s, rr.pal); }
    if (panel.spr) return PixelSprites.url(panel.spr, panel.pal || null);
    if (panel.who) { const npc = NPCS.find(function (n) { return n.id === panel.who; }); if (npc) return PixelSprites.url('humanoid', npc.pal); }
  } catch (e) {}
  return PixelSprites.url('player');
}
function effectivePanels(panels) {
  const f = (S && S.storyFlags) || {};
  return (panels || []).filter(function (p) { try { return !p.cond || p.cond(f); } catch (e) { return true; } });
}
function playStory(id, replay, onDone) {
  const sc = STORY_BY_ID[id];
  if (!sc) return false;
  if (!replay && seenStory(id)) return false;
  if (RT.cutsceneOpen) return false;
  const ov = $id('cutscene');
  if (!ov) return false;
  const panels = effectivePanels(sc.panels);
  if (!panels.length) return false;
  RT.cutscene = { id: id, idx: 0, chars: 0, replay: !!replay, onDone: onDone || null, panels: panels, chosen: false };
  RT.cutsceneOpen = true;
  ov.classList.remove('hidden');
  renderCutscenePanel();
  return true;
}
function queueStory(id) {
  if (!RT.started || RT.cutsceneOpen || RT.panelOpen || RT.settingsOpen) return false;
  if (seenStory(id)) return false;
  return playStory(id, false, null);
}
function checkStoryTriggers() {
  if (!RT.started || RT.cutsceneOpen || RT.panelOpen || RT.settingsOpen) return;
  checkKingdomUp();
  const d = depthAt(S.x, S.y);
  if (storyFlag('deepSea')) { if (queueStory('deepsea')) return; }
  if ((S.dimsVisited || []).length > 1) { if (queueStory('dimensions')) return; }
  if ((S.stats.harvested || 0) >= 10) setStoryFlag('farmer10', true, 'You harvested 10 crops. The fields know your name.');
  if ((S.stats.built || 0) >= 25) setStoryFlag('builder25', true, 'You built 25 structures. A real base stands here.');
  if ((S.stats.tamed || 0) >= 3) setStoryFlag('manyFriends', true, 'Three wild hearts chose you. You collect friends.');
  if ((S.stats.fishCaught || 0) >= 10 && rodGradeOf() >= 2) setStoryFlag('masterFisher', true, 'Ten fish with a fine rod. The seas provide.');
  if (d >= 2 && queueStory('depth2')) return;
  if (d >= 5) queueStory('depth5');
}
function currentCutPanels() {
  const cs = RT.cutscene;
  if (cs && cs.panels) return cs.panels;
  const sc = cs ? STORY_BY_ID[cs.id] : null;
  return sc ? effectivePanels(sc.panels) : [];
}
function showCutChoices(panel) {
  const cs = RT.cutscene;
  const box = $id('cutChoices');
  if (!box) return;
  box.innerHTML = '';
  box.classList.add('hidden');
  if (!cs || cs.chosen || !panel || !panel.choices) return;
  panel.choices.forEach(function (ch, i) {
    const b = document.createElement('button');
    b.className = 'bigBtn pixBtn cutChoiceBtn';
    b.setAttribute('data-choice', String(i));
    b.textContent = ch.label;
    box.appendChild(b);
  });
  box.classList.remove('hidden');
  const nb = $id('cutNextBtn');
  if (nb) nb.textContent = 'CHOOSE ABOVE';
}
function pickCutChoice(i) {
  const cs = RT.cutscene;
  if (!cs || cs.chosen) return;
  const panel = cs.panels[Math.min(cs.idx, cs.panels.length - 1)];
  if (!panel || !panel.choices) return;
  const ch = panel.choices[i];
  if (!ch) return;
  cs.chosen = true;
  S.storyFlags = S.storyFlags || {};
  if (ch.set) for (const k in ch.set) S.storyFlags[k] = ch.set[k];
  if (ch.log) rememberEvent(ch.log);
  if (ch.gold) gainGold(ch.gold, S.x, S.y - 30);
  if (ch.gems) gainGems(ch.gems, S.x, S.y - 50);
  if (ch.reply && ch.reply.length) {
    const rp = effectivePanels(ch.reply);
    cs.panels.splice(cs.idx + 1, 0, ...rp);
  }
  const box = $id('cutChoices');
  if (box) { box.innerHTML = ''; box.classList.add('hidden'); }
  sfx('quest');
  cs.idx++;
  cs.chosen = false;
  save();
  if (cs.idx >= cs.panels.length) closeCutscene();
  else renderCutscenePanel();
}
function renderCutscenePanel() {
  const cs = RT.cutscene; if (!cs) return;
  const sc = STORY_BY_ID[cs.id]; if (!sc) return;
  const panels = currentCutPanels();
  const panel = panels[Math.min(cs.idx, panels.length - 1)];
  cs.chars = 0;
  cs.chosen = false;
  const img = $id('cutPortrait'); if (img) img.src = storyPortraitUrl(panel);
  const sp = $id('cutSpeaker'); if (sp) sp.textContent = PixelSprites.stripEmoji(panel.sp || '???');
  const tt = $id('cutTitle'); if (tt) tt.textContent = sc.title;
  const pr = $id('cutProg'); if (pr) pr.textContent = 'PANEL ' + (cs.idx + 1) + ' / ' + panels.length;
  const nb = $id('cutNextBtn'); if (nb) nb.textContent = cs.idx >= panels.length - 1 ? 'FINISH' : 'NEXT';
  const cb = $id('cutChoices'); if (cb) { cb.innerHTML = ''; cb.classList.add('hidden'); }
  const tx = $id('cutText'); if (tx) tx.textContent = '';
  if (RT.cutTimer) { clearInterval(RT.cutTimer); RT.cutTimer = null; }
  RT.cutTimer = setInterval(function () {
    if (!RT.cutscene) { clearInterval(RT.cutTimer); RT.cutTimer = null; return; }
    cs.chars = Math.min(panel.text.length, cs.chars + 3);
    const tx2 = $id('cutText'); if (tx2) tx2.textContent = panel.text.slice(0, cs.chars);
    if (cs.chars >= panel.text.length) { clearInterval(RT.cutTimer); RT.cutTimer = null; showCutChoices(panel); }
  }, 16);
}
function advanceCutscene() {
  const cs = RT.cutscene; if (!cs) return;
  const panels = currentCutPanels();
  const panel = panels[Math.min(cs.idx, panels.length - 1)];
  if (!panel) return;
  if (cs.chars < panel.text.length) {
    cs.chars = panel.text.length;
    if (RT.cutTimer) { clearInterval(RT.cutTimer); RT.cutTimer = null; }
    const tx = $id('cutText'); if (tx) tx.textContent = panel.text;
    showCutChoices(panel);
    return;
  }
  if (panel.choices && !cs.chosen) return; // must choose first - the story branches here
  if (cs.idx >= panels.length - 1) closeCutscene();
  else { cs.idx++; renderCutscenePanel(); }
}
function skipCutscene() { closeCutscene(); }
function closeCutscene() {
  const cs = RT.cutscene; if (!cs) return;
  if (RT.cutTimer) { clearInterval(RT.cutTimer); RT.cutTimer = null; }
  RT.cutscene = null;
  RT.cutsceneOpen = false;
  const ov = $id('cutscene'); if (ov) ov.classList.add('hidden');
  markStorySeen(cs.id);
  save();
  sfx('quest');
  if (cs.onDone) { const cb = cs.onDone; setTimeout(cb, 60); }
}
function setupCutsceneButtons() {
  const ov = $id('cutscene'); if (!ov) return;
  ov.addEventListener('click', function (e) {
    const chB = e.target.closest('[data-choice]');
    if (chB) { initAudio(); pickCutChoice(parseInt(chB.getAttribute('data-choice'), 10)); return; }
    if (e.target.closest('#cutSkipBtn')) { initAudio(); skipCutscene(); return; }
    initAudio();
    advanceCutscene();
  });
}

/* ---------------- start screen: Title / Play / Settings / About ---------------- */
const SETTING_LABELS = { sound: 'SOUND', music: 'MUSIC', shake: 'SCREEN SHAKE', hurtFlash: 'HURT FLASH', autoDefault: 'AUTO DEFAULT (NEW WORLDS)', peacefulDefault: 'PEACEFUL DEFAULT (NEW WORLDS)', showTemp: 'SHOW TEMPERATURE', reduceMotion: 'REDUCE MOTION', autoFight: 'AUTO-FIGHT', autoMine: 'AUTO-MINE', autoEat: 'AUTO-EAT WHEN HURT', autoDrink: 'AUTO-DRINK FROM WATERSKIN', showFps: 'SHOW FPS', reduceFlash: 'REDUCE FLASHES' };
const CYCLE_SETTING_LABELS = { quality: 'GRAPHICS QUALITY', particles: 'PARTICLES', sfxVol: 'SOUND VOLUME', dayLen: 'DAY LENGTH', shakeAmt: 'SHAKE AMOUNT' };
const CYCLE_VALUES = { quality: ['low', 'medium', 'high'], particles: ['full', 'reduced', 'off'], sfxVol: ['low', 'medium', 'high'], dayLen: ['fast', 'normal', 'long'], shakeAmt: ['off', 'low', 'normal'] };
/* hero customization palettes */
const OUTFIT_COLORS = [{ name: 'AZURE', c: '#3f6fd8' }, { name: 'CRIMSON', c: '#d83a4a' }, { name: 'EMERALD', c: '#3aa85e' }, { name: 'GOLD', c: '#e8b83a' }, { name: 'VIOLET', c: '#8a5fd8' }, { name: 'ROSE', c: '#e878a8' }, { name: 'MIDNIGHT', c: '#3a3a5e' }];
const SKIN_TONES = [{ name: 'PALE', c: '#f8dcc0' }, { name: 'TAN', c: '#f7b27a' }, { name: 'BRONZE', c: '#c98a54' }, { name: 'DEEP', c: '#8a5a34' }];
const HAT_STYLES = ['NONE', 'CAP', 'HOOD', 'CROWN', 'LEAF', 'FLOWER'];
function appearancePal() {
  const a = S.appearance || { outfit: 0, skin: 1, hat: 0 };
  const oc = OUTFIT_COLORS[a.outfit % OUTFIT_COLORS.length];
  return { S: SKIN_TONES[a.skin % SKIN_TONES.length].c, A: oc.c, a: hexBlend(oc.c, '#000000', 0.38) };
}
function cycleSetting(k) {
  const vals = CYCLE_VALUES[k];
  if (!vals) return;
  const i = vals.indexOf(SETTINGS[k]);
  SETTINGS[k] = vals[(i + 1) % vals.length];
  saveSettings();
  if (k === 'quality') { resize(); if (SETTINGS.quality === 'low') RT.particles.length = 0; toast('GRAPHICS QUALITY: ' + SETTINGS.quality.toUpperCase() + (SETTINGS.quality === 'low' ? ' - fewer particles and lighter textures, smoother on old phones' : ''), 'good'); }
  if (k === 'particles' && SETTINGS.particles === 'off') RT.particles.length = 0;
  refreshSettingsUI();
  save();
}
function showMenuPage(pageId) {
  ['menuMain', 'worldsScreen', 'aboutScreen'].forEach(function (id) {
    const el = $id(id);
    if (el) el.classList.toggle('hidden', id !== pageId);
  });
  if (pageId === 'worldsScreen') renderWorldsList();
}
function setupMenuArt() {
  const art = $id('menuArt');
  if (!art || art.childNodes.length) return;
  try {
    const items = [
      { s: 'pine', w: 44, h: 52, cls: '' },
      { s: 'humanoid', pal: NPCS[0].pal, w: 40, h: 50, cls: '' },
      { s: 'player', w: 46, h: 54, cls: '' },
      { s: 'tower', w: 40, h: 58, cls: 'slow' },
      { s: 'dragon', w: 76, h: 62, cls: 'big slow' },
      { s: 'fish', w: 44, h: 34, cls: '' },
      { s: 'house', w: 56, h: 46, cls: '' },
      { s: 'rodIcon', w: 34, h: 42, cls: '' },
      { s: 'gem', w: 34, h: 38, cls: 'slow' },
    ];
    for (const it of items) {
      const img = document.createElement('img');
      img.className = 'menuArtImg ' + (it.cls || '');
      img.src = PixelSprites.url(it.s, it.pal || null);
      img.style.width = it.w + 'px';
      img.style.height = it.h + 'px';
      img.alt = '';
      art.appendChild(img);
    }
  } catch (e) {}
}
function refreshStartScreen() {
  ensureWorldsIndex();
  const idx = loadWorldsIndex();
  const pb = $id('playBtn');
  if (pb) {
    pb.innerHTML = '<span class="menuBtnLbl"><span class="uiIcon" data-icon="sword"></span>' + (idx.worlds.length ? 'PLAY' : 'PLAY - CREATE YOUR FIRST WORLD') + '</span>';
    try { PixelSprites.fillStaticIcons(); } catch (e) {}
  }
  if (CUR_WORLD_ID && S && S.level) registerWorldSummary();
  renderWorldsList();
  refreshSettingsUI();
}
function renderWorldsList() {
  const list = $id('worldList');
  if (!list) return;
  const idx = ensureWorldsIndex();
  if (!idx.worlds.length) {
    list.innerHTML = '<div class="worldRow"><div class="worldInfo"><b>NO WORLDS YET</b><p>Create your first world below. Every world you make is kept forever - switching worlds never erases another one.</p></div></div>';
    return;
  }
  list.innerHTML = idx.worlds.map(function (w) {
    const d = new Date(w.lastPlayed || w.created || Date.now());
    const when = isNaN(d.getTime()) ? '' : d.toLocaleDateString() + ' ' + d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    const delLbl = (RT.armDelWorld === w.id) ? 'TAP AGAIN TO DELETE' : 'DELETE';
    return '<div class="worldRow' + (w.id === CUR_WORLD_ID ? ' current' : '') + '"><div class="worldInfo"><b>' + w.name + '</b><p>LV ' + (w.level || 1) + ' - DEPTH ' + (w.depth || 1) + ' - BOSS #' + (w.bossNum || 1) + ' - ' + fmt(w.gold || 0) + ' GOLD</p><p>LAST PLAYED ' + when + (w.id === CUR_WORLD_ID ? ' - CURRENT WORLD' : '') + '</p></div><button class="ghostBtn" data-world-play="' + w.id + '">PLAY</button><button class="ghostBtn" data-world-del="' + w.id + '" style="background:#7f1d2f">' + delLbl + '</button></div>';
  }).join('');
}
function refreshSettingsUI() {
  document.querySelectorAll('#settingsScreen [data-set]').forEach(function (b) {
    const k = b.getAttribute('data-set');
    b.textContent = (SETTING_LABELS[k] || k) + ': ' + (SETTINGS[k] ? 'ON' : 'OFF');
  });
  document.querySelectorAll('#settingsScreen [data-cycle]').forEach(function (b) {
    const k = b.getAttribute('data-cycle');
    b.textContent = (CYCLE_SETTING_LABELS[k] || k) + ': ' + String(SETTINGS[k] || '').toUpperCase() + ' (tap to change)';
  });
  const eb = $id('eraseWorldBtn');
  if (eb) eb.textContent = RT.armEraseWorld ? 'TAP AGAIN - ERASE THIS WORLD FOREVER!' : 'ERASE CURRENT WORLD';
  try { document.body.classList.toggle('reduceMotion', !!SETTINGS.reduceMotion); } catch (e) {}
  try { PixelSprites.setBtnIcon('soundBtn', SETTINGS.sound ? 'speaker' : 'speakerOff'); } catch (e) {}
  try {
    const ap = S.appearance || { outfit: 0, skin: 1, hat: 0 };
    const ob = $id('lookOutfitBtn'); if (ob) ob.textContent = 'OUTFIT: ' + OUTFIT_COLORS[ap.outfit % OUTFIT_COLORS.length].name;
    const sb = $id('lookSkinBtn'); if (sb) sb.textContent = 'SKIN: ' + SKIN_TONES[ap.skin % SKIN_TONES.length].name;
    const hb = $id('lookHatBtn'); if (hb) hb.textContent = 'HAT: ' + HAT_STYLES[ap.hat % HAT_STYLES.length];
    const ni = $id('heroNameInput'); if (ni && document.activeElement !== ni) ni.value = S.charName || '';
  } catch (e) {}
}
function toggleSetting(k) {
  if (!(k in SETTINGS) || typeof SETTINGS[k] !== 'boolean') return;
  SETTINGS[k] = !SETTINGS[k];
  saveSettings();
  if (k === 'sound') { S.muted = !SETTINGS.sound; if (SETTINGS.sound) sfx('pickup'); if (typeof applyMusicEnabled === 'function') applyMusicEnabled(); }
  if (k === 'music') { initAudio(); if (typeof applyMusicEnabled === 'function') applyMusicEnabled(); }
  if (k === 'autoDefault') toast('NEW worlds will start with AUTO ' + (SETTINGS.autoDefault ? 'ON' : 'OFF'), 'good');
  if (k === 'peacefulDefault') toast('NEW worlds will start with PEACEFUL SUMMONS ' + (SETTINGS.peacefulDefault ? 'ON (no boss ambushes)' : 'OFF'), 'good');
  refreshSettingsUI();
  save();
}
function openSettings() {
  refreshSettingsUI();
  RT.settingsOpen = true;
  const el = $id('settingsScreen');
  if (el) el.classList.remove('hidden');
}
function closeSettings() {
  RT.settingsOpen = false;
  const el = $id('settingsScreen');
  if (el) el.classList.add('hidden');
}
function eraseCurrentWorld() {
  if (!CUR_WORLD_ID) { toast('No world to erase yet', 'bad'); return; }
  if (!RT.armEraseWorld) {
    RT.armEraseWorld = true;
    refreshSettingsUI();
    toast('Tap ERASE again to permanently delete THIS world only. Your other worlds stay.', 'bad');
    setTimeout(function () { RT.armEraseWorld = false; refreshSettingsUI(); }, 4000);
    return;
  }
  RT.armEraseWorld = false;
  const doomed = CUR_WORLD_ID;
  deleteWorldEntry(doomed);
  if (loadWorldsIndex().worlds.length) loadSave();
  else S = freshState();
  calcPlayer();
  toast('World erased. Your other worlds are untouched.', 'good');
  if (RT.started) quitToMenu();
  else { refreshStartScreen(); }
}
function quitToMenu() {
  try { if (CUR_WORLD_ID) save(); } catch (e) {}
  if (RT.cutTimer) { clearInterval(RT.cutTimer); RT.cutTimer = null; }
  RT.cutscene = null; RT.cutsceneOpen = false; RT.settingsOpen = false; RT.panelOpen = false;
  const cs = $id('cutscene'); if (cs) cs.classList.add('hidden');
  const st = $id('settingsScreen'); if (st) st.classList.add('hidden');
  const pn = $id('panel'); if (pn) pn.classList.remove('open');
  RT.started = false;
  const ss = $id('startScreen'); if (ss) ss.classList.remove('hidden');
  showMenuPage('menuMain');
  refreshStartScreen();
}
function startGame(fresh) {
  initAudio();
  if (fresh) {
    const e = createWorldEntry(RT.pendingWorldName || '');
    RT.pendingWorldName = '';
    S = freshState();
    S.worldName = e.name;
  }
  chunks.clear();
  RT.boss = null; RT.projectiles.length = 0; RT.particles.length = 0; RT.floaters.length = 0;
  RT.fishing = null; RT.mounted = null; RT.pets = []; RT.cutscene = null; RT.cutsceneOpen = false; RT.settingsOpen = false;
  if (RT.cutTimer) { clearInterval(RT.cutTimer); RT.cutTimer = null; }
  const stEl = $id('settingsScreen'); if (stEl) stEl.classList.add('hidden');
  const csEl = $id('cutscene'); if (csEl) csEl.classList.add('hidden');
  calcPlayer();
  if (S.hp <= 0) S.hp = P.maxHp;
  if (!S.guideStartBiome) { try { S.guideStartBiome = biomeAt(S.x, S.y).id; } catch (e) {} }
  ensureQuests();
  S.quests.forEach(q => { if (q.kind === 'reach') q.progress = Math.max(q.progress, depthAt(S.x, S.y)); });
  RT.camX = S.x; RT.camY = S.y;
  RT.started = true;
  $id('startScreen').classList.add('hidden');
  syncAutoBtn();
  updateToolUI();
  PixelSprites.setBtnIcon('soundBtn', S.muted ? 'speakerOff' : 'speaker');
  updateHud(true); updateQuestTracker(); updateBossBar(); refreshBadges();
  drawMinimap();
  spawnPetsFromSave();
  save();
  if (fresh) {
    toast('Welcome to ' + S.worldName + '! Walk outward from camp - follow the GUIDE.', 'good');
    setTimeout(function () { playStory('intro', true); }, 900);
  } else {
    toast('Welcome back, hero! Depth ' + depthAt(S.x, S.y) + ' awaits in ' + S.worldName + '.', 'good');
    // a pre-story save (fresh hero that never saw the intro) still gets its opening chapter once
    if (!seenStory('intro') && (S.guideStep || 0) === 0 && S.bossNum === 1 && !(S.defeatedBosses > 0)) setTimeout(function () { playStory('intro', true); }, 900);
  }
  sfx('quest');
}
function enterWorld(id, isNew, name) {
  initAudio();
  try { if (CUR_WORLD_ID) save(); } catch (e) {}
  if (isNew) {
    RT.pendingWorldName = sanitizeWorldName(name || '');
  } else {
    CUR_WORLD_ID = id;
    const idx = loadWorldsIndex(); idx.current = id; saveWorldsIndex();
    if (!loadSave()) { S = freshState(); const we = worldEntry(id); if (we) S.worldName = we.name; }
  }
  startGame(!!isNew);
}
function setupStartScreen() {
  ensureWorldsIndex();
  setupMenuArt();
  const had = loadSave();
  calcPlayer();
  if (had && S.hp <= 0) S.hp = P.maxHp;
  refreshStartScreen();
  showMenuPage('menuMain');
  const pb = $id('playBtn');
  if (pb) pb.addEventListener('click', function () {
    initAudio();
    if (!loadWorldsIndex().worlds.length) enterWorld(null, true, '');
    else showMenuPage('worldsScreen');
  });
  const sb = $id('settingsBtn'); if (sb) sb.addEventListener('click', function () { initAudio(); sfx('pickup'); openSettings(); });
  const ab = $id('aboutBtn'); if (ab) ab.addEventListener('click', function () { initAudio(); sfx('pickup'); showMenuPage('aboutScreen'); });
  const wb = $id('worldsBackBtn'); if (wb) wb.addEventListener('click', function () { showMenuPage('menuMain'); });
  const bk = $id('aboutBackBtn'); if (bk) bk.addEventListener('click', function () { showMenuPage('menuMain'); });
  const cb = $id('createWorldBtn');
  if (cb) cb.addEventListener('click', function () {
    const inp = $id('newWorldName');
    const nm = inp ? inp.value : '';
    if (inp) inp.value = '';
    enterWorld(null, true, nm);
  });
  const wl = $id('worldList');
  if (wl) wl.addEventListener('click', function (e) {
    const playB = e.target.closest('[data-world-play]');
    const delB = e.target.closest('[data-world-del]');
    if (playB) { initAudio(); enterWorld(playB.getAttribute('data-world-play'), false, ''); return; }
    if (delB) {
      const id = delB.getAttribute('data-world-del');
      const idx = loadWorldsIndex();
      if (idx.worlds.length <= 1) { toast('Keep at least one world - create another world first if you want to delete this one', 'bad'); return; }
      if (RT.armDelWorld !== id) {
        RT.armDelWorld = id;
        renderWorldsList();
        setTimeout(function () { if (RT.armDelWorld === id) { RT.armDelWorld = null; renderWorldsList(); } }, 4000);
        return;
      }
      RT.armDelWorld = null;
      const wasCurrent = (CUR_WORLD_ID === id);
      deleteWorldEntry(id);
      if (wasCurrent) { if (!loadSave()) S = freshState(); calcPlayer(); }
      toast('World deleted. Every other world is untouched.', 'good');
      refreshStartScreen();
    }
  });
  const setEl = $id('settingsScreen');
  if (setEl) setEl.addEventListener('click', function (e) {
    const cy = e.target.closest('[data-cycle]');
    if (cy) { initAudio(); cycleSetting(cy.getAttribute('data-cycle')); return; }
    const t = e.target.closest('[data-set]');
    if (t) { initAudio(); toggleSetting(t.getAttribute('data-set')); return; }
    if (e.target.closest('#eraseWorldBtn')) { initAudio(); eraseCurrentWorld(); return; }
    if (e.target.closest('#lookOutfitBtn') || e.target.closest('#lookSkinBtn') || e.target.closest('#lookHatBtn')) {
      initAudio(); S.appearance = S.appearance || { outfit: 0, skin: 1, hat: 0 };
      if (e.target.closest('#lookOutfitBtn')) S.appearance.outfit = (S.appearance.outfit + 1) % OUTFIT_COLORS.length;
      if (e.target.closest('#lookSkinBtn')) S.appearance.skin = (S.appearance.skin + 1) % SKIN_TONES.length;
      if (e.target.closest('#lookHatBtn')) S.appearance.hat = (S.appearance.hat + 1) % HAT_STYLES.length;
      save(); refreshSettingsUI(); sfx('pickup'); return;
    }
    if (e.target.closest('#heroNameBtn')) {
      initAudio(); const inp = $id('heroNameInput');
      S.charName = inp ? inp.value.replace(/[<>&"'`]/g, '').trim().slice(0, 14).toUpperCase() : '';
      save(); refreshSettingsUI(); updateHud(true);
      toast(S.charName ? 'You are now called ' + S.charName + '. The realm will learn the name.' : 'Name cleared - you are HERO again.', 'good');
      return;
    }
    if (e.target.closest('#settingsMenuBtn')) { initAudio(); quitToMenu(); return; }
    if (e.target.closest('#settingsCloseBtn')) { initAudio(); closeSettings(); return; }
  });
  setupCutsceneButtons();
}

/* ---------------- main loop ---------------- */
let lastT = 0;
function loop(t) {
  requestAnimationFrame(loop);
  const dt = Math.min(0.05, (t - lastT) / 1000 || 0.016);
  RT._fpsEma = RT._fpsEma ? (RT._fpsEma * 0.92 + (1 / Math.max(dt, 0.001)) * 0.08) : 60;
  RT._fpsT = (RT._fpsT || 0) + dt;
  if (RT._fpsT > 0.4) {
    RT._fpsT = 0;
    const fe = $id('fpsEl');
    if (fe) { if (SETTINGS.showFps) { fe.classList.remove('hidden'); fe.textContent = Math.round(RT._fpsEma) + ' FPS'; } else fe.classList.add('hidden'); }
  }
  lastT = t;
  if (RT.started && !RT.paused && !RT.panelOpen && !RT.cutsceneOpen && !RT.settingsOpen) update(dt);
  else if (RT.started) { /* frozen frame behind panel/pause */ }
  render();
  if (RT.started && RT.panelOpen) { /* panel pauses world */ }
  if (RT.started && (RT.panelOpen || RT.paused)) {
    // keep boss bar fresh-ish behind panel
    updateBossBar();
  }
}

/* ---------------- boot ---------------- */
