'use strict';
/* Dynamic Bar · estado → render. Reducer puro = mapeia 1:1 para a view Android. */

/* ---------- DADOS ---------- */
const NEWS=['Ponte nova liga as duas margens e encurta o trajeto em 18 minutos','Pesquisa aponta alta no uso de energia solar em residências','Festival de cinema abre inscrições para curtas independentes','Seleção feminina divulga lista de convocadas para os amistosos','Novo satélite brasileiro entra em órbita após lançamento','Mercado formal cria 120 mil vagas no trimestre','Museu inaugura mostra imersiva sobre os oceanos','Fim de semana deve ter sol e temperaturas amenas'];
const TR=[{t:'Neon Horizon',a:'Aurora Vale',d:214},{t:'Vidro Líquido',a:'Maré Alta',d:187},{t:'Sinal Fraco',a:'Lumen',d:241}];
const SRC=['TV','HDMI 1','HDMI 2 · AV','USB'];
const AC={cyan:'var(--cyan)',rose:'var(--rose)',amber:'var(--amber)'};
const P={vol:'<path d="M4 9.5v5h3.5L12 18.5v-13L7.5 9.5H4z"/><path d="M15.5 9a4 4 0 010 6M18 6.5a8 8 0 010 11"/>',
mute:'<path d="M4 9.5v5h3.5L12 18.5v-13L7.5 9.5H4z"/><path d="M16 9.5l5 5M21 9.5l-5 5"/>',
wifi:'<path d="M2.5 9a15 15 0 0119 0M5.5 12.5a10.5 10.5 0 0113 0M8.7 16a6 6 0 016.6 0"/><circle cx="12" cy="19.2" r="1" fill="currentColor"/>',
nowifi:'<path d="M2.5 9a15 15 0 0119 0M5.5 12.5a10.5 10.5 0 0113 0M8.7 16a6 6 0 016.6 0"/><path d="M4 4l16 16"/>',
sun:'<circle cx="12" cy="12" r="4"/><path d="M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M5.3 18.7l1.4-1.4M17.3 6.7l1.4-1.4"/>',
news:'<rect x="3" y="5" width="18" height="14" rx="2.5"/><path d="M7 9h6M7 12.5h10M7 15.5h10"/>',
src:'<path d="M4 12h11M11 7l5 5-5 5"/><path d="M15 4h3.5A1.5 1.5 0 0120 5.5v13a1.5 1.5 0 01-1.5 1.5H15"/>',
game:'<rect x="2.5" y="7.5" width="19" height="10" rx="5"/><path d="M7.5 10.5v4M5.5 12.5h4M16 11.2v.1M18.3 13.6v.1"/>',
xfer:'<path d="M12 4v11M7 11l5 5 5-5M5 20h14"/>',lock:'<rect x="5" y="10.5" width="14" height="10" rx="2.5"/><path d="M8 10.5V8a4 4 0 018 0v2.5"/>',
out:'<rect x="6" y="3" width="12" height="18" rx="3"/><circle cx="12" cy="14.5" r="3"/><circle cx="12" cy="7.5" r="1"/>',
play:'<path d="M8 5.5v13l11-6.5z"/>',pause:'<path d="M8 5.5h3v13H8zM13 5.5h3v13h-3z"/>',
prev:'<path d="M7 5.5h2.5v13H7zM19 5.5v13L10 12z"/>',next:'<path d="M14.5 5.5H17v13h-2.5zM5 5.5v13L14 12z"/>'};
const ic=(k,f)=>`<svg class="ic${f?' f':''}" viewBox="0 0 24 24" aria-hidden="true">${P[k]}</svg>`;

/* ---------- STORE ---------- */
const clamp=(v,a,b)=>Math.min(b,Math.max(a,v));
function createStore(reduce,init){let s=init;const subs=[];
  return{get:()=>s,subscribe:f=>subs.push(f),dispatch(a){const n=reduce(s,a);if(n!==s){s=n;subs.forEach(f=>f(s,a))}}}}
