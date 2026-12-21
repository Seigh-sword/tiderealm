/* ============================================================
   PIXEL SPRITES — all artwork is procedural pixel maps.
   Each sprite is a grid of characters mapped to palette colors,
   rendered to an offscreen canvas at 1px per cell, then drawn
   scaled up with image-smoothing off = chunky pixel art.
   Portable to React Native: the maps below are plain data.
   ============================================================ */
(function () {
  'use strict';

  function makeCanvas(w, h) { const c = document.createElement('canvas'); c.width = w; c.height = h; return c; }

  function renderMap(rows, pal) {
    const h = rows.length;
    const w = Math.max.apply(null, rows.map(function (r) { return r.length; }));
    const c = makeCanvas(w, h);
    const g = c.getContext('2d');
    rows.forEach(function (row, y) {
      for (let x = 0; x < row.length; x++) {
        const col = pal[row[x]];
        if (col) { g.fillStyle = col; g.fillRect(x, y, 1, 1); }
      }
    });
    return c;
  }

  const EYE = '#1d2126', WHITE = '#ffffff';
  const DEFS = {}; // artwork lives in the custom binary pack src/assets/sprites.trpack, decoded by src/game/assetpack.js before boot

  /* per-tier gem colors [main, dark, light] — wood/stone handled by log/rock sprites */
  const TIER_COLORS = [
    ['#57a85e', '#2c6e35', '#b7e8b0'], // wood (unused)
    ['#9aa3ad', '#5f6873', '#eef2f6'], // stone
    ['#e07b39', '#9a4a15', '#ffb27a'], // copper
    ['#cfd6dd', '#8a97a8', '#ffffff'], // iron
    ['#f2c531', '#b97e14', '#ffe9a8'], // gold
    ['#3fd2e6', '#1f7d8f', '#c9f5ff'], // crystal
    ['#5b8def', '#2b4fa3', '#a8c8ff'], // mythril
    ['#f08a2e', '#9a4a12', '#ffb27a'], // dragonite
    ['#a06ee8', '#5f3aa8', '#c9a8ff'], // voidstone
    ['#ffd94d', '#d9a41f', '#fff3c4'], // starsteel
    ['#ffffff', '#3fd2e6', '#ffe9f5'], // infinity
  ];

  /* enemy name -> pixel sprite + palette */
  function E(s, body, dark, light, acc, scale) { return { s: s, pal: { B: body, D: dark, L: light, A: acc, E: EYE, W: WHITE }, scale: scale || 1 }; }
  const ENEMY_SPRITES = {
    'Wolf': E('quad', '#8d7b64', '#5d4f3d', '#b7a68b', '#2b2620'),
    'Boar': E('quad', '#6e4f35', '#453222', '#96795a', '#e8dcc3'),
    'Slime': E('blob', '#58b368', '#2f7d43', '#9fe8ae', '#14532d'),
    'Bear': E('quad', '#7a5636', '#4c3520', '#a37c52', '#3a2a1a', 1.25),
    'Fox': E('quad', '#e07b39', '#a64f1d', '#ffb27a', '#5b3312'),
    'Widow': E('bug', '#2e2430', '#171119', '#57455f', '#e23b3b'),
    'Scorpion': E('bug', '#d99a2b', '#9a6a15', '#f2c56b', '#7c4a12'),
    'Sand Viper': E('serpent', '#cbb83f', '#8f7f22', '#eee08a', '#7c2d12'),
    'Beetle': E('bug', '#2f6f6a', '#1b4442', '#5da89f', '#d9f2ec'),
    'Polar Bear': E('quad', '#eef3f7', '#b9c7d4', '#ffffff', '#33505f', 1.25),
    'Frost Seal': E('blob', '#bfe3ea', '#7fb3c4', '#ffffff', '#2b6b7d'),
    'Tundra Wolf': E('quad', '#dfe7ee', '#9fb0c0', '#ffffff', '#41586b'),
    'Bog Toad': E('blob', '#7da85a', '#4c6b34', '#b7d68f', '#5b3a16', 1.15),
    'Blood Swarm': E('flyer', '#c23b4e', '#7d1f31', '#f08a9a', '#410d18', 0.8),
    'Swamp Gator': E('quad', '#5d7d4a', '#3a522c', '#8fae76', '#24351a', 1.2),
    'Jungle Ape': E('humanoid', '#8a5a35', '#5b3a20', '#b3805a', '#3a2413'),
    'Panther': E('quad', '#3a3348', '#211c2e', '#5d5475', '#e8e2ff'),
    'Venom Parrot': E('flyer', '#5db85d', '#2f7d3a', '#a5e8a5', '#e23b3b'),
    'Imp': E('humanoid', '#e0653a', '#9c3d1c', '#ffb27a', '#ffd94d'),
    'Magma Lizard': E('serpent', '#d95f2e', '#8f3413', '#ff9a5c', '#ffd94d'),
    'Fire Elemental': E('blob', '#f2762e', '#b33a12', '#ffc46b', '#ffe9a8'),
    'Crystalimp': E('humanoid', '#9a6ee8', '#5f3aa8', '#c9a8ff', '#67e8f9'),
    'Bone Horror': E('humanoid', '#e8e4d8', '#a89f8a', '#ffffff', '#3a362c'),
    'Zombie': E('humanoid', '#6f9a52', '#3f6128', '#a8d88a', '#20301a', 1.05),
    'Skeleton': E('humanoid', '#e8e8e0', '#a8a898', '#ffffff', '#4a4a42'),
    'Echo Bat': E('flyer', '#6b5ca8', '#40336e', '#9a8ad4', '#ffd0da'),
    'Void Stalker': E('humanoid', '#4a4468', '#2a2440', '#7d76a8', '#a3e635'),
    'Wraith': E('ghost', '#cfe8f2', '#8ab6c9', '#ffffff', '#1d4b5f'),
    'Void Wisp': E('ghost', '#9a6ee8', '#5f3aa8', '#c9a8ff', '#ffe9a8'),
    'Sky Hawk': E('flyer', '#a8875e', '#6e5638', '#d9c39a', '#2b2118'),
    'Wyrmling': E('dragon', '#4fae8a', '#2c6e54', '#8fd4b5', '#ffd94d'),
    'Storm Pixie': E('flyer', '#7ad7e8', '#3f9db8', '#c9f5ff', '#ffd94d', 0.8),
    'Dune Hound': E('quad', '#c9a86a', '#8f6d3a', '#ecd3a0', '#5b3a16'),
    'Glowbat': E('flyer', '#3a7d8f', '#1f4c5f', '#7ad7e8', '#d9ffb0', 0.9),
    'Mire Leech': E('serpent', '#5da85a', '#2f6e2e', '#9fe8ae', '#7d1f31'),
    'Ash Hound': E('quad', '#4a4a52', '#26262e', '#7d7d8a', '#e23b2e'),
    'Rime Fox': E('quad', '#bfe3ea', '#6fa8bc', '#ffffff', '#2b6b7d'),
    'Thornback': E('quad', '#6e8a4a', '#3d5226', '#a8c47a', '#8a5a33'),
    'Cave Crawler': E('bug', '#8a6a4a', '#4c3520', '#b59a6b', '#ffd94d'),
    'Sandblast Beetle': E('bug', '#e0a83a', '#9a6a15', '#f2d98a', '#7c4a12'),
    'Frost Wisp': E('ghost', '#bfe3ea', '#6fa8bc', '#ffffff', '#2b6b7d'),
    'Cinder Imp': E('humanoid', '#f2762e', '#9c3d1c', '#ffc46b', '#ffd94d'),
    'Reef Snapper': E('serpent', '#2fb8a8', '#177a6e', '#8ae8d8', '#ffd94d'),
    'Moss Golem': E('humanoid', '#6e8a5f', '#3d5226', '#a8c47a', '#b3814d'),
    'Night Panther': E('quad', '#241f33', '#120e1d', '#4a4468', '#ffd94d'),
    'Storm Roc': E('flyer', '#8a97a8', '#4a5568', '#d7dee8', '#f2b234', 1.3),
    'Bog Horror': E('humanoid', '#4a6e3a', '#2c4420', '#7da85a', '#c9f5ff'),
    'Sun Scorpion': E('bug', '#e07b39', '#8f3d12', '#ffb27a', '#ffd94d'),
    'Ice Golem': E('humanoid', '#bfe3ea', '#6fa8bc', '#ffffff', '#8ad7e8'),
    'Void Hound': E('quad', '#4a4468', '#241f38', '#7d76a8', '#a3e635'),
    'Crystal Crawler': E('bug', '#7ad7e8', '#2b7d8f', '#c9f5ff', '#ffffff'),
    'Palm Serpent': E('serpent', '#57b368', '#2c6e35', '#9fe8ae', '#e23b3b'),
    'Burrow Mole': E('quad', '#8a6a4a', '#4c3520', '#b59a6b', '#f28aa0', 0.8),
    'Vampire Bat': E('flyer', '#2b2430', '#120e18', '#57455f', '#e23b3b'),
    'Sludge Blob': E('blob', '#6e8a3a', '#3d5226', '#a8c47a', '#2c4420'),
    'Sky Serpent': E('serpent', '#7ad7e8', '#2b7d8f', '#c9f5ff', '#ffd94d'),
  };

  const PASSIVE_SPRITES = {
    sheep: E('quad', '#eef2f6', '#b9c7d4', '#ffffff', '#5f6873'),
    cow: E('quad', '#a8764a', '#6e4520', '#e8d5b8', '#f28aa0'),
    chicken: E('flyer', '#f4f1e6', '#c9c2b2', '#ffffff', '#e23b3b', 0.65),
    horse: E('quad', '#9a6a45', '#5f3d20', '#c48a5a', '#2b2118', 1.25),
    camel: E('quad', '#d9b06b', '#a97c3d', '#f2d9a8', '#8a5a33', 1.25),
    penguin: E('flyer', '#2b3440', '#171e28', '#ffffff', '#f2762e', 0.8),
    toad: E('blob', '#7da85a', '#4c6b34', '#b7d68f', '#5b3a16', 0.8),
    pig: E('quad', '#f2a0b5', '#c96e87', '#ffd0dd', '#a34a63', 0.85),
    rabbit: E('quad', '#b8b0a4', '#7d7568', '#e8e2d4', '#e23b5a', 0.6),
    duck: E('flyer', '#f4f1e6', '#c9c2b2', '#ffffff', '#f2b234', 0.7),
    goat: E('quad', '#e8e0cc', '#a89a7d', '#fff6e0', '#5f4a2b', 0.9),
    deer: E('quad', '#a8764a', '#6e4520', '#d9b06b', '#ffffff', 1.05),
    turtle: E('blob', '#5da85a', '#2f6e35', '#9fe8ae', '#8a6a4a', 0.85),
    llama: E('quad', '#f0e8da', '#c0b096', '#ffffff', '#8a5a33', 1.15),
    donkey: E('quad', '#8a8a94', '#55555f', '#c0c0c8', '#2b2118', 1.1),
  };

  const BOSS_SPRITES = [
    { s: 'demon', pal: { B: '#c23b3b', D: '#6e1a1a', L: '#f07a5f', A: '#ffd94d', E: '#ffd94d', W: WHITE } },
    { s: 'dragon', pal: { B: '#3f9db8', D: '#1f5f73', L: '#8ad7e8', A: '#ffd94d', E: EYE, W: WHITE } },
    { s: 'skullKing', pal: { B: '#e8e4d8', D: '#8f8875', L: '#ffffff', A: '#e23b3b', E: '#e23b3b', W: WHITE } },
    { s: 'robot', pal: { B: '#8a97a8', D: '#4a5568', L: '#c7d2e0', A: '#3fd2e6', E: '#3fd2e6', W: WHITE } },
  ];

  const TREE_BY_BIOME = {
    plains: { s: 'pine' },
    forest: { s: 'round' },
    desert: { s: 'cactus' },
    snow: { s: 'pine', pal: { B: '#6e4f35', D: '#3d7285', M: '#5f9db0', L: '#ffffff' } },
    swamp: { s: 'palm' },
    jungle: { s: 'palm' },
    volcano: { s: 'dead' },
    crystal: { s: 'crystalTree' },
    void: { s: 'dead', pal: { B: '#4a3f6e', D: '#2c2547', L: '#8a76c9' } },
    sky: { s: 'round', pal: { B: '#7a9a5a', D: '#4a7d5f', M: '#bfe8d8', L: '#ffffff' } },
  };

  /* ---------- cache + API ---------- */
  const cache = {};
  function cacheKey(name, pal) {
    if (!pal) return name;
    const parts = [];
    for (const k in pal) parts.push(k + pal[k]);
    return name + '|' + parts.join(',');
  }
  function get(name, pal) {
    const def = DEFS[name];
    if (!def) return null;
    const key = cacheKey(name, pal);
    if (cache[key]) return cache[key];
    const merged = Object.assign({}, def.pal, pal || {});
    const c = renderMap(def.rows, merged);
    cache[key] = c;
    return c;
  }
  const urlCache = {};
  function url(name, pal) {
    const key = cacheKey(name, pal);
    if (!urlCache[key]) { const c = get(name, pal); if (c) urlCache[key] = c.toDataURL(); }
    return urlCache[key] || '';
  }
  function draw(g, name, cx, cy, w, h, pal, flip) {
    const c = get(name, pal);
    if (!c) return;
    g.save();
    g.imageSmoothingEnabled = false;
    if (flip) { g.translate(cx, cy); g.scale(-1, 1); g.drawImage(c, -w / 2, -h / 2, w, h); }
    else g.drawImage(c, cx - w / 2, cy - h / 2, w, h);
    g.restore();
  }
  function pxIcon(name, pal) {
    return '<img class="pxi" src="' + url(name, pal) + '" alt="">';
  }
  function fillStaticIcons() {
    document.querySelectorAll('[data-icon]').forEach(function (el) {
      const n = el.getAttribute('data-icon');
      el.style.backgroundImage = 'url(' + url(n) + ')';
    });
  }
  function setBtnIcon(btnId, name) {
    const btn = document.getElementById(btnId);
    if (!btn) return;
    const sp = btn.querySelector('[data-icon]') || btn;
    sp.style.backgroundImage = 'url(' + url(name) + ')';
  }

  /* emoji tokens (kept in game data strings) -> pixel sprite icons at render time */
  const EMOJI_ICONS = {
    '🪙': 'coin', '🧪': 'potion', '🍎': 'apple', '⚔️': 'sword', '⚔': 'sword',
    '⛏️': 'pick', '⛏': 'pick', '🛡️': 'shield', '🥾': 'boots', '📿': 'amulet',
    '🌲': 'log', '🪨': 'rock', '📜': 'scroll', '👹': 'skull', '👑': 'crown',
    '⭐': 'star', '💪': 'sword', '❤️': 'heart', '💨': 'wind', '🏕️': 'tent',
    '🔥': 'fire1', '💎': 'gemTier5', '🟠': 'gemTier2', '🔩': 'gemTier3',
    '🟡': 'gemTier4', '🔷': 'gemTier6', '🔶': 'gemTier7', '🔮': 'gemTier8',
    '♾️': 'gemTier10', '✅': 'check', '⬆️': 'arrowUp', '🏆': 'crown',
    '🛒': 'coin', '⚗️': 'potion', '💤': 'star', '🎁': 'check', '🧶': 'cloth', '🥩': 'meat', '🐟': 'fish', '🌱': 'seed', '🥛': 'potion',
  };
  function gemPalForTier(t) { const c = TIER_COLORS[t]; return { C: c[0], c: c[1], W: c[2] }; }
  function iconizeHTML(html) {
    let out = html;
    for (const tok in EMOJI_ICONS) {
      const name = EMOJI_ICONS[tok];
      let rep;
      if (name.indexOf('gemTier') === 0) {
        const t = parseInt(name.slice(7), 10);
        rep = pxIcon('gem', gemPalForTier(t));
      } else {
        rep = pxIcon(name);
      }
      out = out.split(tok).join(rep);
    }
    return stripEmoji(out);
  }
  function stripEmoji(s) {
    if (s == null) return s;
    return ('' + s)
      .replace(/[\u{1F000}-\u{1FAFF}\u{2600}-\u{27BF}\u{2300}-\u{23FF}\u{2B00}-\u{2BFF}\uFE0F]/gu, '')
      .replace(/\s+/g, ' ')
      .trim();
  }

  window.PixelSprites = {
    get: get, url: url, draw: draw, pxIcon: pxIcon,
    fillStaticIcons: fillStaticIcons, setBtnIcon: setBtnIcon,
    iconizeHTML: iconizeHTML, stripEmoji: stripEmoji,
    ENEMY_SPRITES: ENEMY_SPRITES, BOSS_SPRITES: BOSS_SPRITES,
    TREE_BY_BIOME: TREE_BY_BIOME, PASSIVE_SPRITES: PASSIVE_SPRITES, TIER_COLORS: TIER_COLORS,
    gemPalForTier: gemPalForTier, DEFS: DEFS,
  };
})();
