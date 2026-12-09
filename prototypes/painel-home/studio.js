'use strict';
/* ============================================================================
 * studio.js — criador de animações e texto para a telinha LED 32x32.
 * Desenho por frame, timeline, importar GIF (decoder proprio, sem libs) e
 * imagens (cada arquivo = 1 frame), demos, quantizacao p/ paleta LED e
 * export .p32 (RLE indexado — formato pensado pro porte na TV).
 * ========================================================================== */

/* ---------------- paleta LED (as cores reais do painel + extras) ---------------- */
const PALETA_LED = [
  0x1A2028, // off (apagado)
  0xF7F8FC, // branco
  0x7FD8E8, // gelo
  0xFFD25E, // ambar
  0x70DCB2, // menta
  0xF27A9D, // rosa
  0xE8C97A, // dourado
  0xFF5555, // vermelho
  0x58D68D, // verde
  0x5B8DEF, // azul
  0xB07CF7, // roxo
  0xFF9448, // laranja
];

const S = {
  nome: 'minha-anim',
  fps: 8,
  frames: [],            // Uint8ClampedArray(4096) RGBA
  atual: 0,
  ferramenta: 'lapis',   // lapis | borracha | balde | conta
  cor: [247, 248, 252],  // branco
  paletaLED: true,       // quantizar imports p/ paleta do painel
  onion: true,
  tocando: false,
  historico: [],
  texto: 'FEITO NA PHILCO',
  velTexto: 10,
  corTexto1: '#F7F8FC',
  corTexto2: '#FFD25E',
  tocandoTexto: false,
};

const $s = id => document.getElementById(id);
const fIdx = (x, y) => (y * 32 + x) * 4;
const hex2rgb = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];

/* ============================== frames ============================== */
function frameNovo() { const f = new Uint8ClampedArray(4096); return f; }
function frameCopia(f) { return new Uint8ClampedArray(f); }

function frameAtual() {
  if (!S.frames.length) S.frames.push(frameNovo());
  if (S.atual >= S.frames.length) S.atual = S.frames.length - 1;
  return S.frames[S.atual];
}
function undoPush() {
  S.historico.push(frameCopia(frameAtual()));
  if (S.historico.length > 60) S.historico.shift();
}
function undo() {
  const f = S.historico.pop();
  if (!f) return;
  S.frames[S.atual] = f;
  studioRedraw(); timelineRender();
}

/* ============================== editor ============================== */
let edCtx = null, edPintando = false;

function editorInit() {
  const c = $s('studioCanvas');
  c.width = 320; c.height = 320;
  edCtx = c.getContext('2d');
  edCtx.imageSmoothingEnabled = false;

  const cel = ev => {
    const r = c.getBoundingClientRect();
    const x = Math.floor((ev.clientX - r.left) / r.width * 32);
    const y = Math.floor((ev.clientY - r.top) / r.height * 32);
    return [Math.max(0, Math.min(31, x)), Math.max(0, Math.min(31, y))];
  };
  c.addEventListener('pointerdown', ev => {
    undoPush();
    edPintando = true; c.setPointerCapture(ev.pointerId);
    pincel(cel(ev));
    ev.preventDefault();
  });
  c.addEventListener('pointermove', ev => {
    if (!edPintando) return;
    if (S.ferramenta !== 'lapis' && S.ferramenta !== 'borracha') return;  // balde/conta nao arrastam
    pincel(cel(ev));
  });
  c.addEventListener('pointerup', () => { edPintando = false; timelineRender(); });
  c.addEventListener('pointercancel', () => { edPintando = false; });   // capture perdido: para de pintar
  c.addEventListener('lostpointercapture', () => { if (edPintando) { edPintando = false; timelineRender(); } });
}

function pincel([x, y]) {
  const f = frameAtual();
  if (S.ferramenta === 'balde') { floodFill(f, x, y); studioRedraw(); return; }
  if (S.ferramenta === 'conta') {
    const i = fIdx(x, y);
    S.cor = f[i + 3] < 128 ? [26, 32, 40] : [f[i], f[i + 1], f[i + 2]];
    marcarCorSelecionada();
    return;
  }
  const apaga = S.ferramenta === 'borracha';
  const px = apaga ? [0, 0, 0, 0] : [S.cor[0], S.cor[1], S.cor[2], 255];
  pintaCirculo(f, x, y, px);
  studioRedraw();
}