function reducer(s,a){switch(a.type){
  case'MODE':return{...s,mode:a.mode,prev:s.mode===a.mode?s.prev:s.mode,bump:null,muted:a.mode==='mute',xfer:a.mode==='transfer'?38:s.xfer};
  case'OPEN':return{...s,expanded:a.v===undefined?!s.expanded:a.v};
  case'VOL':{ // P1: muda volume → expande ~2s e volta sozinho
    const b=s.bump||{mode:s.mode==='mute'?s.prev:s.mode,open:s.expanded};
    return{...s,vol:clamp(a.v,0,100),muted:false,mode:'volume',expanded:true,bump:b}}
  case'RESTORE':return s.bump?{...s,mode:s.bump.mode,expanded:s.bump.open,bump:null}:s;
  case'PLAY':return{...s,playing:!s.playing};
  case'TRACK':return{...s,track:(s.track+a.d+TR.length)%TR.length,pos:0};
  case'NEWS':return{...s,news:(s.news+a.d+NEWS.length)%NEWS.length};
  case'REFRESH':return{...s,rot:s.rot+3,news:0,fresh:true};
  case'FRESH_OFF':return{...s,fresh:false};
  case'SRC':return{...s,src:(s.src+a.d+SRC.length)%SRC.length};
  case'TICK':{let pos=s.pos+(s.playing?a.dt:0),track=s.track;
    if(pos>=TR[track].d){pos=0;track=(track+1)%TR.length}
    const xfer=s.mode==='transfer'?Math.min(100,s.xfer+1.4):s.xfer;
    return pos===s.pos&&xfer===s.xfer?s:{...s,pos,track,xfer}}
  default:return s}}
const store=createStore(reducer,{mode:'music',prev:'clock',expanded:true,vol:40,muted:false,playing:true,track:0,pos:72,news:2,rot:0,fresh:false,src:2,xfer:38,bump:null});

