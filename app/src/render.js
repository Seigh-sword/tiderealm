/* ---------------- rendering ---------------- */
function daylight() {
  // dayTime 0..1; sun peaks at 0.5... we started at 0.32 (morning)
  return 0.5 + 0.5 * Math.sin((S.dayTime - 0.25) * Math.PI * 2);
}
function clockInfo() {
  // dayTime 0 = 00:00 midnight, 0.25 = 06:00 dawn, 0.5 = 12:00 noon, 0.75 = 18:00 dusk
  const t = (((S.dayTime || 0) % 1) + 1) % 1;
  const hrs = t * 24, hh = Math.floor(hrs), mm = Math.floor((hrs - hh) * 60);
  const phase = (hh >= 5 && hh < 8) ? 'DAWN' : (hh >= 8 && hh < 12) ? 'MORNING' : (hh >= 12 && hh < 17) ? 'AFTERNOON' : (hh >= 17 && hh < 20) ? 'EVENING' : 'NIGHT';
  return { hh, mm, phase, text: String(hh).padStart(2, '0') + ':' + String(mm).padStart(2, '0') };
}

function hexBlend(hex, tint, f) {
  const n = parseInt(hex.slice(1), 16);
  let r = (n >> 16) & 255, g = (n >> 8) & 255, b = n & 255;
  const t = parseInt(tint.slice(1), 16);
  r = Math.round(r + (((t >> 16) & 255) - r) * f);
  g = Math.round(g + (((t >> 8) & 255) - g) * f);
  b = Math.round(b + ((t & 255) - b) * f);
  return 'rgb(' + r + ',' + g + ',' + b + ')';
}
function seasonIdx() { return Math.floor(((S.dayCount || 1) - 1) / 5) % 4; }
function seasonTint() {
  const idx = seasonIdx();
  if (idx === 0) return { col: '#ffffff', f: 0 };
  if (idx === 1) return { col: '#ffb347', f: 0.10 };
  if (idx === 2) return { col: '#c26a2e', f: 0.20 };
  return { col: '#cfe4ff', f: 0.24 };
}
function drawGround() {
  const tile = 72;
  const sTint = seasonTint();
  const tintCache = {};
  const tintCol = function (c) { if (!tintCache[c]) tintCache[c] = sTint.f ? hexBlend(c, sTint.col, sTint.f) : c; return tintCache[c]; };
  const x0 = Math.floor((RT.camX - W / 2) / tile), x1 = Math.floor((RT.camX + W / 2) / tile);
  const y0 = Math.floor((RT.camY - H / 2) / tile), y1 = Math.floor((RT.camY + H / 2) / tile);
  for (let ty = y0; ty <= y1; ty++) {
    for (let tx = x0; tx <= x1; tx++) {
      const wx = tx * tile, wy = ty * tile;
      const cxw = wx + tile / 2, cyw = wy + tile / 2;
      const b = biomeAtTile(cxw, cyw);
      const alt = (Math.floor(hash2(tx, ty, 31) * 2) + ((tx + ty) & 1)) % 2 === 0;
      const px = wx - RT.camX + W / 2, py = wy - RT.camY + H / 2;
      // Is this tile straddling a biome border? (warped region differs at a corner)
      const ck = regionKeyAt(cxw, cyw);
      const isBorder = regionKeyAt(wx + 6, wy + 6) !== ck || regionKeyAt(wx + tile - 6, wy + 6) !== ck || regionKeyAt(wx + 6, wy + tile - 6) !== ck || regionKeyAt(wx + tile - 6, wy + tile - 6) !== ck || regionKeyAt(wx - 40, cyw) !== ck || regionKeyAt(wx + tile + 40, cyw) !== ck || regionKeyAt(cxw, wy - 40) !== ck || regionKeyAt(cxw, wy + tile + 40) !== ck;
      if (isBorder) {
        // TRANSITION TILE: paint 12px cells from the biome under each cell, so pixels of the
        // next land jitter and lean into this one (and vice versa) instead of a hard line.
        const cell = 12, cells = tile / cell;
        for (let gy = 0; gy < cells; gy++) {
          for (let gx = 0; gx < cells; gx++) {
            // jitter the sample point so both lands' pixels mix along the seam (leaning dither)
            const jx = (hash2(tx * 6 + gx, ty * 6 + gy, 909) - 0.5) * 52;
            const jy = (hash2(tx * 6 + gx, ty * 6 + gy, 919) - 0.5) * 52;
            const cb = biomeAtTile(wx + gx * cell + cell / 2 + jx, wy + gy * cell + cell / 2 + jy);
            ctx.fillStyle = tintCol(cb.ground);
            ctx.fillRect(px + gx * cell, py + gy * cell, cell + 1, cell + 1);
            const sh = hash2(tx * 6 + gx, ty * 6 + gy, 808);
            if (sh > 0.7) { // stray leaning pixels of the incoming land
              ctx.fillStyle = tintCol(cb.ground2);
              ctx.fillRect(px + gx * cell + sh * 8, py + gy * cell + (sh * 41) % 9, 3, 3);
            }
            if (cb.water && sh > 0.55) { ctx.fillStyle = 'rgba(255,255,255,0.5)'; ctx.fillRect(px + gx * cell + 3, py + gy * cell + 5, 6, 2); }
            if (cb.id !== b.id && sh > 0.45 && sh <= 0.7) { // and pixels of THIS land leaning back
              ctx.fillStyle = tintCol(b.ground2);
              ctx.fillRect(px + gx * cell + (sh * 29) % 9, py + gy * cell + sh * 8, 3, 3);
            }
          }
        }
      } else {
        ctx.fillStyle = tintCol(b.ground);
        ctx.fillRect(px, py, tile + 1, tile + 1);
        if (alt) { ctx.fillStyle = 'rgba(255,255,255,0.05)'; ctx.fillRect(px, py, tile + 1, tile + 1); }
        // variegated patch of the second ground tone so tiles are never flat color
        const ph1 = hash2(tx, ty, 111), ph2 = hash2(tx, ty, 222), ph3 = hash2(tx, ty, 333), ph4 = hash2(tx, ty, 444);
        ctx.fillStyle = tintCol(b.ground2);
        ctx.globalAlpha = 0.4;
        ctx.fillRect(px + ph1 * 40, py + ph2 * 40, 20 + ph3 * 22, 13 + ph4 * 17);
        ctx.globalAlpha = 1;
        // micro speckles: pebbles, blades, sparkles (deterministic per tile; skipped on LOW quality)
        const speckN = qualityLevel() === 'low' ? 1 : 5;
        for (let k = 0; k < speckN; k++) {
          const mh = hash2(tx, ty, 600 + k * 17);
          ctx.fillStyle = (k % 2) ? 'rgba(0,0,0,0.20)' : 'rgba(255,255,255,0.13)';
          ctx.fillRect(px + mh * (tile - 4), py + hash2(tx, ty, 700 + k * 23) * (tile - 4), 3, 3);
        }
        if (b.decor === 'grass' || b.decor === 'leaf' || b.decor === 'bloom') {
          ctx.fillStyle = 'rgba(20,60,20,0.55)';
          for (let k = 0; k < 3; k++) {
            const bx2 = px + hash2(tx, ty, 800 + k * 31) * (tile - 8), by2 = py + hash2(tx, ty, 900 + k * 37) * (tile - 8);
            ctx.fillRect(bx2, by2 - 4, 2, 5);
            ctx.fillRect(bx2 + 3, by2 - 6, 2, 7);
            ctx.fillRect(bx2 + 6, by2 - 3, 2, 4);
          }
        }
      }

      // BEACHES: dry land hugging the waterline becomes sand, whatever biome it is (snow/ice/lava/void shores stay as they are)
      if (!b.water && b.decor !== 'snow' && b.decor !== 'ice' && b.decor !== 'lava' && b.decor !== 'void') {
        const nearWaterB = isWaterAt(wx - 26, cyw) || isWaterAt(wx + tile + 26, cyw) || isWaterAt(cxw, wy - 26) || isWaterAt(cxw, wy + tile + 26);
        if (nearWaterB) {
          // jittered shoreline: 12px cells sampled with noise, so sand fingers into the grass instead of a blocky tile edge
          const cellB = 12, cellsB = tile / cellB;
          for (let gy2 = 0; gy2 < cellsB; gy2++) for (let gx2 = 0; gx2 < cellsB; gx2++) {
            const jx = (hash2(tx * 6 + gx2, ty * 6 + gy2, 3131) - 0.5) * 34;
            const jy = (hash2(tx * 6 + gx2, ty * 6 + gy2, 3232) - 0.5) * 34;
            const sxp = wx + gx2 * cellB + cellB / 2 + jx, syp = wy + gy2 * cellB + cellB / 2 + jy;
            if (!isBeachAt(sxp, syp) && !isWaterAt(sxp, syp)) continue;
            ctx.fillStyle = hash2(tx * 6 + gx2, ty * 6 + gy2, 3434) > 0.35 ? tintCol('#ecd28c') : tintCol('#d9ba68');
            ctx.fillRect(px + gx2 * cellB, py + gy2 * cellB, cellB + 1, cellB + 1);
          }
          const sh1 = hash2(tx, ty, 777);
          ctx.fillStyle = sh1 > 0.6 ? '#ffffff' : '#f2b8c6';
          ctx.fillRect(px + sh1 * (tile - 6), py + hash2(tx, ty, 888) * (tile - 6), 4, 3);
          ctx.fillStyle = 'rgba(120,90,30,0.5)';
          ctx.fillRect(px + hash2(tx, ty, 999) * (tile - 6), py + hash2(tx, ty, 1010) * (tile - 6), 3, 3);
        }
      }

      if (b.water) {
        // ANIMATED WATER TEXTURE: two wave rows scroll and bob with time, deep patches drift
        const wt = SETTINGS.reduceMotion ? 0 : RT.time;
        const ph2 = Math.floor(wt * 1.4) % 2;
        ctx.fillStyle = 'rgba(255,255,255,0.38)';
        for (let r2 = 0; r2 < 3; r2++) {
          const wy2 = py + 13 + r2 * 22 + (ph2 ? 3 : -3);
          const off2 = (hash2(tx, ty, 1234 + r2 * 7) * 30 + wt * 16 + (ph2 ? 10 : 0)) % 38;
          ctx.fillRect(px + 7 + off2, wy2, 18, 3);
          ctx.fillRect(px + 42 + off2, wy2 + 7, 13, 3);
        }
        ctx.fillStyle = 'rgba(8,32,72,0.35)';
        const dOff = (wt * 6) % 52;
        ctx.fillRect(px + ((hash2(tx, ty, 4321) * 52 + dOff) % 60) - 4, py + hash2(tx, ty, 5678) * 56, 20, 9);
        // foam where this water tile touches land
        const foamPulse = 0.4 + 0.3 * Math.sin(wt * 3 + tx * 1.3 + ty);
        ctx.fillStyle = 'rgba(255,255,255,' + foamPulse.toFixed(2) + ')';
        if (!isWaterAt(wx - 24, cyw)) ctx.fillRect(px + 2, py + 10 + (ph2 ? 3 : 0), 5, 20);
        if (!isWaterAt(wx + tile + 24, cyw)) ctx.fillRect(px + tile - 7, py + 10 + (ph2 ? 0 : 3), 5, 20);
        if (!isWaterAt(cxw, wy - 24)) ctx.fillRect(px + 10 + (ph2 ? 3 : 0), py + 2, 20, 5);
        if (!isWaterAt(cxw, wy + tile + 24)) ctx.fillRect(px + 10 + (ph2 ? 0 : 3), py + tile - 7, 20, 5);
      }
      const h1 = hash2(tx, ty, 101), h2 = hash2(tx, ty, 202), h3 = hash2(tx, ty, 303);
      const sx = px + h1 * tile, sy = py + h2 * tile;
      if (b.water) { ctx.fillStyle = 'rgba(255,255,255,0.55)'; ctx.fillRect(sx, sy, 9, 3); }
      else if (b.decor === 'grass' || b.decor === 'leaf') {
        ctx.fillStyle = 'rgba(0,0,0,0.18)';
        ctx.fillRect(sx, sy - 7, 3, 7);
        ctx.fillRect(sx + 6, sy - 5, 3, 5);
        ctx.fillRect(sx - 6, sy - 4, 3, 4);
        ctx.fillStyle = 'rgba(255,255,255,0.10)';
        ctx.fillRect(sx + 12, sy + 8, 4, 4);
      } else if (b.decor === 'sand') {
        ctx.fillStyle = 'rgba(120,90,30,0.4)';
        ctx.fillRect(sx, sy, 4, 4);
        ctx.fillRect(sx + 15, sy + 10, 3, 3);
        ctx.fillRect(sx - 9, sy + 14, 3, 3);
      } else if (b.decor === 'snow') {
        ctx.fillStyle = 'rgba(255,255,255,0.85)';
        ctx.fillRect(sx, sy, 3, 3);
        ctx.fillRect(sx + 16, sy + 12, 3, 3);
        ctx.fillRect(sx - 8, sy + 18, 2, 2);
      } else if (b.decor === 'swamp') {
        ctx.fillStyle = 'rgba(80,110,170,0.45)';
        ctx.fillRect(sx - 12, sy, 26, 5);
        ctx.fillRect(sx - 6, sy - 4, 14, 4);
        ctx.fillStyle = 'rgba(255,255,255,0.18)';
        ctx.fillRect(sx - 4, sy + 1, 8, 2);
      } else if (b.decor === 'lava') {
        // ANIMATED LAVA CRACKS: dark crust fissures with a pulsing molten core + rising bubbles
        const lt = SETTINGS.reduceMotion ? 0 : RT.time;
        const pulse = 0.5 + 0.5 * Math.sin(lt * 2.4 + h1 * 6.28 + tx * 0.7);
        ctx.fillStyle = 'rgba(255,90,20,' + (0.14 + pulse * 0.16).toFixed(2) + ')';
        ctx.fillRect(sx - 20, sy - 4, 18, 11);
        ctx.fillRect(sx + 2, sy - 6, 20, 11);
        ctx.fillStyle = 'rgba(18,10,8,0.8)';
        ctx.fillRect(sx - 18, sy - 1, 14, 5);
        ctx.fillRect(sx - 6, sy + (h2 > 0.5 ? 3 : -5), 12, 5);
        ctx.fillRect(sx + 4, sy + (h1 > 0.5 ? -3 : 4), 12, 5);
        ctx.fillRect(sx + 14, sy + (h3 > 0.5 ? 2 : -4), 10, 5);
        ctx.fillStyle = 'rgba(255,' + Math.round(85 + pulse * 80) + ',22,' + (0.45 + pulse * 0.5).toFixed(2) + ')';
        ctx.fillRect(sx - 16, sy + 1, 10, 3);
        ctx.fillRect(sx - 4, sy + (h2 > 0.5 ? 5 : -3), 8, 3);
        ctx.fillRect(sx + 6, sy + (h1 > 0.5 ? -1 : 6), 8, 3);
        ctx.fillRect(sx + 16, sy + (h3 > 0.5 ? 4 : -2), 6, 3);
        // bubble that swells and pops on a slow cycle
        const bub = (lt * 0.7 + h3 * 3) % 1;
        if (bub < 0.4) {
          const bs = 3 + bub * 14;
          ctx.fillStyle = 'rgba(255,180,60,' + (0.85 - bub).toFixed(2) + ')';
          ctx.fillRect(sx + 8 - bs / 2, sy - 8 - bs / 2, bs, bs);
        }
      } else if (b.decor === 'crystal') {
        const ct = SETTINGS.reduceMotion ? 0 : RT.time;
        const tw = 0.55 + 0.45 * Math.sin(ct * 3 + h1 * 9);
        ctx.fillStyle = h3 > 0.6 ? 'rgba(103,232,249,' + (0.45 + tw * 0.45).toFixed(2) + ')' : 'rgba(196,181,253,' + (0.35 + tw * 0.45).toFixed(2) + ')';
        ctx.fillRect(sx, sy - 7, 5, 5);
        ctx.fillRect(sx + 1, sy - 3, 3, 6);
        ctx.fillRect(sx + 11, sy + 3, 3, 3);
        if (tw > 0.85) { ctx.fillStyle = 'rgba(255,255,255,0.9)'; ctx.fillRect(sx + 1, sy - 9, 3, 3); }
      } else if (b.decor === 'void') {
        ctx.fillStyle = 'rgba(255,255,255,0.55)';
        ctx.fillRect(sx, sy, 3, 3);
        ctx.fillStyle = 'rgba(167,139,250,0.55)';
        ctx.fillRect(sx + 10, sy - 4, 3, 3);
        ctx.fillRect(sx + 7, sy - 1, 9, 3);
        ctx.fillRect(sx + 10, sy + 2, 3, 3);
      } else if (b.decor === 'cloud') {
        ctx.fillStyle = 'rgba(255,255,255,0.30)';
        ctx.fillRect(sx - 14, sy, 30, 5);
        ctx.fillRect(sx - 8, sy - 4, 18, 4);
      } else if (b.decor === 'mush') {
        ctx.fillStyle = 'rgba(103,232,249,0.8)';
        ctx.fillRect(sx, sy - 4, 4, 4);
        ctx.fillRect(sx + 12, sy + 6, 3, 3);
        ctx.fillStyle = 'rgba(184,74,138,0.8)';
        ctx.fillRect(sx - 10, sy + 8, 7, 4);
        ctx.fillRect(sx - 8, sy + 12, 3, 4);
      } else if (b.decor === 'ash') {
        // ANIMATED ASH: dark drifts + flakes forever drifting sideways with the wind
        const at = SETTINGS.reduceMotion ? 0 : RT.time;
        ctx.fillStyle = 'rgba(40,36,38,0.35)';
        ctx.fillRect(sx - 12, sy, 24, 5);
        ctx.fillRect(sx - 5, sy - 4, 10, 4);
        ctx.fillStyle = 'rgba(230,225,215,0.55)';
        for (let fk = 0; fk < 3; fk++) {
          const fx2 = sx - 16 + ((at * (7 + fk * 3) + hash2(tx, ty, 900 + fk * 31) * 44) % 44);
          const fy2 = sy - 12 + fk * 9 + Math.sin(at * 2 + fk * 2 + tx) * 2;
          ctx.fillRect(fx2, fy2, 3, 3);
        }
        // faint ember crack like distant lava under ash
        const ap = 0.5 + 0.5 * Math.sin(at * 1.6 + h2 * 8);
        if (ap > 0.75) { ctx.fillStyle = 'rgba(255,120,40,' + ((ap - 0.75) * 2).toFixed(2) + ')'; ctx.fillRect(sx - 4, sy + 2, 9, 3); }
      } else if (b.decor === 'gold') {
        ctx.fillStyle = 'rgba(255,217,77,0.9)';
        ctx.fillRect(sx, sy - 3, 4, 4);
        ctx.fillRect(sx + 13, sy + 7, 3, 3);
        ctx.fillRect(sx - 9, sy + 12, 3, 3);
      } else if (b.decor === 'ice') {
        ctx.fillStyle = 'rgba(220,245,255,0.7)';
        ctx.fillRect(sx - 12, sy, 9, 3);
        ctx.fillRect(sx - 5, sy - 3, 3, 9);
        ctx.fillRect(sx + 4, sy + 2, 9, 3);
      } else if (b.decor === 'coral') {
        ctx.fillStyle = 'rgba(240,120,150,0.75)';
        ctx.fillRect(sx, sy - 5, 4, 8);
        ctx.fillRect(sx - 4, sy - 2, 3, 5);
        ctx.fillStyle = 'rgba(240,150,60,0.75)';
        ctx.fillRect(sx + 13, sy + 4, 4, 6);
      } else if (b.decor === 'bone') {
        ctx.fillStyle = 'rgba(240,238,230,0.85)';
        ctx.fillRect(sx - 8, sy, 16, 3);
        ctx.fillRect(sx - 10, sy - 2, 4, 3);
        ctx.fillRect(sx + 6, sy - 2, 4, 3);
        ctx.fillRect(sx - 10, sy + 3, 4, 3);
        ctx.fillRect(sx + 6, sy + 3, 4, 3);
      } else if (b.decor === 'bloom') {
        ctx.fillStyle = h3 > 0.66 ? '#f28aa0' : (h3 > 0.33 ? '#ffd94d' : '#ffffff');
        ctx.fillRect(sx, sy - 2, 4, 4);
        ctx.fillRect(sx + 13, sy + 7, 4, 4);
        ctx.fillStyle = '#57a85e';
        ctx.fillRect(sx + 1, sy + 2, 2, 5);
        ctx.fillRect(sx + 14, sy + 11, 2, 4);
      } else if (b.decor === 'rust') {
        ctx.fillStyle = 'rgba(160,80,35,0.5)';
        ctx.fillRect(sx - 11, sy, 22, 6);
        ctx.fillRect(sx - 4, sy - 4, 9, 4);
      } else if (b.decor === 'shadow') {
        ctx.fillStyle = 'rgba(10,6,24,0.45)';
        ctx.fillRect(sx - 12, sy, 24, 6);
        ctx.fillRect(sx - 6, sy - 5, 12, 5);
      }
    }
  }
}

function toScreen(x, y) { return [x - RT.camX + W / 2, y - RT.camY + H / 2]; }

function drawShadow(x, y, r) {
  const p = toScreen(x, y);
  ctx.fillStyle = 'rgba(0,0,0,0.16)';
  ctx.beginPath(); ctx.ellipse(p[0], p[1] + r * 0.62, r * 1.3, r * 0.42, 0, 0, 7); ctx.fill();
  ctx.fillStyle = 'rgba(0,0,0,0.30)';
  ctx.beginPath(); ctx.ellipse(p[0], p[1] + r * 0.55, r * 0.95, r * 0.32, 0, 0, 7); ctx.fill();
}
function drawHpBarPx(sx, sy, w, frac, color) {
  ctx.fillStyle = '#05070f';
  ctx.fillRect(Math.round(sx - w / 2) - 2, Math.round(sy) - 2, w + 4, 9);
  ctx.fillStyle = '#40101c';
  ctx.fillRect(Math.round(sx - w / 2), Math.round(sy), w, 5);
  ctx.fillStyle = color;
  const fw = Math.max(0, Math.round(w * clamp(frac, 0, 1)));
  ctx.fillRect(Math.round(sx - w / 2), Math.round(sy), fw, 5);
  ctx.fillStyle = '#05070f';
  for (let gx = Math.round(sx - w / 2) + 6; gx < Math.round(sx - w / 2) + fw; gx += 7) ctx.fillRect(gx, Math.round(sy), 1, 5);
}
function pixelLabel(text, sx, sy, color, size) {
  ctx.font = (size || 10) + 'px "Press Start 2P", monospace';
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  ctx.fillStyle = '#05070f';
  ctx.fillText(text, sx + 2, sy + 2);
  ctx.fillStyle = color;
  ctx.fillText(text, sx, sy);
}


function drawNode(n) {
  if (RT.time < n.deadUntil) return;
  const p = toScreen(n.x, n.y);
  const sx = p[0], sy = p[1];
  if (sx < -80 || sx > W + 80 || sy < -80 || sy > H + 80) return;
  const isTarget = RT.target && RT.target.type === 'node' && RT.target.ref === n;
  let spr = 'rock', pal = null, wdt = 48, hgt = 34, cyOff = 0;
  if (n.kind === 'tree') {
    const bNow = biomeAt(n.x, n.y); const t = bNow.treeSprite || PixelSprites.TREE_BY_BIOME[bNow.id] || { s: 'pine' };
    spr = t.s; pal = t.pal; wdt = 54; hgt = 54; cyOff = -12;
  } else if (n.kind === 'dig') { spr = 'rock'; pal = { G: '#b3814d', D: '#7a4a21', L: '#e8c898', W: '#ffd94d' }; wdt = 44; hgt = 28; } else if (n.kind === 'chest') { spr = n.goldC ? 'chestGold' : 'chestClosed'; wdt = 54; hgt = 42; cyOff = -6; } else if (n.kind === 'pond') { spr = 'bush'; pal = { M: '#2b6cb8', D: '#1a4a8f', L: '#7ad7e8', R: '#3fd2e6' }; wdt = 66; hgt = 38; } else if (n.kind === 'rock') {
    spr = 'rock'; wdt = 48; hgt = 30;
  } else if (n.kind === 'ore') {
    spr = 'rock'; wdt = 48; hgt = 30;
  } else if (n.kind === 'crystal') {
    spr = 'crystal'; pal = PixelSprites.gemPalForTier(MAT[n.mat].tier); wdt = 50; hgt = 44; cyOff = -4;
  } else if (n.kind === 'berry') {
    spr = 'bush'; wdt = 50; hgt = 34;
  } else if (n.kind === 'meteor') {
    spr = 'rock'; pal = { G: '#4a4238', D: '#241f18', L: '#8a7a5f', W: '#ffe99a' }; wdt = 52; hgt = 36;
  }
  drawShadow(n.x, n.y, wdt * 0.42);
  if (isTarget) {
    ctx.fillStyle = '#ffd94d';
    const pulse = Math.sin(RT.time * 8) * 2;
    for (let i = 0; i < 8; i++) {
      const a = (i / 8) * Math.PI * 2 + RT.time * 1.5;
      ctx.fillRect(sx + Math.cos(a) * (wdt * 0.62 + pulse) - 3, sy + hgt * 0.32 + Math.sin(a) * 8 - 3, 6, 6);
    }
  }
  const wob = n.wobble > 0 ? Math.sin(RT.time * 30) * 3 * n.wobble : 0;
  const sway = (SETTINGS.reduceMotion || n.kind !== 'tree') ? 0 : Math.sin(RT.time * 1.25 + (n.seed || 0) * 0.37) * 2.2;
  ctx.imageSmoothingEnabled = false;
  PixelSprites.draw(ctx, spr, sx + wob + sway, sy + cyOff, wdt, hgt, pal, false);
  if (n.kind === 'pond') { ctx.fillStyle = 'rgba(255,255,255,0.75)'; ctx.fillRect(sx - 14, sy - 6, 5, 3); ctx.fillRect(sx + 9, sy + 2, 5, 3); ctx.fillStyle = '#7ad7e8'; ctx.fillRect(sx - 2, sy + 7, 6, 3); }
  if (n.kind === 'chest' && n.goldC && Math.floor(RT.time * 2) % 2 === 0) { ctx.fillStyle = '#ffd94d'; ctx.fillRect(sx - 16, sy - 26, 4, 4); ctx.fillRect(sx + 12, sy - 30, 4, 4); ctx.fillRect(sx + 2, sy - 34, 4, 4); }
  if (n.kind === 'ore') {
    const gc = PixelSprites.TIER_COLORS[MAT[n.mat].tier][0];
    ctx.fillStyle = gc;
    ctx.fillRect(sx + 10, sy - 22, 9, 4);
    ctx.fillRect(sx + 7, sy - 18, 15, 4);
    ctx.fillRect(sx + 11, sy - 14, 7, 4);
    ctx.fillStyle = '#ffffff';
    ctx.fillRect(sx + 12, sy - 19, 3, 3);
  }
  if (n.kind === 'meteor') {
    ctx.fillStyle = '#ffe99a';
    ctx.fillRect(sx - 12, sy - 18, 10, 4); ctx.fillRect(sx - 4, sy - 12, 12, 4); ctx.fillRect(sx + 2, sy - 6, 9, 4);
    ctx.fillStyle = '#ffffff';
    ctx.fillRect(sx - 8, sy - 19, 3, 3); ctx.fillRect(sx + 6, sy - 13, 3, 3);
    if (Math.floor(RT.time * 2) % 2 === 0) { ctx.fillRect(sx + 10, sy - 24, 4, 4); }
  }
  if (n.hp < n.maxHp) drawHpBarPx(sx, sy - hgt / 2 - 12 + cyOff, 44, n.hp / n.maxHp, '#ffd94d');
  if (n.wobble > 0) n.wobble = Math.max(0, n.wobble - 0.06);
}


function drawEnemy(e) {
  if (e.dead) return;
  const p = toScreen(e.x, e.y);
  const sx = p[0], sy = p[1];
  if (sx < -110 || sx > W + 110 || sy < -110 || sy > H + 110) return;
  const isBoss = !!e.isBoss;
  let info;
  if (isBoss) {
    const bs = PixelSprites.BOSS_SPRITES[e.sprIdx != null ? e.sprIdx : (e.bossNum % PixelSprites.BOSS_SPRITES.length)];
    info = { s: bs.s, pal: e.pal || bs.pal, scale: 1 };
  } else {
    info = PixelSprites.ENEMY_SPRITES[e.def.name] || PixelSprites.ENEMY_SPRITES['Slime'];
  }
  const sprC = PixelSprites.get(info.s, info.pal);
  const asp = sprC ? sprC.height / sprC.width : 1;
  let wdt = 46 * (info.scale || 1);
  if (e.elite) wdt = 64;
  if (isBoss) wdt = 118;
  const hgt = wdt * asp;
  const bob = Math.sin(e.wob || 0) * (isBoss ? 3 : 2);
  const cy = sy - 4 + bob;
  drawShadow(e.x, e.y, wdt * 0.42);
  if (isBoss) {
    ctx.fillStyle = 'rgba(200,40,50,0.85)';
    for (let i = 0; i < 12; i++) {
      const a = (i / 12) * Math.PI * 2 + RT.time * 0.8;
      ctx.fillRect(sx + Math.cos(a) * wdt * 0.64 - 4, cy + Math.sin(a) * hgt * 0.58 - 4, 8, 8);
    }
  }
  const isTarget = RT.target && (RT.target.ref === e);
  if (isTarget) {
    ctx.fillStyle = 'rgba(255,255,255,0.9)';
    for (let i = 0; i < 10; i++) {
      const a = (i / 10) * Math.PI * 2 + (RT.time * 1.2 % 0.6);
      ctx.fillRect(sx + Math.cos(a) * wdt * 0.72 - 3, cy + Math.sin(a) * hgt * 0.62 - 3, 6, 6);
    }
  }
  const sideSprite = (info.s === 'quad' || info.s === 'serpent' || info.s === 'dragon');
  const flip = sideSprite ? (e.x > S.x) : false;
  PixelSprites.draw(ctx, info.s, sx, cy, wdt, hgt, info.pal, flip);
  if (e.golden && !isBoss) {
    ctx.fillStyle = '#ffd94d';
    for (let i = 0; i < 3; i++) {
      const tw = Math.sin(RT.time * 5 + i * 2.1 + (e.wob || 0)) > 0 ? 4 : 2;
      const gx = sx + Math.cos(RT.time * 2 + i * 2.1) * wdt * 0.45, gy = cy - hgt * 0.55 - i * 6;
      ctx.fillRect(Math.round(gx) - tw, Math.round(gy) - tw, tw * 2, tw * 2);
    }
    if (dist2(S.x, S.y, e.x, e.y) < 150 * 150) pixelLabel('GOLDEN!', sx, cy - hgt / 2 - 16, '#ffd94d', 8);
  }
  if (e.flash > 0) {
    ctx.globalAlpha = 0.35;
    ctx.fillStyle = '#ffffff';
    ctx.fillRect(sx - wdt / 2, cy - hgt / 2, wdt, hgt);
    ctx.globalAlpha = 1;
  }
  if (e.elite && !isBoss) {
    ctx.fillStyle = '#ffd94d';
    const hx = wdt / 2 + 4, hy = hgt / 2 + 2;
    ctx.fillRect(sx - hx - 5, cy - hy - 5, 7, 7);
    ctx.fillRect(sx + hx - 2, cy - hy - 5, 7, 7);
    ctx.fillRect(sx - hx - 5, cy + hy - 2, 7, 7);
    ctx.fillRect(sx + hx - 2, cy + hy - 2, 7, 7);
  }
  if (isBoss) {
    PixelSprites.draw(ctx, 'crown', sx, cy - hgt / 2 - 24, 30, 15, null, false);
    const label = '#' + e.bossNum + ' ' + e.name.split(' ').slice(0, 2).join(' ').toUpperCase();
    pixelLabel(label, sx, cy - hgt / 2 - 44, '#fecaca', 10);
    if (e.hp < e.maxHp || true) drawHpBarPx(sx, cy - hgt / 2 - 34, 92, e.hp / e.maxHp, '#e23b3b');
  } else {
    if (e.elite) pixelLabel('LV' + e.lvl + ' ' + e.def.name.toUpperCase(), sx, cy - hgt / 2 - 14, '#ffd94d', 8);
    if (e.hp < e.maxHp) drawHpBarPx(sx, cy - hgt / 2 - (e.elite ? 26 : 12), e.elite ? 52 : 42, e.hp / e.maxHp, '#e23b3b');
  }
}


