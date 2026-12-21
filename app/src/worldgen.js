function valueNoise(x, y, seed) {
  const xi = Math.floor(x), yi = Math.floor(y), xf = x - xi, yf = y - yi;
  const u = xf * xf * (3 - 2 * xf), v = yf * yf * (3 - 2 * yf);
  const a = hash2(xi, yi, seed), b = hash2(xi + 1, yi, seed), c = hash2(xi, yi + 1, seed), d = hash2(xi + 1, yi + 1, seed);
  return (a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v) * 2 - 1;
}
function warpXY(x, y) {
  return [
    x + valueNoise(x * 0.0035, y * 0.0035, 911) * 320 + valueNoise(x * 0.02, y * 0.02, 912) * 72,
    y + valueNoise(x * 0.0035 + 100, y * 0.0035 + 100, 913) * 320 + valueNoise(x * 0.02, y * 0.02, 914) * 72
  ];
}
function biomeAtTile(x, y) {
  const w = warpXY(x, y);
  return regionBiome(Math.floor(w[0] / REGION), Math.floor(w[1] / REGION));
}
function isWaterAt(x, y) { const b = biomeAtTile(x, y); return !!(b && b.water); }
function isBeachAt(x, y) {
  if (isWaterAt(x, y)) return false;
  const b = biomeAtTile(x, y);
  if (b && (b.decor === 'snow' || b.decor === 'ice' || b.decor === 'lava' || b.decor === 'void')) return false;
  return isWaterAt(x - 58, y) || isWaterAt(x + 58, y) || isWaterAt(x, y - 58) || isWaterAt(x, y + 58);
}
function isFertileAt(x, y) {
  const b = biomeAtTile(x, y);
  if (!b || b.water) return false;
  if (b.id === 'fertile') return true;
  const n = parseInt((b.ground || '').slice(1), 16);
  if (isNaN(n)) return false;
  const lum = (((n >> 16) & 255) * 0.3 + ((n >> 8) & 255) * 0.59 + (n & 255) * 0.11) / 255;
  return lum < 0.42 && (b.decor === 'grass' || b.decor === 'leaf' || b.decor === 'bloom');
}
let _waterInfoCache = { key: '', val: null };
function waterInfoAt(x, y) {
  const b = biomeAtTile(x, y);
  if (!b || !b.water) return null;
  const key = curDimKey() + ':' + Math.round(x / 60) + ',' + Math.round(y / 60);
  if (_waterInfoCache.key === key) return _waterInfoCache.val;
  let dist = 1500;
  outer:
  for (let r = 60; r <= 1500; r += 60) {
    for (let i = 0; i < 12; i++) {
      const a = i / 12 * Math.PI * 2 + r * 0.013;
      if (!isWaterAt(x + Math.cos(a) * r, y + Math.sin(a) * r)) { dist = r; break outer; }
    }
  }
  const df = clamp(dist / 950, 0, 1);
  const isSea = dist >= 700 || b.id === 'ocean';
  const name = isSea ? (b.id === 'ocean' ? 'AZURE OCEAN' : 'THE DEEP SEA') : (b.id === 'lake' ? 'MIRROR LAKE' : (b.id === 'sky' ? 'SKYWATER SHALLOWS' : 'OPEN WATER'));
  let base = 21;
  const si = (typeof seasonIdx === 'function') ? seasonIdx() : 0;
  if (si === 1) base = 25; else if (si === 2) base = 15; else if (si === 3) base = 8;
  if (S && S.weather === 'heatwave') base += 5;
  if (S && S.weather === 'snow') base -= 6;
  if (S && (S.weather === 'rain' || S.weather === 'storm')) base -= 2;
  if (b.decor === 'snow' || b.decor === 'ice') base -= 5;
  const temp = Math.round(clamp(base - df * 16, 0, 32));
  const val = { biome: b, distToLand: dist, depthFactor: df, isSea: isSea, name: name, temp: temp };
  _waterInfoCache = { key: key, val: val };
  return val;
}
function cachedWaterInfo(x, y) { return waterInfoAt(x, y); }
function waterTempAt(x, y) { const w = waterInfoAt(x, y); return w ? w.temp : null; }
function ambientTempAt(x, y) {
  let base = 24;
  const si = (typeof seasonIdx === 'function') ? seasonIdx() : 0;
  if (si === 1) base = 29; else if (si === 2) base = 16; else if (si === 3) base = 8;
  if (S && S.weather === 'heatwave') base += 6;
  if (S && S.weather === 'snow') base -= 7;
  if (S && (S.weather === 'rain' || S.weather === 'storm')) base -= 3;
  if (curDimKey() === 'deep') base -= 4;
  if (curDimKey() === 'umbral') base -= 8;
  if (curDimKey() === 'skyward') base += 2;
  return Math.round(clamp(base, -2, 38));
}
/* ---- story flags: the realm remembers what you do ---- */
function rememberEvent(text) {
  S.storyLog = S.storyLog || [];
  if (S.storyLog.indexOf(text) < 0) S.storyLog.push(text);
}
function setStoryFlag(k, val, label) {
  S.storyFlags = S.storyFlags || {};
  if (S.storyFlags[k] === val) return false;
  S.storyFlags[k] = val;
  if (label) { rememberEvent(label); toast('THE REALM REMEMBERS: ' + label, 'good'); }
  return true;
}
function storyFlag(k) { return !!(S.storyFlags && S.storyFlags[k]); }
/* ---- dimension travel ---- */
function travelToDimension(k) {
  initAudio();
  if (!DIMENSIONS[k]) return false;
  if (k !== curDimKey() && !dimUnlocked(k)) { toast('LOCKED: ' + dimBlockReason(k), 'bad'); return false; }
  if (k === curDimKey()) { toast('You are already in ' + DIMENSIONS[k].name, 'bad'); return false; }
  S.dimension = k;
  chunks.clear();
  _waterInfoCache = { key: '', val: null };
  RT.boss = null; RT.projectiles.length = 0; RT.fishing = null; RT.mounted = null;
  updateBossBar();
  S.dimsVisited = S.dimsVisited || ['overworld'];
  if (S.dimsVisited.indexOf(k) < 0) S.dimsVisited.push(k);
  setStoryFlag('visited_' + k, true, 'You stepped into ' + DIMENSIONS[k].name + '.');
  toast('RIFT OPEN: ' + DIMENSIONS[k].name + ' - ' + DIMENSIONS[k].desc, 'good');
  burst(S.x, S.y, '#c9a8ff', 40, 220, 5, 0.9);
  sfx('level');
  updateHud(true);
  save();
  return true;
}
/* ---- kingdom: farms + buildings grow a realm of your own ---- */
const KING_STRUCT_SCORE = { house: 3, barn: 2, windmill: 3, market: 4, tower: 5, wall: 1, fence: 1, lamp: 1, torch: 1, bench: 1, table: 1, barrel: 1, flower: 1, scarecrow: 2, tent: 1, campfire: 1, floor: 0 };
const KINGDOM_LEVELS = [
  { name: 'CAMP', need: 0 }, { name: 'HAMLET', need: 14 }, { name: 'VILLAGE', need: 34 },
  { name: 'TOWN', need: 62 }, { name: 'KINGDOM', need: 100 }, { name: 'CAPITAL', need: 150 },
];
function kingdomScore() {
  let sc = 0;
  for (const st of (S.structures || [])) sc += (KING_STRUCT_SCORE[st.type] != null ? KING_STRUCT_SCORE[st.type] : 1);
  sc += (S.crops || []).length * 2;
  sc += (S.stats && S.stats.harvested ? Math.floor(S.stats.harvested / 3) : 0);
  sc += (S.pets || []).length * 3;
  let fr = 0; if (S.friendship) for (const k in S.friendship) fr += S.friendship[k] || 0;
  sc += Math.floor(fr / 15);
  return sc;
}
function kingdomLevel() {
  const sc = kingdomScore();
  let lv = 0;
  for (let i = 0; i < KINGDOM_LEVELS.length; i++) if (sc >= KINGDOM_LEVELS[i].need) lv = i;
  return lv;
}
function kingdomInfo() {
  const lv = kingdomLevel();
  const sc = kingdomScore();
  const cur = KINGDOM_LEVELS[lv];
  const nxt = KINGDOM_LEVELS[lv + 1] || null;
  return { score: sc, level: lv, name: cur.name, nextName: nxt ? nxt.name : null, nextNeed: nxt ? nxt.need : null, prog: nxt ? clamp((sc - cur.need) / (nxt.need - cur.need), 0, 1) : 1 };
}
function cropCapNow() { return 24 + kingdomLevel() * 12; }
function checkKingdomUp() {
  const lv = kingdomLevel();
  if (lv > (S.kingdomLevelSeen || 0)) {
    S.kingdomLevelSeen = lv;
    setStoryFlag('kingdom_' + lv, true, 'Your settlement became a ' + KINGDOM_LEVELS[lv].name + '.');
    toast('KINGDOM: your base is now a ' + KINGDOM_LEVELS[lv].name + '! Crops grow faster, farms grow bigger, Mira discounts her shop.', 'good');
    sfx('level');
    burst(S.x, S.y - 10, '#ffd94d', 36, 200, 5, 0.9);
    if (lv >= 1) setTimeout(function () { queueStory('kingdom'); }, 700);
    save();
  }
}
function nearWaterPoint(x, y) {
  const dirs = [];
  const fa = S && S.face != null ? S.face : 0;
  dirs.push(fa);
  for (let i = 0; i < 8; i++) dirs.push(i * Math.PI / 4);
  const radii = [55, 75, 100, 40];
  for (const r of radii) for (const a of dirs) {
    const px = x + Math.cos(a) * r, py = y + Math.sin(a) * r;
    if (isWaterAt(px, py)) return { x: Math.round(px), y: Math.round(py), water: true };
  }
  return null;
}
function enemyCanEnterWater(e) {
  const info = e && e.def ? PixelSprites.ENEMY_SPRITES[e.def.name] : null;
  const s = info && info.s;
  return s === 'flyer' || s === 'ghost' || s === 'dragon' || s === 'serpent';
}
function regionKeyAt(x, y) {
  const w = warpXY(x, y);
  return Math.floor(w[0] / REGION) + ',' + Math.floor(w[1] / REGION);
}