/* ---------- VIEWS (state → {ac, k=assinatura de conteúdo, row, sheet, say, hair, sh}) ---------- */
const fmt=x=>Math.floor(x/60)+':'+String(Math.floor(x%60)).padStart(2,'0');
const row=(i,t,s,chip,cls='')=>`<span class="ico">${ic(i)}</span><span class="txt ${cls}"><b class="t">${t}</b><small class="s">${s}</small></span>${chip?`<span class="chip">${chip}</span>`:''}`;
const card=(l,v,c='',i='')=>`<div class="card ${c}"><small>${l}</small>${c.includes('fc')?i:''}<b>${c.includes('fc')?'':i}${v}</b></div>`;
const hint=h=>`<p class="hint">${h}</p>`;
const bars=n=>`<span class="bars">${[1,2,3,4].map(i=>`<i class="${i<=n?'on':''}"></i>`).join('')}</span>`;
const head=s=>NEWS[(s.news+s.rot)%NEWS.length];
const V={
 volume:s=>({ac:'cyan',k:'v',say:`Volume ${s.vol} por cento`,
  row:row('vol','Volume','Saída · alto-falantes da TV',`<span data-vol></span>%`),
  sheet:`<div class="vrow"><div class="vs"><b data-fill></b></div><div class="col">${card('Saída de áudio','Alto-falantes da TV','',ic('out'))}${card('Wi-Fi','Casa_5G '+bars(3))}</div></div>`+hint('◀ ▶ ajusta · OK muda o som')}),
 wifi:()=>({ac:'cyan',k:'w',say:'Wi-Fi conectado, sinal bom',
  row:row('wifi','Wi-Fi','Casa_5G · conectado',bars(3)),
  sheet:`<div class="grid">${card('Sinal','Excelente · −48 dBm')}${card('Velocidade','312 Mb/s')}${card('Endereço IP','192.168.0.24')}${card('Banda','5 GHz')}</div>`+hint('▲ recolhe')}),
 weather:()=>({ac:'amber',k:'c',say:'Clima: 24 graus, parcialmente nublado',
  row:row('sun','São Paulo','Parcialmente nublado','24°'),
  sheet:`<div class="grid" style="grid-template-columns:repeat(4,1fr)">${[['Agora','24°'],['15h','26°'],['18h','22°'],['21h','19°']].map(([h,t])=>card(h,t,'fc',ic('sun'))).join('')}</div>`+hint('Máx 27° · Mín 18° · chuva 10%')}),
 music:s=>{const t=TR[s.track],n=TR[(s.track+1)%TR.length];return{ac:'amber',k:'m'+s.track+s.playing,hair:'music',say:`${s.playing?'Tocando':'Pausado'}: ${t.t}, ${t.a}`,
  row:`<span class="art"></span><span class="txt"><b class="t">${t.t}</b><small class="s">${t.a}</small></span><span class="tp"><button tabindex="0" data-a="prev" aria-label="Anterior">${ic('prev',1)}</button><button tabindex="0" data-a="play" class="pl" aria-label="${s.playing?'Pausar':'Tocar'}">${ic(s.playing?'pause':'play',1)}</button><button tabindex="0" data-a="next" aria-label="Próxima">${ic('next',1)}</button></span>`,
  sheet:`<div class="time"><span data-pos></span><span>${fmt(t.d)}</span></div>${card('A seguir',`${n.t} · ${n.a}`)}`+hint('◀ ▶ faixa · OK toca/pausa')}},
 news:s=>({ac:'cyan',k:'n'+s.news+s.rot+s.fresh,say:`Notícia ${s.news+1} de 8: ${head(s)}`,
  row:row('news',head(s),`NOTÍCIAS · ${s.news+1}/${NEWS.length}${s.fresh?' · atualizado':''}`,'OK ›','rev'),
  sheet:`<p class="head">${head(s)}</p>`+hint('OK próxima · segurar atualiza')}),
 clock:()=>{const d=new Date();return{ac:'cyan',k:'t',say:'Relógio',
  row:`<span class="big" data-clock>${hm(d)}</span><span class="txt"><b class="t">${d.toLocaleDateString('pt-BR',{weekday:'long'})}</b><small class="s">${d.toLocaleDateString('pt-BR',{day:'numeric',month:'long'})}</small></span>`,
  sheet:`<div class="grid">${card('Próximo alarme','Amanhã · 07:00')}${card('Fuso horário','Brasília · GMT−3')}</div>`}},
 source:s=>({ac:'cyan',k:'s'+s.src,say:`Fonte ${SRC[s.src]}`,
  row:row('src','Fonte',SRC[s.src],'INPUT'),
  sheet:`<div class="grid">${SRC.map((x,i)=>card(i===s.src?'Ativa':'Entrada',x,i===s.src?'on':'')).join('')}</div>`+hint('◀ ▶ troca · OK confirma')}),
 mute:()=>({ac:'rose',k:'x',say:'Mudo ativado',row:row('mute','MUDO','Som desativado','OK ativa'),
  sheet:hint('OK reativa o som · + / − volume')}),
 gaming:()=>({ac:'cyan',k:'g',say:'Modo jogo ativo',row:row('game','MODO JOGO','Latência mínima ativa','8 ms'),
  sheet:`<div class="grid">${card('Pós-processamento','Desligado')}${card('Taxa de quadros','120 Hz · VRR')}</div>`}),
 transfer:s=>({ac:'amber',k:'f',hair:'xfer',sh:1,say:'Transferência em andamento',
  row:row('xfer','TRANSFERÊNCIA','férias_2026.zip',`<span data-xfer></span>%`),
  sheet:`<div class="grid">${card('Velocidade','18 MB/s')}${card('Restante','00:42')}</div>`}),
 remote:()=>({ac:'cyan',k:'r',sh:1,say:'Acesso remoto. PIN 4 8 2 9 1 3',
  row:row('lock','REMOTO','Digite o PIN no celular','<span class="pin">482 913</span>'),
  sheet:`<div class="grid">${card('Dispositivo','Pixel 8 · aguardando')}${card('Expira em','02:00')}</div>`+hint('OK cancela')}),
 nowifi:()=>({ac:'amber',k:'z',say:'Sem Wi-Fi',row:row('nowifi','SEM WI-FI','Rede indisponível','Offline'),
  sheet:`<div class="grid">${card('Rede','Casa_5G')}${card('Dica','Verifique o roteador')}</div>`+hint('OK tenta novamente')})};
const hm=d=>d.toLocaleTimeString('pt-BR',{hour:'2-digit',minute:'2-digit'});

