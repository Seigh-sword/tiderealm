/* ---------------- custom sprite pack (.trpack) ----------------
   All static pixel-art maps ship in ONE binary file: src/assets/sprites.trpack
   Format "TRLPACK1": magic, global RGB palette, index (name -> blob),
   per-sprite RLE pixel runs + local palettes (so runtime palette swaps
   still work). Decoded into PixelSprites.DEFS before boot (main.js waits
   for the trpack-ready event, with a timeout fallback).
   Rebuild the pack with src/tools/pack-sprites.js */
window.__trPack = { ready: false, err: null, defs: null, bytes: 0 };
function trDecodePack(buf) {
  const dv = new DataView(buf);
  const bytes = new Uint8Array(buf);
  let magic = '';
  for (let i = 0; i < 8; i++) magic += String.fromCharCode(bytes[i]);
  if (magic !== 'TRLPACK1') throw new Error('bad pack magic');
  let p = 8;
  const palCount = dv.getUint32(p, true); p += 4;
  const palette = [];
  for (let i = 0; i < palCount; i++) {
    palette.push('#' + [bytes[p], bytes[p + 1], bytes[p + 2]].map(function (v) { return v.toString(16).padStart(2, '0'); }).join(''));
    p += 3;
  }
  const spriteCount = dv.getUint32(p, true); p += 4;
  const index = [];
  for (let i = 0; i < spriteCount; i++) {
    const nl = bytes[p]; p++;
    let name = '';
    for (let j = 0; j < nl; j++) name += String.fromCharCode(bytes[p++]);
    const off = dv.getUint32(p, true); p += 4;
    const len = dv.getUint32(p, true); p += 4;
    index.push({ name: name, off: off, len: len });
  }
  const defs = {};
  for (const s of index) {
    let q = s.off;
    const charCount = bytes[q]; q++;
    const chars = [];
    for (let i = 0; i < charCount; i++) chars.push(String.fromCharCode(bytes[q++]));
    const pal = {};
    for (let i = 0; i < charCount; i++) {
      const gi = dv.getUint16(q, true); q += 2;
      pal[chars[i]] = (gi === 0xFFFF) ? null : palette[gi];
    }
    const w = dv.getUint16(q, true); q += 2;
    const h = dv.getUint16(q, true); q += 2;
    const runs = dv.getUint16(q, true); q += 2;
    const grid = new Array(w * h);
    let gi2 = 0;
    for (let r = 0; r < runs; r++) {
      const cnt = dv.getUint16(q, true); q += 2;
      const ch = chars[bytes[q++]];
      for (let k = 0; k < cnt; k++) grid[gi2++] = ch;
    }
    const rows = [];
    for (let y = 0; y < h; y++) rows.push(grid.slice(y * w, (y + 1) * w).join(''));
    const cleanPal = {};
    for (const c in pal) if (pal[c]) cleanPal[c] = pal[c];
    defs[s.name] = { pal: cleanPal, rows: rows };
  }
  return defs;
}
(function () {
  const fail = function (e) {
    window.__trPack.err = String((e && e.message) || e);
    window.dispatchEvent(new CustomEvent('trpack-fail'));
  };
  try {
    fetch('src/assets/sprites.trpack').then(function (r) {
      if (!r.ok) throw new Error('sprites.trpack HTTP ' + r.status);
      return r.arrayBuffer();
    }).then(function (buf) {
      window.__trPack.bytes = buf.byteLength;
      const defs = trDecodePack(buf);
      window.__trPack.defs = defs;
      window.__trPack.ready = true;
      if (window.PixelSprites && window.PixelSprites.DEFS) Object.assign(window.PixelSprites.DEFS, defs);
      window.dispatchEvent(new CustomEvent('trpack-ready'));
    }).catch(fail);
  } catch (e) { fail(e); }
})();