function chunkKey(cx, cy) { return cx + ',' + cy; }
function genChunk(cx, cy) {
  const key = chunkKey(cx, cy);
  let ch = chunks.get(key);
  if (ch) return ch;
  const seed = Math.floor(hash2(cx, cy, 4242) * 1e9);
  const rng = mulberry32(seed);
  const ox = cx * CHUNK, oy = cy * CHUNK;
  const centerDepth = depthAt(ox + CHUNK / 2, oy + CHUNK / 2) + (dimOf() ? dimOf().tierBonus : 0);
  const biome = biomeAt(ox + CHUNK / 2, oy + CHUNK / 2);
  const w = biome.weights;
  // NO MINERALS IN WATER, EVER: in a water-biome chunk, ore/crystal/rock cannot spawn at all
  // (the per-point isWaterAt check below is the second lock, for land slivers in border chunks).
  const minW = biome.water ? 0 : 1;
  const wList = [ ['tree', w.tree], ['rock', w.rock * minW], ['ore', w.ore * minW], ['crystal', w.crystal * minW], ['berry', w.berry], ['pond', w.pond || 0.35], ['dig', w.dig || 0.25], ['chest', 0.22] ];
  const wTotal = wList.reduce((s, e) => s + e[1], 0);
  const pickKind = () => {
    let r = rng() * wTotal;
    for (const [k, wt] of wList) { r -= wt; if (r <= 0) return k; }
    return 'tree';
  };
  const nodes = [];
  const nCount = 6 + Math.floor(rng() * 4); // calmer world: fewer nodes, more breathing room
  for (let i = 0; i < nCount; i++) {
    const x = ox + 24 + rng() * (CHUNK - 48);
    const y = oy + 24 + rng() * (CHUNK - 48);
    if (x * x + y * y < 210 * 210) continue; // keep camp really clear
    if (isWaterAt(x, y)) continue; // NOTHING spawns on water: no minerals, trees, chests or anything else
    let crowded = false;
    for (const on of nodes) { const odx = x - on.x, ody = y - on.y; if (odx * odx + ody * ody < 58 * 58) { crowded = true; break; } }
    if (crowded) continue; // keep spacing between nodes so the land is not cluttered
    if (!crowded && S.structures) {
      for (const st of S.structures) { if ((st.dim || 'overworld') !== curDimKey()) continue; const sdx = x - st.x, sdy = y - st.y; if (sdx * sdx + sdy * sdy < 80 * 80) { crowded = true; break; } }
      if (crowded) continue; // keep player bases clear too
    }
    const kind = pickKind();
    let mat = 'wood', hp = 16;
    if (kind === 'tree') { mat = 'wood'; hp = Math.round(15 * (1 + centerDepth * 0.18)); }
    else if (kind === 'rock') { mat = 'stone'; hp = Math.round(22 * (1 + centerDepth * 0.18)); }
    else if (kind === 'berry') { mat = 'food'; hp = 8; }
    else if (kind === 'pond') { mat = 'food'; hp = 999999; }
    else if (kind === 'chest') { mat = 'gold'; hp = 1; }
    else if (kind === 'dig') { mat = 'gold'; hp = 8; }
    else if (kind === 'ore') {
      const cap = oreCapTier(centerDepth);
      const t = 2 + Math.floor((cap - 1) * Math.pow(rng(), 1.7));
      mat = MATERIALS[clamp(t, 2, 10)].id;
      hp = Math.round(26 * (1 + t * 0.85) * (1 + centerDepth * 0.1));
    } else if (kind === 'crystal') {
      const t = crystalTier(centerDepth, rng);
      mat = MATERIALS[t].id;
      hp = Math.round(34 * (1 + t * 0.9) * (1 + centerDepth * 0.1));
    }
    nodes.push({ kind, mat, x, y, hp, maxHp: hp, seed: rng() * 1000, deadUntil: 0, wobble: 0, goldC: kind === 'chest' && centerDepth >= 2 && rng() < 0.3 });
  }
  const enemies = [];
  const distC = Math.sqrt((ox + CHUNK / 2) * (ox + CHUNK / 2) + (oy + CHUNK / 2) * (oy + CHUNK / 2));
  let eCount = 1 + Math.floor(rng() * 2); // 1-2 per chunk: far fewer surprise fights
  if (distC < 600) eCount = rng() < 0.55 ? 0 : 1; // gentle near camp — mine and build in peace
  for (let i = 0; i < eCount; i++) {
    const x = ox + 40 + rng() * (CHUNK - 80);
    const y = oy + 40 + rng() * (CHUNK - 80);
    if (x * x + y * y < 380 * 380) continue; // peaceful bubble around camp: no spawns, ever
    if (isWaterAt(x, y)) continue; // no monsters spawn on water
    const def = (rng() < 0.45 && GENERATED_MOBS.length) ? GENERATED_MOBS[Math.floor(rng() * GENERATED_MOBS.length)] : biome.enemies[Math.floor(rng() * biome.enemies.length)];
    const lvl = Math.max(1, Math.round(1 + (centerDepth - 1) * 2 + rng() * (2 + centerDepth * 0.7))) + (S.ascensions || 0) * 2;
    const elite = centerDepth >= 2 && rng() < 0.06;
    const isGolden = !elite && rng() < 0.06 * ((RT.festivalDay === S.dayCount && RT.festival === 0) ? 2 : 1); // spring blossom festival doubles golden monsters
    const scale = levelScale(lvl) * (elite ? 3.2 : 1);
    enemies.push({
      x, y, vx: 0, vy: 0, def, lvl, elite, golden: isGolden,
      hp: Math.round(def.hp * scale), maxHp: Math.round(def.hp * scale),
      dmg: Math.round(def.dmg * (1 + (lvl - 1) * 0.22) * (elite ? 1.6 : 1)),
      spd: def.spd * (0.9 + rng() * 0.25), scale: def.icon.length > 2 ? 1 : 1,
      atkCd: 0, shootCd: 1 + rng() * 2, wanderT: rng() * 3, wx: x, wy: y, dead: false, flash: 0, wob: rng() * 6,
    });
    if (S.seenMobs && S.seenMobs.indexOf(def.name) < 0) S.seenMobs.push(def.name);
  }
  const passives = [];
  const pKinds = passiveTypesFor(biome);
  if (pKinds.length && rng() < 0.45) {
    const pCount = 1; // one shy animal now and then, not a crowd
    for (let pi = 0; pi < pCount; pi++) {
      const px2 = ox + 40 + rng() * (CHUNK - 80), py2 = oy + 40 + rng() * (CHUNK - 80);
      if (px2 * px2 + py2 * py2 < 110 * 110) continue;
      if (isWaterAt(px2, py2)) continue; // no animals spawn on water
      passives.push({ x: px2, y: py2, kind: pKinds[Math.floor(rng() * pKinds.length)], wx: px2, wy: py2, wanderT: rng() * 3, dead: false, wob: rng() * 6, until: 0 });
    }
  }
  ch = { cx, cy, nodes, enemies, passives, biome };
  chunks.set(key, ch);
  return ch;
}
function pruneChunks() {
  const pcx = Math.floor(S.x / CHUNK), pcy = Math.floor(S.y / CHUNK);
  for (const [k, ch] of chunks) {
    if (Math.abs(ch.cx - pcx) > 4 || Math.abs(ch.cy - pcy) > 4) chunks.delete(k);
  }
}
function visibleEntities() {
  const pcx = Math.floor(S.x / CHUNK), pcy = Math.floor(S.y / CHUNK);
  const nodes = [], enemies = [], passives = [];
  for (let cy = pcy - 2; cy <= pcy + 2; cy++)
    for (let cx = pcx - 2; cx <= pcx + 2; cx++) {
      const ch = genChunk(cx, cy);
      for (const n of ch.nodes) nodes.push(n);
      for (const e of ch.enemies) if (!e.dead) enemies.push(e);
      for (const p of (ch.passives || [])) if (!p.dead) passives.push(p);
    }
  return { nodes, enemies, passives };
}

