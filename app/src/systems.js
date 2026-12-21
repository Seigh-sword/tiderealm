/* ---------------- audio (tiny synth) ---------------- */
let audioCtx = null, lastSfx = {};
function initAudio() {
  if (!audioCtx) { try { audioCtx = new (window.AudioContext || window.webkitAudioContext)(); } catch (e) { audioCtx = null; } }
  if (audioCtx && audioCtx.state === 'suspended') audioCtx.resume();
  if (typeof applyMusicEnabled === 'function') applyMusicEnabled();
}
function tone(freq, dur, type, vol, delay, slideTo) {
  if (!audioCtx || S.muted || SETTINGS.sound === false) return;
  const t0 = audioCtx.currentTime + (delay || 0);
  const o = audioCtx.createOscillator(), g = audioCtx.createGain();
  o.type = type || 'sine'; o.frequency.setValueAtTime(freq, t0);
  if (slideTo) o.frequency.exponentialRampToValueAtTime(Math.max(20, slideTo), t0 + dur);
  g.gain.setValueAtTime((vol || 0.08) * (SETTINGS.sfxVol === 'low' ? 0.4 : SETTINGS.sfxVol === 'medium' ? 0.75 : 1), t0);
  g.gain.exponentialRampToValueAtTime(0.0001, t0 + dur);
  o.connect(g); g.connect(audioCtx.destination);
  o.start(t0); o.stop(t0 + dur + 0.02);
}
function sfx(kind) {
  if (!audioCtx || S.muted || SETTINGS.sound === false) return;
  const now = performance.now();
  const gap = kind === 'hit' || kind === 'mine' ? 55 : 0;
  if (lastSfx[kind] && now - lastSfx[kind] < gap) return;
  lastSfx[kind] = now;
  if (kind === 'hit') tone(180 + Math.random() * 60, 0.09, 'square', 0.05, 0, 90);
  else if (kind === 'mine') tone(320 + Math.random() * 120, 0.07, 'triangle', 0.06, 0, 160);
  else if (kind === 'pickup') { tone(660, 0.09, 'sine', 0.07); tone(990, 0.12, 'sine', 0.07, 0.07); }
  else if (kind === 'coin') { tone(880, 0.07, 'sine', 0.06); tone(1320, 0.14, 'sine', 0.06, 0.06); }
  else if (kind === 'hurt') tone(140, 0.16, 'sawtooth', 0.09, 0, 70);
  else if (kind === 'level') { [523, 659, 784, 1046].forEach((f, i) => tone(f, 0.16, 'triangle', 0.09, i * 0.09)); }
  else if (kind === 'quest') { tone(784, 0.12, 'sine', 0.08); tone(1046, 0.2, 'sine', 0.08, 0.1); }
  else if (kind === 'boss') { tone(98, 0.5, 'sawtooth', 0.12, 0, 65); tone(147, 0.5, 'sawtooth', 0.08, 0.12, 98); }
  else if (kind === 'buy') { tone(740, 0.08, 'triangle', 0.08); tone(1108, 0.16, 'triangle', 0.08, 0.07); }
  else if (kind === 'dash') tone(500, 0.14, 'sine', 0.05, 0, 1100);
  else if (kind === 'heal') { tone(520, 0.15, 'sine', 0.07, 0, 880); tone(780, 0.2, 'sine', 0.06, 0.1, 1180); }
}

/* ---------------- save / load ---------------- */
function save() {
  try {
    try { if (typeof RT !== 'undefined' && RT.pets) S.pets = RT.pets.map(function (p) { return { name: p.name, species: p.species, x: Math.round(p.x), y: Math.round(p.y), lvl: p.lvl || 1, evo: p.evo || 0, xp: p.xp || 0 }; }); } catch (e2) {}
    if (CUR_WORLD_ID) { localStorage.setItem(worldSaveKey(CUR_WORLD_ID), JSON.stringify(S)); registerWorldSummary(); } else { localStorage.setItem(SAVE_KEY, JSON.stringify(S)); }
  } catch (e) { /* storage full/blocked */ }
}
function loadSave() {
  try {
    const raw = localStorage.getItem(CUR_WORLD_ID ? worldSaveKey(CUR_WORLD_ID) : SAVE_KEY);
    if (!raw) return false;
    const data = JSON.parse(raw);
    if (!data || data.v !== 1) return false;
    S = Object.assign(freshState(), data);
    S.equip = Object.assign({ weapon: 1, pick: 1, armor: 1, boots: 1, amulet: 1 }, data.equip || {});
    S.stats = Object.assign({ kills: 0, mined: 0, bosses: 0, sold: 0, playTime: 0, fishCaught: 0, cooked: 0, built: 0, planted: 0, harvested: 0, tamed: 0, slept: 0, goldEarned: 0, music: 0, rides: 0, animalsUsed: 0, gemsEarned: 0, chestsOpened: 0, gearFound: 0, forged: 0, enchanted: 0, watered: 0, spicedCooked: 0, milled: 0 }, data.stats || {});
    if (!Array.isArray(S.gear)) S.gear = [];
    S.gearEq = Object.assign({ weapon: -1, pick: -1, armor: -1, boots: -1, amulet: -1 }, data.gearEq || {});
    if (S.gems == null) S.gems = 0;
    if (S.keys == null) S.keys = 0;
    if (S.bandages == null) S.bandages = 0;
    S.stock = Object.assign({ campfire: 0, tent: 0, torch: 0, fence: 0, wall: 0, floor: 0, lamp: 0, bench: 0, flower: 0, barrel: 0, table: 0, scarecrow: 0, bandage: 0, elixir: 0, blockWood: 0, blockStone: 0, blockIron: 0, blockGold: 0, blockCrystal: 0, blockVoid: 0, house: 0, barn: 0, windmill: 0, market: 0, tower: 0 }, data.stock || {});
    if (!S.parts) S.parts = {};
    if (!S.enchStones || typeof S.enchStones !== 'object') S.enchStones = {};
    if (!S.charmLvl || typeof S.charmLvl !== 'object') S.charmLvl = {};
    // migrate old unique charms into leveled charms
    if (S.owned && !S.charmLvl.wardCharm && S.owned.wardCharm) S.charmLvl.wardCharm = 1;
    if (S.owned && !S.charmLvl.horseshoe && S.owned.horseshoe) S.charmLvl.horseshoe = 1;
    if (S.owned && !S.charmLvl.featherCape && S.owned.featherCape) S.charmLvl.featherCape = 1;
    if (['sword', 'pick', 'hand', 'hoe'].indexOf(S.toolMode) < 0) S.toolMode = 'sword';
    if (!S.pantry || typeof S.pantry !== 'object') S.pantry = {};
    if (S.canCharges == null) S.canCharges = 0;
    if (!S.selCrop) S.selCrop = 'sugarcane';
    if (!S.appearance || typeof S.appearance !== 'object') S.appearance = { outfit: 0, skin: 1, hat: 0 };
    if (S.charName == null) S.charName = '';
    if (!S.petMode) S.petMode = 'follow';
    if (S.lastDailyDay == null) S.lastDailyDay = -1;
    if (!S.selBlock) S.selBlock = 'blockWood';
    if (S.guideStep == null) S.guideStep = 0;
    if (S.guideDone == null) S.guideDone = false;
    if (S.guideStartBiome === undefined) S.guideStartBiome = null;
    if (!Array.isArray(S.bossDex)) S.bossDex = [];
    if (!Array.isArray(S.seenMobs)) S.seenMobs = [];
    if (!Array.isArray(S.gearDex)) S.gearDex = [];
    if (!Array.isArray(S.animalDex)) S.animalDex = [];
    if (S.ngPlus == null) S.ngPlus = 0;
    MATERIALS.forEach(m => { if (S.inv[m.id] == null) S.inv[m.id] = 0; });
    if (S.rodGrade == null) S.rodGrade = (S.owned && S.owned.rod) ? 0 : -1;
    if (!Array.isArray(S.storySeen)) S.storySeen = [];
    if (!Array.isArray(S.storyLog)) S.storyLog = [];
    if (!S.storyFlags || typeof S.storyFlags !== 'object') S.storyFlags = {};
    if (!S.dimension || !DIMENSIONS[S.dimension]) S.dimension = 'overworld';
    if (S.kingdomLevelSeen == null) S.kingdomLevelSeen = 0;
    if (!Array.isArray(S.dimsVisited)) S.dimsVisited = ['overworld'];
    if (!S.worldName) { const we = CUR_WORLD_ID ? worldEntry(CUR_WORLD_ID) : null; S.worldName = we ? we.name : 'WORLD 1'; }
    if (!Array.isArray(S.quests)) S.quests = [];
    return true;
  } catch (e) { return false; }
}
function hasSave() { try { return !!(CUR_WORLD_ID && localStorage.getItem(worldSaveKey(CUR_WORLD_ID))) || loadWorldsIndex().worlds.length > 0; } catch (e) { return false; } }
function wipeSave() { try { if (CUR_WORLD_ID) localStorage.removeItem(worldSaveKey(CUR_WORLD_ID)); else localStorage.removeItem(SAVE_KEY); } catch (e) {} }

/* ---------------- canvas setup ---------------- */
const canvas = $id('gameCanvas'), ctx = canvas.getContext('2d');
const mmCanvas = $id('minimap'), mmCtx = mmCanvas.getContext('2d');
let W = 0, H = 0, DPR = 1;
function resize() {
  const qcap = (typeof SETTINGS !== 'undefined' && SETTINGS) ? (SETTINGS.quality === 'low' ? 1 : (SETTINGS.quality === 'medium' ? 1.5 : 2)) : 2;
  DPR = Math.min(window.devicePixelRatio || 1, qcap);
  W = window.innerWidth; H = window.innerHeight;
  canvas.width = Math.round(W * DPR); canvas.height = Math.round(H * DPR);
  canvas.style.width = W + 'px'; canvas.style.height = H + 'px';
  ctx.setTransform(DPR, 0, 0, DPR, 0, 0);
}
window.addEventListener('resize', resize);
resize();

/* ---------------- runtime (non-saved) ---------------- */
const RT = {
  started: false, paused: false, panelOpen: false, panelTab: 'bag',
  camX: 0, camY: 0, time: 0,
  keys: new Set(), joyVec: { x: 0, y: 0 }, joyActive: false,
  actionHeld: false, atkCd: 0, swingT: 0, hurtFlash: 0,
  dashCd: 0, dashT: 0, dashDx: 0, dashDy: 0,
  moveDx: 0, moveDy: 0,
  particles: [], floaters: [], projectiles: [],
  boss: null, bossShootT: 4, bossSummonT: 7, pets: [], mounted: null, fishing: null, swimming: false, calmUntil: 0, thunderT: 0, tamableNear: false, fluteCd: 0, npcCd: {}, achT: 0,
  shake: 0, saveT: 0, pruneT: 0, mmT: 0, hudT: 0, guideMoved: false, hintCd: 0,
  target: null, // {type:'enemy'|'node', ref}
  deadT: 0,
};
const cam = () => RT.camX, camY = () => RT.camY;

/* ---------------- fx ---------------- */
function particleMul() {
  let m = 1;
  if (typeof SETTINGS !== 'undefined' && SETTINGS) {
    if (SETTINGS.particles === 'off') m = 0;
    else if (SETTINGS.particles === 'reduced') m = 0.4;
    if (SETTINGS.quality === 'low') m *= 0.35;
    else if (SETTINGS.quality === 'medium') m *= 0.7;
  }
  return m;
}
function qualityLevel() { return (typeof SETTINGS !== 'undefined' && SETTINGS && SETTINGS.quality) || 'high'; }
function burst(x, y, color, n, spd, size, life) {
  n = Math.round((n || 0) * particleMul());
  for (let i = 0; i < n; i++) {
    if (RT.particles.length > 420) break;
    const a = Math.random() * Math.PI * 2, s = (0.3 + Math.random() * 0.7) * (spd || 120);
    RT.particles.push({ x, y, vx: Math.cos(a) * s, vy: Math.sin(a) * s - 30, life: 0, max: (life || 0.6) * (0.5 + Math.random() * 0.8), size: (size || 4) * (0.6 + Math.random() * 0.8), color });
  }
}
function floater(x, y, text, color, size) {
  if (RT.floaters.length > 60) RT.floaters.shift();
  RT.floaters.push({ x, y: y - 18, text: PixelSprites.stripEmoji(text), color: color || '#fff', size: size || 15, life: 0, max: 1.15 });
}
function toast(msg, cls) {
  const ctn = $id('toastCtn');
  const el = document.createElement('div');
  el.className = 'toast' + (cls ? ' ' + cls : '');
  el.textContent = PixelSprites.stripEmoji(msg);
  ctn.appendChild(el);
  while (ctn.children.length > 3) ctn.removeChild(ctn.firstChild);
  setTimeout(() => { el.classList.add('out'); setTimeout(() => { if (el.parentNode) el.remove(); }, 340); }, 2300);
}

