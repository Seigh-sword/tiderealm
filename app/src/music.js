/* ---------------- generative background music ----------------
   An endless seeded chiptune soundtrack: a pool of named tracks per mood
   (day / night / sea / rain / boss / delves / dimensions). Every track is
   re-composed from its seed each time it plays, so the 18 named tunes
   effectively never repeat - unlimited unique music, zero audio files. */
let musGain = null, musTimer = null, musNoiseBuf = null;
const MUS = { on: false, track: null, trackIdx: -1, step: 0, stepStart: 0, nextT: 0, notes: 0, plays: 0 };
const MUS_SCALES = {
  major: [0, 2, 4, 5, 7, 9, 11],
  minor: [0, 2, 3, 5, 7, 8, 10],
  dorian: [0, 2, 3, 5, 7, 9, 10],
  penta: [0, 2, 4, 7, 9],
};
const MUS_TRACKS = [
  { n: 'Emerald Shores', pool: 'day', root: 57, sc: 'major', bpm: 104, prog: [0, 7, 9, 5], drums: 1, wave: 'square' },
  { n: 'Sunny Meadows', pool: 'day', root: 60, sc: 'penta', bpm: 112, prog: [0, 5, 7, 0], drums: 1, wave: 'triangle' },
  { n: 'Whisperwood Waltz', pool: 'day', root: 55, sc: 'dorian', bpm: 92, prog: [0, -2, 3, 5], drums: 0, wave: 'triangle' },
  { n: 'Golden Hour', pool: 'day', root: 62, sc: 'major', bpm: 98, prog: [0, 9, 5, 7], drums: 1, wave: 'square' },
  { n: 'Moonlit Reef', pool: 'night', root: 57, sc: 'minor', bpm: 84, prog: [0, 3, 5, -2], drums: 0, wave: 'triangle' },
  { n: 'Starfall Lullaby', pool: 'night', root: 60, sc: 'penta', bpm: 78, prog: [0, 7, 3, 5], drums: 0, wave: 'sine' },
  { n: 'Umbral Drift', pool: 'night', root: 53, sc: 'minor', bpm: 88, prog: [0, 0, -4, -2], drums: 1, wave: 'triangle' },
  { n: 'Cold Middle', pool: 'sea', root: 55, sc: 'dorian', bpm: 96, prog: [0, -2, 5, 3], drums: 1, wave: 'triangle' },
  { n: 'Azure Dreaming', pool: 'sea', root: 59, sc: 'major', bpm: 100, prog: [0, 9, 7, 5], drums: 1, wave: 'sine' },
  { n: 'Bell Tolls for Thee', pool: 'boss', root: 50, sc: 'minor', bpm: 132, prog: [0, 0, -2, -4], drums: 2, wave: 'sawtooth' },
  { n: 'FIFTH-STAGE FURY', pool: 'boss', root: 52, sc: 'dorian', bpm: 140, prog: [0, 3, 0, -2], drums: 2, wave: 'square' },
  { n: 'The Maw Below', pool: 'dungeon', root: 48, sc: 'minor', bpm: 108, prog: [0, -2, 0, 3], drums: 1, wave: 'triangle' },
  { n: 'Crystal Halls', pool: 'dungeon', root: 57, sc: 'dorian', bpm: 116, prog: [0, 5, -2, 3], drums: 2, wave: 'square' },
  { n: 'Skyward Waltz', pool: 'dim', root: 62, sc: 'major', bpm: 96, prog: [0, 7, 9, 5], drums: 0, wave: 'sine' },
  { n: 'Void Lullaby', pool: 'dim', root: 55, sc: 'minor', bpm: 82, prog: [0, 3, -2, -4], drums: 0, wave: 'triangle' },
  { n: 'Deep Reef Cathedral', pool: 'dim', root: 53, sc: 'dorian', bpm: 90, prog: [0, 5, 3, -2], drums: 1, wave: 'triangle' },
  { n: 'Rain on the Roof', pool: 'rain', root: 58, sc: 'penta', bpm: 86, prog: [0, 5, 7, 3], drums: 0, wave: 'triangle' },
  { n: 'Storm over the Azures', pool: 'rain', root: 55, sc: 'minor', bpm: 118, prog: [0, -2, 3, 5], drums: 1, wave: 'square' },
  { n: 'Sunset Funk', pool: 'day', root: 50, sc: 'minor', bpm: 112, prog: [0, 0, 3, 5], drums: 2, wave: 'square', style: 'funk' },
  { n: 'Harbor Groove', pool: 'day', root: 53, sc: 'dorian', bpm: 108, prog: [0, -2, 3, 5], drums: 2, wave: 'square', style: 'funk' },
  { n: 'Mirrorball Reef', pool: 'night', root: 55, sc: 'penta', bpm: 104, prog: [0, 7, 9, 5], drums: 2, wave: 'square', style: 'funk' },
];
function musWantedPool() {
  try {
    if (typeof RT !== 'undefined' && RT.boss && !RT.boss.dead) return 'boss';
    if (typeof RT !== 'undefined' && RT.delve) return 'dungeon';
    const dim = (typeof curDimKey === 'function') ? curDimKey() : 'overworld';
    if (dim !== 'overworld') return 'dim';
    if (typeof S !== 'undefined' && S && (S.weather === 'rain' || S.weather === 'storm')) return 'rain';
    if (typeof RT !== 'undefined' && RT.swimming) return 'sea';
    if (typeof daylight === 'function' && daylight() < 0.35) return 'night';
  } catch (e) {}
  return 'day';
}
function musGenMelody(tr, seed) {
  const rng = mulberry32(seed);
  const scale = MUS_SCALES[tr.sc];
  const mel = new Array(8 * 16).fill(-1);
  let deg = 4 + Math.floor(rng() * 3);
  for (let i = 0; i < mel.length; i++) {
    const s = i % 16;
    const r = rng();
    let play = (s % 4 === 0) ? r < 0.86 : (s % 2 === 0) ? r < 0.46 : r < 0.16;
    if (rng() < 0.05) play = false; // breaths between phrases
    if (!play) continue;
    const mv = rng();
    if (mv < 0.38) deg += 0;
    else if (mv < 0.7) deg += (rng() < 0.5 ? -1 : 1);
    else if (mv < 0.89) deg += (rng() < 0.5 ? -2 : 2);
    else deg += (rng() < 0.5 ? -3 : 3);
    deg = clamp(deg, 0, scale.length * 2 - 1);
    mel[i] = deg;
  }
  return mel;
}
function musMidi(tr, chordRoot, deg) {
  const scale = MUS_SCALES[tr.sc];
  const len = scale.length;
  return chordRoot + 12 + scale[((deg % len) + len) % len] + 12 * Math.floor(deg / len);
}
function musNote(midi, t, dur, type, vol) {
  const o = audioCtx.createOscillator(), g = audioCtx.createGain();
  o.type = type || 'square';
  o.frequency.setValueAtTime(440 * Math.pow(2, (midi - 69) / 12), t);
  g.gain.setValueAtTime(0.0001, t);
  g.gain.exponentialRampToValueAtTime(Math.max(0.0002, vol), t + 0.02);
  g.gain.exponentialRampToValueAtTime(0.0001, t + dur);
  o.connect(g); g.connect(musGain);
  o.start(t); o.stop(t + dur + 0.05);
  MUS.notes++;
}
function musHat(t, vol) {
  if (!musNoiseBuf) {
    musNoiseBuf = audioCtx.createBuffer(1, audioCtx.sampleRate * 0.3, audioCtx.sampleRate);
    const d = musNoiseBuf.getChannelData(0);
    for (let i = 0; i < d.length; i++) d[i] = Math.random() * 2 - 1;
  }
  const src = audioCtx.createBufferSource(); src.buffer = musNoiseBuf;
  const f = audioCtx.createBiquadFilter(); f.type = 'highpass'; f.frequency.value = 6000;
  const g = audioCtx.createGain();
  g.gain.setValueAtTime(vol, t);
  g.gain.exponentialRampToValueAtTime(0.0001, t + 0.05);
  src.connect(f); f.connect(g); g.connect(musGain);
  src.start(t); src.stop(t + 0.08);
}
function musKick(t, vol) {
  const o = audioCtx.createOscillator(), g = audioCtx.createGain();
  o.type = 'sine';
  o.frequency.setValueAtTime(130, t);
  o.frequency.exponentialRampToValueAtTime(42, t + 0.11);
  g.gain.setValueAtTime(vol, t);
  g.gain.exponentialRampToValueAtTime(0.0001, t + 0.13);
  o.connect(g); g.connect(musGain);
  o.start(t); o.stop(t + 0.16);
}
function musWah(midi, t, dur, vol) {
  const o = audioCtx.createOscillator(), g = audioCtx.createGain(), f = audioCtx.createBiquadFilter();
  o.type = 'sawtooth';
  o.frequency.setValueAtTime(440 * Math.pow(2, (midi - 69) / 12), t);
  f.type = 'bandpass'; f.Q.value = 2.2;
  f.frequency.setValueAtTime(700, t);
  f.frequency.exponentialRampToValueAtTime(2600, t + dur * 0.4);
  f.frequency.exponentialRampToValueAtTime(800, t + dur);
  g.gain.setValueAtTime(0.0001, t);
  g.gain.exponentialRampToValueAtTime(vol, t + 0.03);
  g.gain.exponentialRampToValueAtTime(0.0001, t + dur);
  o.connect(f); f.connect(g); g.connect(musGain);
  o.start(t); o.stop(t + dur + 0.05);
  MUS.notes++;
}
const MUS_FUNK_BASS = [
  [0, -1, -1, 0, -1, -1, 12, -1, 0, -1, -1, 7, -1, -1, 12, -1],
  [0, -1, -1, 0, -1, 10, -1, 0, -1, -1, 12, -1, 7, -1, -1, 10],
];
function musScheduleStep(rel, t) {
  const tr = MUS.track;
  if (!tr) return;
  const stepDur = 60 / tr.bpm / 4;
  const bar = Math.floor(rel / 16), s = rel % 16;
  const chordRoot = tr.root + tr.prog[bar % tr.prog.length];
  const minorish = (tr.sc === 'minor' || tr.sc === 'dorian');
  const third = minorish ? 3 : 4;
  if (tr.style === 'funk') {
    // slap-funk: syncopated octave bass pops, guitar chops on the offbeats, wah lead
    const fb = MUS_FUNK_BASS[bar % 2][s];
    if (fb >= 0) musNote(chordRoot - 12 + fb, t, stepDur * 1.6, 'triangle', 0.1);
    if (s === 2 || s === 5 || s === 9 || s === 12) { musHat(t, 0.05); musNote(chordRoot + third + 12, t, stepDur * 0.7, 'sawtooth', 0.022); }
    if (s % 8 === 0 || s % 8 === 4) musKick(t, 0.12);
    if (s % 4 === 2) musHat(t, 0.02);
    const fdeg = MUS.mel ? MUS.mel[rel % MUS.mel.length] : -1;
    if (fdeg >= 0) musWah(musMidi(tr, chordRoot, fdeg), t, stepDur * 1.8, 0.055);
    return;
  }
  if (s === 0) { // pad chord, one soft breath per bar
    musNote(chordRoot, t, stepDur * 15, 'triangle', 0.026);
    musNote(chordRoot + third, t, stepDur * 15, 'triangle', 0.02);
    musNote(chordRoot + 7, t, stepDur * 15, 'triangle', 0.02);
  }
  // bass walk
  if (s === 0 || s === 8) musNote(chordRoot - 12, t, stepDur * 3, 'triangle', 0.085);
  else if (s === 10 && bar % 2 === 1) musNote(chordRoot - 5, t, stepDur * 2, 'triangle', 0.06);
  else if (s === 14) musNote(chordRoot - 12 + 7, t, stepDur * 2, 'triangle', 0.055);
  // sparkle arpeggio
  if (s % 2 === 0) {
    const tones = [0, third + 12, 7 + 12, third + 12];
    musNote(chordRoot + tones[(s / 2) % 4], t, stepDur * 1.1, 'square', 0.014);
  }
  // lead melody (8-bar phrase, generated fresh each play)
  const deg = MUS.mel ? MUS.mel[rel % MUS.mel.length] : -1;
  if (deg >= 0) musNote(musMidi(tr, chordRoot, deg), t, stepDur * 1.9, tr.wave, tr.pool === 'boss' ? 0.05 : 0.04);
  // drums
  if (tr.drums >= 1 && s % 4 === 2) musHat(t, 0.018);
  if (tr.drums >= 2) {
    if (s % 8 === 0 || s % 8 === 4) musKick(t, 0.11);
    if (s % 2 === 0) musHat(t, 0.012);
  }
}
function musPickTrack(first) {
  const pool = musWantedPool();
  let cands = MUS_TRACKS.map((tr, i) => i).filter(i => MUS_TRACKS[i].pool === pool);
  if (!cands.length) cands = MUS_TRACKS.map((tr, i) => i);
  if (cands.length > 1 && MUS.trackIdx >= 0) cands = cands.filter(i => i !== MUS.trackIdx);
  const idx = cands[Math.floor(Math.random() * cands.length)];
  MUS.trackIdx = idx;
  MUS.track = MUS_TRACKS[idx];
  MUS.plays++;
  MUS.mel = musGenMelody(MUS.track, (idx + 1) * 7919 + MUS.plays * 1299709);
  if (!first) {
    try { if (typeof RT !== 'undefined' && RT.started && typeof S !== 'undefined' && S && typeof floater === 'function') floater(S.x, S.y - 48, '♪ ' + MUS.track.n, '#ffd94d', 13); } catch (e) {}
  }
}
function musTick() {
  if (!MUS.on || !audioCtx || !musGain || !MUS.track) return;
  const stepDur = 60 / MUS.track.bpm / 4;
  while (MUS.nextT < audioCtx.currentTime + 0.35) {
    const rel = MUS.step - MUS.stepStart;
    if (rel >= 0) musScheduleStep(rel, MUS.nextT);
    MUS.step++;
    MUS.nextT += 60 / MUS.track.bpm / 4;
    // bar boundary: maybe switch track (16 bars played, or the mood changed)
    if (MUS.step % 16 === 0 && rel >= 16 * 16 - 16) {
      const barsPlayed = Math.floor(Math.max(0, rel) / 16);
      if (barsPlayed >= 16 || (barsPlayed >= 4 && musWantedPool() !== MUS.track.pool)) {
        musPickTrack(false);
        MUS.stepStart = MUS.step + 16; // one bar of breath between tunes
      }
    }
  }
}
function startMusic() {
  if (!audioCtx || typeof SETTINGS === 'undefined') return;
  if (SETTINGS.music === false || SETTINGS.sound === false) return;
  try {
    if (!musGain) { musGain = audioCtx.createGain(); musGain.gain.value = 0.9; musGain.connect(audioCtx.destination); }
    musGain.gain.setTargetAtTime(0.9, audioCtx.currentTime, 0.1);
  } catch (e) { return; }
  if (MUS.on) return;
  MUS.on = true;
  MUS.step = 0;
  if (!MUS.track) musPickTrack(true);
  MUS.stepStart = 0;
  MUS.nextT = audioCtx.currentTime + 0.12;
  if (musTimer) clearInterval(musTimer);
  musTimer = setInterval(musTick, 90);
  musTick();
}
function musPlayNamed(name) {
  const idx = MUS_TRACKS.findIndex(tr => tr.n === name);
  if (idx < 0 || !audioCtx) return false;
  MUS.trackIdx = idx;
  MUS.track = MUS_TRACKS[idx];
  MUS.plays++;
  MUS.mel = musGenMelody(MUS.track, (idx + 1) * 7919 + MUS.plays * 1299709);
  MUS.stepStart = MUS.step;
  try { if (typeof S !== 'undefined' && S && typeof floater === 'function') floater(S.x, S.y - 48, '♪ ' + MUS.track.n, '#ffd94d', 13); } catch (e) {}
  if (!MUS.on) startMusic();
  else MUS.nextT = Math.max(MUS.nextT, audioCtx.currentTime + 0.05);
  return true;
}
function stopMusic() {
  MUS.on = false;
  if (musTimer) { clearInterval(musTimer); musTimer = null; }
  try { if (musGain && audioCtx) musGain.gain.setTargetAtTime(0.0001, audioCtx.currentTime, 0.06); } catch (e) {}
}
function applyMusicEnabled() {
  if (typeof SETTINGS === 'undefined') return;
  if (audioCtx && SETTINGS.music !== false && SETTINGS.sound !== false) startMusic();
  else stopMusic();
}
function musicNow() {
  return {
    playing: !!MUS.on,
    track: MUS.track ? MUS.track.n : null,
    pool: MUS.track ? MUS.track.pool : null,
    notes: MUS.notes,
    plays: MUS.plays,
  };
}
