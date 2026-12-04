# Geometria MEDIDA do esboço 3 (runtime, não inspeção)

Fonte: `evaluate` no navegador sobre `index-dark.html` (tema escuro = o da TV), corrigido
pelo fator de escala do `.stage` (`offsetWidth/offsetHeight` são imunes ao
`transform: scale()`, como o `CHANGES.md` afirma). Fator medido: **0,7125**.

Imagens de referência: `ref-dark-music.jpeg` (música, recolhido), `ref-light-weather.jpeg`.

---

## Barra

| Grandeza | Recolhida | Expandida |
|---|---|---|
| largura | **396 px** | **468 px** |
| altura (row) | **56 px** | 56 |
| raio | **28 px** | 28 |
| altura total (row+sheet) | 56 | **202 px** (56 + 146) |

`--w: 396px` · `--w-open: 468px` · `--r: 28px` (styles.css:28). A folha corrigida usa
`width:100%` (CHANGES.md §1) — ela reflowa com a barra, não tem largura própria.

## Camadas (ordem de draw, cada uma = 1 operação)

| # | Camada | Geometria medida | Fundo |
|---|---|---|---|
| 1 | `.bar` vidro | 396×56 (inset 0) | `linear-gradient(160deg, rgba(56,62,78,.52), rgba(6,7,10,.76))` |
| 2 | `.bar::before` especular | inset 0, `opacity:.75` → **1.0 em foco** | `radial-gradient(120% 90% at 0 0, rgba(255,255,255,.22), transparent 52%)`, `linear-gradient(115deg, rgba(255,255,255,.09), transparent 38%, transparent 70%, rgba(255,255,255,.05))` |
| 3 | `.rim` | 396×56, **1 px** | `linear-gradient(150deg, rgba(255,255,255,.28), rgba(255,255,255,.04) 36%, transparent 62%, rgba(0,0,0,.6))` |
| 4 | `.sh` shimmer | inset 0, clip no raio | `linear-gradient(105deg, transparent 35%, rgba(255,255,255,.22) 50%, transparent 65%)`, `translateX(-100% → 100%)`, 3 passadas em 2,2 s |
| 5 | `.row` conteúdo | 396×56 | — |
| 6 | `.sheet` folha | y=56 (recolhida: y=50 pelo `translateY(-6px)`) | — |
| 7 | `.hair` | x=24, w=348 (=396−48), **h=3**, y=53 | fundo `rgba(255,255,255,.1)` |

## Sombra da barra (6 camadas, styles.css:63-64)

```
inset 0 1px 0 rgba(255,255,255,.2)          # fio de luz no topo
inset 0 -12px 24px -14px rgba(0,0,0,.6)     # escurecimento inferior
0 22px 40px -14px rgba(0,0,0,.7)            # sombra projetada
0 2px 6px rgba(0,0,0,.4)
0 0 40px -8px rgba(ac,.32)                  # brilho de acento
+ --ring                                    # anel de foco (abaixo)
```

Anel de foco (styles.css:68): `0 0 0 2px rgba(ac,.95), 0 0 18px 1px rgba(ac,.5)`.
`0 0 18px 1px` é a correção do esboço 2 — `30px 3px` vazava para o conteúdo vizinho a 3 m.

## Linha de conteúdo (modo música, medido)

| Elemento | x | y | w | h | Fonte |
|---|---|---|---|---|---|
| `.art` (capa) | **10** | **10** | **36** | **36** | raio 11 |
| `.t` título | **58** | 10,3 | 218 | 20 | **17 px / 500**, `letter-spacing:-.01em` |
| `.s` apoio | **58** | 31,3 | 218 | 14,4 | **12 px / 300**, dim |
| `.tp` transporte | **288** | 13 | **94** | **30** | 3 × 30 px, gap 2 |
| `.hair` | 24 | 53 | 348 | 3 | — |

Padding da `.row`: `10px 14px 10px 10px` (esq 10, dir 14, topo/base 10) — styles.css:85.
Gap entre elementos: 12 px.

## Cores

| Token | Valor |
|---|---|
| acento música | **255,210,94** (âmbar) |
| `.art` | `conic-gradient(from 200deg, rgb(255,95,162), rgb(255,210,94), rgb(0,229,255), rgb(255,95,162))` |
| `.hair b` tocando | `#FFD25E` + `0 0 8px rgba(255,210,94,.7)` (medido) |
| hair pausado | `#8b909b` |
| hair transferência | âmbar `rgb(255,210,94)` |
| texto | `#f5f7fb` |
| texto dim | `rgba(245,247,251,.64)` |
| cartão | `rgba(255,255,255,.07)` + borda `rgba(255,255,255,.1)` |

## Bolha do ícone (styles.css:86-88)

36×36, raio 50%, `radial-gradient(circle at 30% 22%, rgba(255,255,255,.3), rgba(ac,.24) 55%, rgba(ac,.1))`,
`inset 0 1px 0 rgba(255,255,255,.4)`, `0 0 18px -2px rgba(ac,.55)`.
**Música NÃO tem bolha** — tem a `.art` no lugar (medido: `.ico` = `null` em modo música).

## Folha expandida (202 px de altura)

- `.sheet` padding `2px 14px 14px` (styles.css:109)
- `.vrow` y=41,3 · `.vs` 56×98 raio 20 · `.col` x=82 (=14+56+12)
- `.time` y=54 (música): posição e duração, `tabular-nums`
- card raio 16, padding `8px 12px`
- `.hint` 12 px/300 dim, centralizado

## Movimento

| Transição | Duração | Curva |
|---|---|---|
| abrir folha | **170 ms** (+ delay 70 ms) | `cubic-bezier(.32,.72,0,1)` |
| fechar folha | **130 ms** | idem |
| morph largura/altura | **520 ms** | idem |
| troca de conteúdo | 90 ms | ease-out |
| volume vertical | 140 ms | idem |
| hairline | 500 ms | linear (reset instantâneo ao trocar faixa, por design) |
| pulso de alerta (mudo/gaming/transfer/remoto/sem-wifi) | 480 ms | scale .94 → 1 |
| shimmer | 2,2 s × 3 | idem |