/* ---------------- core gain events ---------------- */
function gainXp(n) {
  n = Math.round(n * ((P && P.gear && P.gear.xpMul) || 1) * (1 + 0.06 * echoRelicLvl('scholar')));
  S.xp += n;
  if (S.xp < P.xpNext) return;
  // BATCH level-ups: late bosses grant astronomical XP - never do DOM work per level
  let levels = 0;
  while (S.xp >= P.xpNext && levels < 200000) {
    S.xp -= P.xpNext;
    S.level++; S.points += 2; levels++;
    P.xpNext = xpNextFor(S.level);
  }
  calcPlayer();
  S.hp = Math.min(P.maxHp, S.hp + P.maxHp * 0.35);
  sfx('level');
  const lf = $id('levelFlash');
  $id('levelFlashText').innerHTML = 'LEVEL UP! LV ' + S.level + '<div style="font-size:11px;color:#fff;text-shadow:2px 2px 0 #05070f">+' + (levels * 2) + ' SKILL POINTS - SPEND IN BAG</div>';
  lf.classList.remove('hidden');
  const inner = lf.firstElementChild;
  inner.style.animation = 'none'; void inner.offsetWidth; inner.style.animation = '';
  setTimeout(() => lf.classList.add('hidden'), 1450);
  burst(S.x, S.y, '#ffd666', 36, 200, 5, 0.9);
  burst(S.x, S.y - 12, '#7ad7e8', 22, 160, 4, 0.8);
  burst(S.x, S.y + 6, '#f28aa8', 18, 140, 3.5, 0.7);
  floater(S.x, S.y - 34, 'LEVEL ' + S.level + '!', '#ffd666', 20);
  toast('⭐ Level ' + S.level + '! +' + (levels * 2) + ' skill points', 'good');
}
function gainGold(n, x, y) {
  n = Math.max(1, Math.round(n * ((P && P.gear && P.gear.goldMul) || 1) * (1 + 0.08 * skillRank('greed')) * (1 + 0.06 * echoRelicLvl('greed'))));
  S.gold += n;
  S.stats.goldEarned = (S.stats.goldEarned || 0) + n;
  if (x != null) floater(x, y, '+' + fmt(n) + ' 🪙', '#ffd666', 14);
}
function gainMat(matId, n, x, y) {
  S.inv[matId] = (S.inv[matId] || 0) + n;
  const m = MAT[matId];
  if (m) floater(x, y, '+' + n + ' ' + m.icon + ' ' + m.name, '#fff', 14);
}
function healPlayer(frac, label) {
  const amt = Math.round(P.maxHp * frac);
  S.hp = Math.min(P.maxHp, S.hp + amt);
  burst(S.x, S.y - 10, '#4ade80', 16, 90, 4, 0.6);
  sfx('heal');
  if (label) floater(S.x, S.y, label + ' +' + amt + ' ❤️', '#4ade80', 15);
  updateHud(true);
}
function hurtPlayer(rawDmg) {
  if (RT.deadT > 0) return;
  const dmg = Math.max(1, Math.round(rawDmg * (1 - P.reduction) * ((S.buffs && S.buffs.a > 0) ? 0.7 : 1)));
  S.hp -= dmg;
  RT.hurtFlash = 0.22; RT.shake = Math.max(RT.shake, 4); RT.lastHurtT = RT.time;
  floater(S.x, S.y - 6, '-' + dmg + ' ❤️', '#f87171', 15);
  sfx('hurt');
  if (S.hp <= 0) playerDie();
  updateHud(true);
}
function playerDie() {
  RT.deadT = 2.2;
  const lost = Math.floor(S.gold * 0.15);
  S.gold -= lost;
  burst(S.x, S.y, '#f87171', 40, 220, 5, 1);
  floater(S.x, S.y, '💀 You fainted!', '#f87171', 22);
  sfx('boss');
}
function respawn() {
  if (RT.delve && RT.delve.active) { RT.delve.active = false; toast('The Delve collapses behind you... loot kept.', 'bad'); }
  if (RT.rush && RT.rush.active) RT.rush.active = false;
  S.x = 0; S.y = 60;
  if (RT.boss) { RT.boss = null; S.nextBossAt = Math.floor(Math.sqrt(S.x * S.x + S.y * S.y)) + 1800; }
  RT.projectiles.length = 0;
  S.hp = P.maxHp;
  RT.camX = S.x; RT.camY = S.y;
  toast('🏕️ You wake up at camp. (Lost 15% gold)', 'bad');
  updateBossBar();
  updateHud(true);
}
/* ================= EXPANSION 10: RIFT DELVES, BOSS RUSH, EVENTS, WANDERING MERCHANT ================= */
function updateDelveChip() {
  const de = $id('delveEl');
  if (!de) return;
  if (RT.delve && RT.delve.active) { de.classList.remove('hidden'); de.textContent = RT.delve.trial ? 'BELL TRIAL - WAVE ' + RT.delve.wave + ' - ' + Math.max(0, Math.round(RT.time - (RT.delve.t0 || RT.time))) + 's (clear wave 5!)' : 'RIFT DELVE - WAVE ' + RT.delve.wave + ' (best ' + (S.delveBest || 0) + ')'; }
  else if (RT.rush && RT.rush.active) { de.classList.remove('hidden'); de.textContent = 'BOSS RUSH - WINS ' + RT.rush.wins + ' (best ' + (S.rushBest || 0) + ')'; }
  else de.classList.add('hidden');
}
function findDelveSpot() {
  for (let r = 0; r < 30000; r += 500) {
    for (let i = 0; i < 10; i++) {
      const a = i / 10 * Math.PI * 2;
      const x = Math.round(600000 + Math.cos(a) * r), y = Math.round(600000 + Math.sin(a) * r);
      if (isWaterAt(x, y)) continue;
      if (!isWaterAt(x + 200, y) && !isWaterAt(x - 200, y) && !isWaterAt(x, y + 200) && !isWaterAt(x, y - 200)) return { x: x, y: y };
    }
  }
  return { x: 600000, y: 600000 };
}
function enterDelve(trial) {
  initAudio();
  if (RT.delve && RT.delve.active) { exitDelve(true); return; }
  if (curDimKey() !== 'overworld') { toast('Rift Delves only open in the OVERWORLD', 'bad'); return; }
  if (RT.boss && !RT.boss.dead) { toast('Finish the boss here first - rifts hate interruptions', 'bad'); return; }
  const spot = RT.delveSpot || (RT.delveSpot = findDelveSpot());
  // the rift clears its arena: no wild depth-12 locals ambush you between waves
  const scx = Math.floor(spot.x / CHUNK), scy = Math.floor(spot.y / CHUNK);
  for (let cy2 = scy - 2; cy2 <= scy + 2; cy2++) for (let cx2 = scx - 2; cx2 <= scx + 2; cx2++) {
    const chc = genChunk(cx2, cy2);
    for (const e of chc.enemies) if (!e.delve) e.dead = true;
  }
  RT.delve = { active: true, x: spot.x, y: spot.y, wave: 0, inWave: false, nextT: RT.time + 1.2, fromX: S.x, fromY: S.y, trial: !!trial, t0: RT.time };
  S.x = spot.x; S.y = spot.y; RT.camX = spot.x; RT.camY = spot.y; RT.fishing = null; RT.mounted = null;
  toast(trial ? 'BELL TRIAL! Clear 5 waves as fast as you can for a medal - the clock is running.' : 'You step through the Rift Delve... waves are coming. Survive, loot every 5th wave, leave when you like. Death keeps your loot but ends the run.', 'good');
  sfx('boss');
  updateDelveChip();
  save();
}
function exitDelve(manual) {
  const d = RT.delve;
  if (!d || !d.active) return;
  d.active = false;
  if (RT.boss && RT.boss.isDelveBoss) { RT.boss = null; updateBossBar(); refreshBadges(); }
  S.x = d.fromX; S.y = d.fromY; RT.camX = S.x; RT.camY = S.y;
  toast('You climb out of the Rift Delve (wave ' + d.wave + ', best ' + (S.delveBest || 0) + '). Loot kept!', 'good');
  sfx('quest');
  updateDelveChip();
  save();
}
function spawnDelveWave(wave) {
  const d = RT.delve;
  const ch = genChunk(Math.floor(d.x / CHUNK), Math.floor(d.y / CHUNK));
  if (!ch) return;
  const n = wave % 5 === 0 ? 2 + wave : 3 + wave * 2;
  const lvl = 2 + wave * 2;
  for (let i = 0; i < n; i++) {
    const a = Math.random() * Math.PI * 2, dist = 250 + Math.random() * 160;
    const x = d.x + Math.cos(a) * dist, y = d.y + Math.sin(a) * dist;
    if (isWaterAt(x, y)) continue;
    const def = GENERATED_MOBS[Math.floor(Math.random() * GENERATED_MOBS.length)];
    const hpv = Math.round(def.hp * levelScale(lvl));
    ch.enemies.push({
      x: x, y: y, vx: 0, vy: 0, def: def, lvl: lvl, elite: (wave % 3 === 0 && i === 0),
      hp: hpv, maxHp: hpv,
      dmg: Math.round(def.dmg * (1 + (lvl - 1) * 0.22)), spd: def.spd * (0.9 + Math.random() * 0.25), scale: 1,
      atkCd: 0, shootCd: 1 + Math.random() * 2, wanderT: Math.random() * 3, wx: x, wy: y, dead: false, flash: 0, wob: Math.random() * 6, delve: true,
    });
    burst(x, y - 6, '#c9a8ff', 8, 120, 4, 0.5);
  }
  if (wave % 5 === 0) spawnDelveBoss(wave);
  toast('DELVE WAVE ' + wave + (wave % 5 === 0 ? ' - THE GUARDIAN STIRS!' : ''), wave % 5 === 0 ? 'bad' : 'good');
  sfx('boss');
}
function spawnDelveBoss(wave) {
  const d = RT.delve;
  const n = wave + 1;
  const st = bossStatsFor(n, 3);
  const rr = bossRosterFor(n);
  RT.boss = {
    x: d.x + 240, y: d.y, vx: 0, vy: 0, isBoss: true, isDelveBoss: true, bossNum: n, name: bossNameFor(n),
    icon: PixelSprites.BOSS_SPRITES[rr.sprIdx].s, sprIdx: rr.sprIdx, pal: rr.pal,
    lvl: st.lvl, hp: st.hp, maxHp: st.hp, dmg: st.dmg, xp: st.xp, gold: st.gold,
    spd: 84 + Math.min(40, n * 1.5), atkCd: 0, flash: 0, dead: false, wob: 0,
  };
  RT.bossShootT = 4; RT.bossSummonT = 8;
  updateBossBar();
  refreshBadges();
}
function delveBossDown(b) {
  gainXp(b.xp);
  gainGold(b.gold, b.x, b.y - 40);
  gainGems(3, b.x, b.y - 70);
  burst(b.x, b.y, '#c9a8ff', 50, 300, 6, 1);
  sfx('level');
  toast('DELVE GUARDIAN DOWN! The rift coughs up its hoard...', 'good');
  RT.boss = null;
  updateBossBar();
  refreshBadges();
  save();
}
function delveTick() {
  const d = RT.delve;
  if (!d || !d.active) return;
  // count straight from the spot chunks (the frame snapshot lags one frame behind a fresh spawn)
  let minions = 0;
  const dcx = Math.floor(d.x / CHUNK), dcy = Math.floor(d.y / CHUNK);
  for (let cy2 = dcy - 1; cy2 <= dcy + 1; cy2++) for (let cx2 = dcx - 1; cx2 <= dcx + 1; cx2++) {
    const chc = genChunk(cx2, cy2);
    for (const e of chc.enemies) if (e.delve && !e.dead) minions++;
  }
  const bossAlive = !!(RT.boss && !RT.boss.dead && RT.boss.isDelveBoss);
  if (minions > 0 || bossAlive) return;
  if (!d.inWave) {
    if (RT.time < d.nextT) return;
    d.wave++;
    d.inWave = true;
    spawnDelveWave(d.wave);
    updateDelveChip();
    return;
  }
  d.inWave = false;
  d.nextT = RT.time + 2.5;
  S.stats.delveWaves = (S.stats.delveWaves || 0) + 1;
  if (d.wave > (S.delveBest || 0)) S.delveBest = d.wave;
  gainGold(Math.round(120 + d.wave * 40), S.x, S.y - 30);
  if (d.wave % 5 === 0) {
    gainGems(3 + Math.floor(d.wave / 5), S.x, S.y - 50);
    addGear(genGear(clamp(depthAt(S.x, S.y), 1, 12), d.wave % 10 === 0), S.x, S.y);
    toast('DELVE WAVE ' + d.wave + ' CLEARED - guardian cache opened (gems + gear)!', 'good');
  } else toast('DELVE WAVE ' + d.wave + ' cleared! Breathe... next wave soon.', 'good');
  sfx('quest');
  if (d.trial && d.wave >= 5) { finishTrial(d); return; }
  updateDelveChip();
  save();
}
function rushStart() {
  initAudio();
  if (RT.rush && RT.rush.active) { rushStop(); return; }
  if (RT.boss && !RT.boss.dead) { toast('A boss is already here - finish it first', 'bad'); return; }
  RT.rush = { active: true, wins: 0 };
  toast('BOSS RUSH! Bosses come one after another. Each win restores 25% HP. Your roster number does not move. End it any time in the LIFE tab.', 'good');
  spawnRushBoss();
  updateDelveChip();
}
function spawnRushBoss() {
  if (!RT.rush || !RT.rush.active) return;
  const w = RT.rush.wins;
  const n = S.bossNum + w;
  const st = bossStatsFor(n, depthAt(S.x, S.y));
  const rr = bossRosterFor(n);
  const ang = S.face || 0;
  RT.boss = {
    x: S.x + Math.cos(ang) * 330, y: S.y + Math.sin(ang) * 330, vx: 0, vy: 0, isBoss: true, isRush: true, bossNum: n, name: bossNameFor(n),
    icon: PixelSprites.BOSS_SPRITES[rr.sprIdx].s, sprIdx: rr.sprIdx, pal: rr.pal,
    lvl: st.lvl, hp: st.hp, maxHp: st.hp, dmg: st.dmg, xp: st.xp, gold: st.gold,
    spd: (76 + Math.min(40, n * 1.5)) * rr.spdMul, atkCd: 0, flash: 0, dead: false, wob: 0,
  };
  RT.bossShootT = 4; RT.bossSummonT = 8;
  updateBossBar();
  refreshBadges();
  toast('RUSH BOSS #' + (w + 1) + ' - ' + RT.boss.name + '!', 'bad');
  sfx('boss');
}
function rushBossDown(b) {
  if (!RT.rush) RT.rush = { active: true, wins: 0 };
  RT.rush.wins++;
  S.stats.rushWins = RT.rush.wins;
  S.rushBest = Math.max(S.rushBest || 0, RT.rush.wins);
  gainXp(Math.round(b.xp * 0.6));
  gainGold(Math.round(b.gold * 0.5), b.x, b.y - 40);
  if (RT.rush.wins % 5 === 0) { gainGems(5, b.x, b.y - 70); toast('RUSH STREAK x' + RT.rush.wins + ': +5 GEMS!', 'good'); }
  S.hp = Math.min(P.maxHp, S.hp + P.maxHp * 0.25);
  burst(b.x, b.y, '#ffd666', 50, 280, 6, 1);
  sfx('level');
  toast('RUSH WIN ' + RT.rush.wins + '! (+25% HP restored)', 'good');
  RT.boss = null;
  updateBossBar();
  refreshBadges();
  updateDelveChip();
  save();
  if (RT.rush.active) setTimeout(function () { if (RT.rush && RT.rush.active && !RT.boss) spawnRushBoss(); }, 1500);
}
function rushStop() {
  if (RT.rush) RT.rush.active = false;
  if (RT.boss && RT.boss.isRush) { RT.boss = null; updateBossBar(); refreshBadges(); }
  toast('Boss Rush ended (best: ' + (S.rushBest || 0) + ')');
  updateDelveChip();
  save();
}
function spawnMerchant() {
  const a = Math.random() * Math.PI * 2, dist = 380;
  const x = S.x + Math.cos(a) * dist, y = S.y + Math.sin(a) * dist;
  const pool = [
    { kind: 'gear', label: 'MYSTERY GEAR', cost: 900 },
    { kind: 'gems', label: '5 GEMS', cost: 700, n: 5 },
    { kind: 'potions', label: '3 POTIONS', cost: 150, n: 3 },
    { kind: 'starshard', label: '3 STARSHARDS', cost: 450, n: 3 },
    { kind: 'keys', label: '2 GOLD KEYS', cost: 350, n: 2 },
    { kind: 'stone', label: 'ENCHANT STONE', cost: 500 },
  ];
  const stock = [];
  while (stock.length < 4) { const it = pool[Math.floor(Math.random() * pool.length)]; if (!stock.some(function (s) { return s.kind === it.kind; })) stock.push(Object.assign({}, it, { sold: false })); }
  RT.merchant = { x: x, y: y, t: 180, stock: stock, name: 'SOLACE THE WANDERER' };
  toast('A WANDERING MERCHANT appears nearby! Walk up and tap HIT/MINE to browse her wares (LIFE tab).', 'good');
  sfx('quest');
}
function buyMerchant(i) {
  initAudio();
  const m = RT.merchant;
  if (!m) return;
  const it = m.stock[i];
  if (!it || it.sold) return;
  if (Math.hypot(S.x - m.x, S.y - m.y) > 280) { toast('Walk closer to the merchant', 'bad'); return; }
  if (S.gold < it.cost) { toast('Need ' + fmt(it.cost) + ' gold', 'bad'); return; }
  S.gold -= it.cost;
  it.sold = true;
  if (it.kind === 'gear') addGear(genGear(depthAt(S.x, S.y), true), m.x, m.y - 20);
  else if (it.kind === 'gems') gainGems(it.n, m.x, m.y - 20);
  else if (it.kind === 'potions') { S.potions += it.n; floater(m.x, m.y - 30, '+' + it.n + ' POTIONS', '#f28aa8', 13); }
  else if (it.kind === 'starshard') gainMat('starshard', it.n, m.x, m.y - 20);
  else if (it.kind === 'keys') { S.keys += it.n; floater(m.x, m.y - 30, '+' + it.n + ' KEYS', '#ffd94d', 13); }
  else if (it.kind === 'stone') { S.enchStones = S.enchStones || {}; const traits = ['burning', 'frost', 'vampiric', 'greedy', 'lucky', 'swift', 'mighty', 'scholar', 'miner']; const tr = traits[Math.floor(Math.random() * traits.length)]; S.enchStones[tr] = (S.enchStones[tr] || 0) + 1; toast('Got a ' + tr.toUpperCase() + ' enchant stone!', 'good'); }
  toast('Bought ' + it.label + '!', 'good');
  sfx('coin');
  save();
}
function spawnMeteorNode() {
  const a = Math.random() * Math.PI * 2, dist = 250 + Math.random() * 450;
  const x = Math.round(S.x + Math.cos(a) * dist), y = Math.round(S.y + Math.sin(a) * dist);
  if (isWaterAt(x, y)) return null;
  const ch = genChunk(Math.floor(x / CHUNK), Math.floor(y / CHUNK));
  if (!ch || !ch.nodes) return null;
  const n = { kind: 'meteor', mat: 'starshard', x: x, y: y, hp: 24, maxHp: 24, seed: Math.random() * 1000, deadUntil: 0, wobble: 0, goldC: false };
  ch.nodes.push(n);
  burst(x, y - 8, '#ffe99a', 16, 160, 4, 0.7);
  floater(x, y - 24, 'STARFALL!', '#ffe99a', 13);
  sfx('mine');
  return n;
}
function checkDexMilestones() {
  S.dexMile = S.dexMile || {};
  const defs = [['mobs', (S.seenMobs || []).length, 204], ['fish', (S.dexFish || []).length, 12], ['crops', (S.dexCrops || []).length, CROPS.length], ['biomes', (S.dexBiomes || []).length, BIOMES.length]];
  const marks = [0.25, 0.5, 0.75, 1];
  for (let di = 0; di < defs.length; di++) {
    const key = defs[di][0], have = defs[di][1], total = defs[di][2];
    for (let mi = 0; mi < 4; mi++) {
      const mk = key + mi;
      if (S.dexMile[mk]) continue;
      if (total > 0 && have / total >= marks[mi]) {
        S.dexMile[mk] = true;
        const goldAmt = 200 * (mi + 1);
        S.gold += goldAmt; S.stats.goldEarned = (S.stats.goldEarned || 0) + goldAmt;
        if (mi === 3) gainGems(3);
        toast('DEX ' + key.toUpperCase() + ' ' + Math.round(marks[mi] * 100) + '% complete! +' + fmt(goldAmt) + ' gold' + (mi === 3 ? ' +3 GEMS' : ''), 'good');
        sfx('quest');
      }
    }
  }
}
function checkRankUp() {
  const r = rankIdx();
  if (r > (S.rankShown || 0)) {
    S.rankShown = r;
    const goldAmt = 300 * (r + 1);
    S.gold += goldAmt; S.stats.goldEarned = (S.stats.goldEarned || 0) + goldAmt;
    if (r > 0) gainGems(r);
    toast('EXPLORER RANK UP: ' + RANKS[r].t + '! +' + fmt(goldAmt) + ' gold' + (r > 0 ? ' +' + r + ' GEMS' : ''), 'good');
    sfx('level');
    save();
  }
}
function exp10Tick() {
  // seasonal festivals: the first day of every season (seasons last 5 days)
  if ((S.dayCount - 1) % 5 === 0 && RT.festDay !== S.dayCount) {
    RT.festDay = S.dayCount; RT.festival = seasonIdx();
    const fests = [
      { n: 'BLOSSOM FESTIVAL', d: 'Golden monsters wander twice as often today!' },
      { n: 'SUNFAIR', d: 'Fish bite eagerly in the warm water today!' },
      { n: 'HARVEST FAIR', d: 'Every harvest yields +1 extra today!' },
      { n: 'FROST FAIR', d: 'Rare fish glitter in the icy water today!' },
    ];
    const f = fests[RT.festival];
    toast(f.n + '! ' + f.d, 'good'); sfx('quest');
  }
  if (!S.hunt) genHunt();
  if (RT.swimming) { const wi = cachedWaterInfo(S.x, S.y); if (wi && wi.temp <= 8) S.stats.coldSwims = (S.stats.coldSwims || 0) + 1; }
  advanceQuestline();
  if (!S.jobs || S.jobs.day !== S.dayCount) genJobs();
  const bid = biomeAt(S.x, S.y).id;
  S.dexBiomes = S.dexBiomes || [];
  if (S.dexBiomes.indexOf(bid) < 0) S.dexBiomes.push(bid);
  checkDexMilestones();
  checkRankUp();
  if (daylight() < 0.35 && RT.bmDay !== S.dayCount) {
    RT.bmDay = S.dayCount;
    if (Math.random() < 0.14) { RT.bloodMoonDay = S.dayCount; toast('BLOOD MOON... the night shift doubles tonight. Night kills may drop gems.', 'bad'); sfx('boss'); }
  }
  if (RT.meteorT > 0) {
    RT.meteorT--;
    if (RT.meteorT % 3 === 0) spawnMeteorNode();
    if (RT.meteorT === 0) toast('The starfall ends. The ground keeps its sparks - mine the glowing rocks!', 'good');
  } else if (Math.random() < 0.0018 && daylight() > 0.3) {
    RT.meteorT = 45;
    toast('STARFALL! Meteors are raining STARSHARDS near you - mine the glowing rocks!', 'good');
    sfx('quest');
  }
  if (RT.merchant) {
    RT.merchant.t--;
    RT.merchant.x += (S.x - RT.merchant.x) * 0.002;
    if (RT.merchant.t <= 0 || dist2(S.x, S.y, RT.merchant.x, RT.merchant.y) > 1600 * 1600) { RT.merchant = null; toast('The wandering merchant drifts on...'); }
  } else if (Math.random() < 0.0012 && daylight() > 0.4) spawnMerchant();
  let nearTotem = null;
  for (const st of (S.structures || [])) {
    if ((st.dim || 'overworld') !== curDimKey()) continue;
    const dd = dist2(S.x, S.y, st.x, st.y);
    if (dd > 1300 * 1300) continue;
    if (st.type === 'sprinkler') { for (const c of (S.crops || [])) if ((c.dim || 'overworld') === curDimKey() && dist2(c.x, c.y, st.x, st.y) < 240 * 240) c.moisture = 95; }
    else if (st.type === 'beehive') { st.hiveT = (st.hiveT || 0) + 1; if (st.hiveT >= 45) { st.hiveT = 0; st.stored = Math.min(3, (st.stored || 0) + 1); } }
    else if (st.type === 'totem' && dd < 220 * 220) nearTotem = st;
  }
  if (nearTotem) {
    RT.totemT = (RT.totemT || 0) + 1;
    if (RT.totemT >= 20) {
      RT.totemT = 0;
      let best = null, bd = 750 * 750;
      for (const n of currentVisible.nodes) {
        if (RT.time < n.deadUntil) continue;
        if (n.kind !== 'ore' && n.kind !== 'crystal') continue;
        const d2 = dist2(S.x, S.y, n.x, n.y);
        if (d2 < bd) { bd = d2; best = n; }
      }
      if (best) {
        const ang = Math.atan2(best.y - S.y, best.x - S.x);
        const dirs = ['east', 'southeast', 'south', 'southwest', 'west', 'northwest', 'north', 'northeast'];
        const di = ((Math.round(ang / (Math.PI / 4)) % 8) + 8) % 8;
        toast('The totem hums: ore lies ' + dirs[di] + ' (~' + Math.round(Math.sqrt(bd)) + 'm)', 'good');
        burst(nearTotem.x, nearTotem.y - 30, '#67e8f9', 8, 90, 3, 0.5);
      }
    }
  }
  delveTick();
}
function finishTrial(d) {
  const secs = Math.max(1, Math.round(RT.time - (d.t0 || RT.time)));
  S.trialMedals = S.trialMedals || {};
  if (!S.trialBest || secs < S.trialBest) S.trialBest = secs;
  let medal = null, reward = '';
  if (secs < 75 && !S.trialMedals.gold) { medal = 'GOLD'; S.trialMedals.gold = true; gainGems(5, S.x, S.y - 60); addGear(genGear(clamp(depthAt(S.x, S.y), 1, 12), true), S.x, S.y); reward = ' +5 gems + epic gear!'; }
  else if (secs < 130 && !S.trialMedals.silver) { medal = 'SILVER'; S.trialMedals.silver = true; gainGems(3, S.x, S.y - 60); reward = ' +3 gems!'; }
  else if (secs < 200 && !S.trialMedals.bronze) { medal = 'BRONZE'; S.trialMedals.bronze = true; gainGems(1, S.x, S.y - 60); reward = ' +1 gem!'; }
  toast('BELL TRIAL COMPLETE in ' + secs + 's!' + (medal ? ' ' + medal + ' MEDAL' + reward : ' (best: ' + S.trialBest + 's)'), 'good');
  sfx('level');
  burst(S.x, S.y - 10, '#ffd94d', 50, 300, 6, 1);
  exitDelve(true);
  save();
}
/* ================= EXPANSION 11: ASCENSION, STREAKS, HUNTS ================= */
function echoGainFor() {
  return Math.max(1, 2 + Math.max(0, (S.level || 1) - 12) + Math.floor((S.defeatedBosses || 0) / 3) + (S.ascensions || 0) * 2);
}
function canAscendNow() {
  if ((S.level || 1) < 12) return { ok: false, why: 'Reach LEVEL 12 to Ascend' };
  if (!nearStructure('bellshrine', 260)) return { ok: false, why: 'Stand by a BELL SHRINE (craft + place one)' };
  return { ok: true, why: '' };
}
function ascendNow() {
  const chk = canAscendNow();
  if (!chk.ok) { toast('Cannot Ascend: ' + chk.why, 'bad'); return false; }
  const gained = echoGainFor();
  S.echoes = (S.echoes || 0) + gained;
  S.ascensions = (S.ascensions || 0) + 1;
  S.level = 1; S.xp = 0; S.points = 0; S.skills = {}; S.str = 0; S.vit = 0; S.agi = 0;
  S.gold = 30; S.gear = []; S.gearEq = { weapon: -1, pick: -1, armor: -1, boots: -1, amulet: -1 };
  S.equip = { weapon: 1, pick: 1, armor: 1, boots: 1, amulet: 1 };
  S.potions = 2; S.food = 2; S.gems = S.gems || 0; S.keys = S.keys || 0;
  S.x = 0; S.y = 60; RT.camX = 0; RT.camY = 60; RT.boss = null;
  if (RT.delve && RT.delve.active) RT.delve.active = false;
  if (RT.rush && RT.rush.active) RT.rush.active = false;
  calcPlayer();
  S.hp = P.maxHp; S.hunger = 100; S.thirst = 100;
  burst(0, 40, '#ffd94d', 80, 340, 7, 1.4);
  burst(0, 20, '#7ad7e8', 50, 260, 5, 1.2);
  floater(0, 0, 'ASCENDED x' + S.ascensions + '!', '#ffd94d', 26);
  toast('ASCENSION ' + S.ascensions + '! The bell rings you new: level, gold and gear reset - your world, buildings, pets and Echoes (+' + gained + ') remain. Monsters and bosses now scale up (+35% per Ascension). Spend Echoes on relics below!', 'good');
  sfx('level');
  updateBossBar(); refreshBadges(); updateDelveChip(); updateHud(true);
  save();
  return true;
}
function buyRelic(id) {
  const def = ECHO_RELICS.find(function (r) { return r.id === id; });
  if (!def) return false;
  S.relics = S.relics || {};
  const lvl = S.relics[id] || 0;
  if (lvl >= def.max) { toast(def.name + ' is already max level (' + def.max + ')', 'bad'); return false; }
  const cost = def.cost * (lvl + 1);
  if ((S.echoes || 0) < cost) { toast('Need ' + cost + ' ECHOES for ' + def.name + ' Lv' + (lvl + 1) + ' (Ascend at a Bell Shrine to earn more)', 'bad'); return false; }
  S.echoes -= cost;
  S.relics[id] = lvl + 1;
  calcPlayer();
  toast(def.name + ' Lv' + (lvl + 1) + ' attuned! ' + def.desc, 'good');
  sfx('level');
  save();
  return true;
}
function claimStreak() {
  const today = new Date().toDateString();
  S.streak = S.streak || { last: '', count: 0, best: 0 };
  if (S.streak.last === today) { toast('Streak reward already claimed today - come back tomorrow!', 'bad'); return false; }
  const yest = new Date(Date.now() - 864e5).toDateString();
  S.streak.count = (S.streak.last === yest) ? (S.streak.count || 0) + 1 : 1;
  S.streak.last = today;
  S.streak.best = Math.max(S.streak.best || 0, S.streak.count);
  const goldAmt = 100 + 50 * Math.min(S.streak.count, 20);
  gainGold(goldAmt, S.x, S.y - 30);
  let extra = '';
  if (S.streak.count % 7 === 0) { gainGems(3, S.x, S.y - 50); extra = ' +3 GEMS (weekly!)'; }
  else if (S.streak.count % 3 === 0) { S.potions++; extra = ' +1 potion'; }
  toast('DAY ' + S.streak.count + ' STREAK! +' + fmt(goldAmt) + ' gold' + extra + ' - the realm rewards those who return.', 'good');
  sfx('quest');
  save();
  return true;
}
function genHunt() {
  S.killBySpecies = S.killBySpecies || {};
  const pool = (S.seenMobs && S.seenMobs.length) ? S.seenMobs : GENERATED_MOBS.map(function (m) { return m.name; });
  const sp = pool[Math.floor(Math.random() * pool.length)];
  const need = 8 + Math.floor(Math.random() * 8) + (S.ascensions || 0) * 3;
  S.hunt = { species: sp, base: S.killBySpecies[sp] || 0, need: need };
  return S.hunt;
}
function huntProgress() {
  if (!S.hunt) return 0;
  return Math.max(0, (S.killBySpecies[S.hunt.species] || 0) - (S.hunt.base || 0));
}
function claimHunt() {
  if (!S.hunt) { genHunt(); return false; }
  if (huntProgress() < S.hunt.need) { toast('Hunt not complete: ' + huntProgress() + '/' + S.hunt.need + ' ' + S.hunt.species + ' (find them further from camp!)', 'bad'); return false; }
  const goldAmt = 300 + S.hunt.need * 25 + (S.ascensions || 0) * 100;
  gainGold(goldAmt, S.x, S.y - 30);
  gainGems(2, S.x, S.y - 50);
  S.stats.huntsDone = (S.stats.huntsDone || 0) + 1;
  toast('HUNT COMPLETE! ' + S.hunt.species + ' culled x' + S.hunt.need + ' - +' + fmt(goldAmt) + ' gold +2 gems. A new hunt is posted!', 'good');
  sfx('quest');
  genHunt();
  save();
  return true;
}
function usePotion() {
  if (S.potions <= 0) { toast('🧪 No potions! Craft or buy one in 🎒 Bag', 'bad'); return false; }
  S.potions--; healPlayer(0.55, '🧪');
  return true;
}
function useFood() {
  if (S.food <= 0) { toast('🍎 No food! Gather berries 🌿 or defeat monsters', 'bad'); return false; }
  S.food--; S.hunger = clamp((S.hunger == null ? 100 : S.hunger) + 38, 0, 100); healPlayer(0.3, 'FOOD');
  guideEvent('eat');
  return true;
}

