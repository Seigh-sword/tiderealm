const SETTINGS_KEY = 'infiniteRealmSettingsV1';
let SETTINGS = { sound: true, shake: true, hurtFlash: true, autoDefault: true, peacefulDefault: false, quality: 'high', particles: 'full', showTemp: true, reduceMotion: false, autoFight: true, autoMine: true, autoEat: true, autoDrink: true, showFps: false, reduceFlash: false, music: true, sfxVol: 'high', dayLen: 'normal', shakeAmt: 'normal' };
function loadSettings() { try { const r = localStorage.getItem(SETTINGS_KEY); if (r) { const d = JSON.parse(r); for (const k in SETTINGS) { if (d[k] == null) continue; if (typeof SETTINGS[k] === 'string') SETTINGS[k] = String(d[k]); else SETTINGS[k] = !!d[k]; } } } catch (e) {} }
function saveSettings() { try { localStorage.setItem(SETTINGS_KEY, JSON.stringify(SETTINGS)); } catch (e) {} }
loadSettings();
let CUR_WORLD_ID = null;
let worldsIndexCache = null;
function worldSaveKey(id) { return 'infiniteRealmSave_' + id; }
function newWorldId() { return 'w' + Date.now().toString(36) + Math.floor(Math.random() * 1e6).toString(36); }
function loadWorldsIndex() {
  if (worldsIndexCache) return worldsIndexCache;
  try { const r = localStorage.getItem(WORLDS_KEY); if (r) { const d = JSON.parse(r); if (d && Array.isArray(d.worlds)) worldsIndexCache = d; } } catch (e) {}
  if (!worldsIndexCache) worldsIndexCache = { worlds: [], current: null };
  return worldsIndexCache;
}
function saveWorldsIndex() { try { localStorage.setItem(WORLDS_KEY, JSON.stringify(worldsIndexCache || { worlds: [], current: null })); } catch (e) {} }
function ensureWorldsIndex() {
  const idx = loadWorldsIndex();
  if (!idx.worlds.length) {
    try {
      const legacy = localStorage.getItem(LEGACY_SAVE_KEY);
      if (legacy) {
        const id = newWorldId();
        localStorage.setItem(worldSaveKey(id), legacy);
        let nm = 'WORLD 1';
        try { const d = JSON.parse(legacy); if (d && d.worldName) nm = d.worldName; } catch (e) {}
        idx.worlds.push({ id: id, name: nm, created: Date.now(), lastPlayed: Date.now(), level: 1, depth: 1, gold: 0, bossNum: 1, defeated: 0 });
        idx.current = id;
        localStorage.removeItem(LEGACY_SAVE_KEY);
      }
    } catch (e) {}
  }
  if (idx.worlds.length && !idx.worlds.some(function (w) { return w.id === idx.current; })) idx.current = idx.worlds[0].id;
  CUR_WORLD_ID = idx.current || null;
  saveWorldsIndex();
  return idx;
}
function worldEntry(id) { const idx = loadWorldsIndex(); return idx.worlds.find(function (w) { return w.id === id; }) || null; }
function registerWorldSummary() {
  if (!CUR_WORLD_ID) return;
  const idx = loadWorldsIndex();
  let e = idx.worlds.find(function (w) { return w.id === CUR_WORLD_ID; });
  if (!e) { e = { id: CUR_WORLD_ID, name: (S && S.worldName) || 'WORLD', created: Date.now() }; idx.worlds.push(e); }
  e.name = (S && S.worldName) || e.name || 'WORLD';
  e.lastPlayed = Date.now();
  e.level = (S && S.level) || 1;
  try { e.depth = depthAt(S.x || 0, S.y || 0); } catch (err) { e.depth = 1; }
  e.gold = (S && S.gold) || 0; e.bossNum = (S && S.bossNum) || 1; e.defeated = (S && S.defeatedBosses) || 0;
  saveWorldsIndex();
}
function sanitizeWorldName(name) {
  return String(name || '').replace(/[<>&"'\u0060]/g, '').replace(/\s+/g, ' ').trim().slice(0, 18).toUpperCase();
}
function createWorldEntry(name) {
  const idx = loadWorldsIndex();
  const id = newWorldId();
  const nm = sanitizeWorldName(name) || ('WORLD ' + (idx.worlds.length + 1));
  const e = { id: id, name: nm, created: Date.now(), lastPlayed: Date.now(), level: 1, depth: 1, gold: 30, bossNum: 1, defeated: 0 };
  idx.worlds.push(e); idx.current = id; CUR_WORLD_ID = id; saveWorldsIndex();
  return e;
}
function deleteWorldEntry(id) {
  const idx = loadWorldsIndex();
  try { localStorage.removeItem(worldSaveKey(id)); } catch (e) {}
  idx.worlds = idx.worlds.filter(function (w) { return w.id !== id; });
  if (idx.current === id) idx.current = idx.worlds.length ? idx.worlds[0].id : null;
  if (CUR_WORLD_ID === id) CUR_WORLD_ID = idx.current;
  saveWorldsIndex();
}
function freshState() {
  return {
    v: 1, x: 0, y: 0, face: 0, hp: 100,
    level: 1, xp: 0, points: 0, str: 0, vit: 0, agi: 0,
    gold: 30, inv: {}, potions: 2, food: 2, gems: 0, keys: 0, bandages: 0,
    gear: [], gearEq: { weapon: -1, pick: -1, armor: -1, boots: -1, amulet: -1 },
    equip: { weapon: 1, pick: 1, armor: 1, boots: 1, amulet: 1 },
    stats: { kills: 0, mined: 0, bosses: 0, sold: 0, playTime: 0, fishCaught: 0, cooked: 0, built: 0, planted: 0, harvested: 0, tamed: 0, slept: 0, goldEarned: 0, music: 0, rides: 0, animalsUsed: 0, gemsEarned: 0, chestsOpened: 0, gearFound: 0, forged: 0, enchanted: 0, watered: 0, spicedCooked: 0, milled: 0, danced: 0, photos: 0, bestCombo: 0, beachSteps: 0, nightKills: 0, primeHarvests: 0, deepFish: 0, coldSwims: 0, darkHarvests: 0, pagesFound: 0, jobsDone: 0, delveWaves: 0, rushWins: 0, meteorsMined: 0, tonicsBrewed: 0, warpTrips: 0, honeyFromHives: 0, bellFragments: 0, goldenKills: 0, shinyCaught: 0, huntsDone: 0 },
    bossNum: 1, defeatedBosses: 0, bossLog: [], nextBossAt: 2600,
    quests: [], questSeq: 1, dayTime: 0.32, dayCount: 1,
    hunger: 100, thirst: 100, fish: 0, meat: 0, meals: 0, seeds: 2, books: 0, maps: 0,
    crops: [], structures: [], pets: [], stock: { campfire: 0, tent: 0, torch: 0, fence: 0, wall: 0, floor: 0, lamp: 0, bench: 0, flower: 0, barrel: 0, table: 0, scarecrow: 0, bandage: 0, elixir: 0, blockWood: 0, blockStone: 0, blockIron: 0, blockGold: 0, blockCrystal: 0, blockVoid: 0, house: 0, barn: 0, windmill: 0, market: 0, tower: 0, sprinkler: 0, beehive: 0, crate: 0, warppad: 0, cauldron: 0, totem: 0, bellshrine: 0 },
    owned: {}, buffs: { w: 0, a: 0, b: 0 }, waterskinCharges: 0,
    friendship: { merchant: 0, farmer: 0, keeper: 0 }, talks: {}, lastGiftDay: -1, lastWorkoutDay: -1,
    achievements: [], treasure: null, weather: 'clear', weatherT: 90,
    endedOnce: false, ngPlus: 0, noAutoBoss: SETTINGS.peacefulDefault,
    parts: {}, bossDex: [], seenMobs: [], gearDex: [], animalDex: [],
    toolMode: 'sword', selBlock: 'blockWood', enchStones: {}, charmLvl: {},
    guideStep: 0, guideDone: false, guideStartBiome: null, rodGrade: -1, storySeen: [], storyLog: [], worldName: 'WORLD 1',
    dimension: 'overworld', storyFlags: {}, kingdomLevelSeen: 0, dimsVisited: ['overworld'],
    appearance: { outfit: 0, skin: 1, hat: 0 }, charName: '', petMode: 'follow', lastDailyDay: -1, bounty: null, homeCharmCd: 0,
    pantry: {}, canCharges: 0, selCrop: 'sugarcane',
    skills: {}, tidePages: 0, pagesRead: [], questline: { stage: 0, done: false }, jobs: { day: -1, list: [] }, townRep: 0,
    dexFish: [], dexCrops: [], dexBiomes: [], dexMile: {}, rankShown: 0, delveBest: 0, rushBest: 0, storage: { mats: {}, pantry: {} },
    ascensions: 0, echoes: 0, relics: {}, killBySpecies: {}, hunt: null, streak: { last: '', count: 0, best: 0 },
    trialBest: 0, trialMedals: {}, shinyFish: [], seenChunks: {},
    muted: !SETTINGS.sound, auto: SETTINGS.autoDefault,
  };
}
let S = freshState();
MATERIALS.forEach(m => { if (S.inv[m.id] == null) S.inv[m.id] = 0; });

let P = null; // derived player stats
function skillRank(id) { return (S.skills && S.skills[id]) || 0; }
function echoRelicLvl(id) { return (S.relics && S.relics[id]) || 0; }
function calcPlayer() {
  const e = S.equip;
  const gb = (typeof gearBonuses === 'function') ? gearBonuses() : null;
  const bell = !!(S.owned && S.owned.bellRelic);
  const maxHp = Math.round((85 + S.level * 15 + S.vit * 11) + e.armor * 20 + e.amulet * 9 + ((S.owned && S.owned.backpack) ? 25 : 0) + (gb ? gb.hpBonus : 0) + skillRank('bulwark') * 12 + (bell ? 15 : 0) + echoRelicLvl('vitality') * 10);
  const dmg = (7.5 + S.level * 2.6 + S.str * 2) * Math.pow(1.21, e.weapon - 1) * (1 + (e.amulet - 1) * 0.06) * (gb ? gb.dmgMul : 1) * (1 + 0.06 * skillRank('might')) * (bell ? 1.08 : 1) * (1 + 0.05 * echoRelicLvl('might'));
  const pick = (5 + S.level * 1.1 + e.pick * 2.6) * Math.pow(1.18, e.pick - 1) * (gb ? gb.pickMul : 1) * (1 + 0.05 * skillRank('prospector'));
  const def = e.armor * 2.2 + S.level * 0.35 + S.vit * 0.25 + (gb ? gb.defBonus : 0) + skillRank('bulwark') * 1.2 + (bell ? 2 : 0);
  const reduction = clamp(def / (def + 65), 0, 0.68);
  const speed = clamp(182 + e.boots * 5 + S.agi * 2.2 + ((S.owned && S.owned.backpack) ? 10 : 0) + (gb ? gb.spdBonus : 0) + skillRank('swiftness') * 6 + echoRelicLvl('swift') * 4, 182, 330 + skillRank('swiftness') * 8 + echoRelicLvl('swift') * 4);
  const crit = clamp(0.05 + S.agi * 0.007 + e.amulet * 0.006 + (gb ? gb.critBonus : 0) + skillRank('fury') * 0.03, 0.05, 0.45 + skillRank('fury') * 0.04);
  const atkTime = clamp(0.40 - S.agi * 0.004 - e.weapon * 0.002, 0.2, 0.4);
  P = { maxHp, dmg, pick, def, reduction, speed, crit, atkTime, xpNext: xpNextFor(S.level), gear: gb };
  if (P.gear) P.gear.burnDps = dmg * (P.gear.burnFrac || 0);
  if (S.hp > P.maxHp) S.hp = P.maxHp;
  return P;
}
function equipCost(key, atLevel) {
  const lvl = atLevel || S.equip[key];
  const gold = Math.round(45 * Math.pow(1.32, lvl - 1) * (key === 'amulet' ? 1.2 : 1));
  const matTier = clamp(Math.floor((lvl - 1) / 3), 0, 10);
  const matAmt = Math.round((4 + lvl * 2.2) * Math.pow(1.12, lvl - 1));
  return { gold, matTier, matAmt };
}
function canAfford(cost) { return S.gold >= cost.gold && (S.inv[MATERIALS[cost.matTier].id] || 0) >= cost.matAmt; }
function bossSummonCost() {
  const depth = depthAt(S.x, S.y);
  const gold = Math.round(120 * Math.pow(1.22, S.bossNum - 1));
  const matTier = highestTierAtDepth(depth);
  const matAmt = 6 + S.bossNum * 2;
  return { gold, matTier, matAmt };
}
function bossStatsFor(n, depth) {
  const r = bossRosterFor(n);
  const CAP = 9e15;
  const ascMul = 1 + (S.ascensions || 0) * 0.35 + (S.ngPlus || 0) * 0.5;
  const rewMul = 1 + (S.ascensions || 0) * 0.25;
  const lvl = 3 + n * 2 + depth * 2;
  const hp = Math.min(CAP, Math.round(300 * Math.pow(1.2, n - 1) * (1 + depth * 0.22) * (1 + (n - 1) * 0.15) * r.hpMul * (r.grand ? 1.5 : 1) * ascMul));
  const dmg = Math.min(CAP, Math.round(11 * Math.pow(1.13, n - 1) * (1 + depth * 0.12) * r.dmgMul * ascMul));
  const xp = Math.min(CAP, Math.round(130 * Math.pow(1.24, n - 1) * (1 + depth * 0.1) * rewMul));
  const gold = Math.min(CAP, Math.round(210 * Math.pow(1.28, n - 1) * (1 + depth * 0.15) * rewMul));
  return { lvl, hp, dmg, xp, gold };
}

/* ---------------- quests ---------------- */
function makeQuest() {
  const seq = S.questSeq++;
  const depth = depthAt(S.x, S.y);
  const kinds = ['kill', 'mine', 'fish', 'cook', 'build', 'tame', 'farm', 'harvest', 'sleep', 'enchant', 'animal', 'ride', 'sell', 'reach', 'boss', 'chest', 'gear', 'gems', 'mine', 'kill'];
  const kind = kinds[seq % kinds.length];
  let q = { seq, kind, progress: 0, target: 1, label: '', rewardGold: 0, rewardMat: -1, rewardMatAmt: 0, done: false };
  const goldBase = (50 + seq * 30) * (1 + depth * 0.35);
  if (kind === 'kill') {
    q.target = 6 + seq * 3 + depth * 2;
    q.label = 'Defeat ' + q.target + ' monsters';
    q.rewardGold = Math.round(goldBase * 1.2);
  } else if (kind === 'mine') {
    const tier = clamp(Math.floor(depth / 2) + (seq % 3), 0, 10);
    q.matTier = tier;
    q.target = 8 + seq * 2 + depth * 3;
    q.label = 'Mine ' + q.target + ' × ' + MATERIALS[tier].name + ' ' + MATERIALS[tier].icon;
    q.rewardGold = Math.round(goldBase);
    q.rewardMat = tier; q.rewardMatAmt = 3 + Math.floor(seq / 4);
  } else if (kind === 'sell') {
    q.target = 15 + seq * 6;
    q.label = 'Sell ' + q.target + ' resources';
    q.rewardGold = Math.round(goldBase * 1.5);
  } else if (kind === 'reach') {
    q.target = depth + 1 + (seq % 2);
    q.label = 'Reach Depth ' + q.target + ' (walk farther from camp)';
    q.progress = depth;
    q.rewardGold = Math.round(goldBase * 0.9);
  } else if (kind === 'fish') {
    q.target = 3 + seq; q.label = 'Catch ' + q.target + ' fish at a pond'; q.rewardGold = Math.round(goldBase * 1.3); q.rewardMat = clamp(highestTierAtDepth(depth), 0, 10); q.rewardMatAmt = 2;
  } else if (kind === 'cook') {
    q.target = 2 + Math.floor(seq / 2); q.label = 'Cook ' + q.target + ' meals at a campfire'; q.rewardGold = Math.round(goldBase);
  } else if (kind === 'build') {
    q.target = 2 + Math.floor(seq / 3); q.label = 'Build ' + q.target + ' structures'; q.rewardGold = Math.round(goldBase);
  } else if (kind === 'tame') {
    q.target = 1; q.label = 'Tame a wild animal pet (feed it MEAT)'; q.rewardGold = Math.round(goldBase * 1.6); q.rewardPotions = 1;
  } else if (kind === 'farm') {
    q.target = 3 + seq; q.label = 'Plant ' + q.target + ' crops'; q.rewardGold = Math.round(goldBase * 0.9);
  } else if (kind === 'harvest') {
    q.target = 2 + Math.floor(seq / 2); q.label = 'Harvest ' + q.target + ' crops'; q.rewardGold = Math.round(goldBase);
  } else if (kind === 'sleep') {
    q.target = 2; q.label = 'Sleep ' + q.target + ' times (bedroll, tent or camp)'; q.rewardGold = Math.round(goldBase * 0.8);
  } else if (kind === 'enchant') {
    q.target = 2; q.label = 'Enchant or brew gear ' + q.target + ' times'; q.rewardGold = Math.round(goldBase * 1.2);
  } else if (kind === 'animal') {
    q.target = 4 + seq; q.label = 'Use animals x' + q.target + ' (milk, shear, eggs...)'; q.rewardGold = Math.round(goldBase);
  } else if (kind === 'ride') {
    q.target = 1; q.label = 'Ride a horse or camel'; q.rewardGold = Math.round(goldBase * 1.2);
  } else if (kind === 'boss') {
    q.target = 1;
    q.label = 'Defeat a Boss 👹';
    q.rewardGold = Math.round(goldBase * 2.2);
    q.rewardMat = clamp(highestTierAtDepth(depth), 0, 10); q.rewardMatAmt = 5;
  } else if (kind === 'chest') {
    q.target = 2 + Math.floor(seq / 3); q.label = 'Open ' + q.target + ' treasure chests (explore dig/rare spots)'; q.rewardGold = Math.round(goldBase * 1.4); q.rewardGems = 3;
  } else if (kind === 'gear') {
    q.target = 2; q.label = 'Find 2 pieces of NAMED GEAR (elites, bosses, chests)'; q.rewardGold = Math.round(goldBase * 1.2); q.rewardGems = 2;
  } else if (kind === 'gems') {
    q.target = 8 + seq; q.label = 'Collect ' + q.target + ' gems'; q.rewardGold = Math.round(goldBase * 1.1);
  }
  q.rewardPotions = seq % 3 === 0 ? 1 : 0;
  return q;
}
function ensureQuests() { while ((S.quests || []).length < 3) S.quests.push(makeQuest()); }
function questEvent(kind, amt, matTier) {
  let changed = false;
  for (const q of S.quests) {
    if (q.done) continue;
    if (q.kind === 'reach') { const d = depthAt(S.x, S.y); if (d > q.progress) { q.progress = d; changed = true; } }
    else if (q.kind === kind) {
      if (kind === 'mine' && q.matTier != null && matTier !== q.matTier) continue;
      q.progress = Math.min(q.target, q.progress + (amt || 1)); changed = true;
    }
    if (q.progress >= q.target && !q.done) { q.done = true; toast('📜 Quest complete! Claim it in Quests', 'good'); sfx('quest'); }
  }
  if (changed) { updateQuestTracker(); refreshBadges(); }
  if (typeof guideEvent === 'function') guideEvent(kind);
}

/* ---------------- world generation ---------------- */
const chunks = new Map();
function biomeAt(x, y) {
  return regionBiome(Math.floor(x / REGION), Math.floor(y / REGION));
}
/* ---------------- dimensions + big seas ---------------- */
const DIMENSIONS = {
  overworld: { name: 'THE OVERWORLD', seed: 0, seaT: 0.38, pool: null, tierBonus: 0, tint: null, desc: 'The endless surface world.' },
  deep: { name: 'THE DEEP', seed: 7331, seaT: 0.66, pool: ['crystal', 'void', 'lava', 'ash', 'shadow', 'mush', 'rust'], tierBonus: 2, tint: 'rgba(18,6,44,0.20)', desc: 'Underworld caverns: crystal, lava cracks and richer ore.' },
  skyward: { name: 'THE SKYWARD REACHES', seed: 9117, seaT: 0.02, pool: ['bloom', 'ice', 'coral', 'grass', 'leaf', 'sand'], tierBonus: 1, tint: 'rgba(120,200,255,0.10)', desc: 'Floating isles over a cloud-sea. Mostly water - swim between islands!' },
  umbral: { name: 'THE UMBRAL VOID', seed: 5150, seaT: 0.58, pool: ['void', 'shadow', 'bone', 'crystal', 'rust', 'ash'], tierBonus: 3, tint: 'rgba(30,8,60,0.26)', desc: 'Starless dark: voidstone, ghosts and the richest loot.' },
};
function curDimKey() { return (S && S.dimension && DIMENSIONS[S.dimension]) ? S.dimension : 'overworld'; }
function dimOf() { return DIMENSIONS[curDimKey()]; }
function dimUnlocked(k) {
  if (!k || k === 'overworld') return true;
  if (k === 'deep') return depthAt(S.x, S.y) >= 3 || (S.defeatedBosses || 0) >= 5;
  if (k === 'skyward') return (S.defeatedBosses || 0) >= 10;
  if (k === 'umbral') return (S.defeatedBosses || 0) >= 25;
  return false;
}
function dimBlockReason(k) {
  if (k === 'deep') return 'Reach Depth 3 (or defeat 5 bosses) to open THE DEEP';
  if (k === 'skyward') return 'Defeat 10 bosses to open THE SKYWARD REACHES';
  if (k === 'umbral') return 'Defeat 25 bosses to open THE UMBRAL VOID';
  return '';
}
function biomeById(id) { for (const b of BIOMES) if (b.id === id) return b; return null; }
function regionBiome(rx, ry) {
  if (rx === 0 && ry === 0) return BIOMES[0]; // gentle plains around camp (every dimension's rift-camp)
  const dimKey = (typeof S !== 'undefined' && S && S.dimension && DIMENSIONS[S.dimension]) ? S.dimension : 'overworld';
  const dim = DIMENSIONS[dimKey];
  // HOME SEA: guarantee one great water body NE of camp so every hero can swim, fish and brave the cold middle early
  if (dimKey === 'overworld') {
    const hdx = rx - 2, hdy = ry + 1;
    if (hdx * hdx + hdy * hdy <= 2.6) {
      const hh = hash2(rx, ry, 2024);
      return hh < 0.6 ? (biomeById('ocean') || BIOMES[10]) : (biomeById('lake') || BIOMES[11]);
    }
  }
  // BIG WATER BODIES: a smooth sea-mask over region space clusters many neighbouring
  // water regions into one true sea/ocean (or a broad lake), never scattered puddles.
  const seaN = valueNoise(rx * 0.22 + dimKey.length * 3.7, ry * 0.22 + dim.seed * 0.001, 31337 + dim.seed);
  const seaN2 = valueNoise(rx * 0.55, ry * 0.55, 777 + dim.seed);
  if (seaN + seaN2 * 0.25 > dim.seaT) {
    const h = hash2(rx, ry, 555 + dim.seed);
    if (h < 0.55) return biomeById('ocean') || BIOMES[10];
    if (h < 0.82) return biomeById('lake') || BIOMES[11];
    return biomeById('sky') || BIOMES[9];
  }
  let pool = BIOMES;
  if (dim.pool) {
    pool = BIOMES.filter(function (b) { return !b.water && dim.pool.indexOf(b.decor) >= 0; });
    if (!pool.length) pool = BIOMES.filter(function (b) { return !b.water; });
  } else {
    pool = BIOMES.filter(function (b) { return !b.water; });
  }
  const idx = Math.floor(hash2(rx, ry, 777 + dim.seed) * pool.length) % pool.length;
  return pool[idx];
}