function pintaCirculo(f, cx, cy, px) {
  for (let dy = -1; dy <= 1; dy++)
    for (let dx = -1; dx <= 1; dx++) {
      if (Math.abs(dx) + Math.abs(dy) > 1) continue;   // pincel em cruz (3 px)
      const x = cx + dx, y = cy + dy;
      if (x < 0 || x > 31 || y < 0 || y > 31) continue;
      const i = fIdx(x, y);
      f[i] = px[0]; f[i + 1] = px[1]; f[i + 2] = px[2]; f[i + 3] = px[3];
    }
}

function floodFill(f, x, y) {
  const i0 = fIdx(x, y);
  const alvo = f[i0 + 3] < 128 ? [0, 0, 0, 0] : [f[i0], f[i0 + 1], f[i0 + 2], 255];
  const novo = S.ferramenta === 'borracha' ? [0, 0, 0, 0] : [S.cor[0], S.cor[1], S.cor[2], 255];
  if (alvo.every((v, k) => v === novo[k])) return;
  const igual = (i) => {
    const a = f[i + 3] < 128 ? 0 : 255;
    return a === alvo[3] && (a === 0 || (f[i] === alvo[0] && f[i + 1] === alvo[1] && f[i + 2] === alvo[2]));
  };
  const pilha = [[x, y]];
  while (pilha.length) {
    const [cx, cy] = pilha.pop();
    if (cx < 0 || cx > 31 || cy < 0 || cy > 31) continue;
    const i = fIdx(cx, cy);
    if (!igual(i)) continue;
    f[i] = novo[0]; f[i + 1] = novo[1]; f[i + 2] = novo[2]; f[i + 3] = novo[3];
    pilha.push([cx + 1, cy], [cx - 1, cy], [cx, cy + 1], [cx, cy - 1]);
  }
}

function studioRedraw() {
  if (!edCtx) return;
  const f = frameAtual(), C = 10;
  edCtx.fillStyle = '#141a24';
  edCtx.fillRect(0, 0, 320, 320);
  // onion skin: frame anterior em 35%
  if (S.onion && S.frames.length > 1) {
    const prev = S.frames[(S.atual - 1 + S.frames.length) % S.frames.length];
    for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) {
      const i = fIdx(x, y);
      if (prev[i + 3] >= 128) {
        edCtx.fillStyle = `rgba(${prev[i]},${prev[i + 1]},${prev[i + 2]},0.30)`;
        edCtx.fillRect(x * C, y * C, C, C);
      }
    }
  }
  // frame atual
  for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) {
    const i = fIdx(x, y);
    if (f[i + 3] >= 128) {
      edCtx.fillStyle = `rgb(${f[i]},${f[i + 1]},${f[i + 2]})`;
      edCtx.fillRect(x * C, y * C, C, C);
    }
  }
  // grade
  edCtx.strokeStyle = '#ffffff14'; edCtx.lineWidth = 1;
  for (let k = 0; k <= 32; k += 4) {
    edCtx.beginPath(); edCtx.moveTo(k * C + .5, 0); edCtx.lineTo(k * C + .5, 320); edCtx.stroke();
    edCtx.beginPath(); edCtx.moveTo(0, k * C + .5); edCtx.lineTo(320, k * C + .5); edCtx.stroke();
  }
  edCtx.strokeStyle = '#ffffff0d';
  for (let k = 0; k <= 32; k++) {
    edCtx.beginPath(); edCtx.moveTo(k * C + .5, 0); edCtx.lineTo(k * C + .5, 320); edCtx.stroke();
    edCtx.beginPath(); edCtx.moveTo(0, k * C + .5); edCtx.lineTo(320, k * C + .5); edCtx.stroke();
  }
}

/* ============================== timeline ============================== */
function timelineRender() {
  const t = $s('studioTimeline');
  t.innerHTML = '';
  S.frames.forEach((f, i) => {
    const d = document.createElement('div');
    d.className = 'thumb-frame' + (i === S.atual ? ' atual' : '');
    const c = document.createElement('canvas');
    c.width = 64; c.height = 64;
    const ctx = c.getContext('2d');
    ctx.fillStyle = '#141a24'; ctx.fillRect(0, 0, 64, 64);
    for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) {
      const j = fIdx(x, y);
      if (f[j + 3] >= 128) {
        ctx.fillStyle = `rgb(${f[j]},${f[j + 1]},${f[j + 2]})`;
        ctx.fillRect(x * 2, y * 2, 2, 2);
      }
    }
    const n = document.createElement('span');
    n.textContent = i + 1;
    d.appendChild(c); d.appendChild(n);
    d.addEventListener('click', () => { S.atual = i; timelineRender(); studioRedraw(); });
    t.appendChild(d);
  });
  $s('studioFrameLbl').textContent = 'frame ' + (S.frames.length ? S.atual + 1 : 0) + '/' + S.frames.length;
}