/* ---------------- combat / mining ---------------- */
function currentTool() { return (S.toolMode === 'pick' || S.toolMode === 'hand' || S.toolMode === 'hoe') ? S.toolMode : 'sword'; }
function toolHint(text) {
  if (RT.time < (RT.hintCd || 0)) return;
  RT.hintCd = RT.time + 2.6;
  floater(S.x, S.y - 30, text, '#ffd94d', 12);
}
function nearestTarget(nodes, enemies) {
  const mode = currentTool();
  const range2 = 105 * 105;
  if (mode === 'hoe') {
    // HOE is for farming: till a crop for faster growth and a bigger harvest. It never fights or mines.
    if (nearbyInteractD() <= 110 * 110) return { type: 'interact', ref: null, d: 0 };
    return null;
  }
  if (mode === 'sword') {
    // Swords are for killing — they never mine rocks or trees.
    let best = null, bestD = Infinity;
    for (const e of enemies) {
      if (e.dead) continue;
      const d = dist2(S.x, S.y, e.x, e.y);
      if (d < bestD) { bestD = d; best = { type: 'enemy', ref: e, d }; }
    }
    if (RT.boss && !RT.boss.dead) {
      const d = dist2(S.x, S.y, RT.boss.x, RT.boss.y);
      if (d <= 130 * 130 && d < bestD) { bestD = d; best = { type: 'boss', ref: RT.boss, d }; }
    }
    if (best && bestD <= range2) return best;
    // gentle interactions (animals, NPCs, crops, treasure, demolish) if nothing to fight
    if (nearbyInteractD() <= 95 * 95) return { type: 'interact', ref: null, d: 0 };
    return best && bestD <= 130 * 130 ? best : null;
  }
  if (mode === 'pick') {
    // Picks are for mining — they never hurt monsters.
    let bestNode = null, bnD = Infinity;
    const now = RT.time;
    for (const n of nodes) {
      if (now < n.deadUntil) continue;
      const d = dist2(S.x, S.y, n.x, n.y);
      if (d < bnD) { bnD = d; bestNode = n; }
    }
    if (bestNode && bnD <= range2) return { type: 'node', ref: bestNode, d: bnD };
    if (rodGradeOf() >= 0) { const wp = nearWaterPoint(S.x, S.y); if (wp) return { type: 'fishspot', ref: wp, d: 0 }; }
    if (nearbyInteractD() <= 95 * 95) return { type: 'interact', ref: null, d: 0 };
    return null;
  }
  // hand mode: interact / build only, no fighting or mining at all
  if (nearbyInteractD() <= 130 * 130) return { type: 'interact', ref: null, d: 0 };
  return null;
}
function nearbyInteractD() {
  let biD = Infinity;
  for (const p of currentVisible.passives) {
    if (p.dead) continue;
    const d = dist2(S.x, S.y, p.x, p.y);
    if (d < biD) biD = d;
  }
  for (const npc of NPCS) { const d = dist2(S.x, S.y, npc.x, npc.y); if (d < biD) biD = d; }
  for (const st of (S.structures || [])) { if (st.type === 'floor' && st.type.indexOf('block') !== 0) continue; const d = dist2(S.x, S.y, st.x, st.y); if (d < biD) biD = d; }
  const canWaterN = (S.owned && S.owned.wateringCan && (S.canCharges || 0) > 0);
  for (const c of (S.crops || [])) {
    if ((c.dim || 'overworld') !== curDimKey()) continue;
    const farmy = c.t >= 75 || (canWaterN && c.t < 75 && (c.moisture == null || c.moisture < 85)) || (currentTool() === 'hoe' && !c.hoed);
    if (farmy) { const d = dist2(S.x, S.y, c.x, c.y); if (d < biD) biD = d; }
  }
  if (S.treasure) { const d = dist2(S.x, S.y, S.treasure.x, S.treasure.y); if (d < biD) biD = d; }
  return biD;
}
function placeSelectedBlock() {
  const type = S.selBlock || 'blockWood';
  if (!S.stock || !(S.stock[type] > 0)) { toolHint('NO ' + type.toUpperCase() + ' - FORGE/CRAFT ONE, TAP BLOCK'); return false; }
  const px = Math.round((S.x + Math.cos(S.face) * 42) / 36) * 36, py = Math.round((S.y + Math.sin(S.face) * 42) / 36) * 36;
  for (const st of (S.structures || [])) { const dx = px - st.x, dy = py - st.y; if (dx * dx + dy * dy < 24 * 24) return false; }
  const ok = placeStructure(type, true);
  if (ok && S.structures && S.structures.length) {
    const st2 = S.structures[S.structures.length - 1];
    RT.lastPlace = { x: st2.x, y: st2.y, press: RT.pressId || 0 };
  }
  return ok;
}
/* Tap/click anywhere: tap a monster -> run over and fight it (sword auto-equipped),
   tap a tree/rock/ore -> run over and mine it (pick auto-equipped), tap ground -> walk there.
   Manual joystick/keys cancel the tap target. */
