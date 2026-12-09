'use strict';
/* ============================================================================
 * arranjar.js — arranjador da Home: pecas nas POSICOES REAIS do app
 * (constantes de ui/HomeSurface.java), arrastaveis, com export de JSON e
 * snippet Java pronto pra colar de volta em HomeSurface.java.
 * Palco = 1280x720 (1 unidade = 1 px da TV).
 * ========================================================================== */

/* --------------- padrao atual do app (HomeSurface.java, 08/12) --------------- */
const PADRAO_APP = {
  rail:  { x: 24,  y: 128, w: 60,   h: 380 },  // RAIL_Y=128; RAIL_W/H=60/44, gap 4; X e fixo no codigo
  pill:  { x: 430, y: 22,  w: 420,  h: 56  },  // aproximacao do pill da DynamicBar (topo, y<~110)
  clock: { x: 840, y: 176, w: 320,  h: 145 },  // CLOCK_RIGHT=1160, CLOCK_Y=266 (baseline), DATE_Y=308
  panel: { x: 536, y: 260, w: 207,  h: 207 },  // PANEL_X/Y/SIZE = 536/260/207
  dock:  { x: 104, y: 518, w: 1072, h: 150 },  // DOCK_X/Y/W/H; tiles 112x104 gap 6 pad 24
};
const RAIL_LABELS = ['In\u00edcio', 'Buscar', 'Apps', 'TV Hub', 'M\u00fasica', 'EQ', 'Teste', 'Ajustes'];
const LS_KEY = 'painelHome.layout.v1';

/* --------------- estado --------------- */
const P = {};                 // id -> {x,y,w,h,visivel}
let selecionado = null;
const $ = id => document.getElementById(id);

function deepCopy(o) { return JSON.parse(JSON.stringify(o)); }
function snap(v) { return Math.max(0, Math.round(v / 2) * 2); }

/* --------------- construcao das pecas --------------- */
function criarPecas() {
  const palco = $('palco');
  for (const id of Object.keys(PADRAO_APP)) {
    const el = document.createElement('div');
    el.className = 'peca'; el.id = 'pc-' + id; el.dataset.peca = id;
    const et = document.createElement('div');
    et.className = 'etiqueta-peca';
    el.appendChild(et);
    const corpo = document.createElement('div');
    corpo.className = 'corpo-peca';
    el.appendChild(corpo);
    palco.appendChild(el);
    preencherCorpo(id, corpo);
    el.addEventListener('pointerdown', ev => iniciarArrasto(ev, id));
  }
  $('palco').addEventListener('pointerdown', ev => {
    if (ev.target.id === 'palco' || ev.target.id === 'grade') selecionar(null);
  });
}

function preencherCorpo(id, corpo) {
  if (id === 'rail') {
    for (const lbl of RAIL_LABELS) {
      const s = document.createElement('div');
      s.className = 'slot-rail'; s.textContent = lbl;
      corpo.appendChild(s);
    }
  } else if (id === 'pill') {
    corpo.innerHTML = '<div class="dot"></div><div class="txt">12:34 \u00b7 24\u00b0 \u266b Faaaixa</div>';
  } else if (id === 'clock') {
    const hoje = new Date();
    corpo.innerHTML =
      '<div class="relogio" style="font-size:118px">' +
        String(hoje.getHours()).padStart(2, '0') + ':' + String(hoje.getMinutes()).padStart(2, '0') +
      '</div><div class="data" style="font-size:20px;margin-top:0">' +
        hoje.getDate() + ' de ' + ['janeiro','fevereiro','mar\u00e7o','abril','maio','junho',
        'julho','agosto','setembro','outubro','novembro','dezembro'][hoje.getMonth()] +
      '</div>';
  } else if (id === 'panel') {
    corpo.innerHTML =
      '<div id="painelBezel">' +
        '<canvas id="painelCanvas" width="207" height="207"></canvas>' +
        '<div id="painelLed"></div>' +
        '<div id="painelLegenda"></div>' +
      '</div>';
  } else if (id === 'dock') {
    let tiles = '';
    for (let i = 1; i <= 9; i++) tiles += '<div class="tile">App ' + i + '</div>';
    corpo.innerHTML = '<div class="dock-titulo">SEUS APPS</div><div class="tiles">' + tiles + '</div>';
  }
}