function frameAdd(duplicar) {
  const f = duplicar ? frameCopia(frameAtual()) : frameNovo();
  S.frames.splice(S.atual + 1, 0, f);
  S.atual++;
  timelineRender(); studioRedraw();
}
function frameDel() {
  if (S.frames.length <= 1) { S.frames[0] = frameNovo(); studioRedraw(); timelineRender(); return; }
  S.frames.splice(S.atual, 1);
  S.atual = Math.max(0, S.atual - 1);
  timelineRender(); studioRedraw();
}
function frameMover(dir) {
  const j = S.atual + dir;
  if (j < 0 || j >= S.frames.length) return;
  [S.frames[S.atual], S.frames[j]] = [S.frames[j], S.frames[S.atual]];
  S.atual = j;
  timelineRender(); studioRedraw();
}

/* ============================== quantização LED ============================== */
function quantizarLED(data) {   // in-place: aproxima cada pixel opaco à paleta do painel
  const pal = PALETA_LED.map(hex => [hex >> 16 & 255, hex >> 8 & 255, hex & 255]);
  for (let i = 0; i < data.length; i += 4) {
    if (data[i + 3] < 128) { data[i] = data[i + 1] = data[i + 2] = data[i + 3] = 0; continue; }
    let melhor = 0, md = Infinity;
    for (let k = 0; k < pal.length; k++) {
      const dr = data[i] - pal[k][0], dg = data[i + 1] - pal[k][1], db = data[i + 2] - pal[k][2];
      const d = dr * dr + dg * dg + db * db;
      if (d < md) { md = d; melhor = k; }
    }
    data[i] = pal[melhor][0]; data[i + 1] = pal[melhor][1]; data[i + 2] = pal[melhor][2]; data[i + 3] = 255;
  }
  return data;
}

/* ============================== importar imagens ============================== */
function importarImagens(files) {
  const lista = [...files];
  let pendentes = lista.length;
  lista.forEach(file => {
    const img = new Image();
    img.onload = () => {
      const c = document.createElement('canvas');
      c.width = 32; c.height = 32;
      const ctx = c.getContext('2d');
      const s = Math.max(32 / img.width, 32 / img.height);   // cover
      ctx.imageSmoothingEnabled = true; ctx.imageSmoothingQuality = 'high';
      ctx.drawImage(img, (32 - img.width * s) / 2, (32 - img.height * s) / 2, img.width * s, img.height * s);
      const data = ctx.getImageData(0, 0, 32, 32).data;
      if (S.paletaLED) quantizarLED(data);
      S.frames.push(new Uint8ClampedArray(data));
      if (--pendentes === 0) {
        S.atual = S.frames.length - 1;
        timelineRender(); studioRedraw();
        toast(S.nome + ': ' + lista.length + ' frame(s) importado(s)');
      }
    };
    img.src = URL.createObjectURL(file);
  });
}

/* ============================== importar GIF (decoder proprio) ============================== */
function importarGIF(file) {
  const rd = new FileReader();
  rd.onload = () => {
    let frames = [];
    try { frames = decodificarGIF(new Uint8Array(rd.result)); }
    catch (e) { toast('GIF n\u00e3o decodificou: ' + e.message); return; }
    if (!frames.length) { toast('GIF sem frames'); return; }
    const delays = frames.map(f => f.delay || 100).sort((a, b) => a - b);
    const mediana = delays[delays.length >> 1] || 100;
    S.fps = Math.max(1, Math.min(30, Math.round(1000 / mediana)));
    $s('studioFps').value = S.fps;
    frames.forEach(f => {
      const d32 = framePara32(f.data, f.w, f.h);
      if (S.paletaLED) quantizarLED(d32);
      S.frames.push(new Uint8ClampedArray(d32));
    });
    S.atual = S.frames.length - 1;
    timelineRender(); studioRedraw();
    toast(S.nome + ': GIF ' + frames.length + ' frames @ ' + S.fps + ' fps');
  };
  rd.readAsArrayBuffer(file);
}