function setTapTargetFromPoint(wx, wy) {
  const { nodes, enemies } = currentVisible;
  let best = null, bestD = Infinity;
  for (const e of enemies) {
    if (e.dead) continue;
    const d = Math.hypot(e.x - wx, e.y - wy);
    if (d < 74 && d < bestD) { bestD = d; best = { kind: 'enemy', ref: e }; }
  }
  if (RT.boss && !RT.boss.dead) {
    const d = Math.hypot(RT.boss.x - wx, RT.boss.y - wy);
    if (d < 84 && d < bestD) { bestD = d; best = { kind: 'boss', ref: RT.boss }; }
  }
  if (!best) for (const n of nodes) {
    if (RT.time < n.deadUntil || n.kind === 'pond') continue;
    const d = Math.hypot(n.x - wx, n.y - wy);
    if (d < 74 && d < bestD) { bestD = d; best = { kind: 'node', ref: n }; }
  }
  if (best) {
    RT.tapTarget = best;
    const wantTool = best.kind === 'node' ? 'pick' : 'sword';
    if (currentTool() !== wantTool) setToolMode(wantTool, true);
    sfx('pickup');
    return best;
  }
  RT.tapTarget = { kind: 'move', x: wx, y: wy };
  return RT.tapTarget;
}
function tapTargetPoint() {
  const t = RT.tapTarget;
  if (!t) return null;
  if (t.kind === 'enemy') { if (!t.ref || t.ref.dead) { RT.tapTarget = null; return null; } return { x: t.ref.x, y: t.ref.y, stop: 74 }; }
  if (t.kind === 'boss') { if (!t.ref || t.ref.dead || RT.boss !== t.ref) { RT.tapTarget = null; return null; } return { x: t.ref.x, y: t.ref.y, stop: 82 }; }
  if (t.kind === 'node') { if (!t.ref || RT.time < t.ref.deadUntil) { RT.tapTarget = null; return null; } return { x: t.ref.x, y: t.ref.y, stop: 72 }; }
  if (t.kind === 'move') { if (dist2(S.x, S.y, t.x, t.y) < 100) { RT.tapTarget = null; return null; } return { x: t.x, y: t.y, stop: 8 }; }
  RT.tapTarget = null;
  return null;
}
/* AUTO seek: walk to the nearest fight (AUTO-FIGHT job) or mine (AUTO-MINE job) in range,
   equip the right tool, and let doAttack swing only once in reach - no more whiffing at air. */