/* --------------- aplicar modelo -> DOM --------------- */
function aplicar(id) {
  const p = P[id], el = $('pc-' + id);
  el.style.display = p.visivel ? '' : 'none';
  el.style.left = p.x + 'px';
  el.style.top = p.y + 'px';
  el.style.width = p.w + 'px';
  el.style.height = p.h + 'px';
  const et = el.querySelector('.etiqueta-peca');
  et.textContent = el.dataset.nome + '  ' + p.x + ',' + p.y;
  if (id === 'panel') {
    const leg = $('painelLegenda');
    leg.style.fontSize = (p.w * 0.058) + 'px';
    leg.style.marginTop = (p.w * 0.041) + 'px';
  }
  if (id === 'clock') atualizarEtiquetaClock();
}

function aplicarTodos() { for (const id of Object.keys(P)) aplicar(id); }

/* --------------- arrasto --------------- */
function iniciarArrasto(ev, id) {
  if (ev.button !== 0) return;
  selecionar(id);
  const p = P[id];
  const dx = ev.clientX / escalaAtual() - (palcoOffsetEsq() + p.x);
  const dy = ev.clientY / escalaAtual() - (palcoOffsetTop() + p.y);
  const el = $('pc-' + id);
  el.classList.add('arrastando');
  el.setPointerCapture(ev.pointerId);
  const mover = e2 => {
    p.x = snap(e2.clientX / escalaAtual() - palcoOffsetEsq() - dx);
    p.y = snap(e2.clientY / escalaAtual() - palcoOffsetTop() - dy);
    aplicar(id); inspectorSync();
  };
  const soltar = () => {
    el.classList.remove('arrastando');
    el.removeEventListener('pointermove', mover);
    el.removeEventListener('pointerup', soltar);
    salvar();
  };
  el.addEventListener('pointermove', mover);
  el.addEventListener('pointerup', soltar);
  ev.preventDefault();
}

function escalaAtual() { return parseFloat($('palcoEscala').dataset.escala || '1'); }
function palcoOffsetEsq() { return $('palco').getBoundingClientRect().left / escalaAtual(); }
function palcoOffsetTop() { return $('palco').getBoundingClientRect().top / escalaAtual(); }

/* --------------- selecao + inspector --------------- */
function selecionar(id) {
  if (selecionado) $('pc-' + selecionado).classList.remove('selecionada');
  selecionado = id;
  if (id) $('pc-' + id).classList.add('selecionada');
  inspectorMontar();
}

function inspectorMontar() {
  const box = $('inspCorpo');
  if (!selecionado) { box.innerHTML = '<div id="inspVazio">Clique numa pe\u00e7a no palco (setas movem; Shift+setas = 8 px).</div>'; return; }
  const p = P[selecionado];
  const nome = $('pc-' + selecionado).dataset.nome;
  let html = '<div class="linha"><label>' + nome + '</label></div>';
  html += campoNum('X', 'x') + campoNum('Y', 'y');
  if (selecionado === 'panel') html += campoNum('Tamanho', 'w', 'h');
  else if (selecionado === 'dock' || selecionado === 'pill') html += campoNum('Larg.', 'w') + campoNum('Alt.', 'h');
  html += '<div class="linha"><label>Vis\u00edvel</label><input type="checkbox" id="inspVis" ' +
          (p.visivel ? 'checked' : '') + '></div>';
  box.innerHTML = html;
  box.querySelectorAll('input[type=number]').forEach(inp => {
    inp.addEventListener('change', () => {
      const v = Math.round(+inp.value || 0);
      if (inp.dataset.dim === 'wh') { p.w = Math.max(40, v); p.h = Math.max(40, v); }
      else p[inp.dataset.dim] = inp.dataset.dim === 'w' || inp.dataset.dim === 'h' ? Math.max(40, v) : v;
      aplicar(selecionado); salvar();
    });
  });
  $('inspVis').addEventListener('change', ev => { p.visivel = ev.target.checked; aplicar(selecionado); salvar(); });
}

function campoNum(rot, dim, dim2) {
  const p = P[selecionado];
  const val = dim2 ? p.w : p[dim];
  return '<div class="linha"><label>' + rot + '</label>' +
    '<input type="number" step="2" value="' + val + '" data-dim="' + (dim2 ? 'wh' : dim) + '"></div>';
}

