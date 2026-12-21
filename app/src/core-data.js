/* ============================================================
   INFINITE REALM — endless 2D RPG (vanilla JS + Canvas)
   World/depth/biomes/bosses scale forever with distance.
   Designed for phone touch, but WASD works too.
   NOTE for React Native port: all game state/rules live here
   in plain JS (no DOM in the "rules" sections); only the
   render/input/panel code at the bottom touches the DOM.
   ============================================================ */
'use strict';

/* ---------------- helpers ---------------- */
const $id = (id) => document.getElementById(id);
const clamp = (v, a, b) => v < a ? a : (v > b ? b : v);
const lerp = (a, b, t) => a + (b - a) * t;
const dist2 = (ax, ay, bx, by) => { const dx = ax - bx, dy = ay - by; return dx * dx + dy * dy; };
const fmt = (n) => {
  n = Math.floor(n);
  if (n >= 1e9) return (n / 1e9).toFixed(2) + 'B';
  if (n >= 1e6) return (n / 1e6).toFixed(2) + 'M';
  if (n >= 1e4) return (n / 1e3).toFixed(1) + 'k';
  return '' + n;
};
function hash2(x, y, s) {
  let h = Math.imul(x | 0, 374761393) + Math.imul(y | 0, 668265263) + Math.imul(s | 0, 974634211);
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
}
function mulberry32(seed) {
  let a = seed >>> 0;
  return function () {
    a |= 0; a = (a + 0x6D2B79F5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

/* ---------------- definitions ---------------- */
const MATERIALS = [
  { id: 'wood',     name: 'Wood',         icon: '🌲', value: 1 },
  { id: 'stone',    name: 'Stone',        icon: '🪨', value: 2 },
  { id: 'copper',   name: 'Copper',       icon: '🟠', value: 4 },
  { id: 'iron',     name: 'Iron',         icon: '🔩', value: 8 },
  { id: 'gold',     name: 'Gold Ore',     icon: '🟡', value: 16 },
  { id: 'crystal',  name: 'Crystal',      icon: '💎', value: 32 },
  { id: 'mythril',  name: 'Mythril',      icon: '🔷', value: 60 },
  { id: 'dragonite',name: 'Dragonite',    icon: '🔶', value: 110 },
  { id: 'voidstone',name: 'Voidstone',    icon: '🔮', value: 190 },
  { id: 'starsteel',name: 'Starsteel',    icon: '⭐', value: 320 },
  { id: 'infinity', name: 'Infinity Shard', icon: '♾️', value: 550 },
  { id: 'cloth', name: 'Cloth', icon: '🧶', value: 20 },
  { id: 'starshard', name: 'Starshard', icon: '⭐', value: 260 },
];
const MAT = {}; MATERIALS.forEach((m, i) => { m.tier = i; MAT[m.id] = m; });

const EQUIP = {
  weapon: { name: 'Weapon', icon: '⚔️', desc: 'Attack damage' },
  pick:   { name: 'Pickaxe', icon: '⛏️', desc: 'Mining power' },
  armor:  { name: 'Armor', icon: '🛡️', desc: 'Max HP + defense' },
  boots:  { name: 'Boots', icon: '🥾', desc: 'Move speed + dash' },
  amulet: { name: 'Amulet', icon: '📿', desc: 'Damage %, HP, crit' },
};

const BIOMES = [
  { id: 'plains', name: 'Emerald Plains', ground: '#437c3a', ground2: '#4c8a41', decor: 'grass', tree: '🌲', weights: { tree: 3, rock: 2, ore: 2, crystal: 0.4, berry: 2, pond: 0.9, dig: 0.3 },
    enemies: [ { icon: '🐺', name: 'Wolf', hp: 26, dmg: 6, spd: 95 }, { icon: '🐗', name: 'Boar', hp: 34, dmg: 7, spd: 80 }, { icon: '🟢', name: 'Slime', hp: 20, dmg: 5, spd: 62 } ] },
  { id: 'fertile', name: 'Fertile Loam', ground: '#2e6b34', ground2: '#255a2b', decor: 'grass', tree: 'oak', weights: { tree: 4, rock: 1, ore: 1, crystal: 0.3, berry: 4.5, pond: 1.2, dig: 0.5 },
    enemies: [ { icon: '', name: 'Wolf', hp: 26, dmg: 6, spd: 95 }, { icon: '', name: 'Slime', hp: 20, dmg: 5, spd: 62 } ] },
  { id: 'forest', name: 'Whisperwood', ground: '#2e5d33', ground2: '#35693a', decor: 'leaf', tree: '🌳', weights: { tree: 6, rock: 1.5, ore: 1.5, crystal: 0.5, berry: 2.5 },
    enemies: [ { icon: '🐻', name: 'Bear', hp: 44, dmg: 9, spd: 74 }, { icon: '🦊', name: 'Fox', hp: 26, dmg: 7, spd: 108 }, { icon: '🕷️', name: 'Widow', hp: 24, dmg: 8, spd: 92 } ] },
  { id: 'desert', name: 'Sunken Dunes', ground: '#c2a356', ground2: '#cdb066', decor: 'sand', tree: '🌵', weights: { tree: 0.7, rock: 3, ore: 3.5, crystal: 0.8, berry: 0.8, pond: 0.5, dig: 1.3 },
    enemies: [ { icon: '🦂', name: 'Scorpion', hp: 28, dmg: 9, spd: 88 }, { icon: '🐍', name: 'Sand Viper', hp: 24, dmg: 8, spd: 96, ranged: true }, { icon: '🪲', name: 'Beetle', hp: 40, dmg: 7, spd: 66 } ] },
  { id: 'snow', name: 'Frostbite Tundra', ground: '#b9c9d8', ground2: '#c6d5e2', decor: 'snow', tree: '🌲', weights: { tree: 2, rock: 3, ore: 3, crystal: 1, berry: 0.6 },
    enemies: [ { icon: '🐻‍❄️', name: 'Polar Bear', hp: 50, dmg: 11, spd: 78 }, { icon: '🦭', name: 'Frost Seal', hp: 30, dmg: 7, spd: 70 }, { icon: '🐺', name: 'Tundra Wolf', hp: 30, dmg: 9, spd: 104 } ] },
  { id: 'swamp', name: 'Murkfen Bog', ground: '#4a6440', ground2: '#526f47', decor: 'swamp', tree: '🌴', weights: { tree: 3, rock: 1.5, ore: 2, crystal: 0.7, berry: 3.5, pond: 2.2, dig: 0.4 },
    enemies: [ { icon: '🐸', name: 'Bog Toad', hp: 32, dmg: 8, spd: 72 }, { icon: '🦟', name: 'Blood Swarm', hp: 18, dmg: 6, spd: 118 }, { icon: '🐊', name: 'Swamp Gator', hp: 52, dmg: 12, spd: 76 } ] },
  { id: 'jungle', name: 'Verdant Jungle', ground: '#2f7038', ground2: '#387d40', decor: 'leaf', tree: '🌴', weights: { tree: 6, rock: 1.5, ore: 2.5, crystal: 1, berry: 3, pond: 1.6, dig: 0.4 },
    enemies: [ { icon: '🐒', name: 'Jungle Ape', hp: 36, dmg: 9, spd: 98 }, { icon: '🐆', name: 'Panther', hp: 30, dmg: 11, spd: 116 }, { icon: '🦜', name: 'Venom Parrot', hp: 22, dmg: 8, spd: 102, ranged: true } ] },
  { id: 'volcano', name: 'Ashen Caldera', ground: '#5a3d35', ground2: '#63463d', decor: 'lava', tree: '🌋', weights: { tree: 0.5, rock: 4, ore: 5, crystal: 1.5, berry: 0.3 },
    enemies: [ { icon: '👹', name: 'Imp', hp: 30, dmg: 10, spd: 92, ranged: true }, { icon: '🦎', name: 'Magma Lizard', hp: 42, dmg: 11, spd: 84 }, { icon: '🔥', name: 'Fire Elemental', hp: 38, dmg: 12, spd: 74 } ] },
  { id: 'crystal', name: 'Glimmerdeep Caverns', ground: '#4a4266', ground2: '#524a71', decor: 'crystal', tree: '💎', weights: { tree: 0.4, rock: 3, ore: 3, crystal: 5.5, berry: 0.5 },
    enemies: [ { icon: '🐉', name: 'Crystalimp', hp: 34, dmg: 10, spd: 88, ranged: true }, { icon: '💀', name: 'Bone Horror', hp: 46, dmg: 12, spd: 78 }, { icon: '🦇', name: 'Echo Bat', hp: 24, dmg: 9, spd: 122 } ] },
  { id: 'void', name: 'Umbral Voidlands', ground: '#2c2745', ground2: '#332d50', decor: 'void', tree: '🔮', weights: { tree: 0.6, rock: 3, ore: 3.5, crystal: 4, berry: 0.4 },
    enemies: [ { icon: '🦑', name: 'Void Stalker', hp: 40, dmg: 13, spd: 96, ranged: true }, { icon: '👻', name: 'Wraith', hp: 36, dmg: 12, spd: 90 }, { icon: '🛸', name: 'Void Wisp', hp: 28, dmg: 11, spd: 110, ranged: true } ] },
  { id: 'sky', name: 'Skywater Shallows', ground: '#2b7fc4', ground2: '#3b93d9', decor: 'cloud', water: true, tree: 'pine', weights: { tree: 0, rock: 0, ore: 0, crystal: 0, berry: 0, pond: 0, dig: 0 },
    enemies: [ { icon: '🦅', name: 'Sky Hawk', hp: 30, dmg: 11, spd: 122 }, { icon: '🐉', name: 'Wyrmling', hp: 48, dmg: 13, spd: 86, ranged: true }, { icon: '🧚', name: 'Storm Pixie', hp: 24, dmg: 10, spd: 106, ranged: true } ] },
  { id: 'ocean', name: 'Azure Ocean', ground: '#1c63ad', ground2: '#2b7fc4', decor: 'water', water: true, tree: 'pine', weights: { tree: 0, rock: 0, ore: 0, crystal: 0, berry: 0, pond: 0, dig: 0 },
    enemies: [ { icon: '🦈', name: 'Reef Snapper', hp: 36, dmg: 10, spd: 104 }, { icon: '🦑', name: 'Deep Lurker', hp: 44, dmg: 12, spd: 88, ranged: true }, { icon: '🐙', name: 'Tide Horror', hp: 52, dmg: 13, spd: 76 } ] },
  { id: 'lake', name: 'Mirror Lake', ground: '#2f9fd8', ground2: '#45b3e8', decor: 'water', water: true, tree: 'pine', weights: { tree: 0, rock: 0, ore: 0, crystal: 0, berry: 0, pond: 0, dig: 0 },
    enemies: [ { icon: '🐸', name: 'Lake Toad', hp: 30, dmg: 8, spd: 84 }, { icon: '🦆', name: 'Mirror Duck', hp: 24, dmg: 7, spd: 98 }, { icon: '🐍', name: 'Lake Serpent', hp: 42, dmg: 11, spd: 92, ranged: true } ] },
];
function hslHex(h, s, l) {
  h = ((h % 360) + 360) % 360; s /= 100; l /= 100;
  const c = (1 - Math.abs(2 * l - 1)) * s;
  const x = c * (1 - Math.abs(((h / 60) % 2) - 1));
  const m = l - c / 2;
  let r = 0, gg = 0, b = 0;
  if (h < 60) { r = c; gg = x; } else if (h < 120) { r = x; gg = c; } else if (h < 180) { gg = c; b = x; }
  else if (h < 240) { gg = x; b = c; } else if (h < 300) { r = x; b = c; } else { r = c; b = x; }
  const p = function (v) { return ('0' + Math.round((v + m) * 255).toString(16)).slice(-2); };
  return '#' + p(r) + p(gg) + p(b);
}
const GEN_ADJ = ['Ember','Frost','Gloom','Radiant','Thorn','Velvet','Crimson','Azure','Amber','Obsidian','Mossy','Stormy','Silent','Burning','Frozen','Golden','Hollow','Misty','Scarlet','Verdant','Ashen','Lunar','Solar','Umbral','Electric'];
const GEN_NOUN = ['Fields','Wastes','Hollows','Reaches','Marshes','Isles','Caverns','Wilds','Dunes','Thickets','Shores','Peaks','Depths','Gardens','Ruins','Flats','Groves','Barrens','Cliffs','Basins','Terraces','Harbors','Steppes','Tundra','Badlands'];
const GEN_DECORS = ['grass','leaf','sand','snow','swamp','lava','crystal','void','cloud','mush','ash','gold','ice','coral','bone','bloom','rust','shadow'];
const GEN_TREES = ['pine','round','palm','cactus','dead','crystalTree','shroom'];
const GEN_ENEMY_NAMES = ['Dune Hound','Glowbat','Mire Leech','Ash Hound','Rime Fox','Thornback','Cave Crawler','Sandblast Beetle','Frost Wisp','Cinder Imp','Reef Snapper','Moss Golem','Night Panther','Storm Roc','Bog Horror','Sun Scorpion','Ice Golem','Void Hound','Crystal Crawler','Palm Serpent','Burrow Mole','Vampire Bat','Sludge Blob','Sky Serpent'];
const GEN_WEIGHTS = {
  grass: { tree: 4, rock: 2, ore: 2.5, crystal: 0.8, berry: 2, pond: 0.7, dig: 0.3 },
  leaf: { tree: 5, rock: 1.5, ore: 2, crystal: 0.8, berry: 2.5, pond: 1, dig: 0.3 },
  cloud: { tree: 2.5, rock: 2.5, ore: 3, crystal: 2.5, berry: 1.2, pond: 0.8, dig: 0.5 },
  bloom: { tree: 3.5, rock: 1.5, ore: 2, crystal: 1, berry: 3, pond: 0.8, dig: 0.3 },
  mush: { tree: 3, rock: 2, ore: 2.5, crystal: 2, berry: 1.5, pond: 1.2, dig: 0.4 },
  sand: { tree: 0.7, rock: 3, ore: 4, crystal: 1, berry: 0.6, pond: 0.5, dig: 1.4 },
  coral: { tree: 1, rock: 3, ore: 3.5, crystal: 1.5, berry: 0.8, pond: 1.6, dig: 0.8 },
  snow: { tree: 2, rock: 3, ore: 3, crystal: 1.2, berry: 0.4, pond: 0.4, dig: 0.5 },
  ice: { tree: 1.5, rock: 3.5, ore: 3.5, crystal: 2, berry: 0.3, pond: 0.8, dig: 0.7 },
  swamp: { tree: 3, rock: 1.5, ore: 2, crystal: 0.8, berry: 3, pond: 2.2, dig: 0.4 },
  lava: { tree: 0.5, rock: 4, ore: 5, crystal: 1.5, berry: 0.3, pond: 0.2, dig: 0.9 },
  ash: { tree: 0.5, rock: 4, ore: 4.5, crystal: 1.5, berry: 0.3, pond: 0.2, dig: 1 },
  rust: { tree: 0.8, rock: 4, ore: 5, crystal: 1, berry: 0.4, pond: 0.3, dig: 1 },
  crystal: { tree: 0.4, rock: 3, ore: 3, crystal: 5.5, berry: 0.5, pond: 0.3, dig: 0.8 },
  gold: { tree: 1, rock: 3.5, ore: 5, crystal: 2, berry: 0.8, pond: 0.3, dig: 1.2 },
  void: { tree: 0.6, rock: 3, ore: 3.5, crystal: 4, berry: 0.4, pond: 0.4, dig: 0.6 },
  shadow: { tree: 1, rock: 3, ore: 3, crystal: 3, berry: 0.5, pond: 0.4, dig: 0.7 },
  bone: { tree: 0.3, rock: 4, ore: 4, crystal: 1.5, berry: 0.2, pond: 0.2, dig: 1.4 },
};
const GEN_PLAN_STATS = {
  blob: { hp: 22, dmg: 5, spd: 62 }, quad: { hp: 30, dmg: 7, spd: 95 }, bug: { hp: 26, dmg: 8, spd: 90 },
  serpent: { hp: 24, dmg: 8, spd: 92 }, flyer: { hp: 22, dmg: 7, spd: 110 }, humanoid: { hp: 34, dmg: 9, spd: 80 },
  ghost: { hp: 26, dmg: 9, spd: 95 }, dragon: { hp: 48, dmg: 12, spd: 85 },
};
for (let gi = 0; gi < 110; gi++) {
  let hue = (gi * 47 + 120) % 360;
  const sat = 42 + (gi % 4) * 10;
  let lig = 30 + (gi % 5) * 5;
  const decor = GEN_DECORS[gi % GEN_DECORS.length];
  // NO BLUE LAND: blue is reserved for water. Former blue-hue land slots become DARK FERTILE grass instead.
  if (decor !== 'cloud' && hue >= 180 && hue <= 268) { hue = 86 + (gi * 29) % 52; lig = Math.max(15, lig - 9); }
  const treeName = GEN_TREES[gi % GEN_TREES.length];
  let treeSprite = { s: treeName };
  if (decor === 'snow' || decor === 'ice') treeSprite = { s: 'pine', pal: { B: '#6e4f35', D: '#3d7285', M: '#5f9db0', L: '#ffffff' } };
  const eNames = [GEN_ENEMY_NAMES[(gi * 3) % 24], GEN_ENEMY_NAMES[(gi * 3 + 8) % 24], GEN_ENEMY_NAMES[(gi * 3 + 15) % 24]];
  const enemies = eNames.map(function (nm, k) {
    const info = (window.PixelSprites && PixelSprites.ENEMY_SPRITES[nm]) || { s: 'blob' };
    const st = GEN_PLAN_STATS[info.s] || GEN_PLAN_STATS.blob;
    return { icon: '', name: nm, hp: st.hp, dmg: st.dmg, spd: st.spd, ranged: (info.s === 'serpent' && k === 1) || (info.s === 'ghost' && k === 2) || (info.s === 'dragon') };
  });
  BIOMES.push({
    id: 'gen' + gi,
    name: GEN_ADJ[gi % 25] + ' ' + GEN_NOUN[Math.floor(gi / 25) % 25],
    ground: decor === 'cloud' ? '#2168ad' : hslHex(hue, sat, lig), ground2: decor === 'cloud' ? '#2f7fc4' : hslHex(hue + 14, Math.max(15, sat - 6), lig + 5), water: decor === 'cloud',
    decor: decor, tree: 'pine', treeSprite: treeSprite,
    weights: GEN_WEIGHTS[decor] || GEN_WEIGHTS.grass,
    enemies: enemies,
  });
}


/* ---- 150 generated mob species (200+ monster types total with handcrafted ones) ---- */
const MOB_CORES = [['Hound','quad'],['Raptor','quad'],['Beetle','bug'],['Serpent','serpent'],['Wisp','ghost'],['Golem','humanoid'],['Stalker','quad'],['Crawler','bug'],['Horror','humanoid'],['Snapper','serpent'],['Leech','serpent'],['Roc','flyer'],['Imp','humanoid'],['Brute','humanoid'],['Spinner','bug'],['Burrower','quad'],['Glider','flyer'],['Maw','blob'],['Sentinel','humanoid'],['Reaver','quad'],['Husk','ghost'],['Drake','dragon'],['Mite','bug'],['Lurker','blob'],['Tyrant','dragon']];
const MOB_PREFIXES = ['Ashen','Void','Iron','Storm','Thorn','Grave','Ember','Frost','Night','Bone','Crystal','Silent','Gilded','Rotting','Starless','Crimson','Pale','Ancient','Howling','Sunken','Umbral','Electric','Mossy','Golden','Hollow','Scarlet','Lunar','Solar','Broken','Eternal'];
const GENERATED_MOBS = [];
if (window.PixelSprites && PixelSprites.ENEMY_SPRITES) {
  const used = new Set(Object.keys(PixelSprites.ENEMY_SPRITES));
  for (let i = 0; i < 150; i++) {
    const core = MOB_CORES[i % MOB_CORES.length];
    const pre = MOB_PREFIXES[Math.floor(i / MOB_CORES.length) % MOB_PREFIXES.length];
    let nm = pre + ' ' + core[0];
    let suffix = ['', ' Prime', ' Rex', ' Major', ' Ancient'];
    let si = 0;
    while (used.has(nm)) { si++; nm = pre + ' ' + core[0] + suffix[si % suffix.length]; if (si > 8) { nm = pre + ' ' + core[0] + ' MK' + i; break; } }
    used.add(nm);
    const plan = core[1];
    const hue = (i * 97 + 40) % 360;
    PixelSprites.ENEMY_SPRITES[nm] = { s: plan, pal: { B: hslHex(hue, 50, 45), D: hslHex(hue, 55, 28), L: hslHex(hue, 65, 68), A: hslHex((hue + 140) % 360, 80, 75), E: '#ffffff', W: '#ffffff' }, scale: 1 };
    const st = GEN_PLAN_STATS[plan] || GEN_PLAN_STATS.blob;
    GENERATED_MOBS.push({ icon: '', name: nm, hp: st.hp + (i % 7), dmg: st.dmg, spd: st.spd, ranged: (plan === 'serpent' && i % 3 === 0) || (plan === 'ghost' && i % 4 === 0) || plan === 'dragon' });
  }
}

/* ---- ZOMBIE + SKELETON: the night shift (also join land biome pools; water biomes stay monster-free on land spawns) ---- */
const ZOMBIE_DEF = { icon: '', name: 'Zombie', hp: 38, dmg: 9, spd: 66 };
const SKELETON_DEF = { icon: '', name: 'Skeleton', hp: 28, dmg: 10, spd: 84, ranged: true };
for (const b of BIOMES) {
  if (b.water || !b.enemies) continue;
  b.enemies.push(ZOMBIE_DEF);
  if (b.decor === 'void' || b.decor === 'shadow' || b.decor === 'bone' || b.decor === 'mush' || b.decor === 'ash' || b.decor === 'crystal' || b.decor === 'swamp') b.enemies.push(SKELETON_DEF);
}

const WORLD_ADJ = ['Verdant', 'Ashen', 'Frozen', 'Shattered', 'Golden', 'Umbral', 'Crystal', 'Burning', 'Silent', 'Electric', 'Ancient', 'Dreaming', 'Radiant', 'Broken', 'Eternal', 'Wild'];
const WORLD_NOUN = ['Expanse', 'Reaches', 'Wilds', 'Dominion', 'Hollow', 'Crown', 'Deep', 'Frontier', 'Sanctum', 'Wastes', 'Isles', 'Abyss', 'Empire', 'Veil', 'Spire', 'Garden'];
function worldNameFor(worldNum) {
  if (worldNum === 1) return 'Verdant Expanse';
  const a = WORLD_ADJ[(worldNum * 7 + 3) % WORLD_ADJ.length];
  const b = WORLD_NOUN[(worldNum * 11 + 5) % WORLD_NOUN.length];
  return a + ' ' + b;
}

/* boss name pieces — combos are effectively endless (#1, #2, … #∞) */
const BOSS_PRE = ['Ashen', 'Void', 'Iron', 'Storm', 'Thorn', 'Grave', 'Ember', 'Frost', 'Night', 'Bone', 'Crystal', 'Thundering', 'Silent', 'Gilded', 'Rotting', 'Starless', 'Crimson', 'Pale', 'Ancient', 'Howling'];
const BOSS_NAMES = ['Zarul', 'Morgath', 'Vexilla', 'Korgh', 'Thalassa', 'Urzul', 'Mephith', 'Orvand', 'Sylthara', 'Grumbach', 'Nyxara', 'Vorath', 'Helka', 'Draumund', 'Iskara', 'Fenrisul', 'Moltress', 'Kaelthar', 'Ymirath', 'Zexul'];
const BOSS_TITLES = ['the Shatterer', 'Devourer of Dawn', 'the Thousand Screams', 'Breaker of Chains', 'the Last Shadow', 'Eater of Stars', 'the Grave King', 'Mother of Ruin', 'the Mountain That Walks', 'Bane of Heroes', 'the Hollow Crown', 'Wrath of the Deep', 'the Endless Winter', 'Singer of Doom', 'the Skin-Taker', 'Lord of Cinders', 'the Unblinking', 'Queen of Teeth', 'the World-Ender', 'He Who Hungers'];
const BOSS_ICONS = ['👹', '🐲', '🐉', '💀', '🤖', '🦑', '🦖', '👿', '🐙', '🦑', '👺', '🎃', '🦂', '🐺', '🦈', '🐗'];
/* ---- the 150-Boss Roster: every number maps to a distinct named boss; past #150 they return Ascended ---- */
const BOSS_FIRST = ['Zarathok','Morgath','Vexilla','Korgh','Thalassa','Urzul','Mephith','Orvand','Sylthara','Grumbach','Nyxara','Vorath','Helka','Draumund','Iskara','Fenrisul','Moltress','Kaelthar','Ymirath','Zexul','Ashkar','Belmoira','Cinderax','Dreadmoth','Emberlyn','Frostmaw','Gloomspire','Hollowrex','Ironveil','Jormunde','Kaazul','Lilithra','Morvain','Nythara','Obsidrax','Pyralis','Quorath','Rimefang','Sylvaris','Threnos','Umbralith','Vexmore','Wraithon','Xylathar','Ysolde','Zephyrax','Avarice','Brakkoth','Chernova','Duskmaul'];
const BOSS_TITLE50 = ['the Shatterer','Devourer of Dawn','the Thousand Screams','Breaker of Chains','the Last Shadow','Eater of Stars','the Grave King','Mother of Ruin','the Mountain That Walks','Bane of Heroes','the Hollow Crown','Wrath of the Deep','the Endless Winter','Singer of Doom','the Skin-Taker','Lord of Cinders','the Unblinking','Queen of Teeth','the World-Ender','He Who Hungers','the Ember Crown','Herald of Ashes','the Iron Widow','Breaker of Oaths','the Pale Rider','Voice of the Void','the Corpse Emperor','Bringer of Rust','the Howling Deep','Sister of Thorns','the Glass Tyrant','Feast of Crows','the Storm Architect','Keeper of Teeth','the Rotting Sun','Warden of the Deep','the Mirror Fiend','Bane of Kings','the Hollow Star','Mother of Graves','the Ashen Bride','Lord of Mites','the Ninth Gate','Devourer of Names','the Silent Forge','Queen of Embers','the Bone Cartographer','Wrath Incarnate','the Last Bell','Eater of Worlds'];
const BOSS_FIRST150 = BOSS_FIRST.slice();
const BOSS_TITLE150 = BOSS_TITLE50.slice();
(function buildBoss150() {
  const PRE = ['Ash','Void','Iron','Storm','Thorn','Grave','Ember','Frost','Night','Bone','Crystal','Thundering','Silent','Gilded','Rotting','Starless','Crimson','Pale','Ancient','Howling','Umbral','Solar','Lunar','Golden','Hollow','Velvet','Scarlet','Mossy','Electric','Obsidian'];
  const CORE = ['kar','moth','vex','gor','thal','urz','phith','vand','thara','mbach','xara','rath','ka','mund','kara','risul','tress','thar','xul','scar','moira','drax','dral','lyn','maw','spire','rex','veil','unde','zul','thra','vain','thara','drax','ralis','rath','fang','varis','nos','lith','more','thon','thar','de','rax','rice','kkoth','nova','maul','gath','illa','gh','assa','zul','ith','vand','thara','mach','xara','rath'];
  const used = new Set(BOSS_FIRST150);
  const SUF = ['', 'ax', 'ith', 'or', 'un', 'ek', 'oss', 'ira', 'ath', 'ul'];
  for (let i = 50; i < 150; i++) {
    let nm = PRE[(i * 7) % PRE.length] + CORE[(i * 11) % CORE.length];
    nm = nm.charAt(0).toUpperCase() + nm.slice(1);
    let si = 0;
    while (used.has(nm)) { si++; nm = PRE[(i * 7 + si) % PRE.length] + CORE[(i * 11 + si * 3) % CORE.length] + SUF[si % SUF.length]; nm = nm.charAt(0).toUpperCase() + nm.slice(1); if (si > 30) { nm = nm + i; break; } }
    used.add(nm);
    BOSS_FIRST150.push(nm);
    const T1 = ['the Shatterer', 'Devourer of Dawn', 'the Last Shadow', 'Breaker of Chains', 'Eater of Stars', 'the Grave King', 'Mother of Ruin', 'Bane of Heroes', 'the Hollow Crown', 'Wrath of the Deep', 'the Endless Winter', 'Singer of Doom', 'Lord of Cinders', 'Queen of Teeth', 'the Ember Crown', 'Herald of Ashes', 'the Pale Rider', 'Voice of the Void', 'the Corpse Emperor', 'Bringer of Rust', 'the Howling Deep', 'Sister of Thorns', 'the Glass Tyrant', 'Keeper of Teeth', 'Warden of the Deep', 'the Mirror Fiend', 'Bane of Kings', 'Mother of Graves', 'the Ashen Bride', 'Devourer of Names', 'Queen of Embers', 'Wrath Incarnate', 'the Sea-Eater', 'the Tide Tyrant', 'Breaker of Bells', 'the Frost Widow', 'King of Cinders', 'the Storm Bride', 'Eater of Moons', 'the Iron Saint'];
    const T2 = ['of the Deep', 'of Ashes', 'of Stars', 'of Teeth', 'of the Void', 'of Embers', 'of Graves', 'of Dawn', 'of Rust', 'of Thorns', 'of Mirrors', 'of Bells', 'of the Tide', 'of Winter', 'of Crows', 'of Chains', 'of the Hollow', 'of Screams'];
    const ti = Math.floor(hash2(i % 13, Math.floor(i / 13), 424242) * 1000);
    BOSS_TITLE150.push(T1[(i * 3) % T1.length] + ' ' + T2[(ti + i) % T2.length]);
  }
})();
const BOSS_CYCLE_WORDS = ['Ascended', 'Eternal', 'Ancient', 'Undying', 'Godlike', 'Infinite'];
const BOSS_ROSTER = [];
for (let i = 0; i < 150; i++) {
  const hue = (i * 137 + 20) % 360;
  BOSS_ROSTER.push({
    name: BOSS_FIRST150[i],
    title: BOSS_TITLE150[(i * 7) % 150],
    sprIdx: i % 4,
    pal: { B: hslHex(hue, 55, 42), D: hslHex(hue, 60, 24), L: hslHex(hue, 75, 68), A: '#ffd94d', E: '#ffd94d', W: '#ffffff' },
    hpMul: 0.85 + ((i * 37) % 10) * 0.05,
    dmgMul: 0.9 + ((i * 29) % 8) * 0.05,
    spdMul: 0.9 + ((i * 13) % 5) * 0.08,
  });
}
function bossRosterFor(n) {
  const idx = (n - 1) % 150;
  const cycle = Math.floor((n - 1) / 150);
  const r = BOSS_ROSTER[idx];
  return { idx: idx, cycle: cycle, name: r.name, title: r.title, sprIdx: r.sprIdx, pal: r.pal, hpMul: r.hpMul, dmgMul: r.dmgMul, spdMul: r.spdMul, grand: (n % 10 === 0) };
}
function bossNameFor(n) {
  const r = bossRosterFor(n);
  const cw = r.cycle === 0 ? '' : (BOSS_CYCLE_WORDS[(r.cycle - 1) % BOSS_CYCLE_WORDS.length] + ' ');
  return cw + r.name + ' ' + r.title;
}

/* ---------------- scaling formulas ---------------- */
const CHUNK = 360, REGION = 1440, DIST_SCALE = 12, DEPTH_DIST = 1800;
function levelScale(lvl) {
  const l = Math.max(0, lvl - 1);
  const ng = (typeof S !== 'undefined' && S && S.ngPlus) || 0;
  return (1 + l * 0.62 + Math.pow(l, 1.55) * 0.045) * (1 + ng * 0.5);
}
function xpNextFor(level) { return Math.round(35 * Math.pow(level, 1.32) + 20); }
function depthAt(x, y) { return Math.floor(Math.sqrt(x * x + y * y) / DEPTH_DIST) + 1; }
function worldAt(x, y) { return Math.floor((depthAt(x, y) - 1) / 4) + 1; }
function metersAt(x, y) { return Math.floor(Math.sqrt(x * x + y * y) / DIST_SCALE); }
function oreCapTier(depth) { return clamp(2 + Math.floor(depth / 2), 2, 10); }
function crystalTier(depth, rng) { return clamp(4 + Math.floor(depth / 3) + Math.floor(rng() * 3), 4, 10); }
function highestTierAtDepth(depth) { return clamp(1 + Math.floor((depth - 1) / 2) + (depth >= 3 ? 1 : 0), 1, 10); }

/* ---------------- state ---------------- */
const SAVE_KEY = 'infiniteRealmSaveV1';
const LEGACY_SAVE_KEY = 'infiniteRealmSaveV1';
const WORLDS_KEY = 'infiniteRealmWorldsV1';