function framePara32(rgba, w, h) {   // cover-fit p/ 32x32
  const tmp = document.createElement('canvas');
  tmp.width = w; tmp.height = h;
  tmp.getContext('2d').putImageData(new ImageData(new Uint8ClampedArray(rgba), w, h), 0, 0);
  const c = document.createElement('canvas');
  c.width = 32; c.height = 32;
  const ctx = c.getContext('2d');
  const s = Math.max(32 / w, 32 / h);
  ctx.imageSmoothingEnabled = true; ctx.imageSmoothingQuality = 'high';
  ctx.drawImage(tmp, (32 - w * s) / 2, (32 - h * s) / 2, w * s, h * s);
  return ctx.getImageData(0, 0, 32, 32).data;
}

/* ---- GIF89a/87a: LZW + composicao com disposal (subset robusto) ---- */
function decodificarGIF(d) {
  let p = 0;
  const sig = String.fromCharCode(d[0], d[1], d[2]);
  if (sig !== 'GIF') throw new Error('nao e GIF');
  const larg = d[6] | (d[7] << 8), alt = d[8] | (d[9] << 8);
  p = 10;
  const packed = d[p]; p += 3;                        // packed + bg + aspect
  let gct = null;
  if (packed & 0x80) { const n = 3 * (2 << (packed & 7)); gct = d.subarray(p, p + n); p += n; }

  const frames = [];
  let gce = { delay: 100, transp: -1, disposal: 0 };
  let tela = new Uint8ClampedArray(larg * alt * 4);   // composicao

  const linhaInterlace = (() => {
    const ordem = new Int32Array(alt);
    if (!alt) return ordem;
    let w = 0;
    for (const [ini, passo] of [[0, 8], [4, 8], [2, 4], [1, 2]])
      for (let y = ini; y < alt; y += passo) if (w < alt) ordem[w++] = y;
    return ordem;
  })();

  while (p < d.length) {
    const b = d[p++];
    if (b === 0x3B) break;                                    // trailer
    if (b === 0x21) {                                         // extensao
      const label = d[p++];
      if (label === 0xF9) {
        const len = d[p++], fim = p + len;
        const flags = d[p]; gce.delay = (d[p + 1] | (d[p + 2] << 8)) * 10;
        gce.transp = (flags & 1) ? d[p + 3] : -1;
        gce.disposal = (flags >> 2) & 7;
        p = fim;
      }
      while (p < d.length && d[p] !== 0) p += 1 + d[p];       // pula sub-blocos
      p++;                                                    // terminador
    } else if (b === 0x2C) {                                  // imagem
      const left = d[p] | (d[p + 1] << 8), top = d[p + 2] | (d[p + 3] << 8);
      const w = d[p + 4] | (d[p + 5] << 8), h = d[p + 6] | (d[p + 7] << 8);
      const pimg = d[p + 8]; p += 9;
      let tabela = gct;
      if (pimg & 0x80) { const n = 3 * (2 << (pimg & 7)); tabela = d.subarray(p, p + n); p += n; }
      const minCode = d[p++];
      const dados = [];
      while (p < d.length && d[p] !== 0) { const n = d[p++]; for (let k = 0; k < n; k++) dados.push(d[p + k]); p += n; }
      p++;                                                    // terminador
      const idx = lzwDecode(minCode, dados, w * h);

      const anterior = (gce.disposal === 3) ? new Uint8ClampedArray(tela) : null;
      for (let row = 0; row < h; row++) {
        const yReal = (pimg & 0x40) ? linhaInterlace[row] : row;
        for (let col = 0; col < w; col++) {
          const pi = idx[row * w + col];
          if (pi === gce.transp) continue;                    // mantem o que ha na tela
          const gx = left + col, gy = top + yReal;
          if (gx >= larg || gy >= alt || pi * 3 + 2 >= (tabela ? tabela.length : 0)) continue;
          const o = (gy * larg + gx) * 4, t = pi * 3;
          tela[o] = tabela[t]; tela[o + 1] = tabela[t + 1]; tela[o + 2] = tabela[t + 2]; tela[o + 3] = 255;
        }
      }
      frames.push({ w: larg, h: alt, delay: gce.delay || 100, data: new Uint8ClampedArray(tela) });

      if (gce.disposal === 2) {                               // fundo: apaga o retangulo
        for (let row = 0; row < h; row++) for (let col = 0; col < w; col++) {
          const gx = left + col, gy = top + row;
          if (gx >= larg || gy >= alt) continue;
          const o = (gy * larg + gx) * 4;
          tela[o] = tela[o + 1] = tela[o + 2] = tela[o + 3] = 0;
        }
      } else if (gce.disposal === 3 && anterior) { tela = anterior; }
    } else {
      break;                                                  // byte desconhecido: para com o que tem
    }
  }
  return frames;
}