function drawPlayer() {
  const p = toScreen(S.x, S.y);
  const sx = p[0], sy = p[1];
  drawShadow(S.x, S.y, 22);
  if (RT.swimming) {
    // SWIMMING ANIMATION: expanding ripples, alternating arm strokes, kicking splashes
    const sp2 = toScreen(S.x, S.y);
    const stp = SETTINGS.reduceMotion ? 0 : RT.time;
    const ring = (stp % 1.2) / 1.2;
    ctx.fillStyle = 'rgba(255,255,255,' + (0.55 * (1 - ring)).toFixed(2) + ')';
    ctx.fillRect(sp2[0] - 16 - ring * 22, sp2[1] + 12, 10, 3);
    ctx.fillRect(sp2[0] + 6 + ring * 22, sp2[1] + 12, 10, 3);
    ctx.fillStyle = 'rgba(90,200,240,0.55)';
    ctx.fillRect(sp2[0] - 26, sp2[1] + 15, 8, 3); ctx.fillRect(sp2[0] + 18, sp2[1] + 16, 8, 3);
    // arm strokes: two skin-coloured squares circling the shoulders in opposite phase
    const stroke = Math.sin(stp * 5.2);
    const stroke2 = Math.sin(stp * 5.2 + Math.PI);
    const movingSw = Math.hypot(RT.moveDx || 0, RT.moveDy || 0) > 0.12;
    const amp = movingSw && !SETTINGS.reduceMotion ? 1 : 0.35;
    ctx.fillStyle = '#f2c79b';
    ctx.fillRect(Math.round(sp2[0] - 24 + Math.cos(S.face) * 3), Math.round(sp2[1] - 12 + stroke * 9 * amp), 7, 7);
    ctx.fillRect(Math.round(sp2[0] + 17 - Math.cos(S.face) * 3), Math.round(sp2[1] - 12 + stroke2 * 9 * amp), 7, 7);
    // wake foam behind the hero while moving
    if (movingSw && !SETTINGS.reduceMotion) {
      ctx.fillStyle = 'rgba(255,255,255,0.6)';
      const bx2 = sp2[0] - Math.cos(S.face) * 22, by2 = sp2[1] + 14 - Math.sin(S.face) * 10;
      ctx.fillRect(Math.round(bx2 - 6 + Math.sin(stp * 9) * 3), Math.round(by2), 9, 3);
      ctx.fillRect(Math.round(bx2 + 8 - Math.sin(stp * 9) * 3), Math.round(by2 + 5), 7, 3);
    }
  }
  const dead = RT.deadT > 0;
  const moving = Math.hypot(RT.moveDx || 0, RT.moveDy || 0) > 0.12;
  const bobY = moving && !dead ? Math.sin(RT.time * 12) * 2 : 0;
  const swimBob = RT.swimming && !dead && !SETTINGS.reduceMotion ? Math.sin(RT.time * 3.4) * 3.2 : 0;
  const flip = Math.cos(S.face) < 0;
  if (RT.mounted) { const mi = PixelSprites.PASSIVE_SPRITES[RT.mounted.kind]; if (mi) PixelSprites.draw(ctx, mi.s, sx, sy + 4, 58, 44, mi.pal, flip); }
  const pyTop = (RT.mounted ? sy - 28 : sy - 10) + bobY + swimBob + (RT.swimming && !RT.mounted ? 7 : 0) - (RT.emoteT > 0 ? Math.abs(Math.sin(RT.time * 9)) * 7 : 0);
  PixelSprites.draw(ctx, 'player', sx, pyTop, 46, 46, appearancePal(), flip);
  if (!dead) {
    const hatStyle = (typeof HAT_STYLES !== 'undefined') ? HAT_STYLES[((S.appearance || {}).hat || 0) % HAT_STYLES.length] : 'NONE';
    if (hatStyle === 'CAP') {
      const oc = OUTFIT_COLORS[((S.appearance || {}).outfit || 0) % OUTFIT_COLORS.length].c;
      ctx.fillStyle = oc; ctx.fillRect(Math.round(sx - 9), Math.round(pyTop + 1), 18, 6);
      ctx.fillStyle = hexBlend(oc, '#000000', 0.38); ctx.fillRect(Math.round(flip ? sx - 17 : sx + 7), Math.round(pyTop + 6), 11, 3);
    } else if (hatStyle === 'HOOD') {
      const oc = OUTFIT_COLORS[((S.appearance || {}).outfit || 0) % OUTFIT_COLORS.length].c;
      ctx.fillStyle = hexBlend(oc, '#000000', 0.3);
      ctx.fillRect(Math.round(sx - 10), Math.round(pyTop), 20, 5);
      ctx.fillRect(Math.round(sx - 10), Math.round(pyTop + 4), 4, 10);
      ctx.fillRect(Math.round(sx + 6), Math.round(pyTop + 4), 4, 10);
    } else if (hatStyle === 'CROWN') {
      ctx.fillStyle = '#f2b234';
      ctx.fillRect(Math.round(sx - 8), Math.round(pyTop - 2), 16, 6);
      ctx.fillRect(Math.round(sx - 8), Math.round(pyTop - 7), 4, 6);
      ctx.fillRect(Math.round(sx - 2), Math.round(pyTop - 8), 4, 7);
      ctx.fillRect(Math.round(sx + 4), Math.round(pyTop - 7), 4, 6);
      ctx.fillStyle = '#e23b5a'; ctx.fillRect(Math.round(sx - 2), Math.round(pyTop + 1), 4, 3);
    } else if (hatStyle === 'LEAF') {
      ctx.fillStyle = '#57a85e';
      ctx.fillRect(Math.round(sx - 7), Math.round(pyTop), 14, 4);
      ctx.fillRect(Math.round(sx - 5), Math.round(pyTop - 5), 9, 5);
      ctx.fillStyle = '#2f7038'; ctx.fillRect(Math.round(sx - 1), Math.round(pyTop - 7), 3, 4);
    } else if (hatStyle === 'FLOWER') {
      const fx0 = Math.round(sx + 7), fy0 = Math.round(pyTop + 1);
      ctx.fillStyle = '#f28aa8';
      ctx.fillRect(fx0 - 5, fy0, 4, 4); ctx.fillRect(fx0 + 4, fy0, 4, 4); ctx.fillRect(fx0 - 1, fy0 - 4, 4, 4); ctx.fillRect(fx0 - 1, fy0 + 4, 4, 4);
      ctx.fillStyle = '#ffd23e'; ctx.fillRect(fx0 - 2, fy0 + 1, 5, 5);
    }
  }
  if (!dead) {
    // pixel sword: chunky squares along the swing arc
    let ang;
    if (RT.swingT > 0) {
      const prog = 1 - RT.swingT / 0.22;
      const sweep = -1.2 + prog * 2.0;
      ang = S.face + (flip ? -sweep : sweep) * 0.7 + (flip ? -0.5 : 0.5);
    } else {
      ang = S.face + (flip ? -2.2 : 2.2) * 0.35;
    }
    const hx = sx + (flip ? -14 : 14), hy = sy - 6 + bobY;
    const tmode = currentTool();
    if (tmode === 'hand') {
      const bc = BLOCK_COLORS[S.selBlock] || '#9a6a3d';
      ctx.fillStyle = '#05070f'; ctx.fillRect(Math.round(hx) - 8, Math.round(hy) - 15, 16, 13);
      ctx.fillStyle = bc; ctx.fillRect(Math.round(hx) - 6, Math.round(hy) - 13, 12, 9);
    } else {
      for (let i = 1; i <= 6; i++) {
        const bx = hx + Math.cos(ang) * i * 6;
        const by = hy + Math.sin(ang) * i * 6;
        ctx.fillStyle = tmode === 'pick' ? (i <= 2 ? '#7a4a21' : (i === 6 ? '#4a5568' : '#9fb2c8')) : (i === 1 ? '#f2b234' : (i === 6 ? '#ffffff' : '#d7dee8'));
        ctx.fillRect(Math.round(bx) - 3, Math.round(by) - 3, 6, 6);
      }
    }
  }
  if (RT.hurtFlash > 0 && SETTINGS.hurtFlash) {
    ctx.globalAlpha = clamp(RT.hurtFlash * 1.4, 0, 0.65) * (SETTINGS.reduceFlash ? 0.35 : 1);
    ctx.fillStyle = '#e23b3b';
    ctx.fillRect(sx - 24, sy - 34, 48, 48);
    ctx.globalAlpha = 1;
  }
  if (dead) pixelLabel('X X', sx, sy - 48, '#f87171', 12);
}


function drawCamp() {
  const p = toScreen(0, 0);
  const sx = p[0], sy = p[1];
  if (sx < -160 || sx > W + 160 || sy < -160 || sy > H + 160) return;
  drawShadow(0, 16, 52);
  PixelSprites.draw(ctx, 'tent', sx - 42, sy - 8, 92, 70, null, false);
  const fireSpr = Math.floor(RT.time * 3) % 2 === 0 ? 'fire1' : 'fire2';
  const flick = 1 + Math.sin(RT.time * 11) * 0.08;
  PixelSprites.draw(ctx, fireSpr, sx + 38, sy + 4, 34 * flick, 34 * flick, null, false);
  const lx = clamp(sx, 90, Math.max(90, W - 90));
  pixelLabel('CAMP - SAFE SPAWN', lx, sy - 56, '#fef3c7', 9);
}


function drawOffscreenIndicators() {
  const drawArrow = function (tx, ty, color, label) {
    const p = toScreen(tx, ty);
    const t_sx = p[0], t_sy = p[1];
    if (t_sx >= 30 && t_sx <= W - 30 && t_sy >= 30 && t_sy <= H - 30) return;
    const ang = Math.atan2(t_sy - H / 2, t_sx - W / 2);
    const ex = clamp(W / 2 + Math.cos(ang) * Math.max(W, H), 36, W - 36);
    const ey = clamp(H / 2 + Math.sin(ang) * Math.max(W, H), 118, H - 180);
    ctx.save();
    ctx.translate(ex, ey);
    ctx.rotate(ang);
    ctx.fillStyle = color;
    ctx.fillRect(4, -6, 14, 12);
    ctx.fillRect(-4, -9, 8, 18);
    ctx.fillRect(-12, -5, 8, 10);
    ctx.restore();
    pixelLabel(label, clamp(ex, 52, Math.max(52, W - 52)), ey + 24, color, 9);
  };
  if (RT.boss) drawArrow(RT.boss.x, RT.boss.y, '#f87171', 'BOSS #' + RT.boss.bossNum);
  const distC = Math.sqrt(S.x * S.x + S.y * S.y);
  if (distC > 700) drawArrow(0, 0, '#7dd3fc', 'CAMP ' + Math.floor(distC / DIST_SCALE) + 'M');
}

function render() {
  if (!RT.started) { // still draw a backdrop behind start screen
    ctx.fillStyle = '#141c38'; ctx.fillRect(0, 0, W, H);
    return;
  }
  const shMul = SETTINGS.shakeAmt === 'off' ? 0 : SETTINGS.shakeAmt === 'low' ? 0.4 : 1;
  const shX = (RT.shake && SETTINGS.shake) ? (Math.random() - 0.5) * RT.shake * shMul : 0;
  const shY = (RT.shake && SETTINGS.shake) ? (Math.random() - 0.5) * RT.shake * shMul : 0;
  ctx.save();
  ctx.translate(shX, shY);
  drawGround();
  if (dimOf() && dimOf().tint) { ctx.fillStyle = dimOf().tint; ctx.fillRect(-20, -20, W + 40, H + 40); }
  drawCamp();
  const visNow = RT.started ? visibleEntities() : { nodes: [], enemies: [], passives: [] };
  const nodes = visNow.nodes, enemies = visNow.enemies, passives = visNow.passives || [];
  // sort by y for fake depth
  const drawables = [];
  for (const n of nodes) if (!(RT.time < n.deadUntil)) drawables.push({ y: n.y, f: () => drawNode(n) });
  for (const e of enemies) if (!e.dead) drawables.push({ y: e.y, f: () => drawEnemy(e) });
  for (const p of passives) if (!p.dead && RT.mounted !== p) drawables.push({ y: p.y, f: () => drawPassive(p) });
  for (const pet of (RT.pets || [])) drawables.push({ y: pet.y, f: () => drawPet(pet) });
  for (const st of (S.structures || [])) if ((st.dim || 'overworld') === curDimKey()) drawables.push({ y: st.y, f: () => drawStructure(st) });
  for (const cr of (S.crops || [])) if ((cr.dim || 'overworld') === curDimKey()) drawables.push({ y: cr.y, f: () => drawCrop(cr) });
  if (curDimKey() === 'overworld') for (const npc of NPCS) drawables.push({ y: npc.y, f: () => drawNPC(npc) });
  if (RT.boss) drawables.push({ y: RT.boss.y, f: () => drawEnemy(RT.boss) });
  drawables.push({ y: S.y, f: drawPlayer });
  drawables.sort((a, b) => a.y - b.y);
  for (const d of drawables) d.f();
  // projectiles
  for (const p of RT.projectiles) {
    const [sx, sy] = toScreen(p.x, p.y);
    ctx.fillStyle = p.color;
    ctx.beginPath(); ctx.arc(sx, sy, p.r, 0, 7); ctx.fill();
    ctx.fillStyle = 'rgba(255,255,255,0.8)';
    ctx.beginPath(); ctx.arc(sx - p.r * 0.3, sy - p.r * 0.3, p.r * 0.35, 0, 7); ctx.fill();
  }
  // particles
  for (const p of RT.particles) {
    const [sx, sy] = toScreen(p.x, p.y);
    ctx.globalAlpha = clamp(1 - p.life / p.max, 0, 1);
    ctx.fillStyle = p.color;
    ctx.beginPath(); ctx.arc(sx, sy, p.size, 0, 7); ctx.fill();
  }
  ctx.globalAlpha = 1;
  // floaters
  ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
  for (const f of RT.floaters) {
    const [sx, sy] = toScreen(f.x, f.y);
    const a = clamp(1 - f.life / f.max, 0, 1);
    ctx.globalAlpha = a;
    ctx.font = f.size + 'px "Press Start 2P", monospace';
    ctx.fillStyle = 'rgba(0,0,0,0.85)';
    ctx.fillText(f.text, sx + 2, sy + 2);
    ctx.lineWidth = 4; ctx.strokeStyle = 'rgba(0,0,0,0.75)';
    ctx.strokeText(f.text, sx, sy);
    ctx.fillStyle = f.color;
    ctx.fillText(f.text, sx, sy);
  }
  ctx.globalAlpha = 1;
  ctx.restore();

  drawMerchant();
  drawDelveRing();
  drawOffscreenIndicators();

  // day/night tint: deep blue nights, burning dawns and dusks, bright days
  const dl = daylight();
  if (dl < 0.42) {
    const a = Math.min(0.38, (0.42 - dl) * 1.15);
    ctx.fillStyle = (RT.bloodMoonDay === S.dayCount) ? ('rgba(58,8,20,' + a.toFixed(3) + ')') : ('rgba(10,14,46,' + a.toFixed(3) + ')');
    ctx.fillRect(0, 0, W, H);
  } else if (dl < 0.62) {
    ctx.fillStyle = 'rgba(255,140,50,' + ((0.62 - dl) * 0.34).toFixed(3) + ')';
    ctx.fillRect(0, 0, W, H);
  }
  if (RT.thunderT > 0) { ctx.fillStyle = 'rgba(255,255,255,' + clamp(RT.thunderT * 2.2, 0, 0.5) * (SETTINGS.reduceFlash ? 0.3 : 1) + ')'; ctx.fillRect(0, 0, W, H); }
  if (daylight() < 0.65) {
    ctx.save();
    ctx.globalCompositeOperation = 'lighter';
    const glow = function (gx, gy, r, a) { for (let i = 4; i >= 1; i--) { const sz = r * i / 4; ctx.fillStyle = 'rgba(255,180,70,' + (a * (1 - i / 5)).toFixed(3) + ')'; ctx.fillRect(gx - sz / 2, gy - sz / 2, sz, sz); } };
    const pp2 = toScreen(S.x, S.y);
    glow(pp2[0], pp2[1] - 8, (S.owned && S.owned.lantern) ? 190 : 105, 0.16);
    for (const st of (S.structures || [])) {
      if (st.type === 'torch' || st.type === 'campfire') {
        const sp = toScreen(st.x, st.y);
        if (sp[0] > -170 && sp[0] < W + 170 && sp[1] > -170 && sp[1] < H + 170) glow(sp[0], sp[1] - 8, st.type === 'torch' ? 95 : 135, 0.15);
      }
    }
    ctx.restore();
  }
  if (S.hp > 0 && P && S.hp / P.maxHp < 0.3 && !SETTINGS.reduceFlash) {
    // low-HP heartbeat vignette: red pulse at the screen edges
    const pa = 0.10 + 0.07 * Math.sin(RT.time * 5);
    ctx.fillStyle = 'rgba(180,20,20,' + pa.toFixed(3) + ')';
    ctx.fillRect(0, 0, W, 26); ctx.fillRect(0, H - 26, W, 26); ctx.fillRect(0, 0, 26, H); ctx.fillRect(W - 26, 0, 26, H);
  }
  if (RT.fishing) {
    const fp = toScreen(S.x, S.y), fn = toScreen(RT.fishing.x != null ? RT.fishing.x : RT.fishing.node.x, (RT.fishing.y != null ? RT.fishing.y : RT.fishing.node.y) - 6);
    ctx.fillStyle = '#f4f1e6';
    for (let i = 1; i <= 10; i++) { const t = i / 10; ctx.fillRect(Math.round(fp[0] + (fn[0] - fp[0]) * t) - 2, Math.round(fp[1] - 14 + (fn[1] - fp[1]) * t) - 2, 4, 4); }
    const bob2 = Math.sin(RT.time * 6) * 3;
    ctx.fillStyle = '#e23b3b'; ctx.fillRect(fn[0] - 3, fn[1] + bob2 - 3, 6, 6);
    ctx.fillStyle = '#ffffff'; ctx.fillRect(fn[0] - 3, fn[1] + bob2 - 3, 6, 2);
  }
  if (RT.deadT > 0) {
    ctx.fillStyle = 'rgba(40,0,0,0.35)';
    ctx.fillRect(0, 0, W, H);
  }
}

function drawMinimap() {
  if (!RT.started) return;
  const mw = 208, mh = 208, cx = mw / 2, cy = mh / 2;
  const range = RT.mmRange || 2600;
  const b = biomeAtTile(S.x, S.y);
  mmCtx.fillStyle = b.ground;
  mmCtx.fillRect(0, 0, mw, mh);
  const toMM = function (x, y) { return [cx + (x - S.x) / range * mw, cy + (y - S.y) / range * mh]; };
  const cell = 13;
  for (let gy = 0; gy < mh; gy += cell) {
    for (let gx = 0; gx < mw; gx += cell) {
      const wx = S.x + (gx - cx) / mw * range, wy = S.y + (gy - cy) / mh * range;
      const bb = biomeAtTile(wx, wy);
      if (bb === b) continue;
      mmCtx.fillStyle = bb.ground;
      mmCtx.globalAlpha = 0.75;
      mmCtx.fillRect(gx, gy, cell, cell);
      mmCtx.globalAlpha = 1;
    }
  }
  let cp = toMM(0, 0);
  if (cp[0] > -14 && cp[0] < mw + 14 && cp[1] > -14 && cp[1] < mh + 14) {
    PixelSprites.draw(mmCtx, 'tent', cp[0], cp[1], 26, 20, null, false);
  }
  const vis = visibleEntities();
  const nodes = vis.nodes;
  const gemColors = PixelSprites.TIER_COLORS.map(function (c) { return c[0]; });
  let drawn = 0;
  for (const n of nodes) {
    if (RT.time < n.deadUntil || drawn > 22) continue;
    if (n.kind !== 'ore' && n.kind !== 'crystal') continue;
    if (n.kind === 'ore' && MAT[n.mat].tier < 4) continue;
    const np = toMM(n.x, n.y);
    if (np[0] < 4 || np[0] > mw - 4 || np[1] < 4 || np[1] > mh - 4) continue;
    mmCtx.fillStyle = gemColors[MAT[n.mat].tier];
    mmCtx.fillRect(np[0] - 2, np[1] - 4, 4, 4);
    mmCtx.fillRect(np[0] - 3, np[1], 6, 3);
    mmCtx.fillRect(np[0] - 1, np[1] + 3, 2, 2);
    drawn++;
  }
  if (RT.boss) {
    let bp = toMM(RT.boss.x, RT.boss.y);
    const clamped = !(bp[0] >= 8 && bp[0] <= mw - 8 && bp[1] >= 8 && bp[1] <= mh - 8);
    bp = [clamp(bp[0], 12, mw - 12), clamp(bp[1], 12, mh - 12)];
    const bs = PixelSprites.BOSS_SPRITES[RT.boss.sprIdx != null ? RT.boss.sprIdx : (RT.boss.bossNum % PixelSprites.BOSS_SPRITES.length)];
    const bob = clamped ? Math.sin(RT.time * 6) * 2 : 0;
    PixelSprites.draw(mmCtx, bs.s, bp[0], bp[1] + bob, clamped ? 18 : 24, clamped ? 18 : 24, RT.boss.pal || bs.pal, false);
  }
  mmCtx.save();
  mmCtx.translate(cx, cy);
  mmCtx.rotate(S.face + Math.PI / 2);
  mmCtx.fillStyle = '#ffd94d';
  mmCtx.fillRect(-2, -9, 4, 6);
  mmCtx.fillRect(-5, -3, 10, 4);
  mmCtx.fillRect(-7, 1, 14, 3);
  mmCtx.fillRect(-4, 4, 8, 3);
  mmCtx.restore();
  mmCtx.strokeStyle = 'rgba(5,7,15,0.9)';
  mmCtx.lineWidth = 4;
  mmCtx.strokeRect(2, 2, mw - 4, mh - 4);
}

/* ---------------- HUD ---------------- */
let hudCache = {};
function setText(id, val) { val = PixelSprites.stripEmoji(val); if (hudCache[id] !== val) { hudCache[id] = val; $id(id).textContent = val; } }
function updateHud(force) {
  if (!P) calcPlayer();
  const hpPct = clamp(S.hp / P.maxHp, 0, 1);
  $id('hpFill').style.width = (hpPct * 100).toFixed(1) + '%';
  setText('hpText', Math.max(0, Math.ceil(S.hp)) + '/' + P.maxHp + (S.hp / P.maxHp < 0.3 ? ' ⚠️' : ''));
  setText('lvlBadge', 'Lv ' + S.level);
  setText('heroName', (S.charName || 'HERO').toUpperCase());
  const xpPct = clamp(S.xp / P.xpNext, 0, 1);
  $id('xpFill').style.width = (xpPct * 100).toFixed(1) + '%';
  setText('xpText', fmt(S.xp) + ' / ' + fmt(P.xpNext) + ' XP');
  $id('hungerFill').style.width = clamp(S.hunger == null ? 100 : S.hunger, 0, 100) + '%';
  setText('hungerText', 'FOOD ' + Math.round(S.hunger == null ? 100 : S.hunger));
  $id('thirstFill').style.width = clamp(S.thirst == null ? 100 : S.thirst, 0, 100) + '%';
  setText('thirstText', 'WATER ' + Math.round(S.thirst == null ? 100 : S.thirst));
  const pb = $id('petBtn'); if (pb) pb.classList.toggle('show', !!RT.tamableNear);
  const sp = $id('skillPts');
  if (S.points > 0) { sp.classList.remove('hidden'); setText('skillPts', '+' + S.points + ' ⭐ pts'); }
  else sp.classList.add('hidden');
  const depth = depthAt(S.x, S.y), world = worldAt(S.x, S.y);
  setText('worldName', 'World ' + world + ' · ' + worldNameFor(world) + (curDimKey() !== 'overworld' ? ' · ' + dimOf().name : '') + ((S.ascensions || 0) > 0 ? ' · ASCENDED x' + S.ascensions : ''));
  const b = biomeAt(S.x, S.y);
  const dl = daylight();
  const icon = b.id === 'desert' ? '☀️' : b.id === 'snow' ? '❄️' : b.id === 'volcano' ? '🌋' : b.id === 'crystal' ? '💎' : b.id === 'void' ? '🔮' : b.id === 'sky' ? '☁️' : '🌿';
  const seas = ['SPRING', 'SUMMER', 'AUTUMN', 'WINTER'];
  const moons = ['NEW MOON', 'CRESCENT MOON', 'HALF MOON', 'GIBBOUS MOON', 'FULL MOON'];
  const clk = clockInfo();
  setText('worldSub', b.name.toUpperCase() + ' - DAY ' + S.dayCount + ' ' + clk.text + ' ' + clk.phase + (clk.phase === 'NIGHT' ? ' · ' + moons[(S.dayCount || 1) % 5] : '') + ' - ' + seas[seasonIdx()] + ' · ' + (S.weather || 'CLEAR').toUpperCase() + ' - ' + Math.floor(S.stats.playTime / 60) + 'M PLAYED');
  setText('goldEl', 'GOLD ' + fmt(S.gold) + ' · GEMS ' + fmt(S.gems || 0));
  setText('depthEl', 'Depth ' + depth + ' · ' + fmt(metersAt(S.x, S.y)) + 'm out');
  const te = $id('tempEl');
  if (te) {
    if (SETTINGS.showTemp) {
      te.classList.remove('hidden');
      const wi = RT.swimming ? cachedWaterInfo(S.x, S.y) : null;
      if (wi) setText('tempEl', 'WATER ' + wi.temp + 'C - ' + wi.name + (wi.isSea ? ' (MIDDLE = COLD!)' : ''));
      else setText('tempEl', 'TEMP ' + ambientTempAt(S.x, S.y) + 'C' + (curDimKey() !== 'overworld' ? ' - ' + dimOf().name : ''));
    } else te.classList.add('hidden');
  }
  setText('potionCount', '' + S.potions);
  $id('dashBtn').classList.toggle('cooling', RT.dashCd > 0.2);
  const pc = $id('potionBtn');
  pc.style.opacity = S.potions > 0 ? '1' : '0.55';
  void force;
}
function updateBossBar() {
  const bar = $id('bossBar');
  if (!RT.boss) { bar.classList.add('hidden'); $id('questTracker').style.visibility = 'visible'; return; }
  bar.classList.remove('hidden');
  $id('questTracker').style.visibility = 'hidden';
  setText('bossNameEl', '👑 BOSS #' + RT.boss.bossNum + ' · ' + RT.boss.name.split(' ').slice(0, 2).join(' ') + ' · Lv' + RT.boss.lvl);
  $id('bossHpFill').style.width = (clamp(RT.boss.hp / RT.boss.maxHp, 0, 1) * 100).toFixed(1) + '%';
}
/* ---------------- guide: step-by-step onboarding ---------------- */
const GUIDE_STEPS = [
  { evt: 'move', title: 'MOVE', text: 'Drag the joystick (or WASD). Walk east to the trees.' },
  { evt: 'mine', title: 'MINE WITH THE PICK', text: 'Tap PICK on the bottom bar, then hold the big button on a tree or rock. Swords only kill!' },
  { evt: 'sell', title: 'SELL YOUR LOOT', text: 'Open BAG (right buttons) and sell wood or stone for gold.' },
  { evt: 'forge', title: 'UPGRADE AT THE FORGE', text: 'Open FORGE and upgrade any track once. Forever — no level cap!' },
  { evt: 'build', title: 'BUILD SOMETHING', text: 'Craft a block in LIFE (or FORGE), tap HAND, hold the big button to place it.' },
  { evt: 'cook', title: 'COOK A MEAL', text: 'At camp or a campfire, open LIFE and cook something tasty.' },
  { evt: 'eat', title: 'EAT + DRINK', text: 'Eat food or a meal and drink water before the bars hit zero.' },
  { poll: function () { return depthAt(S.x, S.y) >= 2; }, title: 'GO FARTHER OUT', text: 'Walk away from camp to Depth 2. Watch land melt pixel-by-pixel at biome borders.' },
  { poll: function () { return (S.defeatedBosses || 0) >= 1 || S.noAutoBoss; }, title: 'BOSS — OR PEACE', text: 'Walk farther to Boss #1... or open BOSSES and turn on PEACEFUL SUMMONS and explore quietly. Your call.' },
  { evt: 'forgeItem', title: 'FORGE + ENCHANT GEAR', text: 'In FORGE, forge named gear from the 400+ recipe catalog, then ENCHANT it with a trait.' },
  { poll: function () { return !!S.guideStartBiome && biomeAt(S.x, S.y).id !== S.guideStartBiome; }, title: 'VISIT A NEW BIOME', text: 'Cross a border into a land you have not seen. There are 123 biomes!' },
  { evt: 'tame', title: 'MAKE A FRIEND', text: 'Get MEAT from kills, walk up to a wolf/boar, tap the heart TAME button.' },
];
function guideEvent(kind) {
  if (!S || S.guideDone) return;
  const st = GUIDE_STEPS[S.guideStep || 0];
  if (!st) return;
  if (st.evt === kind) advanceGuide();
}
function advanceGuide() {
  S.guideStep = (S.guideStep || 0) + 1;
  const nxt = GUIDE_STEPS[S.guideStep];
  if (!nxt) {
    S.guideDone = true;
    toast('GUIDE COMPLETE! The endless realm is yours - forge, build, enchant, explore forever.', 'good');
  } else {
    toast('GUIDE ' + (S.guideStep + 1) + '/' + GUIDE_STEPS.length + ': ' + nxt.title, 'good');
  }
  sfx('quest');
  updateQuestTracker();
  save();
}
function guidePoll() {
  if (!S || S.guideDone) return;
  const st = GUIDE_STEPS[S.guideStep || 0];
  if (!st) return;
  let ok = false;
  if (st.evt === 'move') ok = RT.guideMoved || metersAt(S.x, S.y) > 3;
  else if (st.poll) { try { ok = st.poll(); } catch (e) { ok = false; } }
  if (ok) advanceGuide();
}
function updateQuestTracker() {
  ensureQuests();
  const q = S.quests.find(x => !x.done) || S.quests[0];
  if (!q) return;
  const qt = q.done ? 'DONE: ' + q.label + ' - claim in QUESTS!' : q.label + ' (' + Math.min(q.progress, q.target) + '/' + q.target + ')';
  let txt = qt;
  const lbl = $id('qtLabel');
  if (!S.guideDone) {
    const st = GUIDE_STEPS[S.guideStep || 0];
    if (st) {
      const land = window.innerHeight < 560 && window.innerWidth > window.innerHeight;
      txt = 'GUIDE ' + (S.guideStep + 1) + '/' + GUIDE_STEPS.length + ': ' + st.title + ' - ' + st.text.slice(0, 46) + (land ? '' : ' || ' + qt);
      if (lbl) lbl.textContent = 'GUIDE ' + (S.guideStep + 1) + '/' + GUIDE_STEPS.length;
    }
  } else if (lbl) lbl.textContent = 'QUEST';
  setText('questTrackText', txt);
}
function refreshBadges() {
  if (!RT.started) return;
  $id('badgeBag').classList.toggle('hidden', !(S.points > 0 || S.potions <= 0 && S.food <= 0));
  let afford = false;
  for (const k of Object.keys(EQUIP)) { if (canAfford(equipCost(k))) { afford = true; break; } }
  $id('badgeForge').classList.toggle('hidden', !afford);
  $id('badgeQuest').classList.toggle('hidden', !S.quests.some(q => q.done));
  const sc = bossSummonCost();
  const canBoss = !RT.boss && S.gold >= sc.gold && (S.inv[MATERIALS[sc.matTier].id] || 0) >= sc.matAmt;
  $id('badgeBoss').classList.toggle('hidden', !(!!RT.boss || canBoss));
}

