# Dynamic Bar — Esboço 3 (corrigido)

Correções aplicadas sobre o "Esboço 2". Tudo verificado por **medição de geometria em runtime**
(px de layout via `offsetWidth`/`offsetHeight` — imunes ao `transform: scale()` do `.stage`),
não por inspeção visual. Varredura final: **12 estados × aberto/fechado = 24 checagens, 0 problemas**.

---

## ✅ Flaws corrigidos

### 1. Folha mais larga que a barra (o mais sério)
- **Sintoma:** `.sheet` tinha `width: var(--w-open)` = **468px fixo**, enquanto a barra colapsada
  mede **396px**. Durante a animação de abertura (520ms) a barra passava por 423/458/465 enquanto
  a folha seguia em 468 → **~10–72px cortados na borda direita**, no exato momento em que o olho
  está na barra.
- **Causa:** a largura fixa havia sido adicionada na v2 para fazer `sheet.scrollHeight` medir certo.
  Resolvia a medida e criava o corte.
- **Correção:** `.sheet { width:100%; min-width:0; }` — a folha reflowa junto com a barra.
- **Prova:** `barW == sheetW` em todas as etapas do morph (423→458→465→468).

### 2. Glow de foco forte demais para TV
- **Sintoma:** `0 0 30px 3px` vazava para o conteúdo vizinho a 3m de distância.
- **Correção:** `0 0 18px 1px`, anel mantido em 2px (presença sem vazamento).

### 3. Botões de transporte inalcançáveis por teclado
- **Sintoma:** as setas eram capturadas globalmente (`act(L/R)` trocava faixa), então **nunca**
  era possível focar ⏮ ▶ ⏭. Falha grave de acessibilidade/D-pad.
- **Correção:** `Tab` entra e cicla nos botões; quando o foco está dentro de `.tp`, as setas
  movem entre eles; `:focus` (além de `:focus-visible`) dá anel visível.
- **Verificado em runtime:** foco `play → next → prev` e setas navegando entre os três.

---

## ❌ Candidatos medidos e **descartados** (não eram flaws)

| Candidato | Resultado da medição |
|---|---|
| `size()` com `offsetHeight`+`scrollHeight` | correto: 56 (row) + 146 (sheet) = 202 ✓ |
| Hairline "volta" sem transição | por design: reset instantâneo evita varredura reversa errada |
| Relógio `#hc` dessincronizado | `inSync: true` nos dois medidores |
| Barra "não expande" | artefato de medição com `getBoundingClientRect` (escalado pelo `.stage`) |

---

## 🔴 Restrição única de porte (bloqueador)

O protótipo usa `backdrop-filter: blur(30px) saturate(1.7)`. **Inexistente na API 19**
(`RenderEffect` é API 29, `setBackgroundBlurRadius` é API 31). Portar sem tratar produz
barra opaca, sem vidro. Solução e custo: ver `PORT_MAP.md` §1.

---

## Como rodar

Abrir `index.html` no navegador. Atalhos:

| Tecla | Ação |
|---|---|
| `◀ ▶ ▲ ▼` | D-pad (◀ ▶ = faixa, ▲ ▼ = expandir/recolher) |
| `Tab` / `Shift+Tab` | cicla os botões de transporte (⏮ ▶ ⏭) |
| `Enter` | OK — segurar 600ms em Notícias atualiza |
| `+` / `-` | volume |
| `M` | mudo |
| `1`–`9` `0` | Volume · Wi-Fi · Clima · Música · Notícias · Relógio · Fonte · Mudo · Gaming · Transferência |
| `R` | Remoto (PIN) · `N` Sem Wi-Fi |

## Arquivos

| Arquivo | Papel |
|---|---|
| `index.html` | simulador de Home 1280×720 + barra |
| `styles.css` | tokens + glass + camadas (guia de porte no topo) |
| `app.js` | store/reducer puro + views `state → {ac,k,row,sheet,hair,sh}` |
| `PORT_MAP.md` | tokens e camadas mapeados para Java/Canvas API 19 |
| `CHANGES.md` | este arquivo |