function lzwDecode(minSize, dados, esperado) {
  const clear = 1 << minSize, eoi = clear + 1;
  const prefix = new Int32Array(4096), sufixo = new Uint8Array(4096);
  for (let i = 0; i < clear; i++) { prefix[i] = -1; sufixo[i] = i; }
  let codeSize = minSize + 1, dictSize = eoi + 1;
  const out = new Uint8Array(esperado);
  let op = 0, bits = 0, cur = 0, pos = 0, oldCode = -1;
  const pilha = new Uint8Array(4096);

  const add = (pref, suf) => {
    if (dictSize >= 4096) return;
    prefix[dictSize] = pref; sufixo[dictSize] = suf; dictSize++;
    if (dictSize === (1 << codeSize) && codeSize < 12) codeSize++;
  };
  const primeiro = (code) => { let c = code; while (prefix[c] >= 0) c = prefix[c]; return sufixo[c]; };
  const emite = (code) => {
    let sp = 0, c = code;
    while (c >= 0 && sp < 4096) { pilha[sp++] = sufixo[c]; c = prefix[c]; }
    while (sp > 0 && op < esperado) out[op++] = pilha[--sp];
  };

  while (op < esperado) {
    while (bits < codeSize) {
      if (pos >= dados.length) return out;
      cur |= dados[pos++] << bits; bits += 8;
    }
    let code = cur & ((1 << codeSize) - 1);
    cur >>= codeSize; bits -= codeSize;
    if (code === eoi) break;
    if (code === clear) { codeSize = minSize + 1; dictSize = eoi + 1; oldCode = -1; continue; }
    if (oldCode < 0) { emite(code); oldCode = code; continue; }
    if (code === dictSize) {                                   // KwKwK
      emite(oldCode);
      if (op < esperado) out[op++] = primeiro(oldCode);
      add(oldCode, primeiro(oldCode));
    } else {
      emite(code);
      add(oldCode, primeiro(code));
    }
    oldCode = code;
  }
  return out;
}

/* ============================== demos (geradas por codigo) ============================== */
function demoFrame(cor) { const f = frameNovo(); return { f, cor }; }
function set(f, x, y, rgb, a) {
  if (x < 0 || x > 31 || y < 0 || y > 31) return;
  const i = fIdx(x, y);
  f[i] = rgb[0]; f[i + 1] = rgb[1]; f[i + 2] = rgb[2]; f[i + 3] = a === 0 ? 0 : 255;
}
function disco(f, cx, cy, r, rgb) {
  for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++)
    if ((x - cx) * (x - cx) + (y - cy) * (y - cy) <= r * r) set(f, x, y, rgb);
}

