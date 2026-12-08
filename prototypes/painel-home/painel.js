'use strict';
/* ============================================================================
 * painel.js — telinha LED 32x32, PORT 1:1 do Android (MatrixPanelCore.java +
 * MatrixPanel.java), sem android.*. Fontes, paleta, tempos, dissolve, boot,
 * espectro com peak-hold, nota musical e ripple do remoto: tudo igual ao app.
 * ========================================================================== */

/* ---------------- constantes (MatrixPanelCore) ---------------- */
const COLS = 32, ROWS = 32, CELLS = COLS * ROWS;
const LED = 5, STEP = LED + 1;              // MatrixPanel: LED 5x5, gap 1
const BM_SIZE = COLS * STEP - 1;            // 191
const BEZEL_PX = 8;                         // (207 - 191) / 2
const PANEL_DEFAULT_SIZE = 207;

const BOOT_MS = 700, DISSOLVE_MS = 220, REMOTE_FLASH_MS = 2500,
      CYCLE_SLOT_MS = 6000, MUSIC_FRAME_MS = 66;

const COLOR_OFF   = 0xFF1A2028;
const COLOR_CLOCK = 0xFFF7F8FC;
const COLOR_DATE  = 0xFF7FD8E8;
const COLOR_NOTE  = 0xFFFFD25E;
const COLOR_REMOTE= 0xFF70DCB2;
const BAR_COLORS = [0xFFFFD25E,0xFFF27A9D,0xFF7FD8E8,0xFF70DCB2,
                    0xFFE8C97A,0xFFFFD25E,0xFFF27A9D,0xFF7FD8E8];
const BAR_COUNT = 8, BAR_W = 3, BAR_STEP = 4, BAR_X0 = 1;
const BAR_MAX_H = 22, BAR_MIN_H = 3;

const CONTENT_CLOCK = 0, CONTENT_DATE = 1, CONTENT_MUSIC = 2,
      CONTENT_REMOTE = 3, CONTENT_BOOT = 4;

/* ---------------- fonte 5x7 (FONT_BITS literal) ---------------- */
const FONT_CHARS = ['0','1','2','3','4','5','6','7','8','9',':','/'];
const FONT_BITS = [
  0b01110100011000110001100011000101110n, // 0
  0b00100011000010000100001000010001110n, // 1
  0b01110100010000100110010001000011111n, // 2
  0b11111000100010000010000011000101110n, // 3
  0b00010001100101010010111110001000010n, // 4
  0b11111100001111000001000011000101110n, // 5
  0b00110010001000011110100011000101110n, // 6
  0b11111000010001000100010000100001000n, // 7
  0b01110100011000101110100011000101110n, // 8
  0b01110100011000101111000010001001100n, // 9
  0b00000100001000000000100001000000000n, // :
  0b00001000100001000100010000100010000n, // /
];
const GLYPH_W = 5, GLYPH_H = 7, GLYPH_GAP = 1;

function glyphIndex(c) { return FONT_CHARS.indexOf(c); }
function glyphBit(c, x, y) {
  const g = glyphIndex(c);
  if (g < 0 || x < 0 || x >= GLYPH_W || y < 0 || y >= GLYPH_H) return false;
  return Number((FONT_BITS[g] >> BigInt(34 - y * GLYPH_W - x)) & 1n) === 1;
}
function glyphAdvance(c) {
  if (c === ' ') return 3;
  if (c === ':') return 1;
  if (c === '/') return 5;
  return glyphIndex(c) >= 0 ? GLYPH_W : 0;
}
function textWidth(s) {
  if (!s) return 0;
  let w = 0;
  for (let i = 0; i < s.length; i++) {
    const c = s[i];
    if (glyphIndex(c) < 0 && c !== ' ' && c !== ':' && c !== '/') continue;
    w += glyphAdvance(c);
    if (i < s.length - 1) w += GLYPH_GAP;
  }
  return w;
}