function autoSeekPoint() {
  if (!S.auto) return null;
  const mode = currentTool();
  if (mode !== 'sword' && mode !== 'pick') { RT.autoRef = null; return null; } // HAND/HOE stay fully manual
  const { nodes, enemies } = currentVisible;
  const fightOk = SETTINGS.autoFight !== false, mineOk = SETTINGS.autoMine !== false;
  // stick to the current target while it is still valid (no flip-flopping / tool spam);
  // a monster jumping you mid-mine breaks the stickiness so AUTO fights back
  const cur = RT.autoRef;
  if (cur) {
    if (cur.kind === 'node' && mineOk && cur.ref && RT.time >= cur.ref.deadUntil) {
      let threatened = false;
      if (fightOk) for (const e of enemies) { if (!e.dead && dist2(S.x, S.y, e.x, e.y) < 120 * 120) { threatened = true; break; } }
      if (!threatened) { const d = dist2(S.x, S.y, cur.ref.x, cur.ref.y); if (d <= 320 * 320) return { x: cur.ref.x, y: cur.ref.y, stop: 72, kind: 'node' }; }
    }
    else if (cur.kind === 'enemy' && fightOk && cur.ref && !cur.ref.dead) { const d = dist2(S.x, S.y, cur.ref.x, cur.ref.y); if (d <= 340 * 340) return { x: cur.ref.x, y: cur.ref.y, stop: 74, kind: 'enemy' }; }
    else if (cur.kind === 'boss' && fightOk && RT.boss && !RT.boss.dead) { const d = dist2(S.x, S.y, RT.boss.x, RT.boss.y); if (d <= 360 * 360) return { x: RT.boss.x, y: RT.boss.y, stop: 82, kind: 'boss' }; }
    RT.autoRef = null;
  }
  // fresh pick: a monster in range beats a tree (danger first), then the nearest mine
  let best = null, bd = Infinity;
  if (fightOk) {
    for (const e of enemies) { if (e.dead) continue; const d = dist2(S.x, S.y, e.x, e.y); if (d <= 300 * 300 && d < bd) { bd = d; best = { kind: 'enemy', ref: e, x: e.x, y: e.y, stop: 74 }; } }
    if (RT.boss && !RT.boss.dead) { const d = dist2(S.x, S.y, RT.boss.x, RT.boss.y); if (d <= 340 * 340 && d < bd) { bd = d; best = { kind: 'boss', ref: RT.boss, x: RT.boss.x, y: RT.boss.y, stop: 82 }; } }
  }
  if (mineOk && !best) for (const n of nodes) {
    if (RT.time < n.deadUntil || n.kind === 'pond') continue;
    const d = dist2(S.x, S.y, n.x, n.y);
    if (d <= 300 * 300 && d < bd) { bd = d; best = { kind: 'node', ref: n, x: n.x, y: n.y, stop: 72 }; }
  }
  if (!best) return null;
  RT.autoRef = { kind: best.kind, ref: best.ref };
  const wantTool = best.kind === 'node' ? 'pick' : 'sword';
  if (mode !== wantTool) setToolMode(wantTool, true);
  return best;
}
function doAttack(dt) {
  RT.atkCd -= dt;
  const { nodes, enemies } = currentVisible;
  const mode = currentTool();
  const tgt = nearestTarget(nodes, enemies);
  RT.target = tgt;
  if (mode === 'hand') {
    // HAND: place blocks on empty ground, demolish the block you aim at, talk/harvest up close.
    if (!RT.actionHeld || RT.atkCd > 0) return;
    RT.atkCd = 0.45; RT.swingT = 0.22;
    const cellX = Math.round((S.x + Math.cos(S.face) * 42) / 36) * 36, cellY = Math.round((S.y + Math.sin(S.face) * 42) / 36) * 36;
    let occupied = false, occSt = null;
    for (const st of (S.structures || [])) { const dx = cellX - st.x, dy = cellY - st.y; if (dx * dx + dy * dy < 22 * 22) { occupied = true; occSt = st; break; } }
    // never break the block you just placed during this same button press (no place/break flicker)
    if (occupied && occSt && RT.lastPlace && RT.lastPlace.press === (RT.pressId || 0) && Math.hypot(occSt.x - RT.lastPlace.x, occSt.y - RT.lastPlace.y) < 12) return;
    let closeTalk = false;
    for (const p of currentVisible.passives) if (!p.dead && dist2(S.x, S.y, p.x, p.y) < 52 * 52) { closeTalk = true; break; }
    if (!closeTalk) for (const npc of NPCS) if (dist2(S.x, S.y, npc.x, npc.y) < 52 * 52) { closeTalk = true; break; }
    const hasBlock = S.stock && S.stock[S.selBlock || 'blockWood'] > 0;
    const brokeThisPress = (RT.breakPress || -1) === (RT.pressId || 0);
    // watering a thirsty crop beats placing a block (you chose to stand by a dry crop with a full can)
    if ((S.owned && S.owned.wateringCan && (S.canCharges || 0) > 0) && typeof nearestDryCrop === 'function' && nearestDryCrop(85)) { if (contextInteract()) { RT.breakPress = RT.pressId || 0; return; } }
    // bare HANDS can gather too: punch the nearest tree/rock/ore/crystal/berry/dig node (weak, but enough to grab your first wood and stone - no crafting grind to start)
    {
      let pn = null, pd100 = 95 * 95;
      for (const n of currentVisible.nodes) { if (RT.time < n.deadUntil || n.kind === 'pond' || n.kind === 'chest') continue; const d = dist2(S.x, S.y, n.x, n.y); if (d < pd100) { pd100 = d; pn = n; } }
      if (pn && !closeTalk) { pn.wobble = 1; pn.hp -= 4; burst(pn.x, pn.y - 8, '#d6c9a8', 4, 90, 3, 0.4); sfx('mine'); if (pn.hp <= 0) harvestNode(pn); return; }
    }
    if (!occupied && hasBlock && !closeTalk && !brokeThisPress) { placeSelectedBlock(); return; }
    if (contextInteract()) { RT.breakPress = RT.pressId || 0; return; }
    if (!occupied && !brokeThisPress) placeSelectedBlock();
    return;
  }
  if (mode === 'hoe') {
    // HOE: hold near a crop to till it (+30% growth, +1 bonus harvest). Peaceful tool, like HAND.
    if (!RT.actionHeld && !(S.auto && tgt)) return;
    if (RT.atkCd > 0) return;
    RT.atkCd = 0.45; RT.swingT = 0.22;
    const hc = (typeof nearestUnhoedCrop === 'function') ? nearestUnhoedCrop(100) : null;
    if (hc) { hoeCropAt(hc); return; }
    const ripeC = nearestRipeCrop(95);
    if (ripeC) { harvestCropAt(ripeC); return; }
    if (RT.actionHeld) toolHint('HOE: stand by a crop and hold to TILL it');
    return;
  }
  const autoModeOk = mode === 'sword' ? SETTINGS.autoFight !== false : mode === 'pick' ? SETTINGS.autoMine !== false : false;
  const wantAct = RT.actionHeld || (S.auto && autoModeOk && !!tgt) || (!!RT.tapTarget && !!tgt);
  if (!wantAct || RT.atkCd > 0) return;
  if (!tgt) {
    if (RT.actionHeld) {
      // explain the wrong tool instead of silently doing the other job
      let nearEnemy = false, nearNode = false;
      for (const e of enemies) if (!e.dead && dist2(S.x, S.y, e.x, e.y) < 130 * 130) { nearEnemy = true; break; }
      if (RT.boss && !RT.boss.dead && dist2(S.x, S.y, RT.boss.x, RT.boss.y) < 160 * 160) nearEnemy = true;
      if (!nearEnemy) for (const n of nodes) if (!(RT.time < n.deadUntil) && dist2(S.x, S.y, n.x, n.y) < 120 * 120) { nearNode = true; break; }
      if (mode === 'sword' && nearNode) toolHint('SWORD CANNOT MINE - TAP PICK');
      else if (mode === 'pick' && nearEnemy) toolHint('PICK CANNOT FIGHT - TAP SWORD');
      else if (contextInteract()) { RT.atkCd = 0.45; RT.swingT = 0.22; }
    }
    return;
  }
  RT.atkCd = P.atkTime;
  RT.swingT = 0.22;
  const ref = tgt.ref;
  const ang = Math.atan2(ref ? ref.y - S.y : S.face, ref ? ref.x - S.x : 1);
  S.face = ang;
  if (tgt.type === 'interact') {
    if (contextInteract(!RT.actionHeld)) { RT.atkCd = 0.45; RT.swingT = 0.22; }
    return;
  }
  if (tgt.type === 'fishspot') { startFishingSpot(ref); return; }
  if (tgt.type === 'node') {
    const n = ref;
    if (n.kind === 'pond') { startFishing(n); return; }
    n.wobble = 1;
    n.hp -= P.pick;
    burst(n.x, n.y - 8, n.kind === 'tree' ? '#4ade80' : n.kind === 'crystal' ? '#67e8f9' : '#d6c9a8', 5, 110, 3.5, 0.45);
    sfx('mine');
    if (n.hp <= 0) harvestNode(n);
  } else {
    const e = ref;
    const crit = Math.random() < P.crit;
    const dmg = Math.round(P.dmg * (crit ? 2 : 1) * (0.9 + Math.random() * 0.2) * ((S.buffs && S.buffs.w > 0) ? 1.3 : 1) * ((daylight() < 0.35) ? (1 + 0.12 * skillRank('nightwalker')) : 1));
    e.hp -= dmg; e.flash = 0.14;
    if (P.gear && P.gear.lifesteal > 0) { const hl = Math.round(dmg * P.gear.lifesteal); if (hl > 0) S.hp = Math.min(P.maxHp, S.hp + hl); }
    if (P.gear && P.gear.burnDps > 0) { e.burnT = 3; e.burnDps = P.gear.burnDps; }
    if (P.gear && P.gear.frostSlow) e.slowT = 2.2;
    e.x += Math.cos(ang) * 14; e.y += Math.sin(ang) * 14;
    burst(e.x, e.y - 6, crit ? '#ffb020' : '#ffffff', crit ? 10 : 6, 150, 3.5, 0.5);
    floater(e.x, e.y - 16, (crit ? '💥' : '') + dmg, crit ? '#ffb020' : '#fff', crit ? 20 : 15);
    sfx('hit');
    if (e.hp <= 0) {
      if (tgt.type === 'boss') killBoss(e); else killEnemy(e);
    }
  }
}
function harvestNode(n) {
  if (n.kind === 'chest') { openChest(n); return; }
  n.deadUntil = RT.time + 75; // respawns later
  n.hp = n.maxHp;
  if (n.kind === 'dig') { digLoot(n); return; }
  S.stats.mined++;
  const depth = depthAt(S.x, S.y);
  let label = '';
  if (n.mat === 'food') {
    const amt = 1 + (Math.random() < 0.4 ? 1 : 0);
    S.food += amt;
    floater(n.x, n.y - 10, '+' + amt + ' FOOD', '#4ade80', 15);
    if (Math.random() < 0.35) { S.seeds = (S.seeds || 0) + 1; floater(n.x, n.y - 28, '+1 SEED', '#a3e635', 13); }
    label = 'food';
  } else {
    let amt = 1 + Math.floor(Math.random() * 2);
    if (Math.random() < S.equip.pick * 0.04) amt += 1;
    if (S.equip.pick >= 8 && Math.random() < 0.18) amt += 1;
    if (Math.random() < 0.10 * skillRank('prospector')) amt += 1;
    if (Math.random() < 0.05 * echoRelicLvl('harvest')) amt += 1; // Harvest Echo relic
    if (n.mat === 'starshard') S.stats.meteorsMined = (S.stats.meteorsMined || 0) + 1;
    gainMat(n.mat, amt, n.x, n.y - 6);
    questEvent('mine', amt, MAT[n.mat].tier);
    label = n.mat;
  }
  burst(n.x, n.y - 10, n.kind === 'tree' ? '#22c55e' : n.kind === 'crystal' ? '#67e8f9' : '#facc15', 14, 150, 4, 0.6);
  sfx('pickup');
  if (Math.random() < 0.06 + depth * 0.004) { S.potions++; toast('🧪 Found a potion!', 'good'); }
  refreshBadges();
}
const PARTS_BY_PLAN = {
  quad: { id: 'part_hide', label: 'HIDE' },
  bug: { id: 'part_chitin', label: 'CHITIN' },
  serpent: { id: 'part_venom', label: 'VENOM GLAND' },
  blob: { id: 'part_goo', label: 'GOO' },
  flyer: { id: 'part_feather', label: 'FEATHER' },
  ghost: { id: 'part_ecto', label: 'ECTOPLASM' },
  dragon: { id: 'part_scale', label: 'DRAGON SCALE' },
  humanoid: { id: 'part_relic', label: 'RELIC SHARD' },
};
function gainPart(plan, x, y) {
  const def = PARTS_BY_PLAN[plan];
  if (!def) return;
  S.parts = S.parts || {};
  S.parts[def.id] = (S.parts[def.id] || 0) + 1;
  if (x != null) floater(x, y, '+1 ' + def.label, '#e8dcc3', 12);
}
function enemyRewards(e) {
  const lvl = e.lvl;
  const xp = Math.round((8 + lvl * 5) * (e.elite ? 3 : 1));
  gainXp(xp);
  floater(e.x, e.y - 30, '+' + xp + ' XP', '#7dd3fc', 13);
  const g = Math.max(1, Math.round((4 + lvl * 2.4) * Math.sqrt(levelScale(lvl)) * (0.7 + Math.random() * 0.8) * (e.elite ? 4 : 1) * (e.golden ? 8 : 1) * ((RT.rainbowT || 0) > 0 ? 2 : 1)));
  gainGold(g, e.x, e.y - 20);
  burst(e.x, e.y - 8, '#facc15', e.elite ? 22 : 10, 160, 4, 0.6);
  if (e.golden) { S.stats.goldenKills = (S.stats.goldenKills || 0) + 1; gainGems(2, e.x, e.y - 36); floater(e.x, e.y - 44, 'GOLDEN MONSTER!', '#ffd94d', 17); toast('GOLDEN MONSTER down! Its hoard bursts open (+2 gems, 8x gold).', 'good'); sfx('level'); }
  if (Math.random() < 0.02 * echoRelicLvl('fortune')) gainGems(1, e.x, e.y - 70); // Fortune Echo relic
  // material drop
  const depth = depthAt(S.x, S.y);
  if (Math.random() < 0.34) {
    const tier = clamp(Math.floor(depth / 3 + Math.random() * 2), 0, 10);
    gainMat(MATERIALS[tier].id, 1 + (e.elite ? 2 : 0), e.x, e.y - 26);
  }
  if (Math.random() < (e.elite ? 0.5 : 0.16)) { S.food++; floater(e.x, e.y - 40, '+1 FOOD', '#4ade80', 13); }
  const eSpr = PixelSprites.ENEMY_SPRITES[e.def.name];
  if (eSpr && (eSpr.s === 'quad' || eSpr.s === 'blob' || eSpr.s === 'serpent') && Math.random() < 0.45) { S.meat = (S.meat || 0) + 1; floater(e.x, e.y - 52, '+1 MEAT', '#f28aa0', 13); }
  if (eSpr && Math.random() < (e.elite ? 1 : 0.35)) gainPart(eSpr.s, e.x, e.y - 58);
  if (e.elite && Math.random() < 0.3) { S.books = (S.books || 0) + 1; toast('Found a BOOK! Read it in the LIFE tab'); }
  if (e.elite && Math.random() < 0.35) { S.potions++; toast('🧪 Potion dropped!', 'good'); }
  if (e.elite && Math.random() < 0.35) gainGems(1 + Math.floor(Math.random() * 2), e.x, e.y - 64);
  if (e.elite && Math.random() < 0.3) { S.keys = (S.keys || 0) + 1; toast('KEY dropped! Gold chests need keys', 'good'); }
  if (Math.random() < (e.elite ? 0.45 : 0.015)) addGear(genGear(depth), e.x, e.y);
  if (skillRank('lucky') > 0 && Math.random() < 0.03 * skillRank('lucky')) gainGems(1, e.x, e.y - 70);
  maybeDropTidePage(e.x, e.y, e.elite ? 0.3 : 0.015);
  sfx('coin');
}
function killEnemy(e) {
  e.dead = true;
  S.stats.kills++;
  S.killBySpecies = S.killBySpecies || {};
  if (e.def && e.def.name) S.killBySpecies[e.def.name] = (S.killBySpecies[e.def.name] || 0) + 1;
  if (echoRelicLvl('lifesteal') > 0) S.hp = Math.min(P.maxHp, S.hp + P.maxHp * 0.01 * echoRelicLvl('lifesteal')); // Lifesteal Echo: every kill heals a little
  // killstreak combo: chain kills inside 3.5s for gold and glory
  RT.combo = (RT.time - (RT.lastKillT || -99) < 3.5) ? (RT.combo || 0) + 1 : 1;
  RT.lastKillT = RT.time;
  S.stats.bestCombo = Math.max(S.stats.bestCombo || 0, RT.combo);
  if (RT.combo >= 3) floater(e.x, e.y - 26, 'COMBO x' + RT.combo + '!', RT.combo >= 8 ? '#ffd94d' : '#f9a8d4', RT.combo >= 8 ? 18 : 14);
  if (RT.combo >= 5) gainGold(3 * RT.combo, e.x, e.y - 40);
  if ((e.def.name === 'Zombie' || e.def.name === 'Skeleton') && daylight() < 0.35) { S.stats.nightKills = (S.stats.nightKills || 0) + 1; if (RT.bloodMoonDay === S.dayCount && Math.random() < 0.3) gainGems(1, e.x, e.y - 40); }
  if (S.bounty && S.bounty.day === S.dayCount && !S.bounty.claimed && (S.bounty.left || 0) > 0) S.bounty.left--;
  burst(e.x, e.y - 8, e.elite ? '#ffb020' : '#c4b5fd', e.elite ? 30 : 16, 190, 4.5, 0.7);
  enemyRewards(e);
  questEvent('kill', 1);
}
/* ---- bosses ---- */
function spawnBoss(free) {
  if (RT.boss) { toast('👹 A Boss is already here!', 'bad'); return false; }
  const n = S.bossNum;
  const depth = depthAt(S.x, S.y);
  const st = bossStatsFor(n, depth);
  const ang = S.face || 0;
  const bx = S.x + Math.cos(ang) * 340, by = S.y + Math.sin(ang) * 340;
  const name = bossNameFor(n);
  const rr = bossRosterFor(n);
  RT.boss = {
    x: bx, y: by, vx: 0, vy: 0, isBoss: true, bossNum: n, name,
    icon: PixelSprites.BOSS_SPRITES[rr.sprIdx].s, sprIdx: rr.sprIdx, pal: rr.pal,
    lvl: st.lvl, hp: st.hp, maxHp: st.hp, dmg: st.dmg, xp: st.xp, gold: st.gold,
    spd: (76 + Math.min(40, n * 1.5)) * rr.spdMul, atkCd: 0, flash: 0, dead: false, wob: 0,
  };
  RT.bossShootT = 4; RT.bossSummonT = 8;
  // boss modifiers: one in four bosses mutates (endless variety past the roster)
  if (Math.random() < 0.25) {
    const mods = ['SWIFT', 'ARMORED', 'GREEDY', 'FRENZIED', 'SHIELDED'];
    const mod = mods[Math.floor(Math.random() * mods.length)];
    RT.boss.mod = mod;
    RT.boss.name = name + ' THE ' + mod;
    if (mod === 'SWIFT') RT.boss.spd = Math.round(RT.boss.spd * 1.45);
    else if (mod === 'ARMORED') { RT.boss.hp = RT.boss.maxHp = Math.round(RT.boss.maxHp * 1.6); RT.boss.dmg = Math.round(RT.boss.dmg * 1.15); }
    else if (mod === 'GREEDY') RT.boss.gold *= 3;
    else if (mod === 'FRENZIED') { RT.boss.dmg = Math.round(RT.boss.dmg * 1.3); RT.bossShootT = 2; }
    else if (mod === 'SHIELDED') { RT.boss.hp = RT.boss.maxHp = Math.round(RT.boss.maxHp * 1.25); }
    setTimeout(function () { toast('This boss is ' + mod + '! (mutated bosses pay bonus loot)', 'bad'); }, 600);
  }
  if (n === 1) setTimeout(function () { queueStory('boss1'); }, 1000);
  if (n === 10) setTimeout(function () { queueStory('boss10'); }, 1000);
  if (n === 25) setTimeout(function () { queueStory('boss25'); }, 1000);
  if (n === 150 && !(S.storyFlags && S.storyFlags.finale150)) {
    RT.boss.hp = RT.boss.maxHp = Math.round(RT.boss.maxHp * 2.2);
    RT.boss.dmg = Math.round(RT.boss.dmg * 1.4);
    RT.boss.gold *= 3; RT.boss.xp = Math.round(RT.boss.xp * 2);
    RT.boss.final150 = true;
    toast('THE FINAL BOSS OF THE 150 ROSTER AWAKENS!', 'bad');
  }
  RT.shake = 9;
  burst(bx, by, '#f87171', 46, 280, 6, 1);
  sfx('boss');
  toast('👑 BOSS #' + n + ' — ' + name + '!', 'bad');
  floater(bx, by - 50, '👑 BOSS #' + n, '#f87171', 24);
  updateBossBar();
  refreshBadges();
  return true;
}
function killBoss(b) {
  if (b.isRush) { rushBossDown(b); return; }
  if (b.isDelveBoss) { delveBossDown(b); return; }
  b.dead = true;
  S.stats.bosses++; S.defeatedBosses++;
  const n = b.bossNum;
  S.bossLog.unshift({ num: n, name: b.name, icon: b.icon });
  if (S.bossLog.length > 60) S.bossLog.length = 60;
  S.bossDex = S.bossDex || [];
  const rIdx = bossRosterFor(n).idx;
  if (S.bossDex.indexOf(rIdx) < 0) S.bossDex.push(rIdx);
  // rewards
  gainXp(b.xp);
  gainGold(b.gold, b.x, b.y - 40);
  const depth = depthAt(S.x, S.y);
  const tier = clamp(highestTierAtDepth(depth) + (n % 3 === 0 ? 1 : 0), 0, 10);
  const amt = 12 + n * 3;
  gainMat(MATERIALS[tier].id, amt, b.x, b.y - 60);
  if (Math.random() < 0.6) {
    const t2 = clamp(tier + 1, 0, 10);
    gainMat(MATERIALS[t2].id, 2 + Math.floor(n / 2), b.x, b.y - 80);
  }
  S.potions += 1; S.food += 2;
  if (Math.random() < 0.35) { S.books = (S.books || 0) + 1; floater(b.x, b.y - 90, '+1 BOOK', '#c9a8ff', 15); }
  if (Math.random() < 0.3) { S.maps = (S.maps || 0) + 1; floater(b.x, b.y - 110, '+1 TREASURE MAP', '#ffd94d', 15); }
  gainGems(5 + n, b.x, b.y - 95);
  S.keys = (S.keys || 0) + 1; floater(b.x, b.y - 125, '+1 GOLD KEY', '#ffd94d', 14);
  if ((S.stats.bellFragments || 0) < 2 && Math.random() < 0.35) { S.stats.bellFragments = (S.stats.bellFragments || 0) + 1; toast('A BELL FRAGMENT! (' + S.stats.bellFragments + '/2) - the Tidekeeper questline stirs...', 'good'); sfx('quest'); }
  maybeDropTidePage(b.x, b.y - 110, 0.6);
  addGear(genGear(depth, n % 50 === 0), b.x, b.y);
  // free random equip upgrade
  const keys = Object.keys(EQUIP);
  const luck = keys[Math.floor(Math.random() * keys.length)];
  S.equip[luck]++;
  calcPlayer();
  burst(b.x, b.y, '#ffd666', 70, 320, 6, 1.2);
  burst(b.x, b.y, '#f87171', 40, 240, 5, 1);
  sfx('level');
  toast('🏆 Boss #' + n + ' defeated! ' + EQUIP[luck].icon + ' ' + EQUIP[luck].name + ' +1 Lv ' + S.equip[luck] + '!', 'good');
  questEvent('boss', 1);
  S.bossNum++;
  S.nextBossAt = Math.floor(Math.sqrt(S.x * S.x + S.y * S.y)) + 2200;
  RT.boss = null;
  updateBossBar();
  refreshBadges();
  if (n === 1) setTimeout(function () { queueStory('boss1'); }, 1000);
  if (n === 10) setTimeout(function () { queueStory('boss10'); }, 1000);
  if (n === 25) setTimeout(function () { queueStory('boss25'); }, 1000);
  if (n === 50) setTimeout(function () { queueStory('boss50go'); }, 1000);
  if (n === 75) setTimeout(function () { queueStory('boss75'); }, 1000);
  if (n === 150 && !(S.storyFlags && S.storyFlags.finale150)) {
    S.storyFlags = S.storyFlags || {};
    S.storyFlags.finale150 = true;
    S.endedOnce = true;
    save();
    setTimeout(showEndScreen, 1100);
    return;
  }
  if (n % 150 === 0 && n > 150) toast('A full Ascended roster cycle complete! The realm re-forms stronger...', 'good');
  if (n % 100 === 0) { gainGems(8, b.x, b.y - 140); toast('EPOCH ' + (n / 100) + ' CROSSED! Boss #' + n + ' down - the realm re-forms even deeper (+8 gems).', 'good'); sfx('level'); }
  save();
}
/* ---- the endings: defeat Boss #150, then YOUR story decides how it ends ---- */
function endingVariant() {
  const f = S.storyFlags || {};
  const ki = kingdomInfo();
  if (f.path === 'sailor' && f.deepSea) return { title: 'SAILOR OF THE COLD SEA!', tag: 'YOU CHOSE THE SEA - AND THE SEA CHOSE YOU BACK', text: 'You swam to the freezing middle where the fish turn gold, and came back rich, frostbitten and grinning. Every deep sea in every dimension now whispers your name to its waves. Sailor of the Cold Sea - the roster bows to you.' };
  if (ki.level >= 4) return { title: 'FOUNDER OF THE KINGDOM!', tag: 'YOU DID NOT JUST BEAT THE BOSSES - YOU BUILT A HOME', text: 'Houses, barns, windmills, markets, towers, fields of gold: you built a kingdom in a world that never ends, then walked out and beat all 150 bosses anyway. The kingdom flags fly tonight in your honor, Founder.' };
  if (f.spared1) return { title: 'THE MERCIFUL NAME!', tag: 'YOU SPARED A SPIRIT - AND MERCY CARRIED YOU HERE', text: 'That first spared spirit drifted through the whole realm telling your story, and one hundred forty-nine bosses heard it. Mercy opened doors that swords could not. The realm bows to the Merciful Name.' };
  if (f.crown1) return { title: 'THE CROWNED SLAYER!', tag: 'YOU TOOK THE FIRST CROWN - AND NEVER PUT THE COUNT DOWN', text: 'From the crown of Zarathok to the last name of 150, you collected endings like trophies. The realm respects a crown worn honestly. Crowned Slayer - the count itself bows to you.' };
  if (f.path === 'builder') return { title: 'THE BUILDER CHAMPION!', tag: 'YOU CHOSE TO BUILD - AND BUILT YOUR WAY TO #150', text: 'You chose the path of building at the first campfire, and whether you raised a hamlet or a capital, you built your road to the last boss out of farms, walls and stubborn hope. Builder Champion - the realm bows to you.' };
  if (f.path === 'warrior') return { title: 'CHAMPION OF 150 NAMES!', tag: 'YOU CHOSE WAR AT THE FIRST CAMPFIRE - THE WAR CHOSE YOU BACK', text: 'One hundred fifty bosses, and you never once stopped walking toward the fight. The realm asked for a warrior and you answered every single time. Champion of 150 Names - the count ends with you.' };
  return { title: 'REALM CHAMPION!', tag: 'ALL 150 NAMES ANSWERED - YOUR WAY', text: 'The endless realm bows to you. Every boss from Zarathok to the last name has fallen, and your choices - at campfires, in cold seas, in other dimensions - are what the realm will remember.' };
}
function showEndScreen(force) {
  if (!force && !seenStory('finale')) { playStory('finale', false, function () { showEndScreen(true); }); return; }
  const el = $id('endScreen');
  if (!el) return;
  const ev = endingVariant();
  const ht = $id('endTitleEl'); if (ht) ht.textContent = ev.title;
  const tg = $id('endTagEl'); if (tg) tg.textContent = ev.tag;
  const bp = $id('endBodyEl'); if (bp) bp.textContent = ev.text;
  const st = $id('endStats');
  if (st) st.textContent = 'Level ' + S.level + ' · ' + fmt(S.defeatedBosses) + ' bosses defeated · ' + fmt(S.stats.kills) + ' monsters · ' + fmt(metersAt(S.x, S.y)) + 'm explored · ' + ((S.bossDex || []).length) + '/150 roster bosses in your Bossdex' + (S.ngPlus ? ' · Realm+' + S.ngPlus : '') + '.';
  el.classList.remove('hidden');
  sfx('level');
}
function hideEndScreen() { const el = $id('endScreen'); if (el) el.classList.add('hidden'); }
function startNGPlus() {
  S.ngPlus = (S.ngPlus || 0) + 1;
  S.bossNum = 1;
  S.nextBossAt = Math.floor(Math.sqrt(S.x * S.x + S.y * S.y)) + 2600;
  hideEndScreen();
  toast('NEW REALM+ ' + S.ngPlus + ' - bosses reset to #1, the world is ' + Math.round(S.ngPlus * 50) + '% tougher. Everything you own stays yours!', 'good');
  sfx('level');
  save();
  setTimeout(function () { queueStory('realmplus'); }, 700);
}
function setupEndButtons() {
  const c = $id('endContinueBtn'), ng = $id('endNGPlusBtn');
  if (c) c.addEventListener('click', function () { initAudio(); hideEndScreen(); toast('Endless mode continues - Boss #51 and beyond await. Peaceful mode is in the BOSSES tab.', 'good'); save(); });
  if (ng) ng.addEventListener('click', function () { initAudio(); startNGPlus(); });
}
function summonBossPaid() {
  const cost = bossSummonCost();
  if (S.gold < cost.gold || (S.inv[MATERIALS[cost.matTier].id] || 0) < cost.matAmt) {
    toast('Not enough to summon: need ' + fmt(cost.gold) + '🪙 + ' + cost.matAmt + ' ' + MATERIALS[cost.matTier].icon, 'bad');
    return;
  }
  S.gold -= cost.gold;
  S.inv[MATERIALS[cost.matTier].id] -= cost.matAmt;
  if (spawnBoss(false)) { closePanel(); save(); }
}