const DEMOS = {
  'coracao': () => {   // 2 frames — batendo
    const mk = r => {
      const f = frameNovo(), V = [255, 85, 85];
      disco(f, 11, 11, r - 2, V); disco(f, 20, 11, r - 2, V);
      for (let y = 10; y < 10 + r + 6; y++)
        for (let x = 0; x < 32; x++) {
          const t = (y - 10) / (r + 6), larg = Math.round(r * 1.8 * (1 - t) + 1);
          if (Math.abs(x - 15.5) <= larg / 2) set(f, x, y, V);
        }
      set(f, 10, 8, [255, 255, 255]); set(f, 11, 7, [255, 255, 255]);
      return f;
    };
    return { nome: 'coracao', fps: 3, frames: [mk(8), mk(12), mk(8), mk(12)] };
  },
  'bola': () => {      // 6 frames — quicando
    const ys = [5, 10, 15, 19, 22, 24], A = [255, 210, 94];
    return {
      nome: 'bola', fps: 10,
      frames: ys.map((y, i) => {
        const f = frameNovo();
        disco(f, 15, y, 4, A);
        const sombra = 1 + Math.floor(i / 2);
        for (let x = 15 - sombra * 2; x <= 15 + sombra * 2; x++) set(f, x, 30, [255, 255, 255]);
        return f;
      }),
    };
  },
  'carinha': () => {   // 2 frames — piscando
    const M = [112, 220, 178];
    const mk = fechada => {
      const f = frameNovo();
      for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) {
        const d = (x - 16) * (x - 16) + (y - 16) * (y - 16);
        if (d <= 196 && d >= 150) set(f, x, y, M);           // contorno
      }
      if (fechada) { for (let x = 9; x <= 13; x++) { set(f, x, 13, M); set(f, x, 14, M); } for (let x = 18; x <= 22; x++) { set(f, x, 13, M); set(f, x, 14, M); } }
      else { disco(f, 11, 13, 2, M); disco(f, 20, 13, 2, M); }
      for (let x = 11; x <= 20; x++) set(f, x, 21, M);       // sorriso
      set(f, 10, 20, M); set(f, 21, 20, M);
      return f;
    };
    return { nome: 'carinha', fps: 2, frames: [mk(false), mk(false), mk(true), mk(false)] };
  },
  'ondas': () => {     // 4 frames — diagonais gelo
    const G = [127, 216, 232];
    return {
      nome: 'ondas', fps: 8,
      frames: [0, 1, 2, 3].map(t => {
        const f = frameNovo();
        for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++)
          if ((x + y + t * 2) % 7 < 3) set(f, x, y, G);
        return f;
      }),
    };
  },
};

function carregarDemo(chave) {
  const d = DEMOS[chave]();
  S.nome = d.nome; S.fps = d.fps;
  $s('studioNome').value = d.nome; $s('studioFps').value = d.fps;
  S.frames = d.frames.map(f => f);
  S.atual = 0; S.historico = [];
  timelineRender(); studioRedraw();
}

/* ============================== tocar / export ============================== */
function tocarStudio() {
  if (!S.frames.length) return;
  panelSetCustom({ nome: S.nome, fps: S.fps, frames: S.frames });
  $s('selModo').value = '5';
  $s('selModo').dispatchEvent(new Event('change'));
  toast('Tocando "' + S.nome + '" no painel (' + S.frames.length + ' frames @ ' + S.fps + ' fps)');
}
function tocarTexto() {
  panelSetText(S.texto, S.velTexto, S.corTexto1, S.corTexto2);
  $s('selModo').value = '6';
  $s('selModo').dispatchEvent(new Event('change'));
  toast('Tocando texto no painel');
}

function hex6(v) { return v.toString(16).padStart(6, '0').toUpperCase(); }

function exportarP32() {
  if (!S.frames.length) return null;
  // paleta = cores usadas (+T p/ transparente)
  const pal = [], idxDe = new Map();
  idxDe.set('T', 0); pal.push('T');
  const idxFrame = [];
  for (const f of S.frames) {
    const idx = new Uint8Array(1024);
    for (let c = 0; c < 1024; c++) {
      const i = c * 4;
      let chave;
      if (f[i + 3] < 128) chave = 'T';
      else chave = hex6((f[i] << 16) | (f[i + 1] << 8) | f[i + 2]);
      if (!idxDe.has(chave)) { idxDe.set(chave, pal.length); pal.push(chave); }
      idx[c] = idxDe.get(chave);
    }
    idxFrame.push(idx);
  }
  const L = [];
  L.push('P32V1');
  L.push('NOME ' + S.nome.replace(/\s+/g, '-'));
  L.push('FPS ' + S.fps);
  L.push('LOOP 1');
  L.push('TAM 32 32');
  L.push('PALETA ' + pal.length + ' ' + pal.join(','));
  for (const idx of idxFrame) {
    const partes = [];
    let run = 1;
    for (let c = 1; c <= 1024; c++) {
      if (c < 1024 && idx[c] === idx[c - 1] && run < 4095) { run++; continue; }
      partes.push(run + ':' + idx[c - 1]);
      run = 1;
    }
    L.push('F ' + partes.join(' '));
  }
  return L.join('\n') + '\n';
}

function baixarP32() {
  const txt = exportarP32();
  if (!txt) return;
  const blob = new Blob([txt], { type: 'text/plain' });
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = (S.nome || 'anim').replace(/[^\w\-]/g, '') + '.p32';
  document.body.appendChild(a); a.click(); document.body.removeChild(a);
  toast('.p32 baixado — depois: adb push para /sdcard/philco-panel/ (porte na TV)');
}

