// TIDEREALMS sprite packer — rebuilds src/assets/sprites.trpack (custom
// "TRLPACK1" binary) from src/tools/sprites-defs.json.
// Run it in the browser worker (execute_js) or any JS runtime with fs:
//   await fs.writeFile('src/assets/sprites.trpack', packSprites(DEFS))
// The runtime loader is src/game/assetpack.js (trDecodePack mirrors this layout):
//   magic 'TRLPACK1' | u32 paletteCount | RGB triples |
//   u32 spriteCount | index{nameLen,name,offset,len} | RLE blobs
//   blob: u8 charCount | chars | u16le global palette idx per char (0xFFFF='.')
//         u16le w | u16le h | u16le runCount | runs (u16le count + u8 charIdx)
function packSprites(DEFS) {
  const names = Object.keys(DEFS);
  const palMap = new Map();
  for (const n of names) for (const c in DEFS[n].pal) {
    const hex = DEFS[n].pal[c];
    if (!palMap.has(hex)) palMap.set(hex, palMap.size);
  }
  const palette = [...palMap.keys()];
  const hexToRgb = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];
  const blobs = [];
  for (const name of names) {
    const def = DEFS[name];
    const chars = ['.'];
    const charIdx = { '.': 0 };
    for (const c of Object.keys(def.pal)) { charIdx[c] = chars.length; chars.push(c); }
    const w = Math.max.apply(null, def.rows.map(r => r.length));
    const h = def.rows.length;
    const grid = new Array(w * h);
    for (let y = 0; y < h; y++) {
      const row = def.rows[y];
      for (let x = 0; x < w; x++) {
        const ch = row[x];
        grid[y * w + x] = (ch && def.pal[ch]) ? charIdx[ch] : 0; // unknown chars render transparent
      }
    }
    const runs = [];
    for (let i = 0; i < grid.length;) {
      let j = i + 1;
      while (j < grid.length && grid[j] === grid[i] && j - i < 65535) j++;
      runs.push([j - i, grid[i]]);
      i = j;
    }
    const bytes = [];
    bytes.push(chars.length);
    for (const c of chars) bytes.push(c.charCodeAt(0));
    for (const c of chars) {
      const gi = c === '.' ? 0xFFFF : palMap.get(def.pal[c]);
      bytes.push(gi & 255, (gi >> 8) & 255);
    }
    const u16 = v => bytes.push(v & 255, (v >> 8) & 255);
    u16(w); u16(h); u16(runs.length);
    for (const [cnt, ci] of runs) { u16(cnt); bytes.push(ci); }
    blobs.push(new Uint8Array(bytes));
  }
  const headerSize = 8 + 4 + palette.length * 3 + 4 + names.reduce((s, n) => s + 1 + n.length + 8, 0);
  const total = headerSize + blobs.reduce((s, b) => s + b.length, 0);
  const out = new Uint8Array(total);
  const dv = new DataView(out.buffer);
  let p = 0;
  for (const ch of 'TRLPACK1') out[p++] = ch.charCodeAt(0);
  dv.setUint32(p, palette.length, true); p += 4;
  for (const hex of palette) { const [r, g, b] = hexToRgb(hex); out[p++] = r; out[p++] = g; out[p++] = b; }
  dv.setUint32(p, names.length, true); p += 4;
  let off = headerSize;
  names.forEach((n, i) => {
    out[p++] = n.length;
    for (const ch of n) out[p++] = ch.charCodeAt(0);
    dv.setUint32(p, off, true); p += 4;
    dv.setUint32(p, blobs[i].length, true); p += 4;
    off += blobs[i].length;
  });
  for (const b of blobs) { out.set(b, p); p += b.length; }
  return out;
}
// Browser-worker usage (no Node):
//   const DEFS = JSON.parse(await fs.readTextFile('src/tools/sprites-defs.json'));
//   await fs.writeFile('src/assets/sprites.trpack', packSprites(DEFS));