function inspectorSync() {
  if (!selecionado) return;
  const p = P[selecionado];
  document.querySelectorAll('#inspCorpo input[type=number]').forEach(inp => {
    const d = inp.dataset.dim;
    inp.value = d === 'wh' ? p.w : (d === 'w' ? p.w : d === 'h' ? p.h : d === 'x' ? p.x : p.y);
  });
}

function atualizarEtiquetaClock() { /* largura real do texto atualiza w p/ export */ }

/* --------------- teclado (nudge) --------------- */
document.addEventListener('keydown', ev => {
  if (!selecionado || /INPUT|SELECT|TEXTAREA/.test(document.activeElement.tagName)) return;
  const passo = ev.shiftKey ? 8 : 1;
  const p = P[selecionado];
  if (ev.key === 'ArrowLeft') p.x = Math.max(0, p.x - passo);
  else if (ev.key === 'ArrowRight') p.x += passo;
  else if (ev.key === 'ArrowUp') p.y = Math.max(0, p.y - passo);
  else if (ev.key === 'ArrowDown') p.y += passo;
  else return;
  ev.preventDefault();
  aplicar(selecionado); inspectorSync(); salvar();
});

/* --------------- salvar / carregar / padrao --------------- */
function salvar() {
  try { localStorage.setItem(LS_KEY, JSON.stringify(P)); } catch (e) { /* file:// sem storage */ }
}
function carregar() {
  for (const id of Object.keys(PADRAO_APP)) {
    P[id] = Object.assign({ visivel: true }, deepCopy(PADRAO_APP[id]));
  }
  try {
    const salvo = JSON.parse(localStorage.getItem(LS_KEY) || 'null');
    if (salvo) for (const id of Object.keys(P)) if (salvo[id]) Object.assign(P[id], salvo[id]);
  } catch (e) { /* padrao */ }
}
function usarPadrao() {
  for (const id of Object.keys(PADRAO_APP)) P[id] = Object.assign({ visivel: true }, deepCopy(PADRAO_APP[id]));
  aplicarTodos(); salvar(); inspectorMontar(); gerarJava();
  toast('Layout restaurado para o padr\u00e3o do app (HomeSurface.java)');
}

/* --------------- exportacoes --------------- */
function layoutJson() {
  const o = {};
  for (const id of Object.keys(P)) {
    const p = P[id], el = $('pc-' + id);
    if (!p.visivel) { o[id] = { oculto: true }; continue; }
    if (id === 'rail') o[id] = { y: p.y };
    else if (id === 'clock') o[id] = { right: p.x + el.offsetWidth, yBase: Math.round(p.y + 118 * 0.76), dateYBase: Math.round(p.y + 118 * 0.76 + 42) };
    else if (id === 'panel') o[id] = { x: p.x, y: p.y, size: p.w };
    else o[id] = { x: p.x, y: p.y, w: p.w, h: p.h };
  }
  return o;
}

function gerarJava() {
  const o = layoutJson();
  const L = [];
  L.push('// Gerado por prototypes/painel-home (arranjar) em ' + new Date().toLocaleString('pt-BR'));
  L.push('// Colar sobre as constantes correspondentes em ui/HomeSurface.java.');
  if (o.rail && !o.rail.oculto) L.push('private static final int RAIL_Y = ' + o.rail.y + ';    // rail: X continua fixo no codigo');
  if (o.clock && !o.clock.oculto) L.push('private static final int CLOCK_RIGHT = ' + o.clock.right + ', CLOCK_Y = ' + o.clock.yBase + ', DATE_Y = ' + o.clock.dateYBase + ';');
  if (o.dock && !o.dock.oculto) L.push('private static final int DOCK_X = ' + o.dock.x + ', DOCK_Y = ' + o.dock.y + ', DOCK_W = ' + o.dock.w + ', DOCK_H = ' + o.dock.h + ';');
  if (o.panel && !o.panel.oculto) L.push('private static final int PANEL_X = ' + o.panel.x + ', PANEL_Y = ' + o.panel.y + ', PANEL_SIZE = ' + o.panel.size + ';');
  if (o.pill && !o.pill.oculto) L.push('// pill (barra): ' + JSON.stringify(o.pill) + ' \u2014 aproximacao; a barra real e desenhada pela DynamicBarView.');
  $('saidaJava').value = L.join('\n');
}