/* ============================== ligacao UI ============================== */
function studioInit() {
  editorInit();
  // 1 frame vazio pra comecar
  S.frames.push(frameNovo());
  timelineRender(); studioRedraw();

  document.querySelectorAll('.ferramenta').forEach(b =>
    b.addEventListener('click', () => {
      S.ferramenta = b.dataset.tool;
      document.querySelectorAll('.ferramenta').forEach(x => x.classList.toggle('ativa', x === b));
    }));
  $s('studioOnion').addEventListener('change', ev => { S.onion = ev.target.checked; studioRedraw(); });

  // paleta
  const pal = $s('studioPaleta');
  PALETA_LED.forEach(hex => {
    const b = document.createElement('button');
    b.className = 'swatch';
    b.style.background = '#' + hex6(hex).slice(0, 6);
    b.title = '#' + hex6(hex);
    b.addEventListener('click', () => { S.cor = [hex >> 16 & 255, hex >> 8 & 255, hex & 255]; S.ferramenta = 'lapis'; marcarCorSelecionada(b); });
    pal.appendChild(b);
  });
  $s('studioCor').addEventListener('input', ev => {
    S.cor = hex2rgb(ev.target.value); S.ferramenta = 'lapis'; marcarCorSelecionada();
  });
  marcarCorSelecionada();

  // timeline
  $s('btnFrameAdd').addEventListener('click', () => frameAdd(false));
  $s('btnFrameDup').addEventListener('click', () => frameAdd(true));
  $s('btnFrameDel').addEventListener('click', frameDel);
  $s('btnFramePrev').addEventListener('click', () => frameMover(-1));
  $s('btnFrameNext').addEventListener('click', () => frameMover(1));
  $s('btnUndo').addEventListener('click', undo);
  $s('studioFps').addEventListener('input', ev => { S.fps = +ev.target.value || 8; });
  $s('studioNome').addEventListener('input', ev => { S.nome = ev.target.value || 'anim'; });

  // imports
  $s('fileGIF').addEventListener('change', ev => { if (ev.target.files[0]) importarGIF(ev.target.files[0]); ev.target.value = ''; });
  $s('fileImgs').addEventListener('change', ev => { if (ev.target.files.length) importarImagens(ev.target.files); ev.target.value = ''; });
  $s('selDemo').addEventListener('change', ev => { if (ev.target.value) { carregarDemo(ev.target.value); ev.target.value = ''; } });

  // tocar / export
  $s('btnStudioTocar').addEventListener('click', tocarStudio);
  $s('btnP32').addEventListener('click', baixarP32);
  $s('btnStudioJson').addEventListener('click', () => copiar(
    JSON.stringify({ nome: S.nome, fps: S.fps, frames: S.frames.length }, null, 2),
    'Resumo JSON copiado (frames completos no .p32)'));

  // texto
  $s('inpTexto').addEventListener('input', ev => { S.texto = ev.target.value; if (S.tocandoTexto) panelSetText(S.texto, S.velTexto, S.corTexto1, S.corTexto2); });
  $s('velTexto').addEventListener('input', ev => { S.velTexto = +ev.target.value || 10; if (S.tocandoTexto) panelSetText(S.texto, S.velTexto, S.corTexto1, S.corTexto2); });
  $s('corTexto1').addEventListener('input', ev => { S.corTexto1 = ev.target.value; if (S.tocandoTexto) panelSetText(S.texto, S.velTexto, S.corTexto1, S.corTexto2); });
  $s('corTexto2').addEventListener('input', ev => { S.corTexto2 = ev.target.value; if (S.tocandoTexto) panelSetText(S.texto, S.velTexto, S.corTexto1, S.corTexto2); });
  $s('btnTextoTocar').addEventListener('click', () => { S.tocandoTexto = true; tocarTexto(); });

  // undo via teclado
  document.addEventListener('keydown', ev => {
    if ((ev.ctrlKey || ev.metaKey) && ev.key.toLowerCase() === 'z'
        && !/INPUT|SELECT|TEXTAREA/.test(document.activeElement.tagName)) {
      ev.preventDefault(); undo();
    }
  });

  // demo inicial pra porta ja abrir viva
  carregarDemo('coracao');
}

let swatchAtivo = null;
function marcarCorSelecionada(botao) {
  if (swatchAtivo) swatchAtivo.classList.remove('ativa');
  swatchAtivo = botao || null;
  if (botao) botao.classList.add('ativa');
}
document.addEventListener('DOMContentLoaded', studioInit);