/* ---------------- life systems ---------------- */
const NPCS = [
  { id: 'merchant', name: 'MIRA', x: -85, y: -35, seed: 1.7, color: '#c9a8ff', pal: { B: '#7d5aa8', D: '#4a3573', L: '#a98ad4', A: '#ffd94d', E: '#1d2126', W: '#ffffff' } },
  { id: 'farmer', name: 'TILLER', x: 85, y: -55, seed: 4.2, color: '#9fe8ae', pal: { B: '#5f8a4a', D: '#33512a', L: '#9fd48a', A: '#ffd94d', E: '#1d2126', W: '#ffffff' } },
  { id: 'keeper', name: 'WREN', x: 45, y: 85, seed: 8.9, color: '#7ad7e8', pal: { B: '#2b7d8f', D: '#1a4c5f', L: '#7ad7e8', A: '#f2762e', E: '#1d2126', W: '#ffffff' } },
];
const DIALOGUES = {
  merchant: ['Fine goods, honest prices! See my shop in the LIFE tab.', 'Bosses drop the good loot. Bring crystals, spend gold.', 'Eat well, drink well, wander far, hero.', 'Rain today. Good day for ponds and fishing.', 'They say Aelith the Tidekeeper rang a great bell in the cold middle of the sea. Rings still echo in deep water.', 'I buy a wandering trader\'s wares when she passes. Starshards fetch a king\'s price in the far ports.'],
  farmer: ['Plant seeds with the LIFE tab, harvest when they sparkle gold.', 'Melons love sand, roots love snow, berries love anywhere.', 'Spring grows crops fast. Winter is slow. Plan ahead.', 'Dig spots glint in the sand. Treasure hides where it is dry.', 'Dark soil there - see how the grass deepens? That is FERTILE ground. Crops there run a quarter faster.', 'A sprinkler is worth a week of watering-can walks. Trust an old farmer.'],
  keeper: ['Feed a wolf some MEAT and tap TAME when the heart appears.', 'Horses beat feet every time. Walk up, press HIT/MINE to ride.', 'Cows give milk, sheep give wool, chickens give eggs. Be gentle.', 'A pet is a friend who never leaves. Except to chase butterflies.', 'When the moon runs red, the night shift doubles. Stock potions before dark, hero.', 'Old pets grow grander with every shared hunt. Watch yours - it may evolve.'],
};
const LORE = [
  'The first hero walked until the world forgot to end.',
  'Bosses are numbered by the realm itself. There is no last number.',
  'Deep ore hums in a key that does not exist.',
  'Camp was built by someone who decided to stop walking. Nobody knows who.',
  'Every biome was once every other biome. The realm shuffles its memories.',
  'A full belly and a bedroll can defeat almost any monster.',
  'Treasure maps are drawn by the realm, for heroes who dig.',
  'An Infinity Shard is a piece of forever you can carry.',
  'Sheep dream of electric grass.',
  'The void hounds are just dogs nobody fed.',
  'Walk far enough and you will find a biome you invented in a dream.',
  'Rain is the sky remembering the ocean.',
  'Aelith the Tidekeeper rang the Ninth Bell at the heart of the sea to hold back the Drowned Dark. It has been cracked for nine hundred years.',
  'The bell\'s fragments fell where bosses hoard. The realm hides its keys inside its teeth.',
  'Her journal pages drift like foam: gather eight, and the sea\'s grammar returns.',
  'On Blood Moon nights the water remembers being a door.',
];
const RODS = [
  { id: 'rod', grade: 0, name: 'BAMBOO ROD', bite: 1.0, rare: 0.02, desc: 'Grade 0 rod. Slow bites, common fish. Fish at ponds or blue water.' },
  { id: 'rod1', grade: 1, name: 'OAK ROD', bite: 0.85, rare: 0.07, desc: 'Grade 1 rod. Quicker bites, better fish.' },
  { id: 'rod2', grade: 2, name: 'IRON ROD', bite: 0.7, rare: 0.14, desc: 'Grade 2 rod. Fast bites, rare fish worth gold.' },
  { id: 'rod3', grade: 3, name: 'CRYSTAL ROD', bite: 0.55, rare: 0.24, desc: 'Grade 3 rod. Very fast bites, many rare fish.' },
  { id: 'rod4', grade: 4, name: 'VOID ROD', bite: 0.42, rare: 0.38, desc: 'Grade 4 rod. Blazing bites, rare fish often.' },
  { id: 'rod5', grade: 5, name: 'INFINITY ROD', bite: 0.3, rare: 0.6, desc: 'Grade 5 rod. Instant bites, rare fish most casts.' },
];
function rodGradeOf() {
  let g = (S && S.rodGrade != null) ? S.rodGrade : -1;
  if (S && S.owned && S.owned.rod) g = Math.max(g, 0);
  return g;
}
function rodDisplayName() { const g = rodGradeOf(); return g < 0 ? 'NO ROD' : RODS[g].name; }
const FISH_COMMON = [
  { id: 'minnow', name: 'MINNOW' }, { id: 'perch', name: 'PERCH' }, { id: 'trout', name: 'TROUT' },
  { id: 'bass', name: 'BASS' }, { id: 'carp', name: 'CARP' }, { id: 'salmon', name: 'SALMON' }, { id: 'catfish', name: 'CATFISH' },
];
const FISH_RARE = [
  { id: 'moonfish', name: 'MOONFISH' }, { id: 'embertrout', name: 'EMBER TROUT' },
  { id: 'goldenkoi', name: 'GOLDEN KOI' }, { id: 'voideel', name: 'VOID EEL' }, { id: 'skycarp', name: 'SKY CARP' },
];
function dexFishAdd(id) { S.dexFish = S.dexFish || []; if (S.dexFish.indexOf(id) < 0) S.dexFish.push(id); }
/* ================= PANTRY + CROP CATALOG (300+ crops) + SEASONED DISHES ================= */
// Harvested ingredients that are not mined materials live in S.pantry: sugar, spices, produce, cooked dishes.
const PANTRY = {}; // id -> {name, val} sell value in gold
function defPantry(id, name, val) { PANTRY[id] = { name: name, val: val }; }
defPantry('sugar', 'Sugar', 14);
function addPantry(id, n) { S.pantry = S.pantry || {}; S.pantry[id] = (S.pantry[id] || 0) + n; }
function pantryName(id) {
  if (PANTRY[id]) return PANTRY[id].name;
  if (typeof DISHES !== 'undefined' && DISHES[id]) return DISHES[id].name;
  return String(id).replace(/_/g, ' ').toUpperCase();
}
function pantryVal(id) {
  if (PANTRY[id]) return PANTRY[id].val;
  if (typeof DISHES !== 'undefined' && DISHES[id]) return DISHES[id].val;
  return 8;
}
const CROP_FAMS = ['all', 'grain', 'veg', 'fruit', 'spice', 'sweet', 'herb', 'weird'];
const FAM_PREFS = { grain: ['grass', 'leaf', 'cloud'], veg: ['grass', 'swamp', 'leaf'], fruit: ['bloom', 'leaf', 'grass'], spice: ['sand', 'lava', 'leaf', 'grass'], sweet: ['sand', 'grass', 'coral'], herb: ['bloom', 'grass', 'leaf'], weird: ['mush', 'void', 'shadow', 'grass'] };
const CROPS = [];
const CROP_BY_ID = {};
function addCrop(def) { if (!def || CROP_BY_ID[def.id]) return; CROPS.push(def); CROP_BY_ID[def.id] = def; }
function cropDef(kind) { return CROP_BY_ID[kind] || null; }
function baseCrop(id, name, fam, speed, color, ing, amt, val, opts) {
  opts = opts || {};
  defPantry(ing, opts.ingName || name, val);
  addCrop({
    id: id, name: name, fam: fam, speed: speed, color: color, tall: !!opts.tall,
    ing: ing, amt: amt, xp: opts.xp || 5, prefs: opts.prefs || FAM_PREFS[fam] || ['grass'],
    y: { seeds: opts.seeds == null ? 1 : opts.seeds }
  });
}
// --- the original six, yields preserved exactly ---
addCrop({ id: 'wheat', name: 'Wheat', fam: 'grain', speed: 1.7, color: '#f2d98a', y: { food: 2, seeds: 1 }, xp: 6, prefs: ['grass', 'leaf'] });
addCrop({ id: 'berry', name: 'Berry Bush', fam: 'fruit', speed: 1, color: '#e23b5a', y: { food: 2, seeds: 1 }, xp: 5, prefs: ['grass', 'leaf', 'bloom'] });
addCrop({ id: 'herb', name: 'Herb Patch', fam: 'herb', speed: 0.85, color: '#7ad7a8', y: { mats: { herb: 3 } }, xp: 5, prefs: ['grass', 'bloom'] });
addCrop({ id: 'pumpkin', name: 'Pumpkin', fam: 'veg', speed: 0.5, color: '#f2762e', y: { meals: 1, seeds: 2 }, xp: 8, prefs: ['grass', 'leaf'] });
addCrop({ id: 'melon', name: 'Melon', fam: 'fruit', speed: 1.15, color: '#f2b234', y: { food: 3, thirst: 18 }, xp: 6, prefs: ['sand', 'coral', 'grass'] });
addCrop({ id: 'root', name: 'Root Veg', fam: 'veg', speed: 1.2, color: '#e0a83a', y: { food: 2, hunger: 12 }, xp: 5, prefs: ['snow', 'ice', 'grass'] });
// --- grains ---
baseCrop('rice', 'Rice', 'grain', 1.35, '#f5eeda', 'rice', 2, 6, { tall: true });
baseCrop('corn', 'Corn', 'grain', 0.9, '#ffd23e', 'corn', 2, 6, { tall: true });
baseCrop('barley', 'Barley', 'grain', 1.5, '#e8c97a', 'barley', 2, 5);
baseCrop('oat', 'Oat', 'grain', 1.6, '#e5d3a8', 'oat', 2, 5);
baseCrop('rye', 'Rye', 'grain', 1.5, '#cbb27a', 'rye', 2, 5);
baseCrop('quinoa', 'Quinoa', 'grain', 1.2, '#efe3b8', 'quinoa', 2, 8);
baseCrop('soybean', 'Soybean', 'grain', 1.1, '#9ed08a', 'soybean', 2, 6);
// --- vegetables ---
baseCrop('tomato', 'Tomato', 'veg', 1, '#e83a2e', 'tomato', 2, 6);
baseCrop('potato', 'Potato', 'veg', 1.2, '#d8b078', 'potato', 2, 5);
baseCrop('carrot', 'Carrot', 'veg', 1.3, '#f2762e', 'carrot', 2, 5);
baseCrop('onion', 'Onion', 'veg', 1.4, '#e8dcc8', 'onion', 2, 5);
baseCrop('garlic', 'Garlic', 'veg', 1.4, '#f2ecdc', 'garlic', 2, 7);
baseCrop('cabbage', 'Cabbage', 'veg', 1, '#8fd07a', 'cabbage', 1, 6);
baseCrop('cucumber', 'Cucumber', 'veg', 1.1, '#57a85e', 'cucumber', 2, 5);
baseCrop('zucchini', 'Zucchini', 'veg', 1, '#3f9a52', 'zucchini', 2, 5);
baseCrop('eggplant', 'Eggplant', 'veg', 1.1, '#7a4ab0', 'eggplant', 2, 6);
baseCrop('beet', 'Beetroot', 'veg', 1.3, '#b02a4a', 'beet', 2, 5);
baseCrop('radish', 'Radish', 'veg', 1.8, '#f28aa8', 'radish', 3, 4);
baseCrop('turnip', 'Turnip', 'veg', 1.4, '#e8d8c8', 'turnip', 2, 5);
baseCrop('peanut', 'Peanut', 'veg', 1.2, '#d8b078', 'peanut', 2, 6);
baseCrop('pumpkinvine', 'Winter Squash', 'veg', 0.8, '#e8862e', 'squash', 1, 9);
// --- fruits ---
baseCrop('grape', 'Grape', 'fruit', 0.9, '#8a5fc0', 'grape', 2, 8);
baseCrop('strawberry', 'Strawberry', 'fruit', 1.2, '#e83a5a', 'strawberry', 2, 8);
baseCrop('blueberry', 'Blueberry', 'fruit', 1, '#4a6fd8', 'blueberry', 2, 8);
baseCrop('lemon', 'Lemon', 'fruit', 0.8, '#f2d94d', 'lemon', 2, 7);
baseCrop('orange', 'Orange', 'fruit', 0.8, '#f28a2e', 'orange', 2, 7);
baseCrop('banana', 'Banana', 'fruit', 0.9, '#f2dc6a', 'banana', 2, 7);
baseCrop('pineapple', 'Pineapple', 'fruit', 0.7, '#f2b234', 'pineapple', 1, 14, { tall: true });
baseCrop('mango', 'Mango', 'fruit', 0.8, '#f2a03a', 'mango', 2, 9);
baseCrop('peach', 'Peach', 'fruit', 0.9, '#f2a08a', 'peach', 2, 8);
baseCrop('plum', 'Plum', 'fruit', 0.9, '#7a3a8a', 'plum', 2, 8);
baseCrop('cherry', 'Cherry', 'fruit', 0.8, '#c81e3e', 'cherry', 3, 7);
baseCrop('olive', 'Olive', 'fruit', 0.8, '#6a8a3a', 'olive', 2, 8);
baseCrop('pear', 'Pear', 'fruit', 0.9, '#b8d86a', 'pear', 2, 7);
baseCrop('apple', 'Apple', 'fruit', 0.9, '#e83a2e', 'apple', 2, 7);
baseCrop('apricot', 'Apricot', 'fruit', 0.9, '#f2a05a', 'apricot', 2, 8);
baseCrop('kiwi', 'Kiwi', 'fruit', 1, '#8ab06a', 'kiwi', 2, 9);
baseCrop('fig', 'Fig', 'fruit', 1, '#8a5a9a', 'fig', 2, 9);
baseCrop('honeydew', 'Honeydew', 'fruit', 1, '#cfe8a8', 'honeydew', 1, 12);
baseCrop('dragonfruit', 'Dragonfruit', 'fruit', 0.7, '#e83a8a', 'dragonfruit', 1, 16);
baseCrop('passionfruit', 'Passionfruit', 'fruit', 0.9, '#a04ad8', 'passionfruit', 2, 9);
// --- sweet crops (sugarcane is the sugar source!) ---
baseCrop('sugarcane', 'Sugarcane', 'sweet', 1.1, '#bfe8a8', 'sugarcane', 2, 6, { tall: true, prefs: ['sand', 'grass', 'coral', 'swamp'] });
baseCrop('cocoa', 'Cocoa', 'sweet', 0.8, '#8a5a3a', 'cocoa', 1, 14);
baseCrop('vanilla', 'Vanilla', 'sweet', 0.9, '#f2ead0', 'vanilla', 1, 16, { prefs: ['leaf', 'bloom', 'grass'] });
baseCrop('sunflower', 'Sunflower', 'sweet', 1, '#ffd23e', 'sunflower', 2, 7, { tall: true });
baseCrop('coffee', 'Coffee', 'sweet', 0.9, '#6a3a28', 'coffee', 1, 13);
// --- spices & seasoning (!!) ---
baseCrop('pepper', 'Pepper', 'spice', 1, '#3a3a44', 'pepper', 2, 11, { ingName: 'Pepper' });
baseCrop('chilli', 'Chilli', 'spice', 1.1, '#e83a2e', 'chilli', 3, 9, { ingName: 'Chilli' });
baseCrop('ginger', 'Ginger', 'spice', 1.2, '#e8cf9a', 'ginger', 2, 10);
baseCrop('turmeric', 'Turmeric', 'spice', 1.2, '#f2a81e', 'turmeric', 2, 10);
baseCrop('cinnamon', 'Cinnamon', 'spice', 0.8, '#a86432', 'cinnamon', 1, 15);
baseCrop('nutmeg', 'Nutmeg', 'spice', 0.8, '#8a6a4a', 'nutmeg', 1, 15);
baseCrop('paprika', 'Paprika', 'spice', 1.1, '#c83a1e', 'paprika', 2, 10);
baseCrop('mustard', 'Mustard', 'spice', 1.3, '#f2d94d', 'mustard', 2, 8);
// --- herbs ---
baseCrop('mint', 'Mint', 'herb', 1.3, '#6ad8b8', 'mint', 2, 8);
baseCrop('basil', 'Basil', 'herb', 1.3, '#4ab86a', 'basil', 2, 8);
baseCrop('sage', 'Sage', 'herb', 1.2, '#9ab8a8', 'sage', 2, 8);
baseCrop('rosemary', 'Rosemary', 'herb', 1.1, '#5a8a6a', 'rosemary', 2, 8);
baseCrop('thyme', 'Thyme', 'herb', 1.3, '#7aa86a', 'thyme', 2, 8);
baseCrop('lavender', 'Lavender', 'herb', 1.1, '#a888e8', 'lavender', 1, 11);
baseCrop('honeyflower', 'Honeyflower', 'sweet', 1.1, '#ffd23e', 'honey', 2, 9, { prefs: ['bloom', 'grass', 'leaf'] });
defPantry('moonpetal', 'Moonpetal', 30); defPantry('starfruit', 'Starfruit', 34); defPantry('goldenkelp', 'Golden Kelp', 26); defPantry('bellbloom', 'Bellbloom', 32);
baseCrop('moonpetal', 'Moonpetal', 'weird', 1.3, '#c9a8ff', 'moonpetal', 2, 14, { prefs: ['void', 'shadow', 'mush'] });
baseCrop('starfruit', 'Starfruit', 'fruit', 1.2, '#ffd94d', 'starfruit', 2, 12, { prefs: ['sand', 'cloud', 'crystal'] });
baseCrop('goldenkelp', 'Golden Kelp', 'weird', 0.9, '#e8c832', 'goldenkelp', 3, 12, { prefs: ['coral', 'sand', 'grass'] });
baseCrop('bellbloom', 'Bellbloom', 'sweet', 1.1, '#7ad7e8', 'bellbloom', 2, 13, { prefs: ['bloom', 'grass', 'leaf'] });
baseCrop('tea', 'Tea Leaf', 'herb', 1, '#5a9a52', 'tea', 2, 9, { ingName: 'Tea' });
// --- weird & wonderful ---
baseCrop('mushroom', 'Mushroom', 'weird', 1.2, '#e8d8c8', 'mushroom', 2, 8, { prefs: ['mush', 'leaf', 'void'] });
baseCrop('aloe', 'Aloe', 'weird', 1.3, '#7ac8a8', 'aloe', 1, 10, { prefs: ['sand', 'coral'] });
baseCrop('pricklypear', 'Prickly Pear', 'weird', 1, '#8ad87a', 'pricklypear', 2, 8, { prefs: ['sand', 'ash'] });
baseCrop('kelp', 'Kelp', 'weird', 1.4, '#3a9a6a', 'kelp', 2, 5, { prefs: ['coral', 'sand', 'grass'] });
baseCrop('glowberry', 'Glowberry', 'weird', 1, '#7ae8f2', 'glowberry', 2, 12, { prefs: ['mush', 'void', 'crystal', 'shadow'] });
baseCrop('cotton', 'Cotton', 'weird', 1.1, '#f2f2e8', 'cotton', 2, 6);
// --- GENERATED VARIETIES: prefixes x beloved bases = hundreds more distinct crops to plant & harvest ---
(function buildVarieties() {
  const prefixes = ['Golden', 'Ember', 'Frost', 'Royal', 'Wild', 'Moon', 'Sun', 'Storm', 'Honey', 'Crystal', 'Ancient', 'Rainbow'];
  const varColors = ['#ffd23e', '#f2762e', '#bfe8ff', '#c9a8ff', '#8fd07a', '#e8e8f2', '#f2d94d', '#7ad7e8', '#f2a81e', '#67e8f9', '#d8c8a8', '#f28ad8'];
  const baseIds = ['pepper', 'chilli', 'tomato', 'potato', 'carrot', 'onion', 'strawberry', 'blueberry', 'grape', 'lemon', 'orange', 'apple', 'mango', 'rice', 'corn', 'ginger', 'mint', 'basil', 'sugarcane', 'cocoa'];
  let vi = 0;
  for (const pre of prefixes) {
    for (const bid of baseIds) {
      const b = CROP_BY_ID[bid];
      if (!b) continue;
      vi++;
      const id = pre.toLowerCase() + '_' + bid;
      addCrop({
        id: id, name: pre + ' ' + b.name, fam: b.fam,
        speed: Math.round(b.speed * (0.85 + (vi % 5) * 0.07) * 100) / 100,
        color: varColors[vi % varColors.length], tall: !!b.tall,
        ing: b.ing, amt: b.amt, xp: b.xp, prefs: b.prefs,
        y: { seeds: (b.y && b.y.seeds != null) ? b.y.seeds : 1 }
      });
    }
  }
})();
(function assignCropSeasons() { const sm = { grain: 0, veg: 0, fruit: 1, sweet: 1, spice: 2, herb: 1, weird: 3 }; for (const c of CROPS) c.season = sm[c.fam]; })();
function cropYieldText(def) {
  if (!def) return '';
  const p = [];
  const y = def.y || {};
  if (def.ing) p.push('+' + def.amt + ' ' + pantryName(def.ing));
  if (y.food) p.push('+' + y.food + ' FOOD');
  if (y.hunger) p.push('+' + y.hunger + ' FULLNESS');
  if (y.thirst) p.push('+' + y.thirst + ' WATER');
  if (y.meals) p.push('+' + y.meals + ' MEAL');
  if (y.mats) for (const k in y.mats) p.push('+' + y.mats[k] + ' ' + k.toUpperCase());
  if (y.seeds) p.push('+' + y.seeds + ' SEED');
  return p.join(' ');
}
/* Cooked seasoned dishes (stored in the pantry, eaten from LIFE). Buffs: w=damage, a=armor, b=speed, in seconds. */
const DISHES = {
  dish_sugarTart: { name: 'SUGAR BERRY TART', hunger: 82, heal: 0.30, thirst: 12, buff: 'a', secs: 150, val: 70 },
  dish_spicyRoast: { name: 'SPICY ROAST', hunger: 92, heal: 0.40, thirst: 0, buff: 'w', secs: 180, val: 120 },
  dish_emberStew: { name: 'EMBER PEPPER STEW', hunger: 98, heal: 0.45, thirst: 10, buff: 'w', secs: 180, val: 130 },
  dish_chilliFish: { name: 'CHILLI GRILLED FISH', hunger: 84, heal: 0.32, thirst: 6, buff: 'w', secs: 120, val: 100 },
  dish_glazedPumpkin: { name: 'GLAZED PUMPKIN PIE', hunger: 78, heal: 0.32, thirst: 8, buff: 'a', secs: 150, val: 75 },
  dish_melonSalad: { name: 'HONEY MELON SALAD', hunger: 70, heal: 0.25, thirst: 45, buff: 'b', secs: 150, val: 65 },
  dish_tomatoSoup: { name: 'TOMATO MINT SOUP', hunger: 68, heal: 0.22, thirst: 42, buff: 'b', secs: 120, val: 55 },
  dish_spicedPotato: { name: 'SPICED POTATO WEDGES', hunger: 76, heal: 0.25, thirst: 0, buff: 'w', secs: 90, val: 60 },
  dish_chilliPot: { name: 'CHILLI PEANUT POT', hunger: 88, heal: 0.35, thirst: 5, buff: 'w', secs: 150, val: 95 },
  dish_ricePudding: { name: 'VANILLA RICE PUDDING', hunger: 86, heal: 0.38, thirst: 14, buff: 'a', secs: 180, val: 110 },
  dish_cocoaCake: { name: 'COCOA SUGAR CAKE', hunger: 90, heal: 0.42, thirst: 8, buff: 'a', secs: 180, val: 120 },
  dish_gingerCake: { name: 'GINGERGLAZE CAKE', hunger: 82, heal: 0.32, thirst: 10, buff: 'b', secs: 150, val: 85 },
  dish_goldenStew: { name: 'GOLDEN TURMERIC STEW', hunger: 94, heal: 0.50, thirst: 10, buff: 'a', secs: 150, val: 125 },
  dish_lemonSalad: { name: 'LEMON OLIVE SALAD', hunger: 66, heal: 0.22, thirst: 38, buff: 'b', secs: 180, val: 60 },
  dish_garlicRoast: { name: 'GARLIC HERB ROAST', hunger: 92, heal: 0.40, thirst: 4, buff: 'w', secs: 150, val: 115 },
  dish_applePie: { name: 'CINNAMON APPLE PIE', hunger: 90, heal: 0.40, thirst: 8, buff: 'a', secs: 180, val: 120 },
  dish_pepperCorn: { name: 'PEPPER CORN FEAST', hunger: 96, heal: 0.42, thirst: 6, buff: 'w', secs: 180, val: 130 },
  dish_strawJam: { name: 'STRAWBERRY JAM TART', hunger: 80, heal: 0.30, thirst: 12, buff: 'b', secs: 120, val: 75 },
  dish_gingerFish: { name: 'GINGERGLAZE FISH', hunger: 86, heal: 0.34, thirst: 6, buff: 'a', secs: 120, val: 105 },
  dish_pepperSoup: { name: 'PEPPER PEARL SOUP', hunger: 80, heal: 0.30, thirst: 30, buff: 'w', secs: 120, val: 80 },
  dish_honeyCake: { name: 'HONEY CLOVER CAKE', hunger: 88, heal: 0.40, thirst: 10, buff: 'b', secs: 180, val: 115 },
};
const CRAFTS = [
  { id: 'rod', name: 'BAMBOO ROD (GRADE 0)', desc: 'Fish at ponds or blue water - hold MINE near water', rodGrade: 0, unique: false, cost: { gold: 0, mats: { wood: 6 }, items: {} } },
  { id: 'rod1', name: 'OAK ROD (GRADE 1)', desc: 'Faster bites, better fish than bamboo', rodGrade: 1, unique: false, cost: { gold: 0, mats: { wood: 10, cloth: 2 }, items: {} } },
  { id: 'rod2', name: 'IRON ROD (GRADE 2)', desc: 'Fast bites, rare fish worth gold', rodGrade: 2, unique: false, cost: { gold: 80, mats: { iron: 3, wood: 5 }, items: {} } },
  { id: 'rod3', name: 'CRYSTAL ROD (GRADE 3)', desc: 'Very fast bites, rare fish often', rodGrade: 3, unique: false, cost: { gold: 250, mats: { crystal: 3, iron: 2 }, items: {} } },
  { id: 'rod4', name: 'VOID ROD (GRADE 4)', desc: 'Blazing bites, rare fish most casts', rodGrade: 4, unique: false, cost: { gold: 700, mats: { voidstone: 3, crystal: 3 }, items: {} } },
  { id: 'rod5', name: 'INFINITY ROD (GRADE 5)', desc: 'Near-instant bites, rare fish almost every cast', rodGrade: 5, unique: false, cost: { gold: 2000, mats: { infinity: 3, voidstone: 3 }, items: {} } },
  { id: 'bedroll', name: 'BEDROLL', desc: 'Sleep anywhere, anytime', unique: true, cost: { gold: 0, mats: { wood: 4, cloth: 3 }, items: {} } },
  { id: 'waterskin', name: 'WATERSKIN', desc: 'Carries 5 drinks, refill at ponds/camp/rain', unique: true, cost: { gold: 0, mats: { cloth: 3 }, items: {} } },
  { id: 'backpack', name: 'BACKPACK', desc: '+25 max HP, +speed', unique: true, cost: { gold: 60, mats: { wood: 3, cloth: 5 }, items: {} } },
  { id: 'lantern', name: 'LANTERN', desc: 'Bigger light at night', unique: true, cost: { gold: 120, mats: { iron: 2 }, items: {} } },
  { id: 'flute', name: 'FLUTE', desc: 'Play music, calm animals', unique: true, cost: { gold: 0, mats: { wood: 8 }, items: {} } },
  { id: 'shovel', name: 'SHOVEL', desc: 'Better treasure from dig spots', unique: true, cost: { gold: 0, mats: { wood: 4, stone: 3 }, items: {} } },
  { id: 'hoe', name: 'HOE (FARM TOOL)', desc: 'Unlocks the HOE tool (key 4 / tap HOE below): hold near a crop to till it - +30% growth and +1 bonus harvest!', unique: true, cost: { gold: 0, mats: { wood: 4, stone: 3, iron: 1 }, items: {} } },
  { id: 'wateringCan', name: 'WATERING CAN', desc: 'Carries 6 waters. Stand by a dry crop and hold HAND to water it (watered crops grow 55% faster). Refill at ponds, blue water, camp or rain.', unique: true, cost: { gold: 0, mats: { wood: 3, iron: 2, cloth: 1 }, items: {} } },
  { id: 'homeCharm', name: 'HOMEWARD CHARM', desc: 'Use in BAG: flare instantly home to camp (45s cooldown). For when the deep is too deep.', unique: true, cost: { gold: 120, mats: { crystal: 2 }, items: {} } },
  { id: 'sign', name: 'WOODEN SIGN', desc: 'Placeable: stand by it and tap HIT/MINE to cycle its message (last tap picks it back up)', unique: false, cost: { gold: 0, mats: { wood: 2 }, items: {} } },
  { id: 'sprinkler', name: 'SPRINKLER', desc: 'Placeable: crops within reach stay watered all by themselves', unique: false, cost: { gold: 80, mats: { iron: 3, wood: 4 }, items: {} } },
  { id: 'beehive', name: 'BEEHIVE', desc: 'Placeable: bees gather honey inside - come back and tap to collect (max 3)', unique: false, cost: { gold: 60, mats: { wood: 8, cloth: 2 }, items: {} } },
  { id: 'crate', name: 'STORAGE CRATE', desc: 'Placeable STOREHOUSE: stand within reach, open LIFE and deposit/withdraw materials and pantry goods', unique: false, cost: { gold: 100, mats: { wood: 10, iron: 2 }, items: {} } },
  { id: 'warppad', name: 'WARP PAD', desc: 'Placeable rune pad: place TWO, then stand on one and tap HIT/MINE to warp to its twin', unique: false, cost: { gold: 200, mats: { crystal: 3, stone: 6 }, items: {} } },
  { id: 'cauldron', name: 'ALCHEMY CAULDRON', desc: 'Placeable: stand within reach to brew TONICS in the LIFE tab (strong timed buffs)', unique: false, cost: { gold: 250, mats: { iron: 4, crystal: 2 }, items: {} } },
  { id: 'totem', name: 'PROSPECTOR TOTEM', desc: 'Placeable: hums when ore is near and points you to the closest veins', unique: false, cost: { gold: 150, mats: { wood: 6, crystal: 2 }, items: {} } },
  { id: 'bellshrine', name: 'BELL SHRINE', desc: 'Placeable shrine of the Ninth Bell: at LEVEL 12+ stand here and ASCEND for Echoes + permanent relics (endless progression!)', unique: false, cost: { gold: 300, mats: { crystal: 3, starshard: 2, stone: 8 }, items: {} } },
  { id: 'campfire', name: 'CAMPFIRE', desc: 'Placeable: cook and warm light', unique: false, cost: { gold: 0, mats: { wood: 5, stone: 5 }, items: {} } },
  { id: 'tent', name: 'TENT', desc: 'Placeable: sleep anywhere', unique: false, cost: { gold: 0, mats: { wood: 8, cloth: 4 }, items: {} } },
  { id: 'torch', name: 'TORCH', desc: 'Placeable night light', unique: false, cost: { gold: 0, mats: { wood: 2, cloth: 1 }, items: {} } },
  { id: 'fence', name: 'FENCE', desc: 'Placeable: build your base', unique: false, cost: { gold: 0, mats: { wood: 3 }, items: {} } },
  { id: 'barrel', name: 'BARREL', desc: 'Placeable storage decor', unique: false, cost: { gold: 0, mats: { wood: 6 }, items: {} } },
  { id: 'table', name: 'TABLE', desc: 'Placeable furniture decor', unique: false, cost: { gold: 0, mats: { wood: 6 }, items: {} } },
  { id: 'scarecrow', name: 'SCARECROW', desc: 'Placeable: crops near your base grow 35% faster', unique: false, cost: { gold: 0, mats: { wood: 8, cloth: 2 }, items: {} } },
  { id: 'wall', name: 'STONE WALL', desc: 'Placeable solid wall: raise a house, block paths', unique: false, cost: { gold: 0, mats: { stone: 6 }, items: {} } },
  { id: 'floor', name: 'WOOD FLOOR', desc: 'Placeable floor tile for your base', unique: false, cost: { gold: 0, mats: { wood: 4 }, items: {} } },
  { id: 'lamp', name: 'LAMP POST', desc: 'Placeable warm light for your base', unique: false, cost: { gold: 0, mats: { wood: 3, crystal: 1 }, items: {} } },
  { id: 'bench', name: 'BENCH', desc: 'Placeable seat decor', unique: false, cost: { gold: 0, mats: { wood: 5 }, items: {} } },
  { id: 'flower', name: 'FLOWER POT', desc: 'Placeable garden decor', unique: false, cost: { gold: 0, mats: { herb: 2, stone: 1 }, items: {} } },
  { id: 'house', name: 'HOUSE', desc: 'Placeable KINGDOM building (+3 kingdom score) - a real home for your town', unique: false, cost: { gold: 150, mats: { wood: 14, stone: 8 }, items: {} } },
  { id: 'barn', name: 'BARN', desc: 'Placeable KINGDOM building (+2) - store the harvest, house the animals', unique: false, cost: { gold: 100, mats: { wood: 12, cloth: 3 }, items: {} } },
  { id: 'windmill', name: 'WINDMILL', desc: 'Placeable KINGDOM building (+3) - crops in this dimension grow 30% faster', unique: false, cost: { gold: 250, mats: { wood: 12, stone: 6, cloth: 4 }, items: {} } },
  { id: 'market', name: 'MARKET STALL', desc: 'Placeable KINGDOM building (+4) - your town starts trading', unique: false, cost: { gold: 300, mats: { wood: 10, gold: 6, cloth: 4 }, items: {} } },
  { id: 'tower', name: 'CASTLE TOWER', desc: 'Placeable KINGDOM building (+5) - raise your colors over the realm', unique: false, cost: { gold: 500, mats: { stone: 18, crystal: 4 }, items: {} } },
  { id: 'elixir', name: 'ELIXIR', desc: 'Use in Bag: heals 60% HP + restores food/water', unique: false, cost: { gold: 0, mats: { crystal: 2 }, items: { part_ecto: 2, part_venom: 1 } } },
  { id: 'wardCharm', name: 'WARD CHARM', desc: 'Permanent: +defense (monster parts)', unique: true, cost: { gold: 0, mats: {}, items: { part_hide: 3, part_scale: 1 } } },
  { id: 'horseshoe', name: 'LUCKY HORSESHOE', desc: 'Permanent: +5% crit (monster parts)', unique: true, cost: { gold: 0, mats: {}, items: { part_relic: 2, part_feather: 2 } } },
  { id: 'featherCape', name: 'FEATHER CAPE', desc: 'Permanent: +speed (monster parts)', unique: true, cost: { gold: 0, mats: { cloth: 2 }, items: { part_feather: 4 } } },
  { id: 'bandage', name: 'BANDAGE', desc: 'Use in Bag: heals 35% HP instantly', unique: false, cost: { gold: 0, mats: { cloth: 1, herb: 1 }, items: {} } },
  { id: 'blockWood', name: 'WOOD BLOCK', desc: 'Placeable solid block (HAND tool) - build walls, floors, houses', unique: false, cost: { gold: 0, mats: { wood: 3 }, items: {} } },
  { id: 'blockStone', name: 'STONE BLOCK', desc: 'Placeable solid block (HAND tool)', unique: false, cost: { gold: 0, mats: { stone: 3 }, items: {} } },
  { id: 'blockIron', name: 'IRON BLOCK', desc: 'Placeable solid block (HAND tool)', unique: false, cost: { gold: 0, mats: { iron: 2, stone: 1 }, items: {} } },
  { id: 'blockGold', name: 'GOLD BLOCK', desc: 'Placeable shiny solid block (HAND tool)', unique: false, cost: { gold: 0, mats: { gold: 2 }, items: {} } },
  { id: 'blockCrystal', name: 'CRYSTAL BLOCK', desc: 'Placeable glowing solid block (HAND tool)', unique: false, cost: { gold: 0, mats: { crystal: 2 }, items: {} } },
  { id: 'blockVoid', name: 'VOID BLOCK', desc: 'Placeable dark solid block (HAND tool)', unique: false, cost: { gold: 0, mats: { voidstone: 2 }, items: {} } },
];
const COOKS = [
  { id: 'mealMeat', name: 'ROASTED MEAT MEAL', need: { meat: 2 }, yieldAmt: 1 },
  { id: 'mealFish', name: 'GRILLED FISH MEAL', need: { fish: 2 }, yieldAmt: 1 },
  { id: 'mealTart', name: 'BERRY TART MEAL', need: { food: 2 }, yieldAmt: 1 },
  { id: 'mealStew', name: 'HEARTY STEW (2 MEALS)', need: { meat: 1, fish: 1, food: 1 }, yieldAmt: 2 },
  { id: 'mealFeast', name: 'ROYAL FEAST (3 MEALS)', need: { meat: 1, fish: 1, food: 2 }, yieldAmt: 3 },
  { id: 'mealPie', name: 'PUMPKIN PIE MEAL', need: { seeds: 2 }, yieldAmt: 1 },
  // --- seasoning & processing ---
  { id: 'millSugar', name: 'MILL SUGAR', need: { sugarcane: 2 }, yieldAmt: 1, dish: 'sugar', mill: true, desc: 'Crush 2 farm-harvested SUGARCANE (sweet crop) into 1 SUGAR. No campfire needed - a millstone will do.' },
  // --- seasoned dishes: farm produce + sugar/spices, far stronger than plain meals ---
  { id: 'cookSugarTart', name: 'SUGAR BERRY TART', need: { food: 2, sugar: 1 }, yieldAmt: 1, dish: 'dish_sugarTart', seasoned: true },
  { id: 'cookSpicyRoast', name: 'SPICY ROAST', need: { meat: 2, chilli: 1, pepper: 1 }, yieldAmt: 1, dish: 'dish_spicyRoast', seasoned: true },
  { id: 'cookEmberStew', name: 'EMBER PEPPER STEW', need: { meat: 1, food: 1, pepper: 1, chilli: 1 }, yieldAmt: 1, dish: 'dish_emberStew', seasoned: true },
  { id: 'cookChilliFish', name: 'CHILLI GRILLED FISH', need: { fish: 2, chilli: 1 }, yieldAmt: 1, dish: 'dish_chilliFish', seasoned: true },
  { id: 'cookGlazedPumpkin', name: 'GLAZED PUMPKIN PIE', need: { seeds: 2, sugar: 1 }, yieldAmt: 1, dish: 'dish_glazedPumpkin', seasoned: true },
  { id: 'cookMelonSalad', name: 'HONEY MELON SALAD', need: { food: 2, sugar: 1, mint: 1 }, yieldAmt: 1, dish: 'dish_melonSalad', seasoned: true },
  { id: 'cookTomatoSoup', name: 'TOMATO MINT SOUP', need: { tomato: 2, mint: 1 }, yieldAmt: 1, dish: 'dish_tomatoSoup', seasoned: true },
  { id: 'cookSpicedPotato', name: 'SPICED POTATO WEDGES', need: { potato: 2, pepper: 1 }, yieldAmt: 1, dish: 'dish_spicedPotato', seasoned: true },
  { id: 'cookChilliPot', name: 'CHILLI PEANUT POT', need: { peanut: 2, chilli: 1, food: 1 }, yieldAmt: 1, dish: 'dish_chilliPot', seasoned: true },
  { id: 'cookRicePudding', name: 'VANILLA RICE PUDDING', need: { rice: 2, sugar: 1, vanilla: 1 }, yieldAmt: 1, dish: 'dish_ricePudding', seasoned: true },
  { id: 'cookCocoaCake', name: 'COCOA SUGAR CAKE', need: { cocoa: 2, sugar: 1, food: 1 }, yieldAmt: 1, dish: 'dish_cocoaCake', seasoned: true },
  { id: 'cookGingerCake', name: 'GINGERGLAZE CAKE', need: { ginger: 1, sugar: 1, food: 1 }, yieldAmt: 1, dish: 'dish_gingerCake', seasoned: true },
  { id: 'cookGoldenStew', name: 'GOLDEN TURMERIC STEW', need: { meat: 1, carrot: 1, potato: 1, turmeric: 1 }, yieldAmt: 1, dish: 'dish_goldenStew', seasoned: true },
  { id: 'cookLemonSalad', name: 'LEMON OLIVE SALAD', need: { lemon: 2, olive: 1, mint: 1 }, yieldAmt: 1, dish: 'dish_lemonSalad', seasoned: true },
  { id: 'cookGarlicRoast', name: 'GARLIC HERB ROAST', need: { meat: 1, garlic: 1, basil: 1 }, yieldAmt: 1, dish: 'dish_garlicRoast', seasoned: true },
  { id: 'cookApplePie', name: 'CINNAMON APPLE PIE', need: { apple: 2, sugar: 1, cinnamon: 1 }, yieldAmt: 1, dish: 'dish_applePie', seasoned: true },
  { id: 'cookPepperCorn', name: 'PEPPER CORN FEAST', need: { corn: 2, pepper: 1, meat: 1 }, yieldAmt: 1, dish: 'dish_pepperCorn', seasoned: true },
  { id: 'cookStrawJam', name: 'STRAWBERRY JAM TART', need: { strawberry: 2, sugar: 1 }, yieldAmt: 1, dish: 'dish_strawJam', seasoned: true },
  { id: 'cookGingerFish', name: 'GINGERGLAZE FISH', need: { fish: 2, ginger: 1 }, yieldAmt: 1, dish: 'dish_gingerFish', seasoned: true },
  { id: 'cookPepperSoup', name: 'PEPPER PEARL SOUP', need: { potato: 1, pepper: 1, food: 1 }, yieldAmt: 1, dish: 'dish_pepperSoup', seasoned: true },
  { id: 'cookHoneyCake', name: 'HONEY CLOVER CAKE', need: { honey: 2, food: 1, sugar: 1 }, yieldAmt: 1, dish: 'dish_honeyCake', seasoned: true },
];
const BREWS = [
  { kind: 'w', name: 'STRENGTH BREW', desc: '+30% damage, 3 min', cost: { gold: 0, mats: { crystal: 1 }, items: { meat: 2 } } },
  { kind: 'a', name: 'STONESKIN BREW', desc: '-30% damage taken, 3 min', cost: { gold: 0, mats: { stone: 5 }, items: { food: 1 } } },
  { kind: 'b', name: 'SWIFT BREW', desc: '+25% speed, 3 min', cost: { gold: 0, mats: { wood: 3 }, items: { food: 2 } } },
];
/* ================= EXPANSION 10: TIDEKEEPER LORE, SKILLS, TONICS, MASTERIES, QUESTLINE, RANKS, JOBS ================= */
const PAGE_TEXTS = [
  'PAGE I - I did not build the bell. I found it where the sea is deepest and the water forgets the sun. It was already ringing.',
  'PAGE II - Nine hundred years the Drowned Dark has pressed against the sound. Nine hundred years I kept my hand upon the rope.',
  'PAGE III - The crack came not from a blow but from silence. One year no new hero came to take the watch, and the bell heard its own echo, and broke.',
  'PAGE IV - I broke it myself before the end, lest the Dark learn its language. Two fragments. Eight pages. That is the whole of the key.',
  'PAGE V - The fragments fell true to the realm\'s habit: into the teeth of hoarders. Bosses keep what the sea casts up. It is their nature, and their doom.',
  'PAGE VI - My pages ride the foam into chest and claw. Elites carry them like seeds in their pockets. Kill gently; read thoroughly.',
  'PAGE VII - When the bell rings sound again, the cold middle will warm, the moon will close its red eye, and new heroes will dream of a shore that was never drowned.',
  'PAGE VIII - Ring two fragments and one willing heart. Then sail further. The realm is long, and the tea is on. - A., Tidekeeper',
];
function maybeDropTidePage(x, y, chance) {
  if ((S.tidePages || 0) >= 8) return;
  if (Math.random() < chance) {
    S.tidePages = (S.tidePages || 0) + 1; S.stats.pagesFound = (S.stats.pagesFound || 0) + 1;
    floater(x, y - 30, 'TIDE PAGE ' + S.tidePages + '/8', '#7ad7e8', 14);
    toast('A TIDE PAGE washes loose! Read the Tidekeeper\'s journal in LIFE > BOOKS (' + S.tidePages + '/8)', 'good');
    sfx('quest');
  }
}
function readTidePage() {
  initAudio();
  S.pagesRead = S.pagesRead || [];
  if ((S.tidePages || 0) <= 0) { toast('No tide pages yet - elites, bosses and chests carry them', 'bad'); return; }
  let idx = -1;
  for (let i = 0; i < Math.min(8, S.tidePages); i++) if (S.pagesRead.indexOf(i) < 0) { idx = i; break; }
  if (idx < 0) { toast('All found pages read. ' + PAGE_TEXTS[0], 'good'); return; }
  S.pagesRead.push(idx);
  gainXp(20);
  setStoryFlag('tidepage' + idx, true, PAGE_TEXTS[idx]);
  toast(PAGE_TEXTS[idx], 'good');
  sfx('book');
  save();
}
function nearStructure(type, r) {
  for (const st of (S.structures || [])) if (st.type === type && (st.dim || 'overworld') === curDimKey() && dist2(S.x, S.y, st.x, st.y) < r * r) return st;
  return null;
}
const SKILL_DEFS = [
  { id: 'might', tree: 'WARRIOR', name: 'MIGHT', desc: '+6% damage per rank', max: 3 },
  { id: 'fury', tree: 'WARRIOR', name: 'FURY', desc: '+3% crit chance per rank', max: 3 },
  { id: 'bulwark', tree: 'WARRIOR', name: 'BULWARK', desc: '+12 max HP and armor per rank', max: 3 },
  { id: 'greed', tree: 'WARRIOR', name: 'GREED', desc: '+8% gold from everything per rank', max: 3 },
  { id: 'swiftness', tree: 'ROAMER', name: 'SWIFTNESS', desc: '+run speed per rank', max: 3 },
  { id: 'lucky', tree: 'ROAMER', name: 'LUCKY', desc: 'Monsters drop gems for you per rank', max: 3 },
  { id: 'prospector', tree: 'ROAMER', name: 'PROSPECTOR', desc: '+pick power and bonus ore per rank', max: 3 },
  { id: 'nightwalker', tree: 'ROAMER', name: 'NIGHTWALKER', desc: '+damage with the sword after dark per rank', max: 3 },
  { id: 'deepdiver', tree: 'ROAMER', name: 'DEEPDIVER', desc: '-25% freezing-water damage per rank', max: 3 },
  { id: 'greenthumb', tree: 'HOMESTEADER', name: 'GREEN THUMB', desc: '+crop growth per rank', max: 3 },
  { id: 'animalfriend', tree: 'HOMESTEADER', name: 'ANIMAL FRIEND', desc: '+pet damage per rank', max: 3 },
  { id: 'beastmaster', tree: 'HOMESTEADER', name: 'BEASTMASTER', desc: 'Pets gain up to +50% XP per rank (evolve faster)', max: 3 },
  { id: 'forager', tree: 'HOMESTEADER', name: 'FORAGER', desc: 'Chance of bonus harvest yield per rank', max: 3 },
  { id: 'homebody', tree: 'HOMESTEADER', name: 'HOMEBODY', desc: 'Sleep restores more per rank, even rough camp', max: 3 },
];
function spendSkill(id) {
  initAudio();
  const def = SKILL_DEFS.find(function (s) { return s.id === id; });
  if (!def) return;
  const rank = (S.skills && S.skills[id]) || 0;
  if (rank >= def.max) { toast(def.name + ' is already mastered (rank ' + def.max + ')', 'bad'); return; }
  if (!((S.points || 0) > 0)) { toast('No skill points - level up or work out daily at camp (LIFE > SURVIVAL)', 'bad'); return; }
  S.points--; S.skills = S.skills || {}; S.skills[id] = rank + 1;
  calcPlayer();
  toast(def.name + ' rank ' + (rank + 1) + ' learned! Points left: ' + S.points, 'good');
  sfx('level');
  burst(S.x, S.y - 10, '#ffd94d', 18, 140, 4, 0.6);
  save();
}
const TONICS = [
  { id: 'ember', name: 'EMBER TONIC', desc: '+30% damage for 4 min', cost: { gold: 0, mats: { crystal: 1 }, items: { part_venom: 1 } }, buffs: { w: 240 } },
  { id: 'stone', name: 'STONE TONIC', desc: '-30% damage taken for 4 min', cost: { gold: 0, mats: { stone: 5 }, items: { herb: 2 } }, buffs: { a: 240 } },
  { id: 'swift', name: 'SWIFT TONIC', desc: '+25% speed for 4 min', cost: { gold: 0, mats: { cloth: 2 }, items: { herb: 1 } }, buffs: { b: 240 } },
  { id: 'giant', name: 'GIANT TONIC', desc: 'Heal 50% HP now, +armor and damage for 2 min', cost: { gold: 0, mats: { crystal: 2 }, items: { meat: 2 } }, buffs: { a: 120, w: 120 }, heal: 0.5 },
];
/* ---- EXPANSION 11: Echo relics (permanent prestige powers) + gear sets ---- */
const ECHO_RELICS = [
  { id: 'might', name: 'MIGHT ECHO', desc: '+5% damage per level', cost: 2, max: 5 },
  { id: 'vitality', name: 'VITALITY ECHO', desc: '+10 max HP per level', cost: 2, max: 5 },
  { id: 'greed', name: 'GREED ECHO', desc: '+6% gold per level', cost: 2, max: 5 },
  { id: 'scholar', name: 'SCHOLAR ECHO', desc: '+6% XP per level', cost: 2, max: 5 },
  { id: 'fortune', name: 'FORTUNE ECHO', desc: 'Monsters drop gems: +2% chance per level', cost: 3, max: 5 },
  { id: 'swift', name: 'SWIFT ECHO', desc: '+4 run speed per level', cost: 2, max: 5 },
  { id: 'harvest', name: 'HARVEST ECHO', desc: '+5% chance of bonus ore per level', cost: 3, max: 5 },
  { id: 'lifesteal', name: 'LIFESTEAL ECHO', desc: 'Every kill heals 1% max HP per level', cost: 4, max: 5 },
];
const GEAR_SETS = [
  { id: 'tide', name: 'TIDEBORN', desc: '2pc: +12% damage, +15% gold (4pc doubles)' },
  { id: 'ember', name: 'EMBER COURT', desc: '2pc: burning trail (4pc doubles)' },
  { id: 'bloom', name: 'BLOOMWARDEN', desc: '2pc: +30 HP (4pc doubles)' },
  { id: 'storm', name: 'STORMCALLER', desc: '2pc: +6% crit (4pc doubles)' },
  { id: 'void', name: 'VOIDBOUND', desc: '2pc: +3% lifesteal (4pc doubles)' },
];
function gearSetCounts() {
  const counts = {};
  if (S.gearEq && S.gear) for (const slot of GEAR_SLOTS) {
    const idx = S.gearEq[slot];
    if (idx == null || idx < 0 || idx >= S.gear.length) continue;
    const it = S.gear[idx];
    if (it && it.slot === slot && it.set) counts[it.set] = (counts[it.set] || 0) + 1;
  }
  return counts;
}
function maybeShinyFish(fx, fy, fishId) {
  if (Math.random() >= 0.05) return false;
  S.stats.shinyCaught = (S.stats.shinyCaught || 0) + 1;
  S.shinyFish = S.shinyFish || [];
  if (S.shinyFish.indexOf(fishId) < 0) S.shinyFish.push(fishId);
  const gv = 400 + Math.round(depthAt(S.x, S.y)) * 50;
  gainGold(gv, fx, fy - 44);
  floater(fx, fy - 60, 'SHINY CATCH! +' + fmt(gv) + ' GOLD', '#ffe99a', 16);
  toast('A SHINY fish! It sparkles like a handful of stars (+' + fmt(gv) + ' gold). Shiny collection: ' + S.shinyFish.length + ' kinds.', 'good');
  sfx('level');
  burst(fx, fy - 10, '#ffe99a', 24, 200, 4, 0.8);
  return true;
}
function brewTonic(id) {
  initAudio();
  const t = TONICS.find(function (x) { return x.id === id; });
  if (!t) return;
  if (!nearStructure('cauldron', 180)) { toast('Tonics need your CAULDRON - craft and place one first (LIFE > CRAFTING)', 'bad'); return; }
  if (!payCost(t.cost)) { toast('Not enough ingredients for ' + t.name, 'bad'); return; }
  S.buffs = S.buffs || { w: 0, a: 0, b: 0 };
  for (const k in t.buffs) S.buffs[k] = Math.max(S.buffs[k] || 0, t.buffs[k]);
  if (t.heal) healPlayer(t.heal, 'GIANT TONIC');
  S.stats.tonicsBrewed = (S.stats.tonicsBrewed || 0) + 1;
  burst(S.x, S.y - 8, '#7dff9a', 20, 130, 4, 0.6);
  toast(t.name + ' drunk! ' + t.desc, 'good');
  sfx('heal');
  save();
}
function cookMastery() { return clamp(1 + Math.floor(((S.stats.cooked || 0)) / 15), 1, 5); }
function fishMastery() { return clamp(1 + Math.floor(((S.stats.fishCaught || 0)) / 20), 1, 5); }
function farmMastery() { return clamp(1 + Math.floor(((S.stats.harvested || 0)) / 25), 1, 5); }
const QUESTLINE_DEFS = [
  { title: 'SALT IN THE AIR', desc: 'Swim in freezing water until the cold bites deep (3s in cold water)', lore: 'The sea keeps its cold heart still. Swim until your teeth ache - that is where she listened.', check: function () { return (S.stats.coldSwims || 0) >= 3; }, prog: function () { return 'Cold-water time: ' + Math.round(S.stats.coldSwims || 0) + '/3s'; } },
  { title: 'PAGES OF THE TIDE', desc: 'Find 3 of the Tidekeeper\'s journal pages (elites, bosses, chests)', lore: 'Her journal scatters like foam. Elites carry the pages like seeds in their pockets.', check: function () { return (S.tidePages || 0) >= 3; }, prog: function () { return 'Pages: ' + (S.tidePages || 0) + '/3'; } },
  { title: 'THE DROWNED GARDEN', desc: 'Harvest 5 crops grown on dark FERTILE ground', lore: 'Where the soil darkens, the old gardens remember rain. The drowned beds still feed anyone who tends them.', check: function () { return (S.stats.darkHarvests || 0) >= 5; }, prog: function () { return 'Fertile harvests: ' + (S.stats.darkHarvests || 0) + '/5'; } },
  { title: 'A FRAGMENT OF THE BELL', desc: 'Defeat bosses until one drops a bell fragment', lore: 'Bosses hoard the fragments the way dragons hoard anything bright. Break one. Take one.', check: function () { return (S.stats.bellFragments || 0) >= 1; }, prog: function () { return 'Fragments: ' + (S.stats.bellFragments || 0) + '/1'; } },
  { title: 'LANTERN NIGHT', desc: 'Put down 5 night creatures (zombies/skeletons after dark)', lore: 'The night shift tests the watch. Hold the lantern high and count the pawns of the Dark as they fall.', check: function () { return (S.stats.nightKills || 0) >= 5; }, prog: function () { return 'Night kills: ' + (S.stats.nightKills || 0) + '/5'; } },
  { title: 'HEART OF THE SEA', desc: 'Catch a DEEP-SEA FISH from the cold middle of a great sea', lore: 'Deep fish live where the water turns to glass-cold. Catch one gleaming thing from the middle of the sea.', check: function () { return (S.stats.deepFish || 0) >= 1; }, prog: function () { return (S.stats.deepFish || 0) >= 1 ? 'Caught!' : 'No deep-sea fish yet - fish the cold middle'; } },
  { title: 'THE SECOND FRAGMENT', desc: 'Break another boss for the second bell fragment', lore: 'One fragment hums. Two fragments harmonise. The realm is listening again.', check: function () { return (S.stats.bellFragments || 0) >= 2; }, prog: function () { return 'Fragments: ' + (S.stats.bellFragments || 0) + '/2'; } },
  { title: 'RING THE NINTH BELL', desc: 'Return to the cold middle (20s freezing water) with 3+ bosses defeated', lore: 'Stand where she stood, in water cold enough to ring. The Dark is listening for the old sound.', check: function () { return (S.stats.coldSwims || 0) >= 20 && (S.defeatedBosses || 0) >= 3; }, prog: function () { return 'Cold time ' + Math.round(S.stats.coldSwims || 0) + '/20s - Bosses ' + (S.defeatedBosses || 0) + '/3'; } },
];
function advanceQuestline() {
  if (!S.questline || S.questline.done) return;
  const st = QUESTLINE_DEFS[S.questline.stage];
  if (!st) return;
  if (!st.check()) return;
  const stage = S.questline.stage;
  const goldAmt = 150 + stage * 120;
  S.gold += goldAmt; S.stats.goldEarned = (S.stats.goldEarned || 0) + goldAmt;
  gainXp(40 + stage * 30);
  setStoryFlag('tide' + stage, true, 'THE TIDEKEEPER - ' + st.title + ': ' + st.lore);
  toast('TIDEKEEPER: "' + st.title + '" complete! +' + fmt(goldAmt) + ' gold. ' + st.lore, 'good');
  sfx('quest');
  S.questline.stage++;
  if (S.questline.stage >= QUESTLINE_DEFS.length) {
    S.questline.done = true;
    S.owned = S.owned || {}; S.owned.bellRelic = true;
    gainGems(10);
    setStoryFlag('tidekeeper', true, 'THE NINTH BELL RINGS AGAIN. Aelith\'s fragment hums against your heart: +8% damage, +15 HP, stouter armor, forever. The Dark closes its red eye - for now. Sail further.');
    toast('THE NINTH BELL RINGS AGAIN! You carry the BELLCROWN RELIC forever (+damage, +HP, +armor). The cold middle warms a finger\'s width.', 'good');
    sfx('level');
    burst(S.x, S.y - 10, '#ffd94d', 40, 220, 5, 1);
    calcPlayer();
  }
  save();
}
const RANKS = [
  { t: 'NOVICE', min: 0 }, { t: 'VOYAGER', min: 150 }, { t: 'PATHFINDER', min: 400 },
  { t: 'TIDEWALKER', min: 900 }, { t: 'LEGEND OF THE NINTH BELL', min: 1800 },
];
function rankScore() {
  let s = 0;
  try { s += depthAt(S.x, S.y) * 8; } catch (e) {}
  s += (S.defeatedBosses || 0) * 6 + (S.stats.kills || 0) * 0.05;
  s += ((S.dexFish || []).length + (S.dexCrops || []).length + (S.dexBiomes || []).length + (S.seenMobs || []).length) * 2;
  s += (S.tidePages || 0) * 20 + (S.stats.jobsDone || 0) * 3 + (S.delveBest || 0) * 4 + (S.rushBest || 0) * 6 + (S.ascensions || 0) * 400 + (S.stats.huntsDone || 0) * 10;
  return Math.floor(s);
}
function rankIdx() { const sc = rankScore(); let r = 0; for (let i = 0; i < RANKS.length; i++) if (sc >= RANKS[i].min) r = i; return r; }
function genJobs() {
  const kinds = ['gather', 'deliver', 'slay', 'build', 'fish', 'harvest'];
  const picked = [];
  while (picked.length < 3) { const k = kinds[Math.floor(Math.random() * kinds.length)]; if (picked.indexOf(k) < 0) picked.push(k); }
  const depth = depthAt(S.x, S.y);
  S.jobs = { day: S.dayCount, list: picked.map(function (kind) {
    const j = { kind: kind, base: 0, amt: 5, label: '', gold: 150, claimed: false };
    if (kind === 'gather') { const tier = clamp(Math.floor(depth / 2) + Math.floor(Math.random() * 3), 0, 10); j.tier = tier; j.amt = 5 + Math.floor(Math.random() * 6); j.label = 'GATHER ' + j.amt + ' x ' + MATERIALS[tier].name.toUpperCase(); j.gold = 120 + j.amt * 12; }
    else if (kind === 'deliver') { j.amt = 3; j.label = 'DELIVER 3 FOOD to Mira (carry food, claim at camp)'; j.gold = 180; }
    else if (kind === 'slay') { j.amt = 8 + (S.dayCount % 10); j.base = S.stats.kills || 0; j.label = 'DEFEAT ' + j.amt + ' monsters'; j.gold = 200 + j.amt * 8; }
    else if (kind === 'build') { j.amt = 3; j.base = S.stats.built || 0; j.label = 'BUILD 3 structures'; j.gold = 220; }
    else if (kind === 'fish') { j.amt = 5; j.base = S.stats.fishCaught || 0; j.label = 'CATCH 5 fish'; j.gold = 190; }
    else { j.amt = 8; j.base = S.stats.harvested || 0; j.label = 'HARVEST 8 crops'; j.gold = 200; }
    return j;
  }) };
}
function jobProgress(j) {
  if (j.kind === 'gather') return Math.min((S.inv[MATERIALS[j.tier].id] || 0), j.amt);
  if (j.kind === 'deliver') return Math.min(S.food || 0, j.amt);
  if (j.kind === 'slay') return Math.max(0, (S.stats.kills || 0) - (j.base || 0));
  if (j.kind === 'build') return Math.max(0, (S.stats.built || 0) - (j.base || 0));
  if (j.kind === 'fish') return Math.max(0, (S.stats.fishCaught || 0) - (j.base || 0));
  return Math.max(0, (S.stats.harvested || 0) - (j.base || 0));
}
function claimJob(i) {
  initAudio();
  const j = S.jobs && S.jobs.list && S.jobs.list[i];
  if (!j || j.claimed) return;
  if (jobProgress(j) < j.amt) { toast('Not done yet: ' + jobProgress(j) + '/' + j.amt + ' - ' + j.label, 'bad'); return; }
  if (j.kind === 'gather') { const mid = MATERIALS[j.tier].id; S.inv[mid] = Math.max(0, (S.inv[mid] || 0) - j.amt); }
  if (j.kind === 'deliver') { if (!nearCamp(320)) { toast('Walk to CAMP to hand the food to Mira', 'bad'); return; } S.food = Math.max(0, (S.food || 0) - j.amt); const bf = S.friendship.merchant || 0; S.friendship.merchant = Math.min(100, bf + 4); friendshipMilestone('merchant', bf, S.friendship.merchant); }
  j.claimed = true;
  const goldAmt = Math.round(j.gold * (1 + (S.townRep || 0) * 0.02));
  S.gold += goldAmt; S.stats.goldEarned = (S.stats.goldEarned || 0) + goldAmt;
  S.townRep = (S.townRep || 0) + 1;
  S.stats.jobsDone = (S.stats.jobsDone || 0) + 1;
  gainXp(30);
  toast('JOB DONE: ' + j.label + ' - +' + fmt(goldAmt) + ' gold, town reputation up!', 'good');
  sfx('quest');
  save();
}
/* ================= GEAR: hundreds of named swords, tools & trinkets ================= */
const GEAR_SLOTS = ['weapon', 'pick', 'armor', 'boots', 'amulet'];
const GEAR_SLOT_ICON = { weapon: '⚔️', pick: '⛏️', armor: '🛡️', boots: '🥾', amulet: '📿' };
const GEAR_CORES = {
  weapon: ['Sword', 'Blade', 'Saber', 'Katana', 'Mace', 'Axe', 'Spear', 'Dagger', 'Warhammer', 'Cutlass'],
  pick: ['Pickaxe', 'Drill', 'Mattock', 'Prospector', 'Excavator', 'Shardpick'],
  armor: ['Plate', 'Mail', 'Aegis', 'Garments', 'Bulwark', 'Carapace'],
  boots: ['Boots', 'Treads', 'Greaves', 'Runners', 'Striders'],
  amulet: ['Amulet', 'Charm', 'Pendant', 'Sigil', 'Relic', 'Locket'],
};
const GEAR_PRE = ['Ember', 'Frost', 'Void', 'Storm', 'Thorn', 'Grave', 'Iron', 'Crystal', 'Gilded', 'Silent', 'Ancient', 'Howling', 'Crimson', 'Pale', 'Umbral', 'Solar', 'Lunar', 'Golden', 'Hollow', 'Electric', 'Ashen', 'Rotting', 'Starless', 'Eternal', 'Broken', 'Verdant', 'Scarlet', 'Obsidian', 'Mossy', 'Night'];
const GEAR_SUFFIX = ['the Undying', 'of the Deep', 'Whisperer', 'the Last', 'of Embers', 'the Patient', 'of Teeth', 'the Starless'];
const GEAR_TRAITS = [
  { id: 'burning', label: 'BURNING - hits ignite foes' },
  { id: 'frost', label: 'FROST - hits slow foes' },
  { id: 'vampiric', label: 'VAMPIRIC - heal on hit' },
  { id: 'greedy', label: 'GREEDY - +25% gold' },
  { id: 'lucky', label: 'LUCKY - +8% crit' },
  { id: 'swift', label: 'SWIFT - +speed' },
  { id: 'mighty', label: 'MIGHTY - +15% damage' },
  { id: 'scholar', label: 'SCHOLAR - +20% XP' },
  { id: 'miner', label: 'MINERS - +15% mining power' },
];
const GEAR_RARITY = ['Common', 'Rare', 'Epic', 'Legendary'];
function genGear(depthBias, forceEpic) {
  const depth = depthBias != null ? depthBias : depthAt(S.x, S.y);
  const slot = GEAR_SLOTS[Math.floor(Math.random() * GEAR_SLOTS.length)];
  const cores = GEAR_CORES[slot];
  const core = cores[Math.floor(Math.random() * cores.length)];
  const pre = GEAR_PRE[Math.floor(Math.random() * GEAR_PRE.length)];
  let rarity;
  const rr = Math.random();
  if (forceEpic) rarity = 3;
  else if (rr < 0.55) rarity = 0;
  else if (rr < 0.82) rarity = 1;
  else if (rr < 0.96) rarity = 2;
  else rarity = 3;
  const tier = clamp(1 + Math.floor(depth / 2) + Math.floor(Math.random() * 3) + rarity, 1, 20);
  let name = pre + ' ' + core;
  if (rarity === 3) name += ' ' + GEAR_SUFFIX[Math.floor(Math.random() * GEAR_SUFFIX.length)];
  let trait = 'none';
  if (rarity > 0 || Math.random() < 0.3) trait = GEAR_TRAITS[Math.floor(Math.random() * GEAR_TRAITS.length)].id;
  const it = { slot: slot, name: name, tier: tier, rarity: rarity, trait: trait, pow: Math.round(tier * 10 + rarity * 7 + Math.random() * 5) };
  if (Math.random() < 0.45) it.set = GEAR_SETS[Math.floor(Math.random() * GEAR_SETS.length)].id; // gear-set pieces drop often enough to collect a full set
  if (slot === 'weapon') it.dmgMul = 1 + tier * 0.05 + rarity * 0.04;
  if (slot === 'pick') it.pickMul = 1 + tier * 0.05 + rarity * 0.04;
  if (slot === 'armor') { it.hpBonus = tier * 9; it.defBonus = +(tier * 0.8).toFixed(1); }
  if (slot === 'boots') it.spdBonus = Math.round(tier * 2.2);
  if (slot === 'amulet') { it.critBonus = +(0.02 + tier * 0.004 + rarity * 0.01).toFixed(3); it.hpBonus = tier * 4; }
  return it;
}
function gearStatText(it) {
  const p = [];
  if (it.dmgMul) p.push('DMG x' + it.dmgMul.toFixed(2));
  if (it.pickMul) p.push('PICK x' + it.pickMul.toFixed(2));
  if (it.hpBonus) p.push('HP +' + it.hpBonus);
  if (it.defBonus) p.push('DEF +' + it.defBonus);
  if (it.spdBonus) p.push('SPD +' + it.spdBonus);
  if (it.critBonus) p.push('CRIT +' + Math.round(it.critBonus * 100) + '%');
  if (it.set) { const sd = GEAR_SETS.find(function (s) { return s.id === it.set; }); if (sd) p.push(sd.name + ' SET'); }
  return p.join(' · ') || 'Trinket';
}
function gearTraitLabel(id) {
  for (const t of GEAR_TRAITS) if (t.id === id) return t.label;
  return '';
}
function applyTrait(b, trait, f) {
  f = f || 1;
  switch (trait) {
    case 'burning': b.burnFrac += 0.09 * f; break;
    case 'frost': b.frostSlow = true; break;
    case 'vampiric': b.lifesteal += 0.04 * f; break;
    case 'greedy': b.goldMul *= Math.pow(1.25, f); break;
    case 'lucky': b.critBonus += 0.08 * f; break;
    case 'swift': b.spdBonus += 18 * f; break;
    case 'mighty': b.dmgMul *= Math.pow(1.15, f); break;
    case 'scholar': b.xpMul *= Math.pow(1.2, f); break;
    case 'miner': b.pickMul *= Math.pow(1.15, f); break;
  }
}
const CHARM_FX = {
  wardCharm: { def: 4 }, horseshoe: { crit: 0.05 }, featherCape: { spd: 12 },
  heartLocket: { hp: 35 }, greedIdol: { gold: 0.2 }, scholarFeather: { xp: 0.15 },
  stoneHeart: { def: 3, hp: 10 }, swiftPendant: { spd: 8 }, minersGlove: { pick: 0.12 },
  vampFang: { life: 0.03 }, emberCore: { burn: 0.05 }, frostCore: { frost: true },
};
function gearBonuses() {
  const b = { hpBonus: 0, defBonus: 0, spdBonus: 0, critBonus: 0, dmgMul: 1, pickMul: 1, goldMul: 1, xpMul: 1, lifesteal: 0, burnFrac: 0, frostSlow: false };
  if (S.gearEq && S.gear) {
    for (const slot of GEAR_SLOTS) {
      const idx = S.gearEq[slot];
      if (idx == null || idx < 0 || idx >= S.gear.length) continue;
      const it = S.gear[idx];
      if (!it || it.slot !== slot) continue;
      if (it.dmgMul) b.dmgMul *= it.dmgMul;
      if (it.pickMul) b.pickMul *= it.pickMul;
      if (it.hpBonus) b.hpBonus += it.hpBonus;
      if (it.defBonus) b.defBonus += it.defBonus;
      if (it.spdBonus) b.spdBonus += it.spdBonus;
      if (it.critBonus) b.critBonus += it.critBonus;
      if (it.trait && it.trait !== 'none') applyTrait(b, it.trait, 1);
      if (it.ench) applyTrait(b, it.ench, 1 + ((it.enchLvl || 1) - 1) * 0.5);
    }
  }
  // gear sets: 2pc bonus, doubled at 4pc
  const sc = gearSetCounts();
  for (const sid in sc) {
    const n = sc[sid]; if (n < 2) continue;
    const m = n >= 4 ? 2 : 1;
    if (sid === 'tide') { b.dmgMul *= 1 + 0.12 * m; b.goldMul *= 1 + 0.15 * m; }
    else if (sid === 'ember') b.burnFrac += 0.06 * m;
    else if (sid === 'bloom') b.hpBonus += 30 * m;
    else if (sid === 'storm') b.critBonus += 0.06 * m;
    else if (sid === 'void') b.lifesteal += 0.03 * m;
  }
  // permanent charms (levels 1-5 each)
  const cl = S.charmLvl || {};
  for (const id in CHARM_FX) {
    const lvl = cl[id] || 0;
    if (!lvl) continue;
    const fx = CHARM_FX[id];
    if (fx.def) b.defBonus += fx.def * lvl;
    if (fx.hp) b.hpBonus += fx.hp * lvl;
    if (fx.spd) b.spdBonus += fx.spd * lvl;
    if (fx.crit) b.critBonus += fx.crit * lvl;
    if (fx.life) b.lifesteal += fx.life * lvl;
    if (fx.burn) b.burnFrac += fx.burn * lvl;
    if (fx.gold) b.goldMul *= Math.pow(1 + fx.gold, lvl);
    if (fx.xp) b.xpMul *= Math.pow(1 + fx.xp, lvl);
    if (fx.pick) b.pickMul *= Math.pow(1 + fx.pick, lvl);
    if (fx.frost) b.frostSlow = true;
  }
  return b;
}
function gearEnchText(it) {
  if (!it || !it.ench) return '';
  return ' · ENCH ' + it.ench.toUpperCase() + (it.enchLvl > 1 ? ' Lv' + it.enchLvl : '');
}
function addGear(it, srcX, srcY) {
  S.gear = S.gear || [];
  S.gearEq = S.gearEq || { weapon: -1, pick: -1, armor: -1, boots: -1, amulet: -1 };
  S.stats.gearFound = (S.stats.gearFound || 0) + 1;
  S.gearDex = S.gearDex || [];
  if (S.gearDex.indexOf(it.name) < 0) S.gearDex.push(it.name);
  questEvent('gear', 1);
  if (S.gear.length >= 60) {
    const g = it.tier * 30 + it.rarity * 50;
    gainGold(g, S.x, S.y - 30);
    toast('GEAR BAG FULL - salvaged ' + it.name + ' for +' + g + ' gold', 'good');
    return null;
  }
  const idx = S.gear.length;
  S.gear.push(it);
  const cur = S.gearEq[it.slot];
  const curItem = cur != null && cur >= 0 ? S.gear[cur] : null;
  let autoEq = false;
  if (!curItem || it.pow > (curItem.pow || 0)) { S.gearEq[it.slot] = idx; autoEq = true; }
  calcPlayer();
  const col = ['#d7dee8', '#7ad7e8', '#c9a8ff', '#ffd94d'][it.rarity];
  floater(srcX != null ? srcX : S.x, (srcY != null ? srcY : S.y) - 34, (autoEq ? 'EQUIPPED ' : 'FOUND ') + it.name.toUpperCase(), col, 13);
  toast((autoEq ? 'Equipped: ' : 'Found ') + GEAR_SLOT_ICON[it.slot] + ' ' + it.name + ' (' + GEAR_RARITY[it.rarity] + ' T' + it.tier + (it.trait !== 'none' ? ' · ' + gearTraitLabel(it.trait) : '') + ')', it.rarity >= 2 ? 'good' : '');
  sfx('pickup');
  refreshBadges();
  return idx;
}
function equipGearAt(idx) {
  const it = S.gear && S.gear[idx];
  if (!it) return;
  S.gearEq[it.slot] = idx;
  calcPlayer();
  sfx('buy');
  toast('Equipped ' + it.name + ' - ' + gearStatText(it) + (it.trait !== 'none' ? ' · ' + gearTraitLabel(it.trait) : ''), 'good');
}
function salvageGearAt(idx) {
  const it = S.gear && S.gear[idx];
  if (!it) return;
  const g = it.tier * 30 + it.rarity * 50;
  S.gear.splice(idx, 1);
  for (const slot of GEAR_SLOTS) {
    if (S.gearEq[slot] === idx) S.gearEq[slot] = -1;
    else if (S.gearEq[slot] > idx) S.gearEq[slot]--;
    if (S.gearEq[slot] === -1) {
      let best = -1, bp = -1;
      for (let i = 0; i < S.gear.length; i++) if (S.gear[i].slot === slot && S.gear[i].pow > bp) { bp = S.gear[i].pow; best = i; }
      S.gearEq[slot] = best;
    }
  }
  calcPlayer();
  gainGold(g, S.x, S.y - 30);
  toast('Salvaged ' + it.name + ' for +' + g + ' gold', 'good');
  sfx('coin');
}
/* ================= FORGE: 400+ forgeable items, charms, blocks, enchant stones ================= */
const BLOCK_TYPES = ['blockWood', 'blockStone', 'blockIron', 'blockGold', 'blockCrystal', 'blockVoid'];
const BLOCK_COLORS = { blockWood: '#9a6a3d', blockStone: '#8a97a8', blockIron: '#b8c4d4', blockGold: '#f2b234', blockCrystal: '#67e8f9', blockVoid: '#7c5cd6' };
const BLOCK_CRAFT = {
  blockWood: { gold: 0, mats: { wood: 3 }, items: {} },
  blockStone: { gold: 0, mats: { stone: 3 }, items: {} },
  blockIron: { gold: 0, mats: { iron: 2, stone: 1 }, items: {} },
  blockGold: { gold: 0, mats: { gold: 2 }, items: {} },
  blockCrystal: { gold: 0, mats: { crystal: 2 }, items: {} },
  blockVoid: { gold: 0, mats: { voidstone: 2 }, items: {} },
};
const FORGE_CHARMS = [
  { id: 'wardCharm', name: 'WARD CHARM', desc: '+4 DEF per level', cost: { gold: 200, mats: { iron: 3 }, items: { part_hide: 3, part_scale: 1 } } },
  { id: 'horseshoe', name: 'LUCKY HORSESHOE', desc: '+5% crit per level', cost: { gold: 200, mats: { gold: 2 }, items: { part_relic: 2, part_feather: 2 } } },
  { id: 'featherCape', name: 'FEATHER CAPE', desc: '+12 speed per level', cost: { gold: 150, mats: { cloth: 2 }, items: { part_feather: 4 } } },
  { id: 'heartLocket', name: 'HEART LOCKET', desc: '+35 max HP per level', cost: { gold: 180, mats: { gold: 2 }, items: { part_hide: 3 } } },
  { id: 'greedIdol', name: 'GREED IDOL', desc: '+20% gold per level', cost: { gold: 300, mats: { gold: 4 }, items: { part_relic: 2 } } },
  { id: 'scholarFeather', name: 'SCHOLAR FEATHER', desc: '+15% XP per level', cost: { gold: 180, mats: { crystal: 2 }, items: { part_feather: 3 } } },
  { id: 'stoneHeart', name: 'STONE HEART', desc: '+3 DEF +10 HP per level', cost: { gold: 220, mats: { stone: 5 }, items: { part_scale: 2 } } },
  { id: 'swiftPendant', name: 'SWIFT PENDANT', desc: '+8 speed per level', cost: { gold: 150, mats: { crystal: 1 }, items: { part_feather: 2 } } },
  { id: 'minersGlove', name: "MINER'S GLOVE", desc: '+12% pick power per level', cost: { gold: 200, mats: { iron: 3 }, items: { part_chitin: 3 } } },
  { id: 'vampFang', name: 'VAMPIRE FANG', desc: 'heal on hit, stronger per level', cost: { gold: 350, mats: { mythril: 2 }, items: { part_venom: 2, part_ecto: 1 } } },
  { id: 'emberCore', name: 'EMBER CORE', desc: 'hits burn foes, stronger per level', cost: { gold: 300, mats: { dragonite: 2 }, items: { part_venom: 2 } } },
  { id: 'frostCore', name: 'FROST CORE', desc: 'hits slow foes (permanent)', cost: { gold: 250, mats: { crystal: 3 }, items: { part_ecto: 2 } } },
];
const ENCH_PART = { burning: 'part_venom', frost: 'part_ecto', vampiric: 'part_venom', greedy: 'part_relic', lucky: 'part_feather', swift: 'part_feather', mighty: 'part_scale', scholar: 'part_feather', miner: 'part_chitin' };
const FORGE_CATALOG = [];
(function buildForgeCatalog() {
  for (const slot of GEAR_SLOTS) {
    for (const core of GEAR_CORES[slot]) {
      MATERIALS.slice(0, 11).forEach(function (m, t) {
        FORGE_CATALOG.push({ cat: 'gear', id: 'g_' + slot + '_' + core + '_' + t, name: m.name + ' ' + core, slot: slot, core: core, tier: t, desc: slot.toUpperCase() + ' forged from ' + m.name });
      });
    }
  }
  for (const ch of FORGE_CHARMS) FORGE_CATALOG.push({ cat: 'charms', id: 'c_' + ch.id, name: ch.name, charm: ch.id, desc: ch.desc });
  for (const bt of BLOCK_TYPES) FORGE_CATALOG.push({ cat: 'building', id: 'b_' + bt, name: bt.replace(/([a-z])([A-Z])/g, '$1 $2') + ' BLOCK', block: bt, desc: 'Solid placeable block (HAND tool), snapped to grid' });
  const structCraft = {};
  CRAFTS.forEach(function (c) { structCraft[c.id] = c.cost; });
  ['campfire', 'tent', 'wall', 'floor', 'fence', 'lamp', 'torch', 'bench', 'table', 'barrel', 'flower', 'scarecrow', 'house', 'barn', 'windmill', 'market', 'tower'].forEach(function (tp) {
    if (structCraft[tp]) FORGE_CATALOG.push({ cat: 'building', id: 's_' + tp, name: tp.toUpperCase() + ' x3 BULK', struct: tp, desc: 'Forge 3 at once' });
  });
  FORGE_CATALOG.push({ cat: 'supplies', id: 'sup_bandage', name: 'BANDAGES x3', supply: 'bandage', desc: 'Heal 35% HP each (use in LIFE/BAG)' });
  FORGE_CATALOG.push({ cat: 'supplies', id: 'sup_elixir', name: 'ELIXIRS x2', supply: 'elixir', desc: 'Heal 60% HP + food/water (use in BAG)' });
  FORGE_CATALOG.push({ cat: 'supplies', id: 'sup_potion', name: 'POTIONS x3', supply: 'potion', desc: 'Heal 55% HP (red potion button)' });
  for (const tr of GEAR_TRAITS) FORGE_CATALOG.push({ cat: 'stones', id: 'e_' + tr.id, name: tr.id.toUpperCase() + ' ENCHANT STONE', trait: tr.id, desc: 'Apply to any gear piece in your BAG' });
})();
function scaleCost(cost, n) {
  const c = { gold: (cost.gold || 0) * n, mats: {}, items: {} };
  if (cost.mats) for (const k in cost.mats) c.mats[k] = cost.mats[k] * n;
  if (cost.items) for (const k in cost.items) c.items[k] = cost.items[k] * n;
  return c;
}
function forgeCost(rec) {
  const depth = depthAt(S.x, S.y);
  if (rec.cat === 'gear') {
    const m = {}; m[MATERIALS[rec.tier].id] = 4 + rec.tier * 2;
    return { gold: Math.round((60 + rec.tier * 140) * Math.pow(1.45, rec.tier) * (1 + depth * 0.06)), mats: m, items: {} };
  }
  if (rec.cat === 'charms') {
    const def = FORGE_CHARMS.find(function (c) { return c.id === rec.charm; });
    const lvl = (S.charmLvl && S.charmLvl[rec.charm]) || 0;
    return scaleCost(def.cost, 1 + lvl);
  }
  if (rec.block) return BLOCK_CRAFT[rec.block];
  if (rec.struct) {
    const base = CRAFTS.find(function (c) { return c.id === rec.struct; });
    return base ? scaleCost(base.cost, 3) : { gold: 0, mats: {}, items: {} };
  }
  if (rec.supply === 'bandage') return { gold: 0, mats: { cloth: 3, herb: 3 }, items: {} };
  if (rec.supply === 'elixir') return { gold: 100, mats: { crystal: 4 }, items: { part_ecto: 4, part_venom: 2 } };
  if (rec.supply === 'potion') return { gold: 40, mats: {}, items: { food: 2 } };
  if (rec.trait) {
    const items = {}; items[ENCH_PART[rec.trait]] = 2;
    return { gold: 200, mats: { crystal: 2 }, items: items };
  }
  return { gold: 0, mats: {}, items: {} };
}
function makeForgedGear(rec) {
  const t = rec.tier, slot = rec.slot;
  const rr = Math.random();
  let rarity = rr < Math.max(0.15, 0.55 - t * 0.035) ? 0 : (rr < 0.84 ? 1 : (rr < 0.96 ? 2 : 3));
  if (t >= 8 && rarity < 1) rarity = 1;
  if (t >= 10 && rarity < 2) rarity = 2;
  const tier = clamp(t + 2 + rarity + Math.floor(Math.random() * 2), 1, 20);
  let name = rec.name;
  if (rarity === 3) name += ' ' + GEAR_SUFFIX[Math.floor(Math.random() * GEAR_SUFFIX.length)];
  let trait = 'none';
  if (rarity > 0 || Math.random() < 0.35) trait = GEAR_TRAITS[Math.floor(Math.random() * GEAR_TRAITS.length)].id;
  const it = { slot: slot, name: name, tier: tier, rarity: rarity, trait: trait, pow: Math.round(tier * 10 + rarity * 7 + Math.random() * 5), forged: true };
  if (slot === 'weapon') it.dmgMul = 1 + tier * 0.05 + rarity * 0.04;
  if (slot === 'pick') it.pickMul = 1 + tier * 0.05 + rarity * 0.04;
  if (slot === 'armor') { it.hpBonus = tier * 9; it.defBonus = +(tier * 0.8).toFixed(1); }
  if (slot === 'boots') it.spdBonus = Math.round(tier * 2.2);
  if (slot === 'amulet') { it.critBonus = +(0.02 + tier * 0.004 + rarity * 0.01).toFixed(3); it.hpBonus = tier * 4; }
  return it;
}
function forgeItem(id) {
  initAudio();
  const rec = FORGE_CATALOG.find(function (r) { return r.id === id; });
  if (!rec) return;
  if (rec.cat === 'charms' && ((S.charmLvl && S.charmLvl[rec.charm]) || 0) >= 5) { toast(rec.name + ' is already MAX level 5', 'bad'); return; }
  const cost = forgeCost(rec);
  if (!payCost(cost)) { toast('Cannot afford ' + rec.name + ' - need ' + costText(cost), 'bad'); return; }
  S.stats.forged = (S.stats.forged || 0) + 1;
  if (rec.cat === 'gear') {
    const it = makeForgedGear(rec);
    addGear(it, S.x, S.y - 10);
  } else if (rec.cat === 'charms') {
    S.charmLvl = S.charmLvl || {};
    S.charmLvl[rec.charm] = (S.charmLvl[rec.charm] || 0) + 1;
    if (S.owned) S.owned[rec.charm] = true;
    calcPlayer();
    toast('CHARM FORGED: ' + rec.name + ' Lv' + S.charmLvl[rec.charm] + ' - ' + rec.desc, 'good');
  } else if (rec.block) {
    S.stock = S.stock || {};
    S.stock[rec.block] = (S.stock[rec.block] || 0) + 1;
    toast('Forged ' + rec.name + ' x1 - place it with the HAND tool', 'good');
  } else if (rec.struct) {
    S.stock = S.stock || {};
    S.stock[rec.struct] = (S.stock[rec.struct] || 0) + 3;
    toast('Forged ' + rec.struct.toUpperCase() + ' x3 - place with HAND or LIFE', 'good');
  } else if (rec.supply === 'bandage') { S.stock.bandage = (S.stock.bandage || 0) + 3; toast('Forged BANDAGES x3', 'good'); }
  else if (rec.supply === 'elixir') { S.stock.elixir = (S.stock.elixir || 0) + 2; toast('Forged ELIXIRS x2', 'good'); }
  else if (rec.supply === 'potion') { S.potions += 3; toast('Forged POTIONS x3', 'good'); }
  else if (rec.trait) {
    S.enchStones = S.enchStones || {};
    S.enchStones[rec.trait] = (S.enchStones[rec.trait] || 0) + 1;
    toast('Forged ' + rec.trait.toUpperCase() + ' ENCHANT STONE x' + S.enchStones[rec.trait] + ' - apply it in your BAG', 'good');
  }
  burst(S.x, S.y - 8, '#ffd94d', 18, 160, 4, 0.6);
  sfx('buy');
  guideEvent('forgeItem');
  save();
}
function enchCostFor(it, trait) {
  const lvl = (it && it.ench === trait) ? (it.enchLvl || 1) : 0;
  const depth = depthAt(S.x, S.y);
  const m = {}; m[MATERIALS[highestTierAtDepth(depth)].id] = 3 + lvl * 2;
  const items = {}; items[ENCH_PART[trait]] = 2 + lvl;
  return { gold: Math.round((150 + depth * 40) * (1 + lvl)), mats: m, items: items };
}
function applyEnchantTo(it, trait) {
  if (it.ench === trait) it.enchLvl = Math.min(4, (it.enchLvl || 1) + 1);
  else { it.ench = trait; it.enchLvl = 1; }
}
function enchantEquipped(trait) {
  initAudio();
  RT.enchSlot = RT.enchSlot || 'weapon';
  const slot = RT.enchSlot;
  const idx = S.gearEq && S.gearEq[slot];
  const it = (idx != null && idx >= 0 && S.gear) ? S.gear[idx] : null;
  if (!it) { toast('No ' + slot.toUpperCase() + ' gear equipped - forge or find some gear first (catalog below)', 'bad'); return; }
  if (it.ench === trait && (it.enchLvl || 1) >= 4) { toast(it.name + ' is already MASTERWORK ' + trait.toUpperCase() + ' Lv4', 'bad'); return; }
  const cost = enchCostFor(it, trait);
  if (!payCost(cost)) { toast('Enchanting needs ' + costText(cost), 'bad'); return; }
  applyEnchantTo(it, trait);
  calcPlayer();
  S.stats.enchanted = (S.stats.enchanted || 0) + 1;
  toast(it.enchLvl >= 4 ? 'MASTERWORK! ' + it.name + ' forged to ' + trait.toUpperCase() + ' Lv4!' : 'ENCHANTED ' + it.name + ': ' + trait.toUpperCase() + ' Lv' + it.enchLvl + '!', 'good');
  burst(S.x, S.y - 8, '#c9a8ff', 22, 170, 4, 0.7);
  sfx('level');
  guideEvent('forgeItem');
  save();
}
function applyStone(gearIdx, trait) {
  initAudio();
  const it = S.gear && S.gear[gearIdx];
  if (!it) return;
  if (!S.enchStones || !(S.enchStones[trait] > 0)) { toast('No ' + trait.toUpperCase() + ' stone - forge one in the FORGE tab (ENCHANT STONES below)', 'bad'); return; }
  if (it.ench === trait && (it.enchLvl || 1) >= 4) { toast('Already MASTERWORK ' + trait.toUpperCase() + ' Lv4', 'bad'); return; }
  S.enchStones[trait]--;
  applyEnchantTo(it, trait);
  calcPlayer();
  S.stats.enchanted = (S.stats.enchanted || 0) + 1;
  toast('Stone applied: ' + it.name + ' gains ' + trait.toUpperCase() + ' Lv' + it.enchLvl, 'good');
  sfx('level');
  guideEvent('forgeItem');
  save();
}
/* ================= GEMS & KEYS ================= */
function gainGems(n, x, y) {
  S.gems = (S.gems || 0) + n;
  S.stats.gemsEarned = (S.stats.gemsEarned || 0) + n;
  questEvent('gems', n);
  if (x != null) floater(x, y, '+' + n + ' GEMS', '#c9a8ff', 15);
}
function buyWithGems(id) {
  initAudio();
  if (!nearCamp(320)) { toast('Mira handles gems at CAMP. Walk home first', 'bad'); return; }
  const prices = { key: 3, potions: 5, enchant: 8, gear: 10 };
  if (id === 'sell') {
    if ((S.gems || 0) < 1) { toast('No gems to sell', 'bad'); return; }
    S.gems--; gainGold(40, S.x, S.y - 30); toast('Sold 1 gem for 40 gold', 'good'); sfx('coin'); return;
  }
  const p = prices[id] || 0;
  if ((S.gems || 0) < p) { toast('Need ' + p + ' gems for that', 'bad'); return; }
  S.gems -= p;
  if (id === 'key') { S.keys = (S.keys || 0) + 1; toast('Bought a GOLD KEY! Gold chests await', 'good'); }
  else if (id === 'potions') { S.potions += 3; toast('Bought 3 potions!', 'good'); }
  else if (id === 'enchant') { S.buffs = S.buffs || { w: 0, a: 0, b: 0 }; S.buffs.w = 180; S.buffs.a = 180; S.buffs.b = 180; toast('ALL ENCHANTMENTS ACTIVE - 3 minutes!', 'good'); sfx('level'); }
  else if (id === 'gear') { addGear(genGear(depthAt(S.x, S.y) + 2, true), S.x, S.y); }
  sfx('buy');
}
/* ================= CHESTS ================= */
function openChest(n) {
  const depth = depthAt(S.x, S.y);
  if (n.goldC) {
    if (!((S.keys || 0) > 0)) { toast('LOCKED gold chest - you need a KEY (bosses drop them; buy with gems at camp)', 'bad'); n.hp = n.maxHp; sfx('hurt'); return; }
    S.keys--;
    toast('KEY USED - gold chest opens...', 'good');
  }
  n.deadUntil = RT.time + 360;
  n.hp = n.maxHp;
  S.stats.chestsOpened = (S.stats.chestsOpened || 0) + 1;
  questEvent('chest', 1);
  const goldAmt = Math.round((n.goldC ? 200 : 70) * (1 + depth * 0.35) * (0.7 + Math.random() * 0.8));
  gainGold(goldAmt, n.x, n.y - 26);
  gainGems(n.goldC ? 3 + Math.floor(Math.random() * 6) : 1 + Math.floor(Math.random() * 3), n.x, n.y - 44);
  if (Math.random() < 0.75) gainMat(MATERIALS[clamp(highestTierAtDepth(depth), 0, 10)].id, n.goldC ? 4 : 2, n.x, n.y - 62);
  if (Math.random() < (n.goldC ? 0.85 : 0.45)) addGear(genGear(depth, n.goldC), n.x, n.y);
  if (Math.random() < 0.4) { S.potions++; floater(n.x, n.y - 78, '+1 POTION', '#7ad7e8', 13); }
  if (Math.random() < 0.25) { S.food += 2; floater(n.x, n.y - 92, '+2 FOOD', '#4ade80', 13); }
  if (Math.random() < 0.18) { S.books = (S.books || 0) + 1; floater(n.x, n.y - 106, '+1 BOOK', '#c9a8ff', 13); }
  maybeDropTidePage(n.x, n.y, 0.2);
  burst(n.x, n.y - 10, '#ffd94d', 30, 220, 5, 0.8);
  sfx('coin');
  toast((n.goldC ? 'GOLD CHEST' : 'CHEST') + ' OPENED! +' + fmt(goldAmt) + ' gold - loot inside!', 'good');
  refreshBadges();
}