function copiar(texto, msg) {
  const ok = () => toast(msg);
  if (navigator.clipboard && navigator.clipboard.writeText) {
    navigator.clipboard.writeText(texto).then(ok, () => copiarFallback(texto, msg));
  } else copiarFallback(texto, msg);
}
function copiarFallback(texto, msg) {
  const ta = document.createElement('textarea');
  ta.value = texto; document.body.appendChild(ta); ta.select();
  try { document.execCommand('copy'); toast(msg); } catch (e) { toast('N\u00e3o deu pra copiar \u2014 selecione e copie manualmente'); }
  document.body.removeChild(ta);
}

/* --------------- toast --------------- */
let toastTimer = null;
function toast(msg) {
  const t = $('toast');
  t.textContent = msg; t.classList.add('mostra');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => t.classList.remove('mostra'), 2200);
}

/* --------------- escala do palco --------------- */
function ajustarEscala() {
  const wrap = $('palcoWrap');
  const s = Math.min((wrap.clientWidth - 24) / 1280, (wrap.clientHeight - 24) / 720);
  const esc = Math.max(0.3, Math.min(1, s));
  $('palcoEscala').dataset.escala = esc;
  $('palcoEscala').style.transform = 'scale(' + esc + ')';
  $('palcoEscala').style.width = '1280px';
  $('palcoEscala').style.height = '720px';
}

/* --------------- controles da telinha --------------- */
function ligarTelinha() {
  painelView.init($('painelCanvas'), $('painelLed'), $('painelLegenda'));
  $('selModo').addEventListener('change', ev => {
    const v = ev.target.value;
    painel.forceContent = v === 'auto' ? -1 : parseInt(v, 10);
    panelResetCycle();
  });
  $('chkTocando').addEventListener('change', ev => atualizarMusica());
  $('inpTitulo').addEventListener('input', () => atualizarMusica());
  $('inpArtista').addEventListener('input', () => atualizarMusica());
  $('btnRemoto').addEventListener('click', () => panelNotifyRemote('Central remota conectada', performance.now()));
  $('btnBoot').addEventListener('click', () => {
    if (painel.reduceMotion) { toast('reduceMotion est\u00e1 ligado \u2014 boot fica suprimido (igual ao app)'); return; }
    panelReboot(performance.now());
  });
  $('chkReduce').addEventListener('change', ev => panelSetReduceMotion(ev.target.checked));
  atualizarMusica();
}
function atualizarMusica() {
  const tocando = $('chkTocando').checked;
  panelSetMusic($('inpTitulo').value.trim() || 'Faaaixa Phono', $('inpArtista').value.trim(), tocando, tocando);
}

/* --------------- boot --------------- */
function iniciar() {
  carregar();
  criarPecas();
  // nome legivel nas etiquetas
  const NOMES = { rail: 'Rail', pill: 'Barra', clock: 'Rel\u00f3gio', panel: 'Telinha', dock: 'Dock' };
  for (const id of Object.keys(NOMES)) {
    const el = $('pc-' + id);
    el.dataset.nome = NOMES[id];
  }
  aplicarTodos();
  ajustarEscala();
  window.addEventListener('resize', ajustarEscala);
  ligarTelinha();
  inspectorMontar();

  $('btnSalvar').addEventListener('click', () => { salvar(); toast('Layout salvo no navegador'); });
  $('btnJson').addEventListener('click', () => copiar(JSON.stringify(layoutJson(), null, 2), 'JSON do layout copiado'));
  $('btnJava').addEventListener('click', () => { gerarJava(); copiar($('saidaJava').value, 'Snippet Java copiado'); });
  $('btnPadrao').addEventListener('click', usarPadrao);
  $('btnGrade').addEventListener('click', () => $('palco').classList.toggle('mostrando-grade'));
  $('btnFundo').addEventListener('click', () => {
    const p = $('palco');
    const escuro = p.classList.toggle('fundo-escuro');
    p.classList.toggle('fundo-claro', !escuro);
    $('fundoLbl').textContent = escuro ? 'escuro' : 'claro';
  });
  gerarJava();
  setInterval(gerarJava, 1500);   // acompanha arrastos sem botao extra

  // loop de frames da telinha (igual ao draw() do Java: 0 fps em repouso)
  let ultimoDraw = 0, querFrame = true;
  function loop(t) {
    if (querFrame || painel.wake || t - ultimoDraw > 1000) {
      painel.wake = false;
      querFrame = panelDraw(t);
      ultimoDraw = t;
    }
    requestAnimationFrame(loop);
  }
  requestAnimationFrame(loop);
}
document.addEventListener('DOMContentLoaded', iniciar);