/* ---------- RENDER ---------- */
const $=id=>document.getElementById(id),bar=$('bar'),rowEl=$('row'),sin=$('sin'),sheet=$('sheet'),hairEl=$('hair'),live=$('live');
const RM=matchMedia('(prefers-reduced-motion:reduce)').matches;
let lastK=null,lastSay='',swapT,lastR=0;
function size(s){bar.style.height=(rowEl.offsetHeight+(s.expanded?sheet.scrollHeight:0))+'px'}
function patch(s){ // só texto/transform — sem relayout
  bar.querySelectorAll('[data-vol]').forEach(e=>e.textContent=s.vol);
  const f=bar.querySelector('[data-fill]');if(f)f.style.transform=`scaleY(${s.vol/100})`;
  bar.querySelectorAll('[data-pos]').forEach(e=>e.textContent=fmt(s.pos));
  bar.querySelectorAll('[data-xfer]').forEach(e=>e.textContent=Math.round(s.xfer));
  const r=bar.dataset.hair==='music'?s.pos/TR[s.track].d:bar.dataset.hair==='xfer'?s.xfer/100:0;
  if(r<lastR){hairEl.style.transition='none';hairEl.style.transform=`scaleX(${r})`;hairEl.offsetWidth;hairEl.style.transition=''} // volta ao zero sem varrer ao contrário
  else hairEl.style.transform=`scaleX(${r})`;
  lastR=r;}
function render(s){
  const v=V[s.mode](s);
  bar.style.setProperty('--ac',AC[v.ac]);
  bar.dataset.open=s.expanded;bar.dataset.mode=s.mode;bar.dataset.play=s.playing;bar.dataset.hair=v.hair||'';
  if(!!v.sh!==bar.hasAttribute('data-shimmer'))bar.toggleAttribute('data-shimmer',!!v.sh);
  sheet.setAttribute('aria-hidden',!s.expanded);
  if(v.k!==lastK){const first=lastK===null;lastK=v.k;clearTimeout(swapT);
    const put=()=>{rowEl.innerHTML=v.row;sin.innerHTML=v.sheet;rowEl.classList.remove('swap');sin.classList.remove('swap');size(store.get());patch(store.get())};
    if(first||RM)put();else{rowEl.classList.add('swap');sin.classList.add('swap');swapT=setTimeout(put,90)}
  }else{size(s);patch(s)}
  if(v.say!==lastSay){lastSay=v.say;live.textContent=v.say}
  document.querySelectorAll('.dock [data-m]').forEach(b=>b.classList.toggle('on',b.dataset.m===s.mode));
}
const ALERTS=['mute','gaming','transfer','remote','nowifi'];
store.subscribe((s,a)=>{render(s);
  if(a.type==='MODE'&&!RM)bar.animate([{transform:`scale(${ALERTS.includes(s.mode)?.94:.985})`},{transform:'scale(1)'}],{duration:480,easing:'cubic-bezier(.32,.72,0,1)'})});

/* ---------- INTERAÇÃO (D-pad simulado) ---------- */
let bumpT;
const d=a=>store.dispatch(a);
function vol(v){d({type:'VOL',v});clearTimeout(bumpT);bumpT=setTimeout(()=>d({type:'RESTORE'}),2000)}
function btn(a){a==='play'?d({type:'PLAY'}):d({type:'TRACK',d:a==='next'?1:-1})}
function act(k){const s=store.get(),m=s.mode;
  if(k==='D')return d({type:'OPEN',v:true});if(k==='U')return d({type:'OPEN',v:false});
  if(k==='L'||k==='R'){const n=k==='L'?-1:1;
    if(m==='music')d({type:'TRACK',d:n});else if(m==='news')d({type:'NEWS',d:n});
    else if(m==='volume'||m==='mute')vol(s.vol+n*5);else if(m==='source')d({type:'SRC',d:n});return}
  if(k==='LONG'){if(m==='news'){d({type:'REFRESH'});setTimeout(()=>d({type:'FRESH_OFF'}),1600)}return}
  if(m==='music')d({type:'PLAY'});else if(m==='news')d({type:'NEWS',d:1});
  else if(m==='volume')d({type:'MODE',mode:'mute'});else if(m==='mute')vol(s.vol);
  else if(m==='source')d({type:'SRC',d:1});else if(m==='remote')d({type:'MODE',mode:s.prev==='remote'?'clock':s.prev});
  else d({type:'OPEN'})}