/* ---------------- update ---------------- */
let currentVisible = { nodes: [], enemies: [], passives: [] };
function update(dt) {
  if (!RT.started || RT.paused || RT.panelOpen || RT.cutsceneOpen || RT.settingsOpen || RT.mapOpen) return;
  RT.time += dt;
  S.stats.playTime += dt;
  // day cycle (4 minutes per day)
  const prevPhase = S.dayTime;
  S.dayTime += dt / (SETTINGS.dayLen === 'fast' ? 120 : SETTINGS.dayLen === 'long' ? 480 : 240);
  if (S.dayTime >= 1) { S.dayTime -= 1; S.dayCount++; }
  void prevPhase;

  if (RT.deadT > 0) {
    RT.deadT -= dt;
    updateParticles(dt);
    if (RT.deadT <= 0) respawn();
    return;
  }

  currentVisible = visibleEntities();
  if (!S.seenChunks) S.seenChunks = {};
  const _pcx = Math.floor(S.x / CHUNK), _pcy = Math.floor(S.y / CHUNK), _dk = curDimKey();
  for (let _dy = -1; _dy <= 1; _dy++) for (let _dx = -1; _dx <= 1; _dx++) S.seenChunks[_dk + ':' + (_pcx + _dx) + ',' + (_pcy + _dy)] = 1;
  const enemies = currentVisible.enemies;

  /* --- movement input --- */
  let mx = RT.joyVec.x, my = RT.joyVec.y;
  if (RT.keys.size) {
    let kx = 0, ky = 0;
    if (RT.keys.has('arrowleft') || RT.keys.has('a')) kx -= 1;
    if (RT.keys.has('arrowright') || RT.keys.has('d')) kx += 1;
    if (RT.keys.has('arrowup') || RT.keys.has('w')) ky -= 1;
    if (RT.keys.has('arrowdown') || RT.keys.has('s')) ky += 1;
    if (kx || ky) { const l = Math.hypot(kx, ky); mx = kx / l; my = ky / l; }
  }
  // tap-to-target / AUTO seek steer the hero when no manual input is held
  if (Math.hypot(mx, my) > 0.08) { RT.tapTarget = null; }
  else {
    const seek = tapTargetPoint() || autoSeekPoint();
    if (seek) {
      const sdx = seek.x - S.x, sdy = seek.y - S.y, sd = Math.hypot(sdx, sdy);
      if (sd > seek.stop) { mx = sdx / sd; my = sdy / sd; }
      else { mx = 0; my = 0; }
    }
  }
  const mag = Math.hypot(mx, my);
  if (mag > 1) { mx /= mag; my /= mag; }
  RT.moveDx = mx; RT.moveDy = my;

  const spdMul = ((RT.mounted ? 1.55 : 1) * ((S.buffs && S.buffs.b > 0) ? 1.25 : 1) * (RT.swimming ? 0.65 : 1) * ((RT.swimming && RT.waterInfo && RT.waterInfo.temp <= 7) ? 0.75 : 1) * ((S.thirst != null && S.thirst <= 0) ? 0.7 : 1) * ((S.owned && S.owned.backpack) ? 1.08 : 1));
  RT.dashCd -= dt;
  if (RT.dashT > 0) {
    RT.dashT -= dt;
    S.x += RT.dashDx * P.speed * 2.6 * dt;
    S.y += RT.dashDy * P.speed * 2.6 * dt;
    if (Math.random() < 0.6) burst(S.x, S.y + 8, '#67e8f9', 2, 40, 4, 0.35);
  } else if (mag > 0.08) {
    S.x += mx * P.speed * spdMul * dt;
    S.y += my * P.speed * spdMul * dt;
  }
  if (mag > 0.12) { S.face = Math.atan2(my, mx); RT.guideMoved = true; }
  // solid structures push the hero out (walls really block)
  const SOLID_R = { wall: 27, fence: 20, table: 25, barrel: 16, bench: 19, scarecrow: 13, lamp: 9, tent: 34, campfire: 20, flower: 8, house: 30, barn: 27, windmill: 25, market: 26, tower: 30, blockWood: 24, blockStone: 24, blockIron: 24, blockGold: 24, blockCrystal: 24, blockVoid: 24 };
  for (const st of (S.structures || [])) {
    if ((st.dim || 'overworld') !== curDimKey()) continue;
    const r = SOLID_R[st.type];
    if (!r) continue;
    const dx = S.x - st.x, dy = S.y - st.y, d2 = dx * dx + dy * dy, rr = r + 13;
    if (d2 < rr * rr && d2 > 0.01) { const d = Math.sqrt(d2); S.x = st.x + dx / d * rr; S.y = st.y + dy / d * rr; }
  }

  // regen tiny trickle + amulet regen
  S.hp = Math.min(P.maxHp, S.hp + dt * (0.35 + S.equip.amulet * 0.06 + S.level * 0.015));
  if (RT.time - (RT.lastHurtT || -99) > 5) S.hp = Math.min(P.maxHp, S.hp + P.maxHp * 0.009 * dt);
  RT.autoHealCd = (RT.autoHealCd || 0) - dt;
  if (S.auto && SETTINGS.autoEat !== false && RT.autoHealCd <= 0 && S.hp < P.maxHp * 0.35) {
    if (S.food > 0) { useFood(); RT.autoHealCd = 2; }
    else if (S.potions > 0 && S.hp < P.maxHp * 0.22) { usePotion(); RT.autoHealCd = 2; }
  }
  RT.autoDrinkCd = (RT.autoDrinkCd || 0) - dt;
  if (S.auto && SETTINGS.autoDrink !== false && RT.autoDrinkCd <= 0 && (S.thirst || 100) < 30 && S.owned && S.owned.waterskin && (S.waterskinCharges || 0) > 0) { didDrink(); RT.autoDrinkCd = 6; }

  /* --- life systems --- */
  S.buffs = S.buffs || { w: 0, a: 0, b: 0 };
  for (const bk in S.buffs) if (S.buffs[bk] > 0) S.buffs[bk] = Math.max(0, S.buffs[bk] - dt);
  if ((RT.rainbowT || 0) > 0) RT.rainbowT = Math.max(0, RT.rainbowT - dt);
  if (S.hunger == null) S.hunger = 100;
  if (S.thirst == null) S.thirst = 100;
  const movingNow = Math.hypot(RT.moveDx || 0, RT.moveDy || 0) > 0.12;
  S.hunger = clamp(S.hunger - dt * (movingNow ? 0.20 : 0.09), 0, 100);
  S.thirst = clamp(S.thirst - dt * (movingNow ? 0.26 : 0.14) * (S.weather === 'heatwave' ? 1.9 : 1), 0, 100);
  if (S.hunger <= 0) S.hp -= dt * 1.3;
  if (S.thirst <= 0) S.hp -= dt * 1.7;
  if (S.hp <= 0 && RT.deadT <= 0) playerDie();
  RT.swimming = isWaterAt(S.x, S.y); // blue water is real water: you swim in it
  if (RT.swimming) S.thirst = clamp(S.thirst + dt * 7, 0, 100);
  else for (const pn of currentVisible.nodes) {
    if (pn.kind === 'pond' && dist2(S.x, S.y, pn.x, pn.y) < 50 * 50) { RT.swimming = true; S.thirst = clamp(S.thirst + dt * 7, 0, 100); break; }
  }
  // --- seas, cold middles, temperature ---
  RT.waterInfo = null;
  if (RT.swimming && isWaterAt(S.x, S.y)) {
    const wi = cachedWaterInfo(S.x, S.y);
    RT.waterInfo = wi;
    if (wi) {
      if (wi.isSea && RT.seaName !== wi.name) {
        RT.seaName = wi.name;
        toast('YOU ARE IN ' + wi.name + ' - swim to the middle and the water turns cold... and the fish turn golden.', 'good');
        setStoryFlag('enteredSea', true, 'You swam out into ' + wi.name + '.');
      }
      if (!wi.isSea) RT.seaName = null;
      if (wi.depthFactor > 0.75) setStoryFlag('deepSea', true, 'You reached the cold middle of the deep water.');
      if (wi.temp <= 7) {
        RT.coldT = (RT.coldT || 0) + dt;
        S.hp -= dt * 2.0 * Math.max(0.25, 1 - 0.25 * skillRank('deepdiver')); // DEEPDIVER skill shrugs off freezing water
        S.hunger = clamp(S.hunger - dt * 0.35, 0, 100);
        if (RT.coldT > 4 && RT.time > (RT.coldHintT || 0)) { RT.coldHintT = RT.time + 6; toast('FREEZING WATER (' + wi.temp + 'C) - HEAD BACK TO SHORE!', 'bad'); }
        if (S.hp <= 0 && RT.deadT <= 0) playerDie();
      } else RT.coldT = Math.max(0, (RT.coldT || 0) - dt);
      // swimming animation splashes while moving
      if (movingNow && Math.random() < dt * 9) burst(S.x + (Math.random() - 0.5) * 26, S.y + 12, '#bfe9ff', 2, 70, 3.5, 0.4);
    }
  } else RT.seaName = null;
  if (S.weather === 'rain' || S.weather === 'storm') S.thirst = clamp(S.thirst + dt * 0.9, 0, 100);
  if (S.weatherT == null) S.weatherT = 90;
  S.weatherT -= dt;
  if (S.weatherT <= 0) rerollWeather();
  if (S.weather === 'rain' && Math.random() < dt * 22) spawnWeatherPx('rain');
  if (S.weather === 'storm' && Math.random() < dt * 20) spawnWeatherPx('rain');
  if (S.weather === 'snow' && Math.random() < dt * 9) spawnWeatherPx('snow');
  if (S.weather === 'embers' && Math.random() < dt * 7) spawnWeatherPx('embers');
  if (S.weather === 'storm' && Math.random() < dt * 0.05) { RT.thunderT = 0.18; tone(65, 0.5, 'sawtooth', 0.10, 0, 38); }
  if (RT.thunderT > 0) RT.thunderT -= dt;
  // chimney + campfire smoke curling up (animated life around your base)
  RT.smokeT = (RT.smokeT || 0) - dt;
  if (RT.smokeT <= 0 && !SETTINGS.reduceMotion) {
    RT.smokeT = 0.22;
    for (const st of (S.structures || [])) {
      if ((st.type !== 'campfire' && st.type !== 'house') || (st.dim || 'overworld') !== curDimKey()) continue;
      if (dist2(S.x, S.y, st.x, st.y) > 700 * 700) continue;
      RT.particles.push({ x: st.x + (Math.random() - 0.5) * 10, y: st.y - 14, vx: (Math.random() - 0.5) * 10, vy: -26 - Math.random() * 14, life: 0, max: 1.5, size: st.type === 'house' ? 4 : 3, color: 'rgba(190,190,200,0.5)' });
    }
  }
  // ground FX: footprints in snow/sand, rain splashes at your feet
  RT.fxT = (RT.fxT || 0) - dt;
  const mvFx = Math.hypot(RT.moveDx || 0, RT.moveDy || 0) > 0.12;
  if (mvFx && RT.fxT <= 0 && !SETTINGS.reduceMotion) {
    RT.fxT = 0.32;
    const bFx = biomeAt(S.x, S.y);
    const fpCol = bFx.decor === 'snow' || bFx.decor === 'ice' ? 'rgba(255,255,255,0.75)' : (bFx.decor === 'sand' || bFx.decor === 'coral' || isBeachAt(S.x, S.y)) ? 'rgba(160,120,60,0.8)' : null;
    if (fpCol) RT.particles.push({ x: S.x, y: S.y + 10, vx: 0, vy: 0, life: 0, max: 5, size: 3, color: fpCol });
  }
  if ((S.weather === 'rain' || S.weather === 'storm') && Math.random() < dt * 9 && !SETTINGS.reduceMotion) {
    RT.particles.push({ x: S.x + (Math.random() - 0.5) * 30, y: S.y + 8 + Math.random() * 8, vx: (Math.random() - 0.5) * 30, vy: -30 - Math.random() * 30, life: 0, max: 0.5, size: 2, color: '#9fd8f2' });
  }
  updateFishing(dt);
  const growMul = seasonIdx() === 0 ? 1.3 : (seasonIdx() === 3 ? 0.6 : 1);
  const scareMul = ((S.structures || []).some(function (st) { return st.type === 'scarecrow' && (st.dim || 'overworld') === curDimKey(); })) ? 1.35 : 1;
  const windMul = ((S.structures || []).some(function (st) { return st.type === 'windmill' && (st.dim || 'overworld') === curDimKey(); })) ? 1.3 : 1;
  const kingGrowMul = 1 + kingdomLevel() * 0.08;
  for (const cr of (S.crops || [])) {
    if ((cr.dim || 'overworld') !== curDimKey()) continue;
    if (cr.moisture == null) cr.moisture = 60;
    // soil dries out over time ( faster in summer heatwaves ); rain and storms soak crops for free
    const evap = 0.30 * (seasonIdx() === 0 ? 1.35 : 1) * (S.weather === 'heatwave' ? 2.2 : 1);
    if (S.weather === 'rain' || S.weather === 'storm') cr.moisture = clamp(cr.moisture + dt * 9, 0, 100);
    else cr.moisture = clamp(cr.moisture - dt * evap, 0, 100);
    if (cr.t < 75) {
      const moistMul = cr.moisture < 25 ? 0.35 : (cr.moisture < 60 ? 0.75 : 1.15);
      const cSpeed = (typeof CROP_BY_ID !== 'undefined' && CROP_BY_ID[cr.kind]) ? CROP_BY_ID[cr.kind].speed : 1;
      cr.t = Math.min(75, cr.t + dt * growMul * cSpeed * scareMul * windMul * kingGrowMul * moistMul * (cr.hoed ? 1.3 : 1) * (isFertileAt(cr.x, cr.y) ? 1.25 : 1) * (CROP_BY_ID[cr.kind] && CROP_BY_ID[cr.kind].season === seasonIdx() ? 1.25 : 1) * (1 + 0.05 * skillRank('greenthumb')) * (1 + 0.03 * farmMastery()) * (RT.goldenDay === S.dayCount ? 1.5 : 1));
    }
  }
  for (const p of currentVisible.passives) {
    if (p.dead) continue;
    p.wob = (p.wob || 0) + dt * 6;
    if (RT.mounted === p) { p.x = S.x; p.y = S.y + 12; p.wx = p.x; p.wy = p.y; continue; }
    const calm = RT.time < (RT.calmUntil || 0);
    const pd2 = dist2(S.x, S.y, p.x, p.y);
    if (!calm && pd2 < 78 * 78 && pd2 > 0.01) {
      const d = Math.sqrt(pd2);
      const pnx = p.x + (p.x - S.x) / d * 125 * dt, pny = p.y + (p.y - S.y) / d * 125 * dt;
      if (!isWaterAt(pnx, pny)) { p.x = pnx; p.y = pny; }
    } else {
      p.wanderT -= dt;
      if (p.wanderT <= 0) { p.wanderT = 2 + Math.random() * 3; p.wx = p.x + (Math.random() - 0.5) * 170; p.wy = p.y + (Math.random() - 0.5) * 170; }
      const wd = dist2(p.x, p.y, p.wx, p.wy);
      if (wd > 400) { const d = Math.sqrt(wd); const pnx = p.x + (p.wx - p.x) / d * 42 * dt, pny = p.y + (p.wy - p.y) / d * 42 * dt; if (!isWaterAt(pnx, pny)) { p.x = pnx; p.y = pny; } }
    }
  }
  updatePets(dt);
  RT.achT = (RT.achT || 0) + dt;
  if (RT.achT > 1) { RT.achT = 0; checkAchievements(); updateTamable(); guidePoll(); checkStoryTriggers(); exp10Tick(); if (daylight() < 0.35 && !RT.boss && currentVisible.enemies.filter(function (e) { return !e.dead; }).length < (RT.bloodMoonDay === S.dayCount ? 10 : 7) && Math.random() < 0.55) spawnNightCreature();
    // gentle survival nudges + beachcombing
    if ((S.hunger || 100) < 25 && !RT._warnHungerT || (RT._warnHungerT && RT.time - RT._warnHungerT > 90)) { if ((S.hunger || 100) < 25) { RT._warnHungerT = RT.time; toast('You are STARVING - eat food or a meal soon!', 'bad'); } }
    if ((S.thirst || 100) < 25 && (!RT._warnThirstT || RT.time - RT._warnThirstT > 90)) { RT._warnThirstT = RT.time; toast('You are PARCHED - drink water soon!', 'bad'); }
    if (isBeachAt(S.x, S.y)) S.stats.beachSteps = (S.stats.beachSteps || 0) + 1;
  }
  /* --- milestone boss --- */
  const distU = Math.sqrt(S.x * S.x + S.y * S.y);
  if (!RT.boss && !S.noAutoBoss && distU * 1 >= S.nextBossAt && S.stats.playTime > 8) {
    spawnBoss(true);
  }
  if (Math.floor(distU) !== update._lastDist) {
    update._lastDist = Math.floor(distU);
    questEvent('reach', 0);
  }

  /* --- action --- */
  RT.swingT -= dt;
  if (RT.emoteT > 0) RT.emoteT -= dt;
  if (RT.hurtFlash > 0) RT.hurtFlash -= dt;
  doAttack(dt);

  /* --- enemies --- */
  const now = RT.time;
  for (const e of enemies) {
    if (e.dead) continue;
    e.flash -= dt; e.wob += dt * 6;
    if (e.burnT > 0) { e.burnT -= dt; e.hp -= (e.burnDps || 0) * dt; if (Math.random() < dt * 6) burst(e.x, e.y - 6, '#f2762e', 2, 60, 3, 0.3); if (e.hp <= 0 && !e.dead) { killEnemy(e); continue; } }
    if (e.slowT > 0) e.slowT -= dt;
    const spdMul = e.slowT > 0 ? 0.55 : 1;
    const d2 = dist2(S.x, S.y, e.x, e.y);
    const aggroR = e.elite ? 300 : 230;
    e.atkCd -= dt;
    if (e.def && e.def.ranged) e.shootCd -= dt;
    if (d2 < aggroR * aggroR) {
      const d = Math.sqrt(d2) || 1;
      const dx = (S.x - e.x) / d, dy = (S.y - e.y) / d;
      const range = 46;
      if (d > range) { const nx2 = e.x + dx * e.spd * spdMul * dt, ny2 = e.y + dy * e.spd * spdMul * dt; if (enemyCanEnterWater(e) || !isWaterAt(nx2, ny2)) { e.x = nx2; e.y = ny2; } e.vx = dx; e.vy = dy; }
      else if (e.atkCd <= 0) { e.atkCd = 0.95; hurtPlayer(e.dmg); burst(S.x, S.y - 6, '#f87171', 5, 120, 3.5, 0.4); }
      // ranged spit
      if (e.def && e.def.ranged && e.shootCd <= 0 && d > 90 && d < 340) {
        e.shootCd = 2.3 + Math.random();
        RT.projectiles.push({ x: e.x, y: e.y - 6, vx: dx * 210, vy: dy * 210, life: 1.6, dmg: Math.round(e.dmg * 0.75), r: 6, color: '#a3e635', hostile: true });
        burst(e.x, e.y - 8, '#a3e635', 5, 80, 3, 0.3);
      }
    } else {
      e.wanderT -= dt;
      if (e.wanderT <= 0) { e.wanderT = 2 + Math.random() * 3; e.wx = e.x + (Math.random() - 0.5) * 160; e.wy = e.y + (Math.random() - 0.5) * 160; }
      const wd = dist2(e.x, e.y, e.wx, e.wy);
      if (wd > 400) { const d = Math.sqrt(wd); const nx2 = e.x + (e.wx - e.x) / d * e.spd * spdMul * 0.35 * dt, ny2 = e.y + (e.wy - e.y) / d * e.spd * spdMul * 0.35 * dt; if (enemyCanEnterWater(e) || !isWaterAt(nx2, ny2)) { e.x = nx2; e.y = ny2; } if (isWaterAt(e.wx, e.wy)) { e.wx = e.x + (Math.random() - 0.5) * 160; e.wy = e.y + (Math.random() - 0.5) * 160; } }
    }
    // soft pushes: out of player, out of nodes
    const pd = dist2(S.x, S.y, e.x, e.y);
    if (pd < 36 * 36 && pd > 0.01) { const d = Math.sqrt(pd); e.x += (e.x - S.x) / d * 30 * dt; e.y += (e.y - S.y) / d * 30 * dt; }
  }
  // enemy separation (cheap, active set is small)
  for (let i = 0; i < enemies.length; i++) {
    const a = enemies[i]; if (a.dead) continue;
    for (let j = i + 1; j < enemies.length; j++) {
      const b = enemies[j]; if (b.dead) continue;
      const dx = b.x - a.x, dy = b.y - a.y, dd = dx * dx + dy * dy;
      if (dd < 34 * 34 && dd > 0.01) {
        const d = Math.sqrt(dd), push = (34 - d) * 0.5;
        const nx = dx / d, ny = dy / d;
        a.x -= nx * push; a.y -= ny * push; b.x += nx * push; b.y += ny * push;
      }
    }
  }

  /* --- boss AI --- */
  const boss = RT.boss;
  if (boss && !boss.dead) {
    boss.flash -= dt; boss.wob += dt * 5;
    if (boss.burnT > 0) { boss.burnT -= dt; boss.hp -= (boss.burnDps || 0) * dt; if (Math.random() < dt * 8) burst(boss.x, boss.y - 12, '#f2762e', 3, 80, 3.5, 0.35); if (boss.hp <= 0 && !boss.dead) killBoss(boss); }
    const d2 = dist2(S.x, S.y, boss.x, boss.y);
    const d = Math.sqrt(d2) || 1;
    const dx = (S.x - boss.x) / d, dy = (S.y - boss.y) / d;
    const enraged = boss.hp < boss.maxHp * 0.3;
    const spd = boss.spd * (enraged ? 1.45 : 1);
    boss.atkCd -= dt;
    if (d < 560 && d > 95) { boss.x += dx * spd * dt; boss.y += dy * spd * dt; }
    else if (d <= 105 && boss.atkCd <= 0) { boss.atkCd = 1.15; hurtPlayer(boss.dmg); RT.shake = Math.max(RT.shake, 7); burst(S.x, S.y - 6, '#f97316', 10, 170, 4, 0.5); }
    // radial burst
    RT.bossShootT -= dt;
    if (RT.bossShootT <= 0 && d < 520) {
      RT.bossShootT = enraged ? 3.2 : 5;
      const n = 10 + Math.min(10, boss.bossNum);
      const base = Math.atan2(dy, dx);
      for (let i = 0; i < n; i++) {
        const a = base + (i / n) * Math.PI * 2 + RT.time;
        RT.projectiles.push({ x: boss.x, y: boss.y - 10, vx: Math.cos(a) * 175, vy: Math.sin(a) * 175, life: 2.4, dmg: Math.round(boss.dmg * 0.55), r: 7, color: '#f87171', hostile: true });
      }
      burst(boss.x, boss.y - 10, '#f87171', 18, 200, 4, 0.5);
      sfx('hit');
    }
    // summon minions
    RT.bossSummonT -= dt;
    if (RT.bossSummonT <= 0 && d < 600) {
      RT.bossSummonT = 9;
      const biome = biomeAt(boss.x, boss.y);
      const near = genChunk(Math.floor(boss.x / CHUNK), Math.floor(boss.y / CHUNK));
      for (let i = 0; i < 2; i++) {
        const def = biome.enemies[Math.floor(Math.random() * biome.enemies.length)];
        const lvl = Math.max(1, boss.lvl - 3);
        const scale = levelScale(lvl);
        near.enemies.push({
          x: boss.x + (Math.random() - 0.5) * 140, y: boss.y + (Math.random() - 0.5) * 140, vx: 0, vy: 0, def, lvl, elite: false,
          hp: Math.round(def.hp * scale), maxHp: Math.round(def.hp * scale),
          dmg: Math.round(def.dmg * (1 + (lvl - 1) * 0.22)), spd: def.spd, atkCd: 0, shootCd: 2, wanderT: 0, wx: boss.x, wy: boss.y, dead: false, flash: 0, wob: Math.random() * 6,
        });
        burst(boss.x, boss.y, '#c084fc', 10, 160, 4, 0.5);
      }
      toast('👹 ' + boss.name + ' summons minions!', 'bad');
    }
    updateBossBar();
  }

  /* --- projectiles --- */
  for (let i = RT.projectiles.length - 1; i >= 0; i--) {
    const p = RT.projectiles[i];
    p.x += p.vx * dt; p.y += p.vy * dt; p.life -= dt;
    if (p.life <= 0) { RT.projectiles.splice(i, 1); continue; }
    if (p.hostile && dist2(S.x, S.y - 6, p.x, p.y) < (p.r + 20) * (p.r + 20)) {
      hurtPlayer(p.dmg);
      burst(p.x, p.y, p.color, 8, 140, 3.5, 0.4);
      RT.projectiles.splice(i, 1);
    }
  }

  /* --- fx --- */
  updateParticles(dt);
  for (let i = RT.floaters.length - 1; i >= 0; i--) {
    const f = RT.floaters[i];
    f.life += dt; f.y -= 42 * dt;
    if (f.life > f.max) RT.floaters.splice(i, 1);
  }
  RT.shake = Math.max(0, RT.shake - dt * 22);

  /* --- camera --- */
  RT.camX = lerp(RT.camX, S.x, 1 - Math.pow(0.0015, dt));
  RT.camY = lerp(RT.camY, S.y, 1 - Math.pow(0.0015, dt));

  /* --- timers --- */
  RT.saveT += dt;
  if (RT.saveT >= 5) { RT.saveT = 0; save(); }
  RT.pruneT += dt;
  if (RT.pruneT >= 4) { RT.pruneT = 0; pruneChunks(); }
  RT.hudT += dt;
  if (RT.hudT >= 0.2) { RT.hudT = 0; updateHud(); if (qualityLevel() !== 'low' || ((RT.mmSkip = (RT.mmSkip || 0) + 1) % 3 === 0)) drawMinimap(); }
  // camp fire sparkle
  if (Math.random() < dt * 2 && Math.abs(S.x) < 500 && Math.abs(S.y) < 500) burst(24, 18, '#fb923c', 1, 26, 3, 0.7);
}
function updateParticles(dt) {
  for (let i = RT.particles.length - 1; i >= 0; i--) {
    const p = RT.particles[i];
    p.life += dt;
    p.x += p.vx * dt; p.y += p.vy * dt;
    p.vy += 130 * dt; p.vx *= 0.98; p.vy *= 0.985;
    if (p.life >= p.max) RT.particles.splice(i, 1);
  }
}
function tryDash() {
  if (!RT.started || RT.panelOpen || RT.dashCd > 0 || RT.deadT > 0) return;
  if (RT.swimming) { if (RT.time > (RT.dashHintT || 0)) { RT.dashHintT = RT.time + 3; toast('Cannot dash while swimming', 'bad'); } return; }
  let dx = RT.moveDx, dy = RT.moveDy;
  if (Math.hypot(dx, dy) < 0.1) { dx = Math.cos(S.face); dy = Math.sin(S.face); }
  const l = Math.hypot(dx, dy) || 1;
  RT.dashDx = dx / l; RT.dashDy = dy / l;
  RT.dashT = 0.2;
  RT.dashCd = clamp(2.4 - S.equip.boots * 0.06, 1.1, 2.4);
  sfx('dash');
  burst(S.x, S.y + 6, '#67e8f9', 10, 120, 4, 0.4);
}