/* ---------------- helpers de cor ---------------- */
function hsv(h, s, v) {
  h = h - Math.floor(h);
  const i = Math.floor(h * 6) % 6;
  const f = h * 6 - i, p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
  let r, g, b;
  switch (i) {
    case 0: r = v; g = t; b = p; break;
    case 1: r = q; g = v; b = p; break;
    case 2: r = p; g = v; b = t; break;
    case 3: r = p; g = q; b = v; break;
    case 4: r = t; g = p; b = v; break;
    default: r = v; g = p; b = q; break;
  }
  return (255 << 24) | (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
}
function blend(a, b, t) {
  if (t < 0) t = 0; else if (t > 1) t = 1;
  const ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
  const br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
  return (255 << 24) | (Math.round(ar + (br - ar) * t) << 16)
       | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
}
function css(argb) {
  return 'rgb(' + ((argb >> 16) & 255) + ',' + ((argb >> 8) & 255) + ',' + (argb & 255) + ')';
}

/* ---------------- estado (espelha os statics do MatrixPanel) ---------------- */
const painel = {
  CUR: new Int32Array(CELLS),
  PREV: new Int32Array(CELLS),
  BARS: new Int32Array(BAR_COUNT),
  PEAKS: new Int32Array(BAR_COUNT),
  PEAK_AT: new Float64Array(BAR_COUNT),
  reduceMotion: false,
  bootAt: 0,                 // 0 = ainda nao desenhou (como no Java)
  remoteUntil: 0,
  remoteLabel: '',
  musicCaption: '',
  musicPlaying: false,
  musicHas: false,
  lastContent: -1,
  contentSince: 0,
  // extras do prototipo (nao existem no app): forcar conteudo
  forceContent: -1,          // -1 = AUTO
};

/* API espelhando os metodos statics do MatrixPanel.java */
function panelSetMusic(title, artist, playing, hasTrack) {
  painel.musicPlaying = playing;
  painel.musicHas = hasTrack;
  let cap = (title || 'Sem faixa');
  if (artist) cap += ' \u2014 ' + artist;
  if (cap.length > 46) cap = cap.slice(0, 45) + '\u2026';
  painel.musicCaption = cap;
}
function panelNotifyRemote(label, nowMs) {
  painel.remoteUntil = nowMs + REMOTE_FLASH_MS;
  painel.remoteLabel = label || 'Central remota conectada';
}
function panelSetReduceMotion(v) {
  painel.reduceMotion = v;
  if (v && painel.bootAt === 0) painel.bootAt = -100000; // nunca abre boot
}
function panelResetCycle() { painel.lastContent = -1; painel.remoteUntil = 0; }
function panelReboot(nowMs) { painel.bootAt = nowMs; painel.lastContent = -1; }

/* ---------------- conteudo (MatrixPanelCore.contentAt) ---------------- */
function contentAt(nowMs, playing, hasTrack, remoteUntilMs) {
  if (painel.forceContent >= 0 && painel.forceContent !== CONTENT_BOOT) return painel.forceContent;
  if (nowMs < remoteUntilMs) return CONTENT_REMOTE;
  if (playing && hasTrack) return CONTENT_MUSIC;
  const slot = Math.floor(nowMs / CYCLE_SLOT_MS);
  return (slot % 3 === 2) ? CONTENT_DATE : CONTENT_CLOCK;
}
function dissolvePixel(x, y, progress) {
  const h = (x * 7 + y * 13 + ((x * y) % 5) * 11) % 97;
  return (h / 97) < progress;
}
function bootColor(x, y, progress) {
  const wave = ((x + y) / 62 + progress * 1.6) % 1;
  return hsv(wave, 0.85, 1);
}

/* ---------------- espectro (eqHeights) ---------------- */
function eqHeights(nowMs, reduceMotion, out) {
  const t = (nowMs % 100000) / 1000;
  for (let i = 0; i < BAR_COUNT && i < out.length; i++) {
    if (reduceMotion) { out[i] = ((BAR_MAX_H - BAR_MIN_H) / 2 | 0) + BAR_MIN_H; continue; }
    const phase = i * 0.9;
    let v = 0.5 + 0.28 * Math.sin(t * 4.1 + phase)
               + 0.16 * Math.sin(t * 9.7 + phase * 2.3)
               + 0.06 * Math.sin(t * 17.3 + phase * 4.1);
    if (v < 0) v = 0; else if (v > 1) v = 1;
    out[i] = BAR_MIN_H + Math.round(v * (BAR_MAX_H - BAR_MIN_H));
  }
}

/* ---------------- render por modo (MatrixPanel.renderContent) ---------------- */
function fillOff() { painel.CUR.fill(COLOR_OFF); }

function clockString() {
  const d = new Date();   // relogio de parede (Calendar.getInstance() no Java)
  return String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0');
}
function dateString() {
  const d = new Date();
  return d.getDate() + ' ' + (d.getMonth() + 1);
}

function drawMatrixText(s, color) {
  const w = textWidth(s);
  let gx = (COLS - w) >> 1;
  const topRow = (ROWS - GLYPH_H) >> 1;
  for (let i = 0; i < s.length; i++) {
    const ch = s[i];
    const adv = glyphAdvance(ch);
    if (adv === 0) continue;
    if (ch !== ' ') {
      for (let gy = 0; gy < GLYPH_H; gy++) {
        for (let gxx = 0; gxx < GLYPH_W; gxx++) {
          if (glyphBit(ch, gxx, gy) && gx + gxx >= 0 && gx + gxx < COLS
              && topRow + gy >= 0 && topRow + gy < ROWS) {
            painel.CUR[(topRow + gy) * COLS + gx + gxx] = color;
          }
        }
      }
    }
    gx += adv + GLYPH_GAP;
  }
}

function drawMusic(now) {
  eqHeights(now, painel.reduceMotion, painel.BARS);
  for (let i = 0; i < BAR_COUNT; i++) {           // peak-hold (queda ~1 lin/160ms)
    if (painel.BARS[i] >= painel.PEAKS[i]) {
      painel.PEAKS[i] = painel.BARS[i];
      painel.PEAK_AT[i] = now;
    } else if (now - painel.PEAK_AT[i] > 400 && painel.PEAKS[i] > BAR_MIN_H) {
      painel.PEAKS[i] -= 1;
      painel.PEAK_AT[i] = now - 240;
    }
  }
  for (let i = 0; i < BAR_COUNT; i++) {
    const bx = BAR_X0 + i * BAR_STEP, h = painel.BARS[i];
    if (bx + BAR_W > COLS) break;
    const color = BAR_COLORS[i % BAR_COLORS.length];
    for (let row = ROWS - h; row < ROWS; row++)
      for (let w = 0; w < BAR_W; w++) painel.CUR[row * COLS + bx + w] = color;
    const peakRow = ROWS - 1 - Math.min(painel.PEAKS[i], BAR_MAX_H);
    if (peakRow < ROWS - h) {
      painel.CUR[peakRow * COLS + bx] = COLOR_CLOCK;
      painel.CUR[peakRow * COLS + bx + 1] = COLOR_CLOCK;
    }
  }
  const bounce = (Math.floor(now / 400) % 2 === 0) ? 0 : 1;   // notinha
  const noteTop = 1 + bounce, noteLeft = COLS - 6;
  const noteRows = [0b0011, 0b0010, 0b0010, 0b0111, 0b0111];
  for (let r = 0; r < noteRows.length; r++)
    for (let cxx = 0; cxx < 4; cxx++)
      if (((noteRows[r] >> (3 - cxx)) & 1) === 1 && noteTop + r < ROWS)
        painel.CUR[(noteTop + r) * COLS + noteLeft + cxx] = COLOR_NOTE;
}

function setIfInside(cx, cy, color) {
  if (cx >= 0 && cx < COLS && cy >= 0 && cy < ROWS) painel.CUR[cy * COLS + cx] = color;
}

function drawRemote(now) {
  const p = 1 - (painel.remoteUntil - now) / REMOTE_FLASH_MS;
  const ringP = (p * 3) % 1;
  const r = 3 + Math.round(ringP * 10);
  const color = blend(COLOR_REMOTE, COLOR_OFF, 0.25 + 0.6 * ringP);
  const cx0 = COLS / 2, cy0 = ROWS / 2;
  for (let dy = -r; dy <= r; dy++) {
    const dx = r - Math.abs(dy);
    setIfInside(cx0 + dx, cy0 + dy, color);
    setIfInside(cx0 - dx, cy0 + dy, color);
    setIfInside(cx0 + dy, cy0 + dx, color);
    setIfInside(cx0 + dy, cy0 - dx, color);
  }
  for (let dy = -2; dy <= 2; dy++)
    for (let dx = -2; dx <= 2; dx++) setIfInside(cx0 + dx, cy0 + dy, COLOR_REMOTE);
}

function renderContent(content, now) {
  fillOff();
  if (painel.forceContent === CONTENT_BOOT) {          // boot forcado (so prototipo)
    const p = ((now - painel.bootAt) / BOOT_MS) % 1;
    for (let cy = 0, i = 0; cy < ROWS; cy++)
      for (let cx = 0; cx < COLS; cx++, i++) painel.CUR[i] = bootColor(cx, cy, p);
    return;
  }
  switch (content) {
    case CONTENT_BOOT: {
      const p = (now - painel.bootAt) / BOOT_MS;
      for (let cy = 0, i = 0; cy < ROWS; cy++)
        for (let cx = 0; cx < COLS; cx++, i++) painel.CUR[i] = bootColor(cx, cy, p);
      break;
    }
    case CONTENT_CLOCK: drawMatrixText(clockString(), COLOR_CLOCK); break;
    case CONTENT_DATE:  drawMatrixText(dateString(), COLOR_DATE); break;
    case CONTENT_MUSIC: drawMusic(now); break;
    case CONTENT_REMOTE: drawRemote(now); break;
  }
}

/* ---------------- desenho no canvas (pushPixels 1:1) ---------------- */
const painelView = {
  canvas: null, ctx: null, off: null, offCtx: null, img: null,
  led: null, caption: null,
  init(canvas, led, caption) {
    this.canvas = canvas;
    this.ctx = canvas.getContext('2d');
    this.ctx.imageSmoothingEnabled = false;
    this.off = document.createElement('canvas');
    this.off.width = BM_SIZE; this.off.height = BM_SIZE;
    this.offCtx = this.off.getContext('2d');
    this.img = this.offCtx.createImageData(BM_SIZE, BM_SIZE);
    const d = this.img.data;
    for (let i = 3; i < d.length; i += 4) d[i] = 255;   // alfa fixo
    this.led = led; this.caption = caption;
  },
  pushPixels() {
    const d = this.img.data, CUR = painel.CUR;
    for (let cy = 0; cy < ROWS; cy++) {
      const by = cy * STEP;
      for (let cx = 0; cx < COLS; cx++) {
        const v = CUR[cy * COLS + cx];
        const r = (v >> 16) & 255, g = (v >> 8) & 255, b = v & 255;
        const bx = cx * STEP;
        for (let dy = 0; dy < LED; dy++) {
          let row = ((by + dy) * BM_SIZE + bx) * 4;
          for (let dx = 0; dx < LED; dx++) {
            d[row] = r; d[row + 1] = g; d[row + 2] = b; row += 4;
          }
        }
      }
    }
    this.offCtx.putImageData(this.img, 0, 0);
  },
};

/* Draw do Java -> retorna true quando quer o proximo frame (0 fps em repouso). */
function panelDraw(now) {
  if (painel.bootAt === 0) painel.bootAt = painel.reduceMotion ? -100000 : now;
  const booting = !painel.reduceMotion && now - painel.bootAt < BOOT_MS
                  && (painel.forceContent < 0 || painel.forceContent === CONTENT_BOOT);
  let content = booting ? CONTENT_BOOT
    : contentAt(now, painel.musicPlaying, painel.musicHas, painel.remoteUntil);

  if (content !== painel.lastContent) {
    if (painel.lastContent >= 0) painel.PREV.set(painel.CUR);
    painel.contentSince = now;
    painel.lastContent = content;
  }
  const progress = painel.reduceMotion ? 1
    : Math.min(1, (now - painel.contentSince) / DISSOLVE_MS);

  renderContent(content, now);
  if (progress < 1 && painel.lastContent >= 0) {
    for (let cy = 0, i = 0; cy < ROWS; cy++)
      for (let cx = 0; cx < COLS; cx++, i++)
        if (!dissolvePixel(cx, cy, progress)) painel.CUR[i] = painel.PREV[i];
  }
  painelView.pushPixels();
  painelView.ctx.drawImage(painelView.off, 0, 0);

  // LED de power + legenda (MatrixPanel.draw)
  const vivo = content === CONTENT_MUSIC;
  painelView.led.classList.toggle('vivo', vivo);
  const cap = content === CONTENT_REMOTE ? painel.remoteLabel
    : content === CONTENT_MUSIC ? painel.musicCaption : '';
  painelView.caption.textContent = cap;

  return booting
    || (content === CONTENT_MUSIC && painel.musicPlaying && !painel.reduceMotion)
    || (now < painel.remoteUntil && !painel.reduceMotion)
    || (progress < 1 && !painel.reduceMotion);
}