const MODES=[['1','volume','Volume'],['2','wifi','Wi-Fi'],['3','weather','Clima'],['4','music','Música'],['5','news','Notícias'],['6','clock','Relógio'],['7','source','Fonte'],['8','mute','Mudo'],['9','gaming','Gaming'],['0','transfer','Transferência'],['r','remote','Remoto'],['n','nowifi','Sem Wi-Fi']];
$('dock').innerHTML='<p>◀ ▶ ▲ ▼ · Enter = OK (segure p/ atualizar notícias) · + / − volume · M mudo</p>'+MODES.map(([k,m,l])=>`<button data-m="${m}"><kbd>${k.toUpperCase()}</kbd>${l}</button>`).join('');
$('dock').addEventListener('click',e=>{const b=e.target.closest('[data-m]');if(b){d({type:'MODE',mode:b.dataset.m});bar.focus()}});

let down=0,longT,long=false;
function pressStart(){if(down)return;down=1;long=false;longT=setTimeout(()=>{long=true;act('LONG')},600)}
function pressEnd(t){if(!down)return;down=0;clearTimeout(longT);if(long)return;const b=t&&t.closest&&t.closest('[data-a]');b?btn(b.dataset.a):act('OK')}
/* Foco fino: quando o foco está num botão de transporte (⏮ ▶ ⏭), as setas movem entre
   eles e o Enter aciona o botão focado — sem disparar troca de faixa. Fora disso, as
   setas mantêm o comportamento de D-pad (◀ ▶ = faixa, ▲ ▼ = expandir/recolher). */
const inTp=()=>{const a=document.activeElement;return !!(a&&a.closest&&a.closest('.tp'))};
function tpFocus(dir){const b=[...bar.querySelectorAll('.tp button')];if(!b.length)return;const i=b.indexOf(document.activeElement);
  e_guard=1;b[(i<0?0:(i+dir+b.length)%b.length)].focus()}
let e_guard=0;
addEventListener('keydown',e=>{if(e_guard){e_guard=0;e.preventDefault();return}
  if(e.ctrlKey||e.metaKey||e.altKey)return;const k=e.key,K={ArrowLeft:'L',ArrowRight:'R',ArrowUp:'U',ArrowDown:'D'};
  if(K[k]&&inTp()){e.preventDefault();if(k==='ArrowLeft'||k==='ArrowRight')tpFocus(k==='ArrowLeft'?-1:1);return}
  if(K[k]){e.preventDefault();return act(K[k])}
  if(k==='Enter'||k===' '){e.preventDefault();return pressStart()}
  if(k==='+'||k==='=')return vol(store.get().vol+5);if(k==='-')return vol(store.get().vol-5);
  // Tab entra/cicla nos botões de transporte (⏮ ▶ ⏭); setas movem entre eles quando focados.
  if(k==='Tab'){const b=[...bar.querySelectorAll('.tp button')];if(!b.length)return;e.preventDefault();
    const i=b.indexOf(document.activeElement);b[(i<0?0:(i+(e.shiftKey?-1:1)+b.length)%b.length)].focus();return}
  const m=k.toLowerCase()==='m'?['','mute']:MODES.find(x=>x[0]===k.toLowerCase());
  if(m){const s=store.get();s.mode==='mute'&&k.toLowerCase()==='m'?vol(s.vol):d({type:'MODE',mode:m[1]});bar.focus()}});
addEventListener('keyup',e=>{if(e.key==='Enter'||e.key===' '){e.preventDefault();pressEnd(document.activeElement)}});
bar.addEventListener('pointerdown',e=>{if(!e.target.closest('[data-a]'))pressStart()});
bar.addEventListener('pointerup',e=>{if(e.target.closest('[data-a]')){down=1;long=false}pressEnd(e.target)});

/* ---------- RELÓGIO, TICK, ESCALA ---------- */
setInterval(()=>d({type:'TICK',dt:.5}),500);              // só muda estado se tocando/transferindo
setInterval(()=>{if(store.get().mode==='news')d({type:'NEWS',d:1})},9000); // ciclo de notícias
function clocks(){const n=new Date();document.querySelectorAll('[data-clock],#hc').forEach(e=>e.textContent=hm(n))}
setInterval(clocks,1000);
function fit(){const k=Math.min(innerWidth/1280,innerHeight/720),st=$('stage');
  st.style.transform=`translate(${(innerWidth-1280*k)/2}px,${(innerHeight-720*k)/2}px) scale(${k})`}
addEventListener('resize',fit);fit();render(store.get());clocks();bar.focus();
