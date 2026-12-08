// Testes do nucleo PURO de sincronia dos speakers (sem DOM/fetch).
// Contrato atual (pos-2026-12-08): rate PLL + hard seek 300 ms, mediana-5 no drift,
// EWMA 0.5, sem integrador; slider manual +/-3000 ms via alvo (retargetAudio).
// Uso: node pure-sync.test.js <pagina.html | RemoteCommandServer.java>
const fs = require('fs');
const src = fs.readFileSync(process.argv[2], 'utf8');

function extractCore(src) {
  let body = src;
  if (/^package\s/m.test(src)) {           // modo java: linhas  + "..."
    const out = [];
    for (const ln of src.split('\n')) {
      const m = ln.match(/^\s*\+\s*"([\s\S]*)"\s*;?\s*$/);
      if (m) out.push(m[1].replace(/\\"/g, '"').replace(/\\\\/g, '\\'));
    }
    body = out.join('\n');
  }
  const b = body.indexOf('/*PURE-SYNC-BEGIN');
  const e = body.indexOf('/*PURE-SYNC-END');
  if (b < 0 || e < 0) return null;
  return body.slice(b, e);
}
const block = extractCore(src);
if (!block) { console.error('FAIL: bloco PURE-SYNC nao encontrado'); process.exit(2); }
const core = new Function(
  block.replace(/\/\*PURE-SYNC-BEGIN[\s\S]*?\*\//, '').replace(/\/\*PURE-SYNC-END\*\//, '')
  + '\nreturn {spkClamp:spkClamp, spkMedian:spkMedian, spkQuant10:spkQuant10, spkBadgeMs:spkBadgeMs, spkSyncParams:spkSyncParams, spkClockUpdate:spkClockUpdate, spkStep:spkStep, spkResetWindow:spkResetWindow, spkNextPollMs:spkNextPollMs, targetSecCore:targetSecCore};'
)();
const P = core.spkSyncParams();
const PAUTO = Object.assign({}, P, { auto: true });       // auto ligado
const PMAN = Object.assign({}, P, { auto: false });       // auto desligado

let pass = 0, fail = 0;
function check(name, cond, extra) {
  if (cond) { pass++; console.log('PASS ' + name); }
  else { fail++; console.log('FAIL ' + name + (extra !== undefined ? ' :: ' + extra : '')); }
}
const approx = (a, b, tol) => Math.abs(a - b) <= (tol === undefined ? 1e-6 : tol);

// ---------- utilitarios ----------
check('spkMedian impar', core.spkMedian([3, 1, 2]) === 2);
check('spkMedian par', core.spkMedian([4, 1, 3, 2]) === 2.5);
check('spkMedian vazio', core.spkMedian([]) === 0);
check('spkMedian nao ordena o original', (function () { var a = [3, 1, 2]; core.spkMedian(a); return a[0] === 3; })());
check('spkClamp', core.spkClamp(5, 0, 3) === 3 && core.spkClamp(-5, 0, 3) === 0 && core.spkClamp(2, 0, 3) === 2);
check('spkQuant10', core.spkQuant10(42) === 40 && core.spkQuant10(45) === 50 && core.spkQuant10(0) === 0);
check('spkQuant10(-42)', core.spkQuant10(-42) === -40);
check('badge congela em 0 abaixo de 25 ms', core.spkBadgeMs(24) === 0 && core.spkBadgeMs(-18) === 0);
check('badge quantiza acima de 25 ms', core.spkBadgeMs(42) === 40 && core.spkBadgeMs(-55) === -50);

// ---------- spkSyncParams ----------
check('rttMaxMs 300', P.rttMaxMs === 300);
check('maxRate 1,2%', approx(P.maxRate, 0.012));
check('kp = maxRate/90', approx(P.kp, 0.012 / 90));
check('hardSeekMs 300', P.hardSeekMs === 300);
check('deadbandMs 20', P.deadbandMs === 20);
check('ringMax 20', P.ringMax === 20);
check('ewmaAlpha 0.15', approx(P.ewmaAlpha, 0.15));

// ---------- spkClockUpdate ----------
function fresh() { return { ring: [], samples: [], bestRtt: null, offset: 0, init: false, stable: false, stableTicks: 0, lastOffset: 0 }; }
function cu(st, smp, rtt, now) { return core.spkClockUpdate(st, smp, rtt, now, P); }

let st = fresh();
st = cu(st, 100, 60, 1000); st = cu(st, 102, 58, 2100); st = cu(st, 99, 62, 3200);
st = cu(st, 101, 55, 4300); st = cu(st, 999, 200, 5400);   // rtt 200 > best*1.5+20 = 102.5
check('porta rejeita rtt alto vs melhor', st.samples.length === 4, 'n=' + st.samples.length);
check('bestRtt registrado', st.bestRtt === 55, 'best=' + st.bestRtt);
check('offset nao foi envenenado', Math.abs(st.offset - 101) < 6, 'offset=' + st.offset);
check('anel guarda no maximo 20', (function () {
  const s = fresh();
  for (let i = 0; i < 30; i++) core.spkClockUpdate(s, 100, 50, i * 1100, P);
  return s.ring.length === 20;
})());
st = cu(st, 777, 400, 6500);   // rtt > 300 -> rejeitado
check('rtt > 300 nao amostra', st.samples.length === 4);
check('rtt NaN nao amostra', (function () { const s = cu(fresh(), 100, NaN, 0); return s.samples.length === 0; })());
let st2 = fresh();
st2 = cu(st2, 100, 40, 0); st2 = cu(st2, 103, 42, 1100); st2 = cu(st2, 101, 41, 2200);
st2 = cu(st2, 102, 43, 3300); st2 = cu(st2, 480, 44, 4400);
check('mediana-5 blinda outlier de offset', Math.abs(st2.offset - 102) < 10, 'offset=' + st2.offset);
let st3 = fresh();
st3 = cu(st3, 100, 40, 0);
const after1 = st3.offset;
st3 = cu(st3, 140, 40, 1100);
check('EWMA lento (alpha 0.15) nao salta', Math.abs(st3.offset - after1) < 10, 'from ' + after1 + ' to ' + st3.offset);
let st4 = fresh();
for (let i = 0; i < 6; i++) st4 = cu(st4, 100, 40, i * 1100);
st4 = cu(st4, 5000, 40, 7000);
check('salto impossivel rearma o estimador', st4.samples.length <= 1, 'n=' + st4.samples.length);
let st5 = fresh();
for (let i = 0; i < 40; i++) st5 = cu(st5, 120, 40, i * 1100);
check('estimador declara estavel', st5.stable === true && st5.offset === 120);

// ---------- spkStep (auto ligado) ----------
function freshAuto() { return { hist: [], errEwma: 0, ewmaInit: false }; }
let s = freshAuto();
let r = core.spkStep(s, 900, PAUTO, true, true);
check('stalled: sem seek, sem rate', r.action === 'none' && r.rate === 1);
let s2 = freshAuto();
r = core.spkStep(s2, 900, PAUTO, false, false);
check('readyOk=false: sem seek', r.action === 'none' && r.rate === 1);
let s3 = freshAuto();
r = core.spkStep(s3, 350, PAUTO, false, true);
check('erro 350 -> hard seek', r.action === 'seek' && r.rate === 1, 'action=' + r.action);
let s4 = freshAuto();
r = core.spkStep(s4, 299, PAUTO, false, true);
check('erro 299 (< hardSeek) -> rate, nao seek', r.action === 'rate' && r.rate > 1 && r.rate <= 1 + P.maxRate, 'rate=' + r.rate);
let s5 = freshAuto();
r = core.spkStep(s5, 45, PAUTO, false, true);
check('erro 45 -> rate parcial (< maxRate)', r.action === 'rate' && r.rate > 1 && r.rate < 1 + P.maxRate, 'rate=' + r.rate);
let s6 = freshAuto();
r = core.spkStep(s6, -45, PAUTO, false, true);
check('erro negativo -> rate < 1', r.action === 'rate' && r.rate < 1 && r.rate >= 1 - P.maxRate, 'rate=' + r.rate);
let s7 = freshAuto();
r = core.spkStep(s7, 15, PAUTO, false, true);
check('deadband 15 -> nenhuma acao', r.action === 'none' && r.rate === 1);
let s8 = freshAuto();
r = core.spkStep(s8, NaN, PAUTO, false, true);
check('NaN nao explode', r.action === 'none' && r.rate === 1 && isFinite(r.drift));
// mediana-5: pico unico nao dispara seek
let s9 = freshAuto();
core.spkStep(s9, 10, PAUTO, false, true);
core.spkStep(s9, 12, PAUTO, false, true);
core.spkStep(s9, 300, PAUTO, false, true);
r = core.spkStep(s9, 11, PAUTO, false, true);
check('mediana-5 blinda pico unico', r.action !== 'seek', 'action=' + r.action);
// serra de periodo 5 (periodo completo na janela) -> drift estavel, sem seek
let s10 = freshAuto(), seeks = 0, worst = 0;
for (let i = 0; i < 90; i++) {
  const saw = 60 + 120 * ((i % 5) - 2) / 2;           // -60..180 centrado em 60
  const rr = core.spkStep(s10, saw, PAUTO, false, true);
  if (rr.action === 'seek') seeks++;
  if (i >= 30) worst = Math.max(worst, Math.abs(rr.drift - 60));
}
check('serra periodo-5: 0 seeks', seeks === 0, 'seeks=' + seeks);
check('serra periodo-5: drift estavel (|e-60|<=26)', worst <= 26, 'worst=' + worst);

// ---------- spkStep (auto desligado) ----------
let s11 = freshAuto();
r = core.spkStep(s11, 2500, PMAN, false, true);
check('auto OFF: erro grande nao corrige sozinho', r.action === 'none' && r.rate === 1);
check('auto OFF: drift reportado finito', isFinite(r.drift));

// ---------- longevidade ----------
let s12 = freshAuto();
for (let i = 0; i < 600; i++) core.spkStep(s12, Math.sin(i / 3) * 120, PAUTO, false, true);
r = core.spkStep(s12, 50, PAUTO, false, true);
check('600 ticks: sem NaN, rate no limite', isFinite(r.drift) && r.rate <= 1 + P.maxRate && r.rate >= 1 - P.maxRate);

// ---------- spkNextPollMs / spkResetWindow ----------
check('poll PLAYING 450 (estable)', core.spkNextPollMs('PLAYING', 0, 10000, true) === 450);
check('poll instable 300', core.spkNextPollMs('PLAYING', 0, 10000, false) === 300);
check('poll PREPARING 300', core.spkNextPollMs('PREPARING', 0, 10000, true) === 300);
check('reset zera janela', (function () { const w = core.spkResetWindow({hist: [1, 2, 3], errEwma: 5, ewmaInit: true}); return w.hist.length === 0 && w.errEwma === 0 && w.ewmaInit === false; })());

// ---------- targetSecCore ----------
const now = 1000000;
const tgt = { status: 'PLAYING', positionMs: 1000, durationMs: 0, snapshotMs: now, serverTimeMs: now };
check('targetSecCore basico', approx(core.targetSecCore(tgt, now, 0, 0), 1.0));
check('targetSecCore com delay +300', approx(core.targetSecCore(tgt, now, 0, 300), 1.3));
check('targetSecCore com offset +50', approx(core.targetSecCore(tgt, now, 50, 0), 1.05));
const sp = { status: 'PAUSED', positionMs: 2000, durationMs: 0, snapshotMs: 0, serverTimeMs: 0 };
check('targetSecCore PAUSED nao avanca', approx(core.targetSecCore(sp, now, 0, 0), 2.0));
const sd3 = { status: 'PLAYING', positionMs: 1000, durationMs: 1500, snapshotMs: now, serverTimeMs: now };
check('targetSecCore grampeia na duracao', core.targetSecCore(sd3, now, 0, 0) <= 1.5 + 1e-9);
check('targetSecCore nao fica negativo', core.targetSecCore({ status: 'PLAYING', positionMs: 0, durationMs: 0, snapshotMs: now + 5000, serverTimeMs: now }, now, 0, -3000) === 0);

console.log('---');
console.log(pass + ' pass, ' + fail + ' fail');
process.exit(fail ? 1 : 0);