const ACH_DEFS = [
  { id: 'fish1', label: 'FIRST CATCH', reward: 50, check: function () { return S.stats.fishCaught >= 1; } },
  { id: 'fish10', label: 'FISHER', reward: 300, check: function () { return S.stats.fishCaught >= 10; } },
  { id: 'cook5', label: 'CAMP COOK', reward: 200, check: function () { return S.stats.cooked >= 5; } },
  { id: 'build5', label: 'BUILDER', reward: 250, check: function () { return S.stats.built >= 5; } },
  { id: 'harvest10', label: 'HARVEST HAND', reward: 250, check: function () { return S.stats.harvested >= 10; } },
  { id: 'planter', label: 'FARMER', reward: 200, check: function () { return S.stats.planted >= 15; } },
  { id: 'pet1', label: 'PET OWNER', reward: 300, check: function () { return S.stats.tamed >= 1; } },
  { id: 'ride1', label: 'HORSE RIDER', reward: 150, check: function () { return S.stats.rides >= 1; } },
  { id: 'sleep5', label: 'SOUND SLEEPER', reward: 200, check: function () { return S.stats.slept >= 5; } },
  { id: 'rich1', label: 'EARNER 1K GOLD', reward: 200, check: function () { return (S.stats.goldEarned || 0) >= 1000; } },
  { id: 'rich2', label: 'GOLDEN HANDS 25K', reward: 1000, check: function () { return (S.stats.goldEarned || 0) >= 25000; } },
  { id: 'depth10', label: 'DEEP EXPLORER', reward: 500, check: function () { return depthAt(S.x, S.y) >= 10; } },
  { id: 'depth25', label: 'ABYSS WALKER', reward: 2000, check: function () { return depthAt(S.x, S.y) >= 25; } },
  { id: 'boss5', label: 'BOSS SLAYER X5', reward: 800, check: function () { return S.defeatedBosses >= 5; } },
  { id: 'boss25', label: 'BOSS SLAYER X25', reward: 4000, check: function () { return S.defeatedBosses >= 25; } },
  { id: 'music1', label: 'FIRST SONG', reward: 100, check: function () { return S.stats.music >= 1; } },
  { id: 'chest1', label: 'TREASURE HUNTER', reward: 150, check: function () { return (S.stats.chestsOpened || 0) >= 1; } },
  { id: 'chest15', label: 'CHEST BREAKER X15', reward: 1200, check: function () { return (S.stats.chestsOpened || 0) >= 15; } },
  { id: 'gear1', label: 'NAMED AND DANGEROUS', reward: 200, check: function () { return (S.stats.gearFound || 0) >= 1; } },
  { id: 'gear25', label: 'GEAR COLLECTOR X25', reward: 2000, check: function () { return (S.stats.gearFound || 0) >= 25; } },
  { id: 'gems250', label: 'GEM TYCOON', reward: 2500, check: function () { return (S.stats.gemsEarned || 0) >= 250; } },
  { id: 'boss50', label: 'FIFTY BOSSES SLAIN', reward: 6000, check: function () { return S.defeatedBosses >= 50; } },
  { id: 'build25', label: 'MASTER BUILDER X25', reward: 1500, check: function () { return (S.stats.built || 0) >= 25; } },
  { id: 'build100', label: 'CITY FOUNDER X100', reward: 6000, check: function () { return (S.stats.built || 0) >= 100; } },
  { id: 'dex100', label: 'FIELD NATURALIST', reward: 2000, check: function () { return (S.seenMobs || []).length >= 100; } },
  { id: 'parts50', label: 'PART HOARDER', reward: 1200, check: function () { let t = 0; for (const k in (S.parts || {})) t += S.parts[k]; return t >= 50; } },
  { id: 'spiced1', label: 'SEASONED CHEF', reward: 300, check: function () { return (S.stats.spicedCooked || 0) >= 1; } },
  { id: 'sugar1', label: 'SUGAR MILLER', reward: 250, check: function () { return (S.stats.milled || 0) >= 1; } },
  { id: 'water25', label: 'MASTER GARDENER', reward: 400, check: function () { return (S.stats.watered || 0) >= 25; } },
  { id: 'harvest100', label: 'HARVEST LEGEND X100', reward: 1500, check: function () { return (S.stats.harvested || 0) >= 100; } },
  { id: 'nightOwl', label: 'NIGHT HUNTER X5', reward: 600, check: function () { return (S.stats.nightKills || 0) >= 5; } },
  { id: 'photog1', label: 'SNAPSHOT!', reward: 150, check: function () { return (S.stats.photos || 0) >= 1; } },
  { id: 'dancer3', label: 'DANCE LIKE NOBODY DIES', reward: 200, check: function () { return (S.stats.danced || 0) >= 3; } },
  { id: 'combo10', label: 'COMBO X10', reward: 800, check: function () { return (S.stats.bestCombo || 0) >= 10; } },
  { id: 'beachWalker', label: 'BEACHCOMBER', reward: 300, check: function () { return (S.stats.beachSteps || 0) >= 200; } },
  { id: 'prime1', label: 'PRIME HARVEST', reward: 250, check: function () { return (S.stats.primeHarvests || 0) >= 1; } },
  { id: 'delve5', label: 'DELVER OF THE DEEP - WAVE 5', reward: 800, check: function () { return (S.delveBest || 0) >= 5; } },
  { id: 'rush5', label: 'BOSS RUSH x5', reward: 1000, check: function () { return (S.rushBest || 0) >= 5; } },
  { id: 'page8', label: 'THE WHOLE JOURNAL', reward: 1200, check: function () { return (S.tidePages || 0) >= 8; } },
  { id: 'bell', label: 'THE NINTH BELL RINGS AGAIN', reward: 3000, check: function () { return !!(S.storyFlags && S.storyFlags.tidekeeper); } },
  { id: 'meteor1', label: 'STARFALL SALVADOR', reward: 400, check: function () { return (S.stats.meteorsMined || 0) >= 1; } },
  { id: 'tonic1', label: 'FIRST TONIC', reward: 250, check: function () { return (S.stats.tonicsBrewed || 0) >= 1; } },
  { id: 'asc1', label: 'FIRST ASCENSION', reward: 1500, check: function () { return (S.ascensions || 0) >= 1; } },
  { id: 'asc3', label: 'THRICE REBORN', reward: 5000, check: function () { return (S.ascensions || 0) >= 3; } },
  { id: 'gold1', label: 'GOLDEN HUNTER', reward: 600, check: function () { return (S.stats.goldenKills || 0) >= 1; } },
  { id: 'shiny1', label: 'SHINY CATCH!', reward: 800, check: function () { return (S.stats.shinyCaught || 0) >= 1; } },
  { id: 'trialG', label: 'GOLD TRIALIST', reward: 2000, check: function () { return !!(S.trialMedals && S.trialMedals.gold); } },
  { id: 'hunt5', label: 'MASTER HUNTER X5', reward: 1200, check: function () { return (S.stats.huntsDone || 0) >= 5; } },
  { id: 'streak7', label: 'SEVEN-DAY STREAK', reward: 1000, check: function () { return !!((S.streak || {}).best >= 7); } },
  { id: 'set4', label: 'FULL SET WORN', reward: 1200, check: function () { const c = gearSetCounts(); for (const k in c) if (c[k] >= 4) return true; return false; } },
];
const TAMABLE = { 'Wolf': 1, 'Boar': 1, 'Fox': 1, 'Panther': 1, 'Tundra Wolf': 1, 'Bear': 1, 'Polar Bear': 1, 'Dune Hound': 1, 'Ash Hound': 1, 'Rime Fox': 1, 'Night Panther': 1, 'Void Hound': 1, 'Burrow Mole': 1, 'Thornback': 1 };
const PET_NAMES = ['Biscuit', 'Miso', 'Pickles', 'Wasabi', 'Mochi', 'Pepper', 'Waffles', 'Socks', 'Pretzel', 'Tofu'];
for (const gm of GENERATED_MOBS) { const gi = PixelSprites.ENEMY_SPRITES[gm.name]; if (gi && gi.s === 'quad' && Math.random() < 0.3) TAMABLE[gm.name] = 1; }
function itemCount(key) {
  if (S.parts && key in S.parts) return S.parts[key] || 0;
  if ((S.pantry && key in S.pantry) || PANTRY[key] || (typeof DISHES !== 'undefined' && DISHES[key])) return (S.pantry && S.pantry[key]) || 0;
  if (key === 'meat') return S.meat || 0;
  if (key === 'fish') return S.fish || 0;
  if (key === 'food') return S.food || 0;
  if (key === 'meals') return S.meals || 0;
  if (key === 'seeds') return S.seeds || 0;
  return (S.inv && S.inv[key]) || 0;
}
function deductItem(key, n) {
  if (S.parts && key in S.parts) { S.parts[key] -= n; return; }
  if ((S.pantry && key in S.pantry) || PANTRY[key] || (typeof DISHES !== 'undefined' && DISHES[key])) { S.pantry = S.pantry || {}; S.pantry[key] = (S.pantry[key] || 0) - n; return; }
  if (key === 'meat') S.meat -= n;
  else if (key === 'fish') S.fish -= n;
  else if (key === 'food') S.food -= n;
  else if (key === 'meals') S.meals -= n;
  else if (key === 'seeds') S.seeds -= n;
  else S.inv[key] = (S.inv[key] || 0) - n;
}
function canPay(cost) {
  if (!cost) return true;
  if (cost.gold && S.gold < cost.gold) return false;
  if (cost.mats) for (const k in cost.mats) if (itemCount(k) < cost.mats[k]) return false;
  if (cost.items) for (const k in cost.items) if (itemCount(k) < cost.items[k]) return false;
  return true;
}
function payCost(cost) {
  if (!canPay(cost)) return false;
  if (cost.gold) S.gold -= cost.gold;
  if (cost.mats) for (const k in cost.mats) deductItem(k, cost.mats[k]);
  if (cost.items) for (const k in cost.items) deductItem(k, cost.items[k]);
  return true;
}
const ITEM_ICONS = { meat: '🥩', fish: '🐟', food: '🍎', seeds: '🌱', meals: '🍎' };
function costText(cost) {
  const parts = [];
  if (cost.gold) parts.push(PixelSprites.pxIcon('coin') + ' ' + fmt(cost.gold));
  if (cost.mats) for (const k in cost.mats) parts.push((MAT[k] ? MAT[k].icon : '❓') + ' x' + cost.mats[k] + ' ' + (MAT[k] ? MAT[k].name : k));
  if (cost.items) for (const k in cost.items) parts.push((ITEM_ICONS[k] || '') + 'x' + cost.items[k] + ' ' + pantryName(k).toUpperCase() + ' (have ' + itemCount(k) + ')');
  return parts.join(' + ') || 'FREE';
}
function nearCamp(d) { return Math.hypot(S.x, S.y) < (d || 320); }
function nearFire() {
  if (nearCamp(300)) return true;
  for (const st of (S.structures || [])) if (st.type === 'campfire' && (st.dim || 'overworld') === curDimKey() && dist2(S.x, S.y, st.x, st.y) < 130 * 130) return true;
  return false;
}
function canSleepHere() {
  if (S.owned && S.owned.bedroll) return true;
  if (nearCamp(320)) return true;
  for (const st of (S.structures || [])) if ((st.type === 'tent' || st.type === 'campfire' || st.type === 'house') && (st.dim || 'overworld') === curDimKey() && dist2(S.x, S.y, st.x, st.y) < 130 * 130) return true;
  return false;
}
function passiveTypesFor(biome) {
  if (biome.water) return []; // open water has no land animals
  const d = biome.decor;
  if (d === 'grass' || d === 'leaf' || d === 'cloud' || d === 'bloom' || d === 'mush') return ['sheep', 'cow', 'chicken', 'horse', 'pig', 'rabbit', 'goat', 'deer', 'llama', 'donkey', 'sheep', 'chicken'];
  if (d === 'sand' || d === 'coral') return ['camel', 'chicken', 'duck', 'turtle', 'pig'];
  if (d === 'snow' || d === 'ice') return ['penguin', 'sheep', 'rabbit'];
  if (d === 'swamp') return ['toad', 'chicken', 'duck', 'turtle'];
  return [];
}
function spawnPetsFromSave() {
  if (!RT.pets) RT.pets = [];
  if (RT.pets.length) return;
  for (const p of (S.pets || [])) RT.pets.push({ name: p.name, species: p.species, x: (p.x != null ? p.x : S.x + 40), y: (p.y != null ? p.y : S.y + 40), atkCd: 0, wob: Math.random() * 6, lvl: p.lvl || 1, evo: p.evo || 0, xp: p.xp || 0 });
}
function checkAchievements() {
  if (!S.achievements) S.achievements = [];
  for (const a of ACH_DEFS) {
    if (S.achievements.indexOf(a.id) >= 0) continue;
    let ok = false;
    try { ok = a.check(); } catch (e) { ok = false; }
    if (ok) {
      S.achievements.push(a.id);
      S.gold += a.reward;
      toast('ACHIEVEMENT: ' + a.label + ' (+' + fmt(a.reward) + ' GOLD)', 'good');
      sfx('quest');
    }
  }
}
function rerollWeather() {
  const prevW = S.weather;
  const d = biomeAt(S.x, S.y).decor;
  let pool = ['clear', 'clear', 'rain', 'heatwave'];
  if (d === 'swamp' || d === 'leaf') pool = ['rain', 'rain', 'storm', 'clear'];
  else if (d === 'snow' || d === 'ice') pool = ['snow', 'snow', 'clear', 'storm'];
  else if (d === 'lava' || d === 'ash') pool = ['embers', 'embers', 'clear', 'heatwave'];
  else if (d === 'sand' || d === 'coral') pool = ['heatwave', 'clear', 'clear', 'storm'];
  else if (d === 'cloud') pool = ['clear', 'rain', 'clear'];
  else if (d === 'void' || d === 'shadow') pool = ['storm', 'clear', 'clear'];
  S.weather = pool[Math.floor(Math.random() * pool.length)];
  S.weatherT = 70 + Math.random() * 80;
  if (S.weather === 'clear' && Math.random() < 0.09) { RT.goldenDay = S.dayCount; toast('GOLDEN HOUR day! All crops grow 50% faster today.', 'good'); }
  if (prevW === 'storm' && S.weather === 'clear' && Math.random() < 0.7) { RT.rainbowT = 90; toast('A RAINBOW arcs over the realm! For 90s every monster pays DOUBLE gold.', 'good'); sfx('quest'); }
}
function spawnWeatherPx(kind) {
  if (RT.particles.length > 420) return;
  if (Math.random() > particleMul()) return;
  const wx = S.x + (Math.random() - 0.5) * 1100;
  const wy = S.y - 320 - Math.random() * 120;
  if (kind === 'rain') RT.particles.push({ x: wx, y: wy, vx: -45, vy: 330, life: 0, max: 1.5, size: 3, color: '#6fc3e8' });
  else if (kind === 'snow') RT.particles.push({ x: wx, y: wy, vx: (Math.random() - 0.5) * 36, vy: 46, life: 0, max: 3.2, size: 3, color: '#ffffff' });
  else if (kind === 'embers') RT.particles.push({ x: S.x + (Math.random() - 0.5) * 800, y: S.y + 240, vx: (Math.random() - 0.5) * 24, vy: -55, life: 0, max: 1.8, size: 3, color: '#f2762e' });
}
function eatMeal() {
  if (!S.meals || S.meals <= 0) { toast('No cooked meals! Cook at a campfire in the LIFE tab', 'bad'); return false; }
  S.meals--;
  S.hunger = clamp(S.hunger + 65, 0, 100);
  S.thirst = clamp(S.thirst + 8, 0, 100);
  healPlayer(0.35, 'MEAL');
  guideEvent('eat');
  return true;
}
function didDrink() {
  if (!(S.owned && S.owned.waterskin) || !(S.waterskinCharges > 0)) return false;
  S.waterskinCharges--;
  S.thirst = clamp(S.thirst + 42, 0, 100);
  floater(S.x, S.y - 24, '+WATER', '#7ad7e8', 13);
  sfx('pickup');
  guideEvent('eat');
  return true;
}
function refillWaterskin() {
  if (!(S.owned && S.owned.waterskin)) { toast('You need a WATERSKIN - craft one in the LIFE tab', 'bad'); return; }
  let nearWater = nearCamp(320) || RT.swimming || S.weather === 'rain' || S.weather === 'storm';
  if (!nearWater) for (const n of currentVisible.nodes) if (n.kind === 'pond' && dist2(S.x, S.y, n.x, n.y) < 110 * 110) { nearWater = true; break; }
  if (!nearWater) { if (isWaterAt(S.x, S.y)) nearWater = true; }
  if (!nearWater) { toast('Find water: blue water, a pond, camp, or rain', 'bad'); return; }
  S.waterskinCharges = 5;
  toast('Waterskin refilled (5 drinks)', 'good');
  sfx('pickup');
}
function afterLife() { renderPanel(); updateHud(true); refreshBadges(); save(); }
function craftItem(id) {
  const def = CRAFTS.find(function (c) { return c.id === id; });
  if (!def) return;
  initAudio();
  if (def.rodGrade != null) {
    if (rodGradeOf() >= def.rodGrade) { toast('You already have a better rod: ' + rodDisplayName(), 'bad'); return; }
    if (!payCost(def.cost)) { toast('Cannot afford ' + def.name, 'bad'); return; }
    S.rodGrade = def.rodGrade; S.owned = S.owned || {}; S.owned.rod = true;
    if (def.rodGrade >= 3) setStoryFlag('fineRod', true, 'You crafted a ' + def.name + '. The deep fish will notice you.');
    toast('Crafted ' + def.name + '! Fish at ponds or blue water with the PICK tool - better rods bite faster and catch rarer fish.', 'good');
    burst(S.x, S.y - 8, '#7ad7e8', 16, 150, 4, 0.6);
    sfx('buy');
    return;
  }
  if (def.unique && S.owned && S.owned[id]) { toast('Already owned: ' + def.name, 'bad'); return; }
  if (!payCost(def.cost)) { toast('Cannot afford ' + def.name, 'bad'); return; }
  if (def.unique) {
    S.owned = S.owned || {};
    S.owned[id] = true;
    if (typeof CHARM_FX !== 'undefined' && CHARM_FX[id]) { S.charmLvl = S.charmLvl || {}; S.charmLvl[id] = Math.max(S.charmLvl[id] || 0, 1); }
    if (id === 'waterskin') S.waterskinCharges = 5;
    if (id === 'wateringCan') S.canCharges = 6;
    if (id === 'hoe') toast('Crafted HOE! Tap the HOE tool (bottom bar, key 4) then hold near a crop to TILL it.', 'good');
    calcPlayer();
    toast('Crafted ' + def.name + '!', 'good');
    burst(S.x, S.y - 8, '#ffd94d', 16, 150, 4, 0.6);
  } else {
    S.stock = S.stock || {};
    S.stock[id] = (S.stock[id] || 0) + 1;
    toast('Crafted ' + def.name + ' x1 - place it in BUILD below', 'good');
  }
  sfx('buy');
}
function cookRecipe(id) {
  const r = COOKS.find(function (c) { return c.id === id; });
  if (!r) return;
  initAudio();
  if (!r.mill && !nearFire()) { toast('You need a campfire: return to camp or craft+place one', 'bad'); return; }
  if (!payCost({ gold: 0, mats: {}, items: r.need })) { toast('Not enough ingredients for ' + r.name, 'bad'); return; }
  S.stats.cooked++;
  questEvent('cook', 1);
  if (r.dish) {
    addPantry(r.dish, r.yieldAmt * (Math.random() < 0.07 * cookMastery() ? 2 : 1));
    if (r.mill) { S.stats.milled = (S.stats.milled || 0) + 1; toast('Milled 1 SUGAR from sugarcane! Sugar sweetens seasoned dishes.', 'good'); }
    else if (r.seasoned) {
      S.stats.spicedCooked = (S.stats.spicedCooked || 0) + 1;
      setStoryFlag('seasonedDish', true, 'You cooked your first seasoned dish: ' + r.name + '. Sugar, pepper and chilli change everything.');
      toast('Seasoned dish cooked: ' + r.name + '! Eat it from LIFE below for big food, healing and a bonus buff.', 'good');
    } else toast('Cooked ' + r.name + '!', 'good');
  } else {
    S.meals = (S.meals || 0) + r.yieldAmt * (Math.random() < 0.07 * cookMastery() ? 2 : 1);
    toast('Cooked ' + r.name + '! +' + r.yieldAmt + ' meal', 'good');
  }
  burst(S.x, S.y - 6, '#f2762e', 14, 130, 4, 0.6);
  sfx('buy');
}
function eatDish(id) {
  const d = DISHES[id];
  if (!d || itemCount(id) <= 0) { toast('No ' + (d ? d.name : id) + ' to eat - cook it at a campfire first', 'bad'); return false; }
  deductItem(id, 1);
  S.hunger = clamp((S.hunger || 0) + d.hunger, 0, 100);
  if (d.thirst) S.thirst = clamp((S.thirst || 0) + d.thirst, 0, 100);
  S.buffs = S.buffs || { w: 0, a: 0, b: 0 };
  if (d.buff) S.buffs[d.buff] = Math.max(S.buffs[d.buff] || 0, d.secs);
  healPlayer(d.heal || 0.2, d.name);
  const buffName = d.buff === 'w' ? 'DAMAGE +' : (d.buff === 'a' ? 'ARMOR +' : 'SPEED +');
  toast(d.name + ' eaten! +' + d.hunger + ' food' + (d.buff ? ' - ' + buffName + Math.round(d.secs / 60) + ' min' : ''), 'good');
  guideEvent('eat');
  sfx('heal');
  return true;
}
function sellPantry() {
  initAudio();
  let total = 0, n = 0;
  for (const k in (S.pantry || {})) {
    const c = S.pantry[k] || 0;
    if (c > 0) { total += c * pantryVal(k); n += c; }
  }
  if (n <= 0) { toast('Pantry is empty - farm crops, mill sugar and cook seasoned dishes to stock it', 'bad'); return; }
  S.pantry = {};
  S.gold += total; S.stats.sold = (S.stats.sold || 0) + n; S.stats.goldEarned = (S.stats.goldEarned || 0) + total;
  toast('Sold ' + n + ' pantry goods for ' + fmt(total) + ' gold!', 'good');
  sfx('coin');
}
function placeStructure(type, quiet) {
  initAudio();
  if (!S.stock || !(S.stock[type] > 0)) { if (!quiet) toast('Craft a ' + type.toUpperCase() + ' first (FORGE / LIFE below)', 'bad'); return false; }
  const dimCount = (S.structures || []).filter(function (st) { return (st.dim || 'overworld') === curDimKey(); }).length;
  if (dimCount >= 120) { if (!quiet) toast('Too many structures in this dimension (120 max per dimension)', 'bad'); return false; }
  let px = S.x + Math.cos(S.face) * 42, py = S.y + Math.sin(S.face) * 42;
  if (type.indexOf('block') === 0) { px = Math.round(px / 36) * 36; py = Math.round(py / 36) * 36; } // blocks snap to a tile grid, Minecraft-style
  if (isWaterAt(px, py)) { if (!quiet) toast('Cannot build on water - find dry land', 'bad'); return false; }
  S.stock[type]--;
  S.structures.push({ x: Math.round(px), y: Math.round(py), type: type, dim: curDimKey() });
  S.stats.built++;
  questEvent('build', 1);
  checkKingdomUp();
  burst(px, py, '#b3814d', 12, 120, 4, 0.5);
  sfx('mine');
  if (!quiet) toast('Built ' + type.toUpperCase() + '!', 'good');
  updateToolUI();
  save();
  return true;
}
function useElixir() {
  initAudio();
  if (!S.stock || !(S.stock.elixir > 0)) { toast('No elixirs! Craft one in the LIFE tab (crystal + monster parts)', 'bad'); return; }
  S.stock.elixir--;
  healPlayer(0.6, 'ELIXIR');
  S.hunger = clamp((S.hunger || 0) + 25, 0, 100);
  S.thirst = clamp((S.thirst || 0) + 25, 0, 100);
  sfx('heal');
}
function useBandage() {
  initAudio();
  if (!S.stock || !(S.stock.bandage > 0)) { toast('No bandages! Craft them in the LIFE tab (cloth + herb)', 'bad'); return; }
  S.stock.bandage--;
  healPlayer(0.35, 'BANDAGE');
  sfx('heal');
}
function plantCrop(kArg) {
  initAudio();
  if (!(S.seeds > 0)) { toast('No seeds! Harvest any ripe crop or buy seeds from Mira at camp', 'bad'); return; }
  const dimCrops = (S.crops || []).filter(function (c) { return (c.dim || 'overworld') === curDimKey(); }).length;
  if (dimCrops >= cropCapNow()) { toast('Farm is full in this dimension (' + cropCapNow() + ' crops max - grow your KINGDOM to expand farms)', 'bad'); return; }
  // explicit crop id wins; then the crop you picked in the LIFE picker; then a biome-suitable crop
  let def = cropDef(kArg) || cropDef(S.selCrop);
  if (!def) {
    const d = biomeAt(S.x, S.y).decor;
    def = CROPS.find(function (c) { return c.prefs && c.prefs.indexOf(d) >= 0; }) || cropDef('berry');
  }
  const cpx = Math.round(S.x + Math.cos(S.face) * 34), cpy = Math.round(S.y + Math.sin(S.face) * 34);
  if (isWaterAt(cpx, cpy)) { toast('Cannot plant on water - find dry land', 'bad'); return; }
  S.seeds--;
  S.crops.push({ x: cpx, y: cpy, kind: def.id, t: 0, dim: curDimKey(), moisture: 60, hoed: false });
  S.stats.planted++;
  questEvent('farm', 1);
  toast('Planted ' + def.name.toUpperCase() + ' - keep it WATERED (HAND tool + watering can) and harvest when ripe!', 'good');
  sfx('pickup');
}
function nearestCropIn(maxD, pred) {
  let best = null, bd = maxD * maxD;
  for (const c of (S.crops || [])) {
    if ((c.dim || 'overworld') !== curDimKey()) continue;
    if (pred && !pred(c)) continue;
    const d = dist2(S.x, S.y, c.x, c.y);
    if (d < bd) { bd = d; best = c; }
  }
  return best;
}
function nearestDryCrop(maxD) { return nearestCropIn(maxD || 85, function (c) { return c.t < 75 && (c.moisture == null || c.moisture < 85); }); }
function nearestUnhoedCrop(maxD) { return nearestCropIn(maxD || 100, function (c) { return !c.hoed; }); }
function nearestRipeCrop(maxD) { return nearestCropIn(maxD || 95, function (c) { return c.t >= 75; }); }
function waterCropAt(c) {
  if (!c) return false;
  if (!(S.owned && S.owned.wateringCan)) { toast('You need a WATERING CAN to water crops - craft one in the LIFE tab', 'bad'); return false; }
  if (!((S.canCharges || 0) > 0)) { toast('Watering can is EMPTY - refill it at blue water, a pond, camp or in rain (LIFE tab)', 'bad'); return false; }
  S.canCharges--;
  c.moisture = 100;
  S.stats.watered = (S.stats.watered || 0) + 1;
  const def = cropDef(c.kind);
  floater(c.x, c.y - 18, 'WATERED ' + (def ? def.name.toUpperCase() : ''), '#7ad7e8', 13);
  burst(c.x, c.y - 6, '#6fc3e8', 12, 120, 3.5, 0.5);
  sfx('pickup');
  return true;
}
function hoeCropAt(c) {
  if (!c || c.hoed) return false;
  if (!(S.owned && S.owned.hoe)) { toast('You need a HOE to till soil - craft one in the LIFE tab, then tap the HOE tool', 'bad'); return false; }
  c.hoed = true;
  const def = cropDef(c.kind);
  floater(c.x, c.y - 18, 'TILLED! +' + (def ? def.name.toUpperCase() : 'CROP'), '#d8b078', 13);
  burst(c.x, c.y - 4, '#8a6844', 12, 120, 4, 0.5);
  sfx('mine');
  return true;
}
function refillCan() {
  initAudio();
  if (!(S.owned && S.owned.wateringCan)) { toast('You need a WATERING CAN - craft one in the LIFE tab', 'bad'); return; }
  let nearWater = nearCamp(320) || RT.swimming || S.weather === 'rain' || S.weather === 'storm';
  if (!nearWater) for (const n of currentVisible.nodes) if (n.kind === 'pond' && dist2(S.x, S.y, n.x, n.y) < 110 * 110) { nearWater = true; break; }
  if (!nearWater && isWaterAt(S.x, S.y)) nearWater = true;
  if (!nearWater) { toast('Find water: blue water, a pond, camp, or rain', 'bad'); return; }
  S.canCharges = 6;
  toast('Watering can refilled (6 waters) - hold HAND by a dry crop to water it', 'good');
  sfx('pickup');
}
function harvestCropAt(c) {
  const i = S.crops.indexOf(c);
  if (i < 0) return;
  S.crops.splice(i, 1);
  S.stats.harvested++;
  questEvent('harvest', 1);
  S.dexCrops = S.dexCrops || []; if (S.dexCrops.indexOf(c.kind) < 0) S.dexCrops.push(c.kind);
  if (isFertileAt(c.x, c.y)) S.stats.darkHarvests = (S.stats.darkHarvests || 0) + 1;
  const def = cropDef(c.kind);
  const y = (def && def.y) || {};
  const parts = [];
  const tilledBonus = c.hoed ? 1 : 0; // hoed soil gives one extra unit of the main yield
  const prime = !!(c.hoed && (c.moisture == null ? 60 : c.moisture) >= 80 && Math.random() < 0.35); // tilled + well-watered = chance of a PRIME harvest
  if (def && def.ing) {
    let amt = def.amt + (tilledBonus && !y.food && !y.meals ? 1 : 0) + (prime ? 1 : 0);
    if (Math.random() < 0.12 * skillRank('forager')) { amt += 1; parts.push('FORAGER BONUS'); }
    if (RT.festivalDay === S.dayCount && RT.festival === 2) { amt += 1; parts.push('HARVEST FAIR +1'); }
    addPantry(def.ing, amt);
    parts.push('+' + amt + ' ' + pantryName(def.ing).toUpperCase());
  }
  if (y.food) { const foodAmt = y.food + (tilledBonus && !def.ing ? 1 : 0) + (prime && !def.ing ? 1 : 0); S.food += foodAmt; parts.push('+' + foodAmt + ' FOOD'); }
  if (y.mats) for (const k in y.mats) { S.inv[k] = (S.inv[k] || 0) + y.mats[k]; parts.push('+' + y.mats[k] + ' ' + k.toUpperCase()); }
  if (y.meals) { S.meals = (S.meals || 0) + y.meals + (tilledBonus && !def.ing && !y.food ? 1 : 0); parts.push('+' + (y.meals + (tilledBonus && !def.ing && !y.food ? 1 : 0)) + ' MEAL'); }
  if (y.seeds) { S.seeds = (S.seeds || 0) + y.seeds; parts.push('+' + y.seeds + ' SEED'); }
  if (y.hunger) { S.hunger = clamp(S.hunger + y.hunger, 0, 100); parts.push('+FULLNESS'); }
  if (y.thirst) { S.thirst = clamp(S.thirst + y.thirst, 0, 100); parts.push('+WATER'); }
  if (!parts.length) { S.food += 2; parts.push('+2 FOOD'); }
  if (prime) { S.stats.primeHarvests = (S.stats.primeHarvests || 0) + 1; parts.unshift('PRIME HARVEST!'); }
  gainXp((def && def.xp) || 5);
  floater(c.x, c.y - 14, parts.join(' '), '#4ade80', 13);
  burst(c.x, c.y - 6, '#57a85e', 12, 130, 4, 0.5);
  sfx('pickup');
}
function sleepNow() {
  initAudio();
  if (!canSleepHere()) { toast('You need a bedroll, tent, or campfire to sleep', 'bad'); return; }
  // shelter quality: a real HOUSE restores you fully, a tent nearly, everywhere else partial
  let sleepFrac = 0.7, sleepKind = 'rough camp';
  for (const st of (S.structures || [])) {
    if ((st.dim || 'overworld') !== curDimKey() || dist2(S.x, S.y, st.x, st.y) > 150 * 150) continue;
    if (st.type === 'house') { sleepFrac = 1.0; sleepKind = 'a real bed in your house'; break; }
    if (st.type === 'tent' && sleepFrac < 0.85) sleepFrac = 0.85;
  }
  if (S.owned && S.owned.bedroll && sleepFrac < 0.8) sleepFrac = 0.8;
  sleepFrac = Math.min(1, Math.max(sleepFrac, 0.7 + 0.1 * skillRank('homebody')));
  if (sleepKind === 'rough camp' && sleepFrac >= 0.85) sleepKind = 'a snug tent';
  S.dayTime = 0.30;
  S.dayCount = (S.dayCount || 1) + 1;
  S.hp = Math.min(P.maxHp, S.hp + P.maxHp * sleepFrac);
  S.hunger = clamp(S.hunger - 15, 0, 100);
  S.thirst = clamp(S.thirst - 12, 0, 100);
  S.stats.slept++;
  questEvent('sleep', 1);
  rerollWeather();
  RT.fishing = null;
  toast('You slept well (' + sleepKind + '). Day ' + S.dayCount + ' dawns.', 'good');
  burst(S.x, S.y - 6, '#c9a8ff', 18, 110, 4, 0.7);
  sfx('heal');
}
function workout() {
  initAudio();
  if (!nearCamp(320)) { toast('Work out at CAMP (near the tent)', 'bad'); return; }
  if (S.lastWorkoutDay === S.dayCount) { toast('Already trained today. Rest, eat, return tomorrow!', 'bad'); return; }
  S.lastWorkoutDay = S.dayCount;
  S.points = (S.points || 0) + 1;
  S.hunger = clamp(S.hunger - 8, 0, 100);
  toast('Workout done! +1 SKILL POINT (spend in BAG)', 'good');
  burst(S.x, S.y - 8, '#ffd94d', 16, 160, 4, 0.6);
  sfx('level');
}
function togglePhotoMode() {
  const on = document.body.classList.toggle('photoMode');
  if (on) {
    S.stats.photos = (S.stats.photos || 0) + 1;
    const fl = document.createElement('div');
    fl.style.cssText = 'position:fixed;inset:0;background:#fff;z-index:999;pointer-events:none;opacity:0.9;transition:opacity .45s';
    document.body.appendChild(fl);
    requestAnimationFrame(function () { fl.style.opacity = '0'; });
    setTimeout(function () { fl.remove(); }, 500);
    toast('PHOTO MODE: UI hidden for your screenshot. Press the camera button or P to bring it back.', 'good');
    save();
  }
  return on;
}
function playFlute() {
  initAudio();
  if (!(S.owned && S.owned.flute)) { toast('Craft a FLUTE in the LIFE tab first', 'bad'); return; }
  if (RT.time < (RT.fluteCd || 0)) { toast('The flute needs a breath...', 'bad'); return; }
  RT.fluteCd = RT.time + 18;
  RT.calmUntil = RT.time + 9;
  RT.fluteSong = ((RT.fluteSong || 0) + 1) % 3;
  const songs = [
    { name: 'River Tune', seq: [392, 523, 587, 659, 587, 523, 440, 392] },
    { name: 'Ember Waltz', seq: [330, 392, 440, 523, 440, 392, 330, 294] },
    { name: 'Sky Reel', seq: [523, 659, 784, 880, 784, 659, 587, 523] },
  ];
  const song = songs[RT.fluteSong];
  for (let i = 0; i < song.seq.length; i++) tone(song.seq[i], 0.26, 'triangle', 0.085, i * 0.16);
  burst(S.x, S.y - 18, '#7ad7e8', 14, 90, 4, 0.9);
  S.stats.music++;
  toast('You play the ' + song.name + '. The wild calms down... (play again for another tune)', 'good');
}
function doEmote() {
  initAudio();
  RT.emoteT = 1.4;
  S.stats.danced = (S.stats.danced || 0) + 1;
  RT.emoteIdx = ((RT.emoteIdx || 0) + 1) % 3;
  const names = ['You wave at the realm!', 'You dance a little jig!', 'You leap for joy!'];
  burst(S.x, S.y - 16, RT.emoteIdx === 1 ? '#f28aa8' : '#ffd94d', 14, 110, 4, 0.7);
  floater(S.x, S.y - 30, ['WAVE!', 'DANCE!', 'JUMP!'][RT.emoteIdx], '#ffd94d', 15);
  toast(names[RT.emoteIdx], 'good');
}
function useHomeCharm() {
  initAudio();
  if (!(S.owned && S.owned.homeCharm)) { toast('Craft a HOMEWARD CHARM in the LIFE tab first', 'bad'); return false; }
  if (RT.time < (RT.homeCdUntil || 0)) { toast('The charm is still warm... wait a few seconds', 'bad'); return false; }
  RT.homeCdUntil = RT.time + 45;
  S.x = 0; S.y = 60; RT.camX = 0; RT.camY = 60; RT.fishing = null;
  burst(0, 40, '#c9a8ff', 24, 160, 4, 0.7);
  toast('The charm flares violet - you are home at camp!', 'good');
  sfx('level');
  save();
  return true;
}
function claimDaily() {
  initAudio();
  if (S.lastDailyDay === S.dayCount) { toast('Today\'s daily gift is already claimed - tomorrow brings more!', 'bad'); return; }
  S.lastDailyDay = S.dayCount;
  const goldAmt = 100 + Math.min(900, (S.dayCount || 1) * 25);
  S.gold += goldAmt; S.stats.goldEarned = (S.stats.goldEarned || 0) + goldAmt;
  let extra = '';
  if ((S.dayCount || 1) % 7 === 0) { gainGems(2); extra = ' + 2 GEMS (weekly bonus!)'; }
  if ((S.dayCount || 1) % 3 === 0) { S.potions++; extra += ' + 1 POTION'; }
  toast('Daily gift claimed: +' + fmt(goldAmt) + ' gold' + extra + '!', 'good');
  sfx('coin');
  burst(S.x, S.y - 10, '#ffd666', 20, 160, 4, 0.7);
}
function ensureBounty() {
  if (!S.bounty || S.bounty.day !== S.dayCount) {
    const target = 8 + Math.floor(Math.random() * 8);
    S.bounty = { day: S.dayCount, target, left: target, claimed: false, rewardGold: 150 + (S.dayCount || 1) * 10, rewardGems: 2 };
  }
  return S.bounty;
}
function claimBounty() {
  initAudio();
  const b = ensureBounty();
  if (b.left > 0) { toast('Bounty not done yet: ' + b.left + ' monsters to go!', 'bad'); return; }
  if (b.claimed) { toast('That bounty is already claimed - a fresh one posts tomorrow.', 'bad'); return; }
  b.claimed = true;
  S.gold += b.rewardGold; S.stats.goldEarned = (S.stats.goldEarned || 0) + b.rewardGold;
  gainGems(b.rewardGems);
  toast('BOUNTY CLAIMED: +' + fmt(b.rewardGold) + ' gold and +' + b.rewardGems + ' gems!', 'good');
  sfx('coin');
}
function enchantCost() {
  const matId = MATERIALS[highestTierAtDepth(depthAt(S.x, S.y))].id;
  const m = {}; m[matId] = 3;
  return { gold: 100, mats: m, items: {} };
}
function enchantItem(kind) {
  initAudio();
  if (!payCost(enchantCost())) { toast('Enchanting needs 100 gold + 3 rare material (go deeper for rarer)', 'bad'); return; }
  S.buffs = S.buffs || { w: 0, a: 0, b: 0 };
  S.buffs[kind] = 180;
  questEvent('enchant', 1);
  toast('ENCHANTED! Buff active for 3 minutes', 'good');
  burst(S.x, S.y - 8, '#c9a8ff', 22, 170, 4, 0.7);
  sfx('level');
}
function brewItem(kind) {
  const def = BREWS.find(function (b) { return b.kind === kind; });
  if (!def) return;
  initAudio();
  if (!payCost(def.cost)) { toast('Not enough ingredients for ' + def.name, 'bad'); return; }
  S.buffs = S.buffs || { w: 0, a: 0, b: 0 };
  S.buffs[kind] = 180;
  questEvent('enchant', 1);
  toast('Brewed ' + def.name + '! Buff active for 3 minutes', 'good');
  sfx('buy');
}
function readBook() {
  initAudio();
  if (!(S.books > 0)) { toast('No books. Elites and bosses drop them', 'bad'); return; }
  S.books--;
  const line = LORE[Math.floor(Math.random() * LORE.length)];
  gainXp(20 + S.level * 6);
  if (Math.random() < 0.35) { S.points = (S.points || 0) + 1; toast('BOOK: ' + line + ' (+1 SKILL POINT!)', 'good'); }
  else toast('BOOK: ' + line, 'good');
  sfx('quest');
}
function useTreasureMap() {
  initAudio();
  if (!(S.maps > 0)) { toast('No treasure maps. Bosses sometimes drop them', 'bad'); return; }
  if (S.treasure) { toast('You already have a treasure marked - follow the GOLD arrow', 'bad'); return; }
  S.maps--;
  const a = Math.random() * Math.PI * 2, d = 900 + Math.random() * 600;
  { let aa = a; for (let tt = 0; tt < 12; tt++) { const tx2 = Math.round(S.x + Math.cos(aa) * d), ty2 = Math.round(S.y + Math.sin(aa) * d); if (!isWaterAt(tx2, ty2)) { S.treasure = { x: tx2, y: ty2 }; break; } aa += 1.1; } if (!S.treasure) S.treasure = { x: Math.round(S.x + Math.cos(a) * d), y: Math.round(S.y + Math.sin(a) * d) }; }
  toast('TREASURE MAP! Follow the GOLD arrow and dig there', 'good');
  sfx('quest');
}
function digLoot(n) {
  const depth = depthAt(S.x, S.y);
  let amt = Math.round((25 + depth * 15 + Math.random() * 40) * ((S.owned && S.owned.shovel) ? 1.5 : 1));
  gainGold(amt, n.x, n.y - 8);
  const tier = clamp(Math.floor(depth / 2) + Math.floor(Math.random() * 2), 0, 10);
  gainMat(MATERIALS[tier].id, 1 + Math.floor(Math.random() * 2), n.x, n.y - 24);
  if (Math.random() < 0.14) { S.books = (S.books || 0) + 1; floater(n.x, n.y - 40, '+1 BOOK', '#c9a8ff', 14); }
  burst(n.x, n.y - 6, '#b3814d', 14, 140, 4, 0.5);
  sfx('coin');
}
function digTreasure() {
  const depth = depthAt(S.x, S.y);
  const amt = Math.round(200 + depth * 60);
  gainGold(amt, S.treasure.x, S.treasure.y - 10);
  const tier = clamp(highestTierAtDepth(depth) + 1, 0, 10);
  gainMat(MATERIALS[tier].id, 5, S.treasure.x, S.treasure.y - 30);
  S.books = (S.books || 0) + 1;
  if (Math.random() < 0.4) { S.maps = (S.maps || 0) + 1; floater(S.treasure.x, S.treasure.y - 46, '+1 MAP', '#ffd94d', 14); }
  burst(S.treasure.x, S.treasure.y, '#ffd94d', 42, 260, 5, 1);
  toast('TREASURE FOUND!', 'good');
  sfx('level');
  S.treasure = null;
}
function buyShop(id) {
  initAudio();
  if (!nearCamp(320)) { toast('Mira the merchant is at CAMP. Walk home (follow CAMP arrow)', 'bad'); return; }
  const prices0 = { food: 15, seeds: 10, cloth: 40, meat: 25, rod: 100, charm: 200 };
  const p = Math.max(1, Math.round((prices0[id] || 0) * (1 - kingdomLevel() * 0.05)));
  if (S.gold < p) { toast('Need ' + p + ' gold for that', 'bad'); return; }
  if (id === 'rod') {
    if (rodGradeOf() >= 0) { toast('You already own a rod: ' + rodDisplayName(), 'bad'); return; }
    S.gold -= p; S.owned = S.owned || {}; S.owned.rod = true; S.rodGrade = Math.max(S.rodGrade || -1, 0);
    toast('Bought BAMBOO ROD! Fish at ponds or blue water by holding MINE near water', 'good');
  } else if (id === 'charm') {
    S.gold -= p; S.owned = S.owned || {}; S.owned.charm = true;
    toast('Bought PET CHARM: next tame always works', 'good');
  } else {
    S.gold -= p;
    if (id === 'food') S.food++;
    else if (id === 'seeds') S.seeds = (S.seeds || 0) + 1;
    else if (id === 'cloth') S.inv.cloth = (S.inv.cloth || 0) + 2;
    else if (id === 'meat') S.meat = (S.meat || 0) + 1;
    toast('Bought 1 ' + id.toUpperCase(), 'good');
  }
  sfx('coin');
}
function friendshipMilestone(id, before, after) {
  if (Math.floor(before / 25) === Math.floor(after / 25)) return;
  if (id === 'merchant') { S.gold += 150; toast('MIRA slipped you 150 gold. Friendship pays!', 'good'); }
  else if (id === 'farmer') { S.seeds = (S.seeds || 0) + 3; toast('TILLER gave you 3 SEEDS!', 'good'); }
  else if (id === 'keeper') { S.meat = (S.meat || 0) + 2; toast('WREN gave you 2 MEAT for your animals!', 'good'); }
}
function giftNPC(id) {
  initAudio();
  if (!(S.food > 0)) { toast('Bring FOOD to gift (berries work)', 'bad'); return; }
  S.food--;
  const before = S.friendship[id] || 0;
  S.friendship[id] = Math.min(100, before + 9);
  friendshipMilestone(id, before, S.friendship[id]);
  toast('They loved your gift! Friendship +' + '9', 'good');
  sfx('pickup');
}
function talkNPC(npc) {
  RT.npcCd = RT.npcCd || {};
  if (RT.time < (RT.npcCd[npc.id] || 0)) { toast(npc.name + ' is busy for a moment...', ''); return true; }
  RT.npcCd[npc.id] = RT.time + 14;
  const lines = DIALOGUES[npc.id] || ['Hello, traveler.'];
  const idx = S.talks[npc.id] || 0;
  S.talks[npc.id] = idx + 1;
  const before = S.friendship[npc.id] || 0;
  S.friendship[npc.id] = Math.min(100, before + 3);
  friendshipMilestone(npc.id, before, S.friendship[npc.id]);
  toast(npc.name + ': ' + lines[idx % lines.length]);
  floater(npc.x, npc.y - 42, npc.name, npc.color, 10);
  sfx('pickup');
  return true;
}
function toggleRide(p) {
  p.until = RT.time + 1.5;
  if (RT.mounted === p) { RT.mounted = null; RT.fishing = null; toast('Dismounted'); return true; }
  RT.mounted = p;
  RT.fishing = null;
  S.stats.rides++;
  questEvent('ride', 1);
  toast('Riding! Much faster. HIT/MINE again to dismount', 'good');
  sfx('dash');
  return true;
}
function passiveInteract(p) {
  initAudio();
  S.animalDex = S.animalDex || [];
  if (S.animalDex.indexOf(p.kind) < 0) S.animalDex.push(p.kind);
  if (p.kind === 'horse' || p.kind === 'camel' || p.kind === 'donkey' || p.kind === 'llama') { if (RT.time < (p.until || 0)) return true; return toggleRide(p); }
  if (RT.time < (p.until || 0)) { toast('Give it a moment...'); return true; }
  if (p.kind === 'cow') {
    p.until = RT.time + 55;
    S.thirst = clamp(S.thirst + 45, 0, 100);
    S.hunger = clamp(S.hunger + 10, 0, 100);
    S.stats.animalsUsed++; questEvent('animal', 1);
    floater(p.x, p.y - 24, '+MILK - WATER+', '#7ad7e8', 13);
    sfx('heal');
  } else if (p.kind === 'sheep') {
    p.until = RT.time + 70;
    S.inv.cloth = (S.inv.cloth || 0) + 1;
    S.stats.animalsUsed++; questEvent('animal', 1);
    floater(p.x, p.y - 24, '+1 CLOTH', '#ffffff', 14);
    sfx('pickup');
  } else if (p.kind === 'chicken') {
    p.until = RT.time + 40;
    S.food++;
    S.stats.animalsUsed++; questEvent('animal', 1);
    floater(p.x, p.y - 22, '+1 EGG (FOOD)', '#4ade80', 13);
    sfx('pickup');
  } else if (p.kind === 'penguin') {
    p.until = RT.time + 50;
    S.fish = (S.fish || 0) + 1;
    S.stats.animalsUsed++; questEvent('animal', 1);
    floater(p.x, p.y - 24, '+1 FISH (GIFT)', '#7ad7e8', 13);
    sfx('pickup');
  } else if (p.kind === 'toad') {
    p.until = RT.time + 60;
    S.seeds = (S.seeds || 0) + 1;
    S.stats.animalsUsed++; questEvent('animal', 1);
    floater(p.x, p.y - 22, '+1 SEED', '#a3e635', 13);
    toast('The toad croaks happily and drops a seed. Nature is generous.');
    sfx('pickup');
  } else if (p.kind === 'pig') {
    p.until = RT.time + 80;
    S.food += 1; S.seeds = (S.seeds || 0) + 1;
    S.stats.animalsUsed++; questEvent('animal', 1);
    floater(p.x, p.y - 22, '+TRUFFLE +FOOD +SEED', '#f28aa0', 13);
    sfx('pickup');
  } else if (p.kind === 'rabbit') {
    p.until = RT.time + 65;
    S.inv.cloth = (S.inv.cloth || 0) + 1;
    S.stats.animalsUsed++; questEvent('animal', 1);
    floater(p.x, p.y - 22, '+SOFT FUR (CLOTH)', '#ffffff', 13);
    sfx('pickup');
  } else if (p.kind === 'duck') {
    p.until = RT.time + 45;
    S.food++;
    S.stats.animalsUsed++; questEvent('animal', 1);
    floater(p.x, p.y - 22, '+1 DUCK EGG (FOOD)', '#4ade80', 13);
    sfx('pickup');
  } else if (p.kind === 'goat') {
    p.until = RT.time + 55;
    S.thirst = clamp(S.thirst + 35, 0, 100);
    S.hunger = clamp(S.hunger + 8, 0, 100);
    S.stats.animalsUsed++; questEvent('animal', 1);
    floater(p.x, p.y - 24, '+GOAT MILK', '#7ad7e8', 13);
    sfx('heal');
  } else if (p.kind === 'deer') {
    p.until = RT.time + 90;
    S.inv.bone = (S.inv.bone || 0) + 1; S.meat = (S.meat || 0) + 1;
    S.stats.animalsUsed++; questEvent('animal', 1);
    floater(p.x, p.y - 24, '+ANTLER BONE +MEAT', '#e8dcc3', 13);
    sfx('pickup');
  } else if (p.kind === 'turtle') {
    p.until = RT.time + 100;
    if (Math.random() < 0.35) { S.inv.pearl = (S.inv.pearl || 0) + 1; floater(p.x, p.y - 22, '+1 PEARL!', '#7ad7e8', 14); }
    else { S.fish = (S.fish || 0) + 1; floater(p.x, p.y - 22, '+1 FISH (GIFT)', '#7ad7e8', 13); }
    S.stats.animalsUsed++; questEvent('animal', 1);
    sfx('pickup');
  }
  return true;
}
function tryTame() {
  initAudio();
  let best = null, bd = 115 * 115;
  for (const e of currentVisible.enemies) {
    if (e.dead || !TAMABLE[e.def.name]) continue;
    const d = dist2(S.x, S.y, e.x, e.y);
    if (d < bd) { bd = d; best = e; }
  }
  if (!best) return false;
  if ((RT.pets || []).length >= 3) { toast('Full party! (3 pets max)', 'bad'); return true; }
  if ((S.meat || 0) < 2) { toast('It wants MEAT x2. Defeat monsters for meat', 'bad'); return true; }
  S.meat -= 2;
  const hasCharm = !!(S.owned && S.owned.charm);
  if (hasCharm) S.owned.charm = false;
  if (hasCharm || Math.random() < 0.55) {
    best.dead = true;
    const nm = PET_NAMES[Math.floor(Math.random() * PET_NAMES.length)];
    RT.pets.push({ name: nm, species: best.def.name, x: best.x, y: best.y, atkCd: 0, wob: Math.random() * 6 });
    if (!S.pets) S.pets = [];
    S.pets.push({ name: nm, species: best.def.name, x: Math.round(best.x), y: Math.round(best.y) });
    S.stats.tamed++;
    questEvent('tame', 1);
    if (S.stats.tamed === 1) setTimeout(function () { queueStory('tame'); }, 800);
    burst(best.x, best.y - 8, '#f28aa0', 22, 150, 4, 0.7);
    toast(nm + ' the ' + best.def.name + ' joins you!', 'good');
    sfx('level');
  } else {
    best.atkCd = 0;
    toast('It bolted! Try again (bring more meat)', 'bad');
  }
  updateHud(true);
  save();
  return true;
}
function rodBiteTime() { const g = rodGradeOf(); const mul = g >= 0 ? RODS[g].bite : 1; return (2.5 + Math.random() * 3.5) * mul; }
function startFishing(n) {
  initAudio();
  if (rodGradeOf() < 0) { toast('You need a FISHING ROD - craft a BAMBOO ROD in the LIFE tab', 'bad'); return; }
  if (RT.fishing && RT.fishing.node === n) return;
  RT.fishing = { node: n, x: n.x, y: n.y, t: rodBiteTime() };
  floater(S.x, S.y - 26, 'CAST!', '#7ad7e8', 13);
  sfx('mine');
}
function startFishingSpot(wp) {
  initAudio();
  if (rodGradeOf() < 0) { toast('You need a FISHING ROD - craft a BAMBOO ROD in the LIFE tab', 'bad'); return; }
  if (RT.fishing && RT.fishing.x === wp.x && RT.fishing.y === wp.y) return;
  RT.fishing = { node: null, x: wp.x, y: wp.y, t: rodBiteTime() };
  floater(S.x, S.y - 26, 'CAST!', '#7ad7e8', 13);
  sfx('mine');
}
function updateFishing(dt) {
  if (!RT.fishing) return;
  const f = RT.fishing;
  if (Math.hypot(RT.moveDx || 0, RT.moveDy || 0) > 0.2) { RT.fishing = null; return; }
  if (f.node) { if (dist2(S.x, S.y, f.node.x, f.node.y) > 115 * 115) { RT.fishing = null; return; } }
  else { if (dist2(S.x, S.y, f.x, f.y) > 150 * 150 || !isWaterAt(f.x, f.y)) { RT.fishing = null; return; } }
  f.t -= dt;
  if (f.t <= 0) {
    const g = rodGradeOf();
    const depth = depthAt(S.x, S.y);
    const fx0 = f.node ? f.node.x : f.x, fy0 = f.node ? f.node.y : f.y;
    const wi = cachedWaterInfo(fx0, fy0);
    const deepBonus = wi ? wi.depthFactor : 0;
    const rareChance = ((g >= 0 ? RODS[g].rare : 0.02) + depth * 0.004 + deepBonus * 0.3) * ((RT.festivalDay === S.dayCount && RT.festival === 3) ? 1.5 : 1); // Frost Fair: rarer fish glitter
    const fx = fx0, fy = fy0;
    if (Math.random() < Math.min(0.92, rareChance)) {
      const gv = Math.round((15 + g * 30 + depth * 3 + Math.random() * 20) * (1 + deepBonus * 1.5));
      S.fish = (S.fish || 0) + 1;
      S.stats.fishCaught++;
      setStoryFlag('rareFish', true, 'You caught a gleaming rare fish worth real gold.');
      questEvent('fish', 1);
      const fk = FISH_RARE[Math.floor(Math.random() * FISH_RARE.length)];
      dexFishAdd(fk.id);
      maybeShinyFish(fx, fy, fk.id);
      if (deepBonus > 0.6) S.stats.deepFish = (S.stats.deepFish || 0) + 1;
      gainGold(gv, fx, fy - 30);
      floater(fx, fy - 16, (deepBonus > 0.6 ? 'DEEP-SEA ' : '') + fk.name + '! +' + gv + ' GOLD', '#ffd94d', 15);
      burst(fx, fy - 4, '#ffd94d', 14, 150, 3.5, 0.6);
      sfx('quest');
      if (g >= 3 && Math.random() < 0.18) { gainGems(1, fx, fy - 48); }
    } else if (g === 0 && Math.random() < 0.12) {
      gainGold(2, fx, fy - 24);
      floater(fx, fy - 16, 'OLD BOOT... +2 GOLD', '#cbd5f5', 13);
      burst(fx, fy - 4, '#7ad7e8', 6, 110, 3, 0.45);
      sfx('mine');
    } else {
      S.fish = (S.fish || 0) + 1;
      S.stats.fishCaught++;
      questEvent('fish', 1);
      const ck = FISH_COMMON[Math.floor(Math.random() * FISH_COMMON.length)];
      dexFishAdd(ck.id);
      maybeShinyFish(fx, fy, ck.id);
      floater(fx, fy - 16, '+1 ' + ck.name, '#7ad7e8', 15);
      burst(fx, fy - 4, '#7ad7e8', 9, 130, 3, 0.5);
      sfx('pickup');
    }
    f.t = (3 + Math.random() * 4) * (g >= 0 ? RODS[g].bite : 1) * ((S.weather === 'rain' || S.weather === 'storm') ? 0.6 : 1) * (daylight() < 0.35 ? 0.8 : 1) * (1 - 0.04 * fishMastery()) * ((RT.festivalDay === S.dayCount && RT.festival === 1) ? 0.7 : 1); // Sunfair
  }
}
function spawnNightCreature() {
  // Zombies and skeletons claw out of the dark around you at night (land only - never in water)
  const defs = [ZOMBIE_DEF, SKELETON_DEF];
  for (let tries = 0; tries < 14; tries++) {
    const a = Math.random() * Math.PI * 2, d = 470 + Math.random() * 230;
    const x = S.x + Math.cos(a) * d, y = S.y + Math.sin(a) * d;
    if (isWaterAt(x, y)) continue;
    const ch = genChunk(Math.floor(x / CHUNK), Math.floor(y / CHUNK));
    if (!ch || !ch.enemies) continue;
    const def = defs[Math.floor(Math.random() * defs.length)];
    const lvl = Math.max(1, Math.round(depthAt(x, y) * 1.5 + 1));
    const scale = levelScale(lvl);
    const e = {
      x, y, vx: 0, vy: 0, def, lvl, elite: false,
      hp: Math.round(def.hp * scale), maxHp: Math.round(def.hp * scale),
      dmg: Math.round(def.dmg * (1 + (lvl - 1) * 0.22)), spd: def.spd * (0.9 + Math.random() * 0.25), scale: 1,
      atkCd: 0, shootCd: 1 + Math.random() * 2, wanderT: Math.random() * 3, wx: x, wy: y, dead: false, flash: 0, wob: Math.random() * 6,
    };
    ch.enemies.push(e);
    if (S.seenMobs && S.seenMobs.indexOf(def.name) < 0) S.seenMobs.push(def.name);
    burst(x, y - 6, '#9a6ee8', 10, 120, 4, 0.5);
    return e;
  }
  return null;
}
function contextInteract(autoSafe) {
  if (S.treasure && dist2(S.x, S.y, S.treasure.x, S.treasure.y) < 80 * 80) { digTreasure(); return true; }
  for (const c of (S.crops || [])) if (c.t >= 75 && (c.dim || 'overworld') === curDimKey() && dist2(S.x, S.y, c.x, c.y) < 85 * 85) { harvestCropAt(c); return true; }
  // watering: a dry growing crop drinks before anything else is demolished
  if (S.owned && S.owned.wateringCan && (S.canCharges || 0) > 0) {
    const dc = nearestDryCrop(85);
    if (dc && waterCropAt(dc)) return true;
  }
  for (const st of (S.structures || [])) {
    if (st.type !== 'sign' || (st.dim || 'overworld') !== curDimKey()) continue;
    if (dist2(S.x, S.y, st.x, st.y) >= 80 * 80) continue;
    const cur = SIGN_TEXTS.indexOf(st.txt || SIGN_TEXTS[0]);
    if (cur >= SIGN_TEXTS.length - 1) {
      if (autoSafe) return true; // AUTO reads signs, never picks them up
      const i = S.structures.indexOf(st); if (i >= 0) S.structures.splice(i, 1);
      S.stock = S.stock || {}; S.stock.sign = (S.stock.sign || 0) + 1;
      floater(st.x, st.y - 20, 'SIGN PICKED UP', '#ffb27a', 13); sfx('mine'); save(); return true;
    }
    st.txt = SIGN_TEXTS[cur + 1];
    floater(st.x, st.y - 40, st.txt, '#ffd94d', 12);
    toast('Sign reads: "' + st.txt + '" (keep tapping - the last tap picks it up)', 'good');
    sfx('pickup'); save(); return true;
  }
  // warp pads: stand on one, tap to warp to its twin
  {
    const pads = (S.structures || []).filter(function (s) { return s.type === 'warppad' && (s.dim || 'overworld') === curDimKey(); });
    for (let pi = 0; pi < pads.length; pi++) {
      const pad = pads[pi];
      if (dist2(S.x, S.y, pad.x, pad.y) < 55 * 55) {
        const partner = pads[pi % 2 === 0 ? pi + 1 : pi - 1];
        if (!partner) { toast('This warp pad hums alone - place its twin somewhere, then tap again', 'bad'); return true; }
        S.x = partner.x; S.y = partner.y; RT.camX = partner.x; RT.camY = partner.y; RT.fishing = null;
        S.stats.warpTrips = (S.stats.warpTrips || 0) + 1;
        burst(partner.x, partner.y - 6, '#c9a8dd', 20, 170, 4, 0.7);
        toast('WARP!', 'good'); sfx('quest'); save();
        return true;
      }
    }
  }
  // beehive: collect stored honey (tap twice with an empty hive to demolish it instead)
  for (const st of (S.structures || [])) {
    if (st.type !== 'beehive' || (st.dim || 'overworld') !== curDimKey()) continue;
    if (dist2(S.x, S.y, st.x, st.y) >= 80 * 80) continue;
    if ((st.stored || 0) > 0) { addPantry('honey', st.stored); S.stats.honeyFromHives = (S.stats.honeyFromHives || 0) + st.stored; floater(st.x, st.y - 24, '+' + st.stored + ' HONEY', '#ffd23e', 14); st.stored = 0; sfx('pickup'); save(); return true; }
    if (RT.time - (st._tapT || -9) < 1.5) continue;
    st._tapT = RT.time;
    toast('The bees are still working... tap again quickly to demolish', '');
    return true;
  }
  // wandering merchant: tap to open trade
  if (RT.merchant && dist2(S.x, S.y, RT.merchant.x, RT.merchant.y) < 110 * 110) { openPanel('life'); return true; }
  let bSt = null, bdSt = 68 * 68;
  for (const st of (S.structures || [])) {
    if (st.type === 'floor') continue;
    if ((st.dim || 'overworld') !== curDimKey()) continue;
    const d = dist2(S.x, S.y, st.x, st.y);
    if (d < bdSt) { bdSt = d; bSt = st; }
  }
  if (bSt && !autoSafe) { // AUTO never demolishes your own base - only a held button does
    const i = S.structures.indexOf(bSt);
    if (i >= 0) S.structures.splice(i, 1);
    S.stock = S.stock || {};
    S.stock[bSt.type] = (S.stock[bSt.type] || 0) + 1;
    burst(bSt.x, bSt.y - 6, '#b3814d', 12, 130, 4, 0.5);
    floater(bSt.x, bSt.y - 20, 'DEMOLISHED', '#ffb27a', 13);
    toast('Demolished ' + bSt.type.toUpperCase() + ' - back in stock x' + S.stock[bSt.type], 'good');
    sfx('mine');
    save();
    return true;
  }
  let bestP = null, bd = 95 * 95;
  for (const p of currentVisible.passives) {
    if (p.dead) continue;
    const d = dist2(S.x, S.y, p.x, p.y);
    if (d < bd) { bd = d; bestP = p; }
  }
  if (bestP) return passiveInteract(bestP);
  if (curDimKey() === 'overworld') for (const npc of NPCS) if (dist2(S.x, S.y, npc.x, npc.y) < 95 * 95) return talkNPC(npc);
  return false;
}
function updatePets(dt) {
  if (!RT.pets) RT.pets = [];
  RT.pets.forEach(function (pet, i) {
    pet.atkCd -= dt;
    pet.wob = (pet.wob || 0) + dt * 6;
    let tgt = null, td = 260 * 260;
    for (const e of currentVisible.enemies) {
      if (e.dead) continue;
      if ((S.petMode === 'stay' || S.petMode === 'guard') && pet.ax != null && dist2(pet.ax, pet.ay, e.x, e.y) > 320 * 320) continue;
      const d = dist2(pet.x, pet.y, e.x, e.y);
      if (d < td) { td = d; tgt = { ref: e, boss: false }; }
    }
    if (RT.boss && !RT.boss.dead) {
      const d = dist2(pet.x, pet.y, RT.boss.x, RT.boss.y);
      if (d < td) { td = d; tgt = { ref: RT.boss, boss: true }; }
    }
    let destX, destY, range;
    if (tgt) { destX = tgt.ref.x; destY = tgt.ref.y; range = 40; }
    else if (S.petMode === 'stay' || S.petMode === 'guard') {
      if (pet.ax == null) { pet.ax = pet.x; pet.ay = pet.y; }
      destX = pet.ax; destY = pet.ay; range = 8;
    } else {
      const ang = (RT.pets.length ? (i / RT.pets.length) * Math.PI * 2 : 0) + RT.time * 0.3;
      destX = S.x + Math.cos(ang) * 56; destY = S.y + Math.sin(ang) * 42 + 14; range = 10;
    }
    const dx = destX - pet.x, dy = destY - pet.y, dd = Math.hypot(dx, dy);
    if (dd > range && dd > 0.01) {
      const sp = (tgt ? 238 : 205) * (1 + 0.08 * (pet.evo || 0));
      pet.x += dx / dd * sp * dt;
      pet.y += dy / dd * sp * dt;
    } else if (tgt && pet.atkCd <= 0) {
      pet.atkCd = 0.7;
      const e = tgt.ref;
      const evoMul = 1 + 0.25 * (pet.evo || 0) + 0.1 * skillRank('animalfriend');
      const dmg = Math.round((5 + S.level) * evoMul * (0.9 + Math.random() * 0.3));
      e.hp -= dmg; e.flash = 0.14;
      floater(e.x, e.y - 18, dmg, '#f9a8d4', 12);
      burst(e.x, e.y - 6, '#f28aa0', 4, 110, 3, 0.4);
      if (e.hp <= 0) {
        if (tgt.boss) killBoss(e); else killEnemy(e);
        pet.xp = (pet.xp || 0) + 1 + ((skillRank('beastmaster') > 0 && Math.random() < 0.5 * skillRank('beastmaster')) ? 1 : 0);
        const newEvo = pet.xp >= 15 ? 2 : (pet.xp >= 5 ? 1 : 0);
        if (newEvo > (pet.evo || 0)) {
          pet.evo = newEvo; pet.lvl = newEvo + 1;
          floater(pet.x, pet.y - 30, (pet.name || 'PET') + ' EVOLVED!', '#ffd94d', 14);
          toast((pet.name || 'Your pet') + ' evolved to stage ' + (newEvo + 1) + '! Bigger, grander, deadlier.', 'good');
          sfx('level');
          burst(pet.x, pet.y - 10, '#ffd94d', 22, 160, 4, 0.7);
          save();
        }
      }
    }
  });
}
function updateTamable() {
  let ok = false;
  if ((S.meat || 0) >= 2 && (!RT.pets || RT.pets.length < 3)) {
    for (const e of currentVisible.enemies) {
      if (!e.dead && TAMABLE[e.def.name] && dist2(S.x, S.y, e.x, e.y) < 115 * 115) { ok = true; break; }
    }
  }
  RT.tamableNear = ok;
}
function drawPassive(p) {
  const info = PixelSprites.PASSIVE_SPRITES[p.kind];
  if (!info) return;
  const pp = toScreen(p.x, p.y);
  const sx = pp[0], sy = pp[1];
  if (sx < -80 || sx > W + 80 || sy < -80 || sy > H + 80) return;
  drawShadow(p.x, p.y, 20 * (info.scale || 1));
  const sprC = PixelSprites.get(info.s, info.pal);
  const asp = sprC ? sprC.height / sprC.width : 1;
  const wdt = 46 * (info.scale || 1), hgt = wdt * asp;
  const bob = Math.sin(p.wob || 0) * 2;
  const flip = info.s === 'quad' ? (p.x > S.x) : false;
  PixelSprites.draw(ctx, info.s, sx, sy - 4 + bob, wdt, hgt, info.pal, flip);
  if ((p.kind === 'horse' || p.kind === 'camel') && dist2(S.x, S.y, p.x, p.y) < 130 * 130 && RT.mounted !== p) {
    pixelLabel('RIDE', sx, sy - hgt / 2 - 10, '#ffd94d', 8);
  }
}
function drawPet(pet) {
  const info = PixelSprites.ENEMY_SPRITES[pet.species] || PixelSprites.ENEMY_SPRITES['Wolf'];
  if (!info) return;
  const pp = toScreen(pet.x, pet.y);
  const sx = pp[0], sy = pp[1];
  if (sx < -90 || sx > W + 90 || sy < -90 || sy > H + 90) return;
  const evoMul = 1 + 0.16 * (pet.evo || 0);
  drawShadow(pet.x, pet.y, 22 * (info.scale || 1) * evoMul);
  const bob = Math.sin(pet.wob || 0) * 2;
  const wdt = 50 * (info.scale || 1) * evoMul;
  const sprC = PixelSprites.get(info.s, info.pal);
  const asp = sprC ? sprC.height / sprC.width : 1;
  const hgt = wdt * asp;
  const flip = info.s === 'quad' ? (pet.x > S.x) : false;
  PixelSprites.draw(ctx, info.s, sx, sy - 4 + bob, wdt, hgt, info.pal, flip);
  if ((pet.evo || 0) >= 2) { ctx.fillStyle = '#ffd94d'; const tw = Math.sin(RT.time * 4 + (pet.wob || 0)) > 0 ? 3 : 2; ctx.fillRect(Math.round(sx) - tw, Math.round(sy - hgt / 2 - 10) - tw, tw * 2, tw * 2); }
  if (dist2(S.x, S.y, pet.x, pet.y) < 170 * 170) pixelLabel((pet.name || 'PET') + ((pet.evo || 0) > 0 ? ' +' : ''), sx, sy - hgt / 2 - 18, '#ffd94d', 8);
}
function drawMerchant() {
  const m = RT.merchant;
  if (!m) return;
  const pp = toScreen(m.x, m.y);
  const sx = pp[0], sy = pp[1];
  if (sx < -80 || sx > W + 80 || sy < -80 || sy > H + 80) return;
  drawShadow(m.x, m.y, 20);
  const bob = Math.sin(RT.time * 3) * 2;
  PixelSprites.draw(ctx, 'merchant', sx, sy - 6 + bob, 40, 56, null, m.x < S.x);
  pixelLabel('SOLACE - WANDERING MERCHANT', sx, sy - 46 + bob, '#ffd94d', 8);
  if (dist2(S.x, S.y, m.x, m.y) < 140 * 140) pixelLabel('TAP TO TRADE', sx, sy - 58 + bob, '#7ad7e8', 8);
}
function drawDelveRing() {
  const d = RT.delve;
  if (!d || !d.active) return;
  for (let i = 0; i < 24; i++) {
    const a = i / 24 * Math.PI * 2 + RT.time * 0.2;
    const wx = d.x + Math.cos(a) * 320, wy = d.y + Math.sin(a) * 320;
    const pp = toScreen(wx, wy);
    if (pp[0] < -40 || pp[0] > W + 40 || pp[1] < -40 || pp[1] > H + 40) continue;
    ctx.fillStyle = i % 2 ? '#5d4a7a' : '#8a6ab8';
    ctx.fillRect(pp[0] - 7, pp[1] - 10, 14, 20);
    ctx.fillStyle = '#c9a8dd';
    ctx.fillRect(pp[0] - 3, pp[1] - 14, 6, 5);
  }
  const pc = toScreen(d.x, d.y - 170);
  pixelLabel('RIFT DELVE - WAVE ' + d.wave, pc[0], pc[1], '#c9a8dd', 10);
}
const SIGN_TEXTS = ['CAMP THAT WAY <-', '-> DEEP SEA (COLD!)', 'FERN FARM THIS WAY', 'BEWARE THE NIGHT SHIFT', 'SUCH CROPS. WOW.', 'HOME SWEET HOME', 'THE BELL REMEMBERS', 'COLD WATER = TREASURE WATER', 'MIND THE MOON', 'PICK UP = LAST LINE'];
function drawStructure(st) {
  const pp = toScreen(st.x, st.y);
  const sx = pp[0], sy = pp[1];
  if (sx < -90 || sx > W + 90 || sy < -90 || sy > H + 90) return;
  drawShadow(st.x, st.y, 22);
  if (st.type === 'campfire') {
    ctx.fillStyle = '#8a97a8';
    for (let i = 0; i < 6; i++) { const a = i / 6 * Math.PI * 2; ctx.fillRect(sx + Math.cos(a) * 17 - 4, sy + 8 + Math.sin(a) * 6 - 3, 8, 6); }
    const fs = Math.floor(RT.time * 3) % 2 === 0 ? 'fire1' : 'fire2';
    PixelSprites.draw(ctx, fs, sx, sy - 4, 32, 34, null, false);
  } else if (st.type === 'tent') {
    PixelSprites.draw(ctx, 'tent', sx, sy - 10, 72, 54, null, false);
  } else if (st.type === 'torch') {
    PixelSprites.draw(ctx, 'torch', sx, sy - 8, 22, 32, null, false);
  } else if (st.type === 'fence') {
    PixelSprites.draw(ctx, 'fence', sx, sy - 4, 54, 32, null, false);
  } else if (st.type === 'barrel') {
    PixelSprites.draw(ctx, 'barrel', sx, sy - 6, 32, 38, null, false);
  } else if (st.type === 'table') {
    PixelSprites.draw(ctx, 'table', sx, sy - 4, 54, 30, null, false);
  } else if (st.type === 'scarecrow') {
    PixelSprites.draw(ctx, 'scarecrow', sx, sy - 12, 34, 48, null, false);
  } else if (st.type === 'house') {
    PixelSprites.draw(ctx, 'house', sx, sy - 14, 76, 62, null, false);
  } else if (st.type === 'barn') {
    PixelSprites.draw(ctx, 'barn', sx, sy - 12, 72, 56, null, false);
  } else if (st.type === 'windmill') {
    const wp = SETTINGS.reduceMotion ? 0 : RT.time;
    PixelSprites.draw(ctx, 'windmill', sx, sy - 20, 54, 72, null, false);
    ctx.fillStyle = '#e8dcc3';
    for (let wi = 0; wi < 4; wi++) {
      const wa = wp * 0.9 + wi * Math.PI / 2;
      ctx.fillRect(Math.round(sx + Math.cos(wa) * 13) - 3, Math.round(sy - 38 + Math.sin(wa) * 13) - 3, 6, 6);
    }
  } else if (st.type === 'market') {
    PixelSprites.draw(ctx, 'market', sx, sy - 12, 68, 54, null, false);
  } else if (st.type === 'tower') {
    PixelSprites.draw(ctx, 'tower', sx, sy - 22, 52, 84, null, false);
  } else if (st.type === 'wall') {
    PixelSprites.draw(ctx, 'wall', sx, sy - 8, 58, 40, null, false);
  } else if (st.type === 'floor') {
    ctx.fillStyle = '#9a6a3d'; ctx.fillRect(sx - 26, sy + 2, 52, 14);
    ctx.fillStyle = '#b3814d'; ctx.fillRect(sx - 26, sy + 2, 52, 4);
    ctx.fillStyle = '#7a4a21'; ctx.fillRect(sx - 2, sy + 2, 4, 14);
  } else if (st.type === 'lamp') {
    PixelSprites.draw(ctx, 'lamp', sx, sy - 16, 26, 44, null, false);
    const nf = 1 - daylight();
    if (nf > 0.35) { ctx.fillStyle = 'rgba(255,214,102,' + (0.13 * nf).toFixed(2) + ')'; ctx.beginPath(); ctx.arc(sx, sy - 26, 36, 0, 7); ctx.fill(); }
  } else if (st.type === 'bench') {
    PixelSprites.draw(ctx, 'bench', sx, sy - 2, 48, 26, null, false);
  } else if (st.type === 'flower') {
    PixelSprites.draw(ctx, 'flower', sx, sy - 4, 30, 32, null, false);
  } else if (st.type === 'sign') {
    ctx.fillStyle = '#7a4a21'; ctx.fillRect(sx - 3, sy - 16, 6, 24);
    ctx.fillStyle = '#b3814d'; ctx.fillRect(sx - 20, sy - 30, 40, 17);
    ctx.fillStyle = '#8a5f30'; ctx.fillRect(sx - 20, sy - 30, 40, 3); ctx.fillRect(sx - 20, sy - 16, 40, 3);
    ctx.fillStyle = '#5f3d20'; ctx.fillRect(sx - 13, sy - 24, 26, 3); ctx.fillRect(sx - 10, sy - 19, 20, 3);
    if (dist2(S.x, S.y, st.x, st.y) < 110 * 110) pixelLabel(st.txt || SIGN_TEXTS[0], sx, sy - 44, '#ffd94d', 8);
  } else if (st.type === 'sprinkler') {
    PixelSprites.draw(ctx, 'sprinkler', sx, sy - 8, 36, 34, null, false);
  } else if (st.type === 'beehive') {
    PixelSprites.draw(ctx, 'beehive', sx, sy - 6, 36, 34, null, false);
    if ((st.stored || 0) > 0 && dist2(S.x, S.y, st.x, st.y) < 110 * 110) pixelLabel('HONEY x' + st.stored + ' - TAP!', sx, sy - 42, '#ffd23e', 8);
  } else if (st.type === 'crate') {
    PixelSprites.draw(ctx, 'crate', sx, sy - 6, 38, 32, null, false);
  } else if (st.type === 'warppad') {
    PixelSprites.draw(ctx, 'warppad', sx, sy - 2, 52, 26, null, false);
    if (dist2(S.x, S.y, st.x, st.y) < 90 * 90) pixelLabel('WARP PAD - TAP TO WARP', sx, sy - 34, '#c9a8dd', 8);
  } else if (st.type === 'cauldron') {
    PixelSprites.draw(ctx, 'cauldron', sx, sy - 6, 38, 32, null, false);
  } else if (st.type === 'totem') {
    PixelSprites.draw(ctx, 'totem', sx, sy - 10, 30, 42, null, false);
  } else if (st.type === 'bellshrine') {
    PixelSprites.draw(ctx, 'bellshrine', sx, sy - 12, 58, 62, null, false);
    if (dist2(S.x, S.y, st.x, st.y) < 110 * 110) pixelLabel('BELL SHRINE - ASCEND HERE', sx, sy - 66, '#ffd94d', 8);
  } else if (st.type.indexOf('block') === 0) {
    const bc = BLOCK_COLORS[st.type] || '#8a97a8';
    ctx.fillStyle = '#05070f'; ctx.fillRect(sx - 19, sy - 24, 38, 34);
    ctx.fillStyle = bc; ctx.fillRect(sx - 17, sy - 22, 34, 30);
    ctx.fillStyle = 'rgba(255,255,255,0.38)'; ctx.fillRect(sx - 17, sy - 22, 34, 7);
    ctx.fillStyle = 'rgba(0,0,0,0.25)'; ctx.fillRect(sx - 17, sy + 3, 34, 5);
    ctx.strokeStyle = 'rgba(0,0,0,0.35)'; ctx.lineWidth = 2; ctx.strokeRect(sx - 12, sy - 17, 24, 19);
    ctx.fillStyle = 'rgba(255,255,255,0.55)';
    ctx.fillRect(sx - 10, sy - 12, 4, 4); ctx.fillRect(sx + 6, sy - 8, 4, 4);
    ctx.fillStyle = 'rgba(0,0,0,0.3)';
    ctx.fillRect(sx - 6, sy - 4, 5, 3); ctx.fillRect(sx + 2, sy + 1, 5, 3);
  }
}
function drawCrop(c) {
  const pp = toScreen(c.x, c.y);
  const sx = pp[0], sy = pp[1];
  if (sx < -60 || sx > W + 60 || sy < -60 || sy > H + 60) return;
  const def = cropDef(c.kind);
  const g = clamp(c.t / 75, 0, 1);
  const moist = c.moisture == null ? 60 : c.moisture;
  // soil tells the story: dark and damp when watered, pale and dusty when thirsty
  ctx.fillStyle = 'rgba(0,0,0,0.22)';
  ctx.beginPath(); ctx.ellipse(sx, sy + 11, 15, 5, 0, 0, 7); ctx.fill();
  ctx.fillStyle = moist > 60 ? '#4a2f18' : (moist > 30 ? '#5f3d20' : '#8a6844');
  ctx.fillRect(sx - 12, sy + 8, 24, 5);
  if (c.hoed) { ctx.fillStyle = 'rgba(0,0,0,0.35)'; ctx.fillRect(sx - 10, sy + 9, 20, 1); ctx.fillRect(sx - 10, sy + 11, 20, 1); }
  const ripe = g >= 1;
  // gentle breeze sway (frozen when Reduce Motion is on)
  ctx.save();
  ctx.translate(SETTINGS.reduceMotion ? 0 : Math.sin(RT.time * 1.8 + c.x * 0.06 + c.y * 0.04) * 1.6 * g, 0);
  if (g < 0.35) {
    ctx.fillStyle = '#57a85e';
    ctx.fillRect(sx - 2, sy + 2, 4, 8);
    ctx.fillRect(sx - 7, sy - 2, 5, 4);
    ctx.fillRect(sx + 3, sy - 4, 5, 4);
  } else if (def && def.tall) {
    // tall crops (sugarcane, corn, rice, pineapple, sunflower): stalks that tower as they ripen
    const hh = 16 + g * 34;
    ctx.fillStyle = '#57a85e';
    ctx.fillRect(sx - 9, sy + 9 - hh, 5, hh);
    ctx.fillRect(sx - 2, sy + 9 - hh * 1.12, 5, hh * 1.12);
    ctx.fillRect(sx + 6, sy + 9 - hh * 0.92, 5, hh * 0.92);
    ctx.fillStyle = '#3f8a47';
    ctx.fillRect(sx - 13, sy + 9 - hh * 0.8, 5, 3);
    ctx.fillRect(sx + 10, sy + 9 - hh * 0.85, 5, 3);
    if (ripe) {
      ctx.fillStyle = def.color || '#ffd23e';
      ctx.fillRect(sx - 10, sy + 9 - hh - 4, 7, 7);
      ctx.fillRect(sx - 3, sy + 9 - hh * 1.12 - 5, 7, 7);
      ctx.fillRect(sx + 5, sy + 9 - hh * 0.92 - 4, 7, 7);
    }
  } else {
    const sz = 24 + g * 22;
    PixelSprites.draw(ctx, 'bush', sx, sy - 4, sz, sz * 0.68, null, false);
    if (ripe) {
      ctx.fillStyle = (def && def.color) || { melon: '#f2b234', root: '#e0a83a', wheat: '#f2d98a', herb: '#7ad7a8', pumpkin: '#f2762e' }[c.kind] || '#e23b5a';
      ctx.fillRect(sx - 6, sy - 10, 6, 6);
      ctx.fillRect(sx + 6, sy - 4, 6, 6);
      ctx.fillRect(sx - 1, sy + 2, 6, 6);
    }
  }
  if (ripe && Math.floor(RT.time * 2) % 2 === 0) { ctx.fillStyle = '#ffd94d'; ctx.fillRect(sx + 12, sy - 16, 4, 4); ctx.fillRect(sx - 14, sy - 12, 4, 4); }
  // thirsty crops beg with a bobbing droplet
  if (moist < 30 && g > 0.2) {
    const bob = Math.sin(RT.time * 4 + sx * 0.1) * 2;
    ctx.fillStyle = '#6fc3e8';
    ctx.fillRect(sx - 2, sy - 18 + bob, 4, 6);
    ctx.fillStyle = '#bfe8ff';
    ctx.fillRect(sx - 1, sy - 20 + bob, 2, 2);
  }
  ctx.restore();
}
function drawNPC(npc) {
  const wx = npc.x + Math.sin(RT.time * 0.4 + npc.seed) * 16;
  const wy = npc.y + Math.cos(RT.time * 0.3 + npc.seed) * 10;
  const pp = toScreen(wx, wy);
  const sx = pp[0], sy = pp[1];
  if (sx < -70 || sx > W + 70 || sy < -70 || sy > H + 70) return;
  drawShadow(wx, wy + 14, 20);
  const bob = Math.sin(RT.time * 3 + npc.seed) * 1.5;
  PixelSprites.draw(ctx, 'humanoid', sx, sy - 8 + bob, 40, 50, npc.pal, false);
  pixelLabel(npc.name, sx, sy - 42, npc.color, 8);
  const hearts = Math.floor((S.friendship[npc.id] || 0) / 20);
  for (let i = 0; i < hearts; i++) PixelSprites.draw(ctx, 'heart', sx - 16 + i * 11, sy - 54, 10, 9, null, false);
}
