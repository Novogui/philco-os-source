# Beam Max — Arquitetura das novas superfícies de UI/UX

**Data:** 30/11/2026 ~03:45 -03:00
**Autor:** AGY (Beam Max), supervisor central
**Status:** PROPOSTA — nenhuma linha de código de produto alterada neste trabalho
**Escopo autorizado pelo dono:** pacote completo priorizado; entregável = documento de arquitetura
**Base analisada:** `main` @ `459a9fc` + árvore suja
**Aviso de concorrência:** outra sessão editou `MainActivity.java` às 03:40:53 desta mesma data
(removeu o tilt 3D do relógio e dos menus). Os números de linha abaixo são **aproximados** e
servem para localizar o trecho, não como referência estável. Releia antes de editar.

---

## 0. Sumário executivo

Hoje o produto tem **uma Home muito completa e uma pilha de diálogos isolados**. O que falta
não é "mais um menu": falta uma **camada de superfícies** com entrada previsível, foco
completo e custo zero em repouso. Propomos:

| # | Superfície | Prioridade | Por que existe | Tamanho |
|---|---|---|---|---|
| 0 | Infraestrutura `SurfaceHost` + `SurfaceChrome` + tokens | **P0** | Sem ela, cada tela nova repete os bugs de foco e a cadeia de janelas do D-pad sintético | S |
| 1 | **Central de Comando** (avisos + atalhos + timer de sono) | **P0** | É o *hub* que dá entrada às demais e resolve "onde fica o que falhou" | M |
| 2 | **Busca universal** (teclado D-pad, sem IME) | **P1** | A TV tem ~15 apps e nenhuma forma de achar; hoje só o app Música tem busca | L |
| 3 | **Modo Jogos** (host + teste de rede + música) | **P1** | Gaming Mode já funciona, mas a UI é um `AlertDialog` que pede IP no escuro | M |
| 4 | **Galeria & Recebidos** (fotos/vídeos + transferência) | **P2** | Fotos próprias, vídeos e arquivos recebidos não têm casa | L |
| 5 | **Primeira execução & Ajuda do controle** | **P2** | TV formatada/atualizada volta sem saber navegar; cidade, Wi-Fi e teclas | S |
| 6 | **Guia de canais** | **P3 / bloqueado** | Não existe fonte de grade provada no firmware; construir seria inventar dado | L |

Regra que vale para tudo: **nenhuma superfície nova pode duplicar uma função já provada**
(Quick Controls, Central Remota, Diagnóstico, player). Onde a função existe, a superfície
apenas **chama** o caminho existente.

---

## 1. Regras de arquitetura (não negociáveis)

1. **Uma superfície por vez.** Sem pilha de telas. `BACK` fecha e devolve o foco à Home.
   Exceção estudada e recusada na Fase 1: pilha de profundidade 1 (Comando → Ajustes →
   voltar ao Comando) — o custo de foco não justifica dois toques economizados.
2. **Nada de Activity nova.** Toda superfície é `Dialog` com janela transparente, o padrão
   já provado por `showAppDrawer()` (`MainActivity` ~5493) e `DiagnosticsPanel.show()`.
   Activity nova custa memória de janela, ciclo de vida e segundo `InputMethod`.
3. **Views nativas + Canvas apenas.** Sem Compose, sem WebView, sem RecyclerView (não há
   support library no projeto), sem biblioteca nova. Listas = `LinearLayout` + `ScrollView`.
4. **Custo zero em repouso.** Superfície fechada não tem `Handler`, `Timer`, `Thread`,
   animação ou listener de rede ativo. Tudo é criado no `show()` e removido no `dismiss()`.
5. **Foco explícito nas quatro bordas.** Container não é focável; quem navega são os filhos;
   toda borda tem `nextFocus*` apontando para si mesma ou para o vizinho real.
6. **Uma única via para hardware.** Reflection/Realtek continua só em `MainActivity`.
   Superfícies novas recebem uma interface implementada por ela (ver §3.6). Proibido copiar
   `readRealtekValue`, `setRealtekMute`, `TvManager` ou `PlayingSource` para `ui/`.
7. **API 19 é requisito.** Nada de `getDrawable(int)` (API 21), `View.setBackground(Drawable)`
   (API 16 ok), `java.util.function`, `Stream`, `JobScheduler`, `MediaSession` moderna.
   `android.util.LruCache`, `View.generateViewId`, `java.text.Normalizer` existem e são usados.
8. **Sem segredo na tela e no arquivo.** Nenhuma superfície exibe SSID, MAC, PIN, cookie,
   token ou caminho de keystore. O PIN da Central Remota continua só onde já está hoje.

---

## 2. Mapa real do que existe hoje (ANALYZED)

| Superfície | Onde vive | Entrada | Foco | Observação |
|---|---|---|---|---|
| Home | `createHome()` ~602 | launcher HOME | ilha de foco no dock | 9 tiles; coluna direita 392dp; dock 1040×110 |
| Dynamic Bar | `createDynamicBar()` ~958 | foco no topo | 1 alvo único | OK/◀▶ controlam mídia/manchete; ▼ vai ao clima |
| Mini-player | `createNowPlayingBar()` | foco na coluna direita | 3 chips + abrir | `music_*` ids |
| Clima | `createWeatherCard()` | foco | 1 alvo | `weather_box` |
| Notícias | `createNewsStrip()` | foco | 1 alvo | `news_strip` |
| Screensaver | `createIdleScreensaver()` | inatividade/botão Standby | overlay full-screen | já tem `focusBeforeSaver` |
| Quick Controls | `showQuickControls()` ~4531 | cápsula "Ajustes" (MENU abre Ajustes nativos, não este painel) | ~10 botões + 3 sliders | **já é o hub de ajustes**: TV, Imagem, Som, Status, Remota, Entrada, Energia |
| App drawer | `showAppDrawer()` ~5493 | tile "Apps" | grid 5 col | melhor modelo de grid do projeto |
| Central Remota | `showRemoteCommandDialog()` ~4440 | Quick Controls | 2 botões | PIN + servidor |
| Status/PSS | `showSystemStatusDialog()` ~5011 | Quick Controls | 2 botões | CPU/GPU/memória |
| Diagnóstico | `ui/DiagnosticsPanel.java` | — | 2 botões | **existe, compila, mas não está chamado na Home** (grep 03:42) |
| Dynamic Bar v2 | `ui/DynamicBar*.java` | — | — | **existe, compila, não está montado** em `MainActivity` (não há referência) |
| Modo Jogos | `startGamingMode()` ~4023 | tile "Jogos" | diálogo de IP | teste TCP já existe (`tcpTestGamingHost`) |
| Galeria/Transferência | `MusicActivity` ~1185 | dentro do app Música | — | servidor HTTP sob demanda já existe |
| Seletor de paisagens/fotos | `showScenePicker()` ~3305 / `showPhotoPicker()` ~3517 | cápsula Paisagens | 1 painel + 2 botões | — |

**Conclusão do mapa:** o que falta não é função, é **superfície**. Duas funções prontas
(Diagnóstico e Dynamic Bar v2) estão mortas por falta de um ponto de montagem — o
`SurfaceHost` também resolve isso.

### 2.1 A armadilha que vai morder qualquer tela nova

`dispatchSyntheticDpad()` (~5742) escolhe a janela de destino com uma cadeia fixa:

```java
if (systemStatusDialog != null && ...) targetWindow = systemStatusDialog.getWindow();
else if (quickControlsDialog != null && ...) targetWindow = quickControlsDialog.getWindow();
else if (joystickControlDialog != null && ...) ...
else if (activeModalDialog != null && ...) ...
```

O gamepad analógico e o HAT não geram `KeyEvent`: geram `dispatchSyntheticDpad`, que move o
foco na janela escolhida. **Um `Dialog` novo que não entrar nessa cadeia deixa o controle
mudo dentro da tela** (o ponteiro continua movendo os tiles atrás). Foi exatamente o bug do
app drawer, que precisou de `activeModalDialog = dialog` (~5622).

Regra: toda superfície nova **tem** que ser registrada. Por isso a Fase 0 troca a cadeia por
uma única consulta (`surfaceHost.currentWindow()`), antes de qualquer tela nova.

---

## 3. Infraestrutura mínima (Fase 0)

### 3.1 `ui/SurfaceHost.java`

```java
public final class SurfaceHost {
    public SurfaceHost(Activity activity);
    /** Registra e mostra. Devolve null se a Activity estiver fechando ou o saver visível. */
    public Dialog show(String id, Dialog dialog, int restoreFocusId);
    public void dismiss(String id);
    public boolean isShowing();
    public String currentId();
    /** Usado por dispatchSyntheticDpad: janela que deve receber o D-pad sintético. */
    public android.view.Window currentWindow();
}
```

Comportamento:

- Guarda `currentId`, `currentDialog`, `restoreFocusId`.
- Captura `restoreFocusId` de `activity.getWindow().getCurrentFocus()` no `show()`.
- No `OnDismissListener`: limpa estado e devolve foco; se o id anterior não existir ou estiver
  `GONE`, cai em `R.id.tile_smarttube` (mesma semente já usada em ~1584 e ~5797).
- Recusa `show()` quando `activity.isFinishing()`, `isIdleScreensaverVisible()` ou já existe
  uma superfície aberta com o mesmo id (idempotente).
- Nunca chama `show()` de dentro de `onCreate` antes de a janela existir: use `decor.post()`.

### 3.2 `ui/SurfaceChrome.java` + `ui/PhilcoTokens.java`

Chrome compartilhado (sem XML, sem tema novo):

```java
public final class SurfaceChrome {
    public static final int W_STANDARD = 1120, H_STANDARD = 620;
    public static final int W_COMPACT  = 880,  H_COMPACT  = 520;

    public static LinearLayout panel(Context c, int widthDp, int heightDp); // vidro + padding 28
    public static TextView title(Context c, String text);                  // 26sp medium
    public static TextView label(Context c, String text);                  // 13sp caps dim
    public static TextView body(Context c, String text);                   // 16sp light
    public static TextView footer(Context c, String text);                 // 12sp dim
    public static TextView chip(Context c, int glyph, String text, int accent); // focável
    public static void applyWindow(Dialog d, int widthDp, int heightDp);   // dim 0.66, bg transparente
    public static void ring(TextView v, boolean focused, int accent);      // troca drawable cacheado
    public static LinearLayout.LayoutParams lp(int w, int h);
}
```

Tokens: **uma fonte só**. Hoje há 12 constantes privadas em `MainActivity` (~149-165). A
Fase 0 move os valores para `ui/PhilcoTokens` (públicos) e `MainActivity` passa a referenciá-los,
sem mudar nenhuma cor.

| Token | Valor | Uso |
|---|---|---|
| `GOLD` | `#D9B45E` | acento padrão, mídia |
| `GOLD_LIGHT` | `#F2D68D` | foco de mídia, destaque quente |
| `PANEL_FILL` | `#12171D` | painel de superfície |
| `PANEL_STROKE` | `#3A424B` | borda 1dp |
| `TEXT_WHITE` | `#F5F3EE` | título/valor |
| `TEXT_DIM` | `#B9C1CD` | rótulo/rodapé |
| `CYAN` | `#57D6D0` | estado neutro/transferência |
| `GREEN` | `#50D3A0` | sucesso/online |
| `DANGER` | `#FF8A80` | erro/Wi-Fi off |
| `VIOLET` | `#B18CFF` | Gaming |
| `FOCUS_RING` | `#FFFFFF` | anel 2dp |
| vidro | `0x14FFFFFF` / `0x29FFFFFF` / `0x38FFFFFF` | fundo, borda, fundo focado |

**Direção visual confirmada na árvore suja (03:40):** superfícies **planas**. O tilt 3D do
relógio e dos menus foi removido por outra sessão; as telas novas não devem reintroduzir
`rotationY`/`cameraDistance`. Vidro = gradiente estático + borda clara, como
`panelGlassBackground()`.

### 3.3 Roteamento do D-pad (substituição da cadeia)

```java
android.view.Window targetWindow = surfaceHost.currentWindow();
if (targetWindow == null) targetWindow = getWindow();
```

O ramo do seletor de paisagens (que usa `scenePickerKeyHandler`, não foco) continua **antes**
desse trecho. Diálogos legados passam a se registrar via `surfaceHost.show(...)` sem mudar
nada do conteúdo deles.

**Migração dos legados (mesma Fase 0, um por vez, com backup):** status, quick controls,
menu do joystick, central remota, app drawer. O `activeModalDialog` some.

### 3.4 Contrato de foco (checklist obrigatório por superfície)

- [ ] Container raiz `focusable=false` (o projeto já foi mordido por raiz full-screen focável).
- [ ] Primeiro alvo recebe foco no `show()`, via `view.post(...)`.
- [ ] Toda borda tem `nextFocusLeft/Right/Up/Down` explícito e aponta para id existente.
- [ ] Nenhum `setVisibility(GONE)` em pai que contém o foco; mover o foco antes.
- [ ] `BACK` fecha (dialog `cancelable`), sem deixar timer nem listener.
- [ ] Ao fechar, foco volta para o controle que abriu (via `SurfaceHost`).
- [ ] Teste de 5 s segurando cada direção em cada borda, no controle real.
- [ ] `contentDescription` em todo alvo (leitor do sistema e regressão de acessibilidade).

### 3.5 Contrato de tempo e memória

- `Handler` próprio só enquanto aberto; `removeCallbacksAndMessages(null)` no `dismiss()`.
- Nenhuma thread nova por abertura. Trabalho pesado usa thread nomeada **de vida curta**
  (`new Thread(r, "surface-search-index")`) e cancela por flag booleana no `dismiss()`.
- `onPause` da Activity fecha superfície (mesmo padrão de `dismissQuickControlsForStandby`).
- Bitmap só por demanda, `RGB_565`, tamanho máximo 1280×720, `recycle()` explícito no fechamento.
- Nada de `View.animate()` em loop; entrada = alpha 160 ms uma vez, como o resto do app.

### 3.6 Acesso a hardware sem segunda via

```java
public interface SurfaceActions {
    // leitura de estado (barata, sem I/O)
    String sourceLabel(); int volumePercent(); boolean muted();
    int wifiBars(); String wifiLabel(); boolean musicActive(); String musicLabel();
    long sleepRemainingMs();
    // navegação para caminhos já provados
    void openTvSettings(); void openQuickControls(); void openDiagnostics();
    void openRemoteCenter(); void openMusic();
    // hardware, implementado em MainActivity
    void setVolume(int percent); void setMuted(boolean);
    void setSleepTimer(long minutes); void cancelSleepTimer();
    // jogos
    void startGaming(String host); void resumeMusicAfterGaming();
}
```

`MainActivity` implementa numa classe interna e passa para as superfícies. Isso mantém
`TvManager`, `AudioManager`, backlight e `PlayingSource` em **um** lugar.

### 3.7 O que fazer com o código morto (decisão da Fase 0)

Existem hoje **duas** implementações de Dynamic Bar: a legada (`createDynamicBar`, em uso) e
`ui/DynamicBarView+Controller+Arbitrator+State+Event` (compila, não montada). E o
`DiagnosticsPanel` também não está chamado. Sem decisão, a Central de Comando vira um
**terceiro** modelo de notificação.

Decisão proposta:

1. `DynamicBarEvent` + `DynamicBarArbitrator` passam a ser o **modelo único de eventos**
   (P0 persistente, P1 com TTL). A Central de Comando **lê** o estado arbitrado e guarda um
   histórico curto em `NoticeStore`. Não nasce modelo novo.
2. `DynamicBarView`/`DynamicBarController` recebem um ponto de montagem real atrás de flag
   (`dynbar.v2`) **ou** vão para `ui/archive/`. Não podem ficar mortos.
3. `DiagnosticsPanel.show()` ganha ponto de entrada pelo chip "Diagnóstico" da Central de
   Comando e pelo "i" do Quick Controls. O long-press de MENU proposto antes fica descartado
   (decisão A: MENU continua abrindo Ajustes nativos).

---

## 4. Mapa global de entrada (o que muda onde)

| Tecla / gesto | Hoje | Proposta | Risco |
|---|---|---|---|
| ▲▼◀▶ | foco | igual | — |
| OK | ação do alvo | igual | — |
| BACK | framework (Home: nada) | fecha superfície; na Home, nada | baixo |
| **MENU** | `launchSettings()` (~5880) | **igual — Ajustes nativos** (decisão do dono, 30/11) | — |
| MENU longo | nada (no código atual) | **descartado**: exigiria adiar os Ajustes para `ACTION_UP` | — |
| VOL ± | sistema + Dynamic Bar | igual | — |
| L1/R1 | VOL ± (gamepad) | igual | — |
| START/X | MENU | igual | — |
| SELECT/B | BACK | igual | — |
| 4 ombros | menu de jogo | igual | — |

**Decisão A — resolvida pelo dono (30/11):** MENU continua abrindo os **Ajustes nativos**.
Consequências assumidas:

- A Central de Comando fica com **uma única porta de entrada visível**: o status row (§4.1).
  Por isso o badge de não lido é **obrigatório**, não decorativo.
- O chip "Ajustes da TV" continua dentro da Central (atalho redundante e barato), mas a
  Central **não** substitui o MENU em nenhum fluxo.
- O long-press de MENU para o Diagnóstico (proposta anterior) fica **descartado**: exigiria
  mover os Ajustes para `ACTION_UP`, exatamente o que o dono pediu para não mudar. O painel
  abre pelo chip "Diagnóstico" da Central e pelo "i" do Quick Controls.
- Custo aceito: a Central é menos descoberta. Mitigação em duas camadas — badge no status row
  e "peek" opcional na Dynamic Bar quando um aviso novo chega (§5.1, "Peek opcional").

### 4.1 Entrada visual sem gastar pixel novo (agora a única)

A linha de status (Wi-Fi · áudio), hoje decorativa (`createStatusRow`, ~725), vira **alvo de
foco**: OK abre a Central de Comando; um ponto dourado de 6dp aparece quando há aviso não
lido. É a única adição visível na Home em todo o pacote — 6dp.

Com a decisão A (MENU intacto), este é o **único caminho de entrada visível**. Regras:

- `status_row` recebe id próprio e `contentDescription` ("Estado do sistema. Abre a Central").
- Sem aviso: OK ainda abre a Central (não pode virar alvo inerte).
- Badge é um `View` de 6dp `TOKEN_GOLD` com margem de 6dp, `focusable=false`; não desloca a
  linha (posicionado em `FrameLayout` interno, como o indicador do dock).
- A linha **não** ganha fundo próprio; foco = anel branco fino, igual à cápsula.

`status_row` entra na cadeia: `news_strip` ▼/▲ → `status_row` → `now_playing` → `weather_box`.
Sem mexer em ids existentes.

---

## 5. As superfícies

### 5.1 Central de Comando — P0

**Frase:** "Tudo o que aconteceu e tudo o que dá para fazer, em um lugar só."

**Problema que resolve:** falhas de hoje são `Toast` de 2 s que ninguém lê (SmartTube
ausente, clima offline, servidor parado). E não há hub: app drawer, diagnóstico, jogos,
galeria e timer não têm porta de entrada coerente.

**Geometria:** `880 × 520dp`, centrado (x 200..1080, y 100..620), raio 26dp, padding 28dp.

```
+--------------------------------------------------------------------+
| CENTRAL PHILCOOS                       21:14    HDMI 2 · Áudio 30% |
|                                                                    |
| AVISOS                                   ATALHOS                   |
| +--------------------------------+   +------------+ +------------+ |
| | ! Sem conexão Wi-Fi       há 2m|   |  Buscar    | |   Jogos    | |
| | > 3 músicas recebidas     há 5m|   +------------+ +------------+ |
| | · Manchete G1             há 9m|   |  Galeria   | |  Ajustes   | |
| |                                |   +------------+ +------------+ |
| |   (vazio: "Tudo em ordem")     |   | Diagnóstico| |  Standby   | |
| +--------------------------------+   +------------+ +------------+ |
|                                                                    |
| TIMER DE SONO    [30 min] [60 min] [90 min] [Cancelar · 42:10]      |
| Voltar fecha · OK abre · ▲▼◀▶ navega                               |
+--------------------------------------------------------------------+
```

**Conteúdo**

| Bloco | Dados | Origem |
|---|---|---|
| Cabeçalho | hora, fonte ativa, volume/mudo | `updateClock`, `PlayingSource`, `AudioManager` |
| Avisos | até 6 linhas (12 guardadas) | `NoticeStore` alimentado pelos pontos de falha já existentes |
| Atalhos | 6 chips | `SurfaceActions` |
| Timer | restante em `mm:ss` | `SleepTimer` |

**`NoticeStore`** (novo, `ui/notice/NoticeStore.java`)

```java
public final class NoticeStore {
    public enum Kind { INFO, WARN, ERROR, DONE }
    public static void post(Context c, Kind kind, String title, String detail);
    public static List<Notice> snapshot(Context c);   // <= 12, mais novo primeiro
    public static int unread(Context c);
    public static void markAllRead(Context c);
}
```

- Persistência em `SharedPreferences` (`philco_notices`), uma `String` com registros separados
  por `\u001E` e campos por `\u001F`. `detail` truncado em 80 caracteres. `apply()`.
- Sem imagem, sem stack trace, sem dado pessoal. `post()` é O(1) e seguro no main thread.
- Chamadas na Fase 1 (no máximo 6 pontos): SmartTube não encontrado, clima sem rede,
  transferência concluída, Central Remota iniciada/parada, Gaming encerrado, erro de app.

**Peek opcional (Fase 1.5, só se a Dynamic Bar v2 for montada):** quando um aviso `WARN`/
`ERROR` nasce com a Home em foco, a Dynamic Bar mostra o aviso por 6 s (`P1`, TTL próprio) e
`OK` abre a Central. Não entra no aceite da Fase 1 e **não** pode ser implementado sobre a
barra legada sem antes decidir §3.7 — caso contrário vira o terceiro modelo de notificação.

**Timer de sono** (novo, `ui/timer/SleepTimer.java`) — função inexistente hoje e de alto valor
numa TV de quarto:

```java
public final class SleepTimer {
    public static void set(Context c, long minutes);  // 0 cancela
    public static long remainingMs(Context c);
    public static boolean isActive(Context c);
    public static void cancel(Context c);
}
```

- Guarda `elapsedDeadline` (`SystemClock.elapsedRealtime`) **e** `wallDeadline`. Reboot
  invalida `elapsed`; o wall-clock decide se expirou.
- Ao vencer: se música tocando → adia como o standby por inatividade já faz; senão mostra
  contagem de 10 s no saver e chama `requestIdleRest()`.
- Reaproveita o `foregroundHandler` existente — **nenhum handler novo**.
- Estado visível no status row (`⏻ 42:10`) enquanto ativo.

**Navegação**

- Foco inicial: primeiro aviso não lido; se não houver, `cc_search`.
- Lista de avisos: ▲▼ com auto-limite; ▶ salta para o chip da mesma linha.
- Grade de chips: 3×2; bordas autoreferentes; ◀ volta para o último aviso.
- Timer: última linha; ▲/▼ conecta ao último chip; ◀▶ percorre 30/60/90/Cancelar.
- `BACK` fecha. Potenciais armadilhas: nenhum container focável.

**Custo:** ≤ 1,5 MB (≈ 40 TextViews + drawables cacheados por acento). Sem thread.

**Aceite**

| Critério | Medida |
|---|---|
| Abre em ≤ 250 ms | log com `SystemClock.elapsedRealtime` no `show()` e no primeiro frame |
| Foco nunca preso | 20 aberturas + 5 s em cada direção |
| Avisos persistem entre processos | matar o app, reabrir, aviso continua |
| Timer desliga no prazo | teste de 2 min com contagem visível |
| PSS delta ≤ 1,5 MB | `dumpsys meminfo` antes/depois, mesma tela |
| Zero timer em repouso | 10 min com a Central fechada e nenhum log do handler |

---

### 5.2 Busca universal — P1

**Frase:** "Achar um app, uma música ou um canal em três toques no controle."

**Problema:** 9 tiles no dock + dezenas de apps no drawer; o app Música tem busca com
`EditText` (IME), o que numa TV é lento e às vezes impossível. Nada busca apps.

**Geometria:** `1120 × 640dp` (x 80..1200, y 40..680).

```
+--------------------------------------------------------------------+
| BUSCAR                                         3 resultados        |
| +---------------------------+  +---------------------------------+ |
| | ▸ musica_                 |  | [APP] Música       Player local | |
| | A B C D E F G H           |  | [TRK] Música suave · Ana       | |
| | I J K L M N O P           |  | [APP] Music Player Sistema     | |
| | Q R S T U V W X           |  |                                 | |
| | Y Z 0 1 2 3 4 5           |  |                                 | |
| | 6 7 8 9 [espaço] [apagar] |  |                                 | |
| | [limpar]  [recentes: ...] |  |                                 | |
| +---------------------------+  +---------------------------------+ |
| ▲▼◀▶ navega · OK digita · ▶ do teclado entra nos resultados · Voltar |
+--------------------------------------------------------------------+
```

**Decisões de projeto**

- **Sem `EditText`.** Teclado próprio em grade 8×5 (37 teclas) = uma `TextView` por tecla,
  sem fundo próprio (drawable compartilhado por acento). Sem IME, sem `InputMethodManager`,
  sem `windowSoftInput` — uma fonte inteira de bugs de foco desaparece.
- **Sem acentos no teclado.** A consulta é normalizada (`Normalizer.NFD` + remoção de
  diacríticos + `toLowerCase(pt-BR)`), então "musica" encontra "Música".
- **Busca por prefixo e por palavra.** Casa se o termo é prefixo de qualquer palavra do
  rótulo. Limite de 24 resultados, seções Apps / Músicas / Canais (canais só se a fonte
  existir — §5.6).
- **Índice de apps** construído uma vez por processo, em thread curta, a partir de
  `PackageManager.getInstalledApplications`, com o mesmo filtro do drawer (esconde
  `com.google.android.youtube*`, rótulo = nome do pacote, duplicados). Cache estático;
  invalida em `ACTION_PACKAGE_ADDED/REMOVED` apenas se a superfície estiver aberta.
- **Histórico:** 5 últimos termos, em prefs, exibidos como chips não focáveis? **Focáveis**,
  como linha extra acima do teclado (▼ do "limpar" leva ao histórico).

**Contratos**

```java
public final class TextNormalizer { public static String of(String s); }
public final class KeypadGrid extends LinearLayout {       // reutilizado pelo Modo Jogos
    public interface Listener { void onKey(String key); void onErase(); void onClear(); }
    public KeypadGrid(Context c, String[] keys, int columns, Listener l);
    public void setQuery(String visible);
}
public final class SearchIndex {
    public static void buildAsync(Context c, Runnable done);
    public static List<Result> query(Context c, String normalized); // <= 24
}
public final class SearchSurface {
    public static Dialog show(Activity a, SurfaceHost host, SurfaceActions actions);
}
```

**Custo:** índice de apps ≤ 300 KB (≈ 60 rótulos + ícones reaproveitados do `PackageManager`,
não decodificados manualmente); teclado ≈ 300 KB; resultados ≤ 800 KB (ícones já vêm do PM).
Pico ≤ 2,5 MB. Thread só na indexação, nomeada, com flag de cancelamento.

**Riscos**

- Digitar letra por letra no D-pad é lento. Mitigação: resultado aparece a partir da 1ª letra;
  histórico e "recentes" no topo; sem teclado numérico separado.
- Ícones de app (`Drawable`) ocupam memória. **Não** converter para `Bitmap`; usar o
  `Drawable` direto no `ImageView` (como o drawer faz hoje).

**Aceite**

| Critério | Medida |
|---|---|
| "mus" acha Música e faixas | teste manual na TV |
| Nenhuma dependência de IME | `uiautomator dump` sem janela de IME; `dumpsys input_method` inalterado |
| Resultado em ≤ 150 ms após a 3ª tecla | log de `query()` |
| Prefixo + acento | harness: `TextNormalizer` com 20 casos |
| Nenhum app cru na lista | comparação com o drawer |

---

### 5.3 Modo Jogos — P1

**Frase:** "Saber se o Moonlight vai rodar bem antes de sair da Home."

**Problema:** `promptGamingHostIp()` (~4030) pede IP num `AlertDialog` sem teclado numérico,
sem memória do último host, e o teste TCP (`tcpTestGamingHost`) é chamado só depois. O
usuário digita no escuro e descobre o resultado num `Toast`.

**Geometria:** `860 × 520dp`.

```
+--------------------------------------------------------------+
| JOGOS · MOONLIGHT                                 21:14       |
|                                                              |
| HOST                                                         |
| +----------------------------+  +-------------------------+  |
| | 192.168.0.__    [192.168.0.50]                       |  |  |
| +----------------------------+  +-------------------------+  |
| [ digitar IP ]   [ testar conexão ]                          |
|                                                              |
| ● 12 ms · bom     3 amostras TCP 47989 · timeout 1,5 s       |
|                                                              |
| MÚSICA   "Faixa X" pausada em 1:23                            |
| [ Iniciar Moonlight ]        [ Retomar música ]              |
| O teste informa; não bloqueia. Se falhar, você decide.       |
+--------------------------------------------------------------+
```

**Conteúdo e comportamento**

- Hosts salvos (até 3) como chips; o último é pré-selecionado.
- "Digitar IP" abre o **mesmo** `KeypadGrid` com teclas `0-9 .` (4×4) — reuso direto.
- "Testar conexão": `LatencyProbe` novo, 3 amostras TCP 47989, timeout 1,5 s, em thread.
  Resultado classificado com os limiares do plano revisado (bom ≤ 20 ms, aceitável ≤ 50 ms,
  ruim acima; calibrar na TV antes de fixar).
- **`LatencyProbe` substitui** `tcpTestGamingHost` (extraído de `MainActivity`, uma via só).
  O diálogo legado permanece até a superfície estar `DEVICE_VALIDATED`.
- "Iniciar Moonlight" usa o caminho actual (`startGamingMode` → música pausada → intent
  explícita). "Retomar música" só aparece se havia música tocando.
- Nada de monitorar latência durante o jogo (fora de escopo — plano revisado).

**Contratos**

```java
public final class LatencyProbe {                 // sem Android View
    public interface Callback { void onResult(int[] ms, int failures); }
    public static void run(String host, int port, Callback cb);  // thread própria, 3x1.5s
}
public final class HostStore {                    // prefs, <= 3 hosts
    public static String last(Context c); public static void remember(Context c, String ip);
}
public final class GamesSurface {
    public static Dialog show(Activity a, SurfaceHost host, SurfaceActions actions);
}
```

**Custo:** ≤ 1 MB. Thread de 3 s no máximo, cancelada por flag ao fechar.
**Aceite:** teste com host real e com host inexistente; foco entre teclado numérico e
botões; resultado exibido mesmo se o intent do Moonlight falhar; 0 ANR.

---

### 5.4 Galeria & Recebidos — P2

**Frase:** "Suas fotos na TV, e o que o celular mandou."

**Problema:** o seletor de fotos (`showPhotoPicker`) lista `MediaStore` num diálogo simples;
vídeos e arquivos recebidos via `LocalMediaTransferServer` (que vive no app Música) não têm
superfície na Home.

**Geometria:** `1120 × 620dp`; trilho esquerdo 210dp + grade 4×2 de tiles 200×140dp.

```
+--------------------------------------------------------------------+
| GALERIA                                          24 fotos · 3 vídeos |
| +----------+  +--------+ +--------+ +--------+ +--------+           |
| | Música   |  | [foto] | | [foto] | | [foto] | | [foto] |           |
| | Fotos  ◀ |  +--------+ +--------+ +--------+ +--------+           |
| | Vídeos   |  +--------+ +--------+ +--------+ +--------+           |
| | Recebidos|  | [foto] | | [foto] | | [foto] | | [foto] |           |
| +----------+  +--------+ +--------+ +--------+ +--------+           |
| [ Usar como papel de parede ]   [ Abrir ]   [ Receber do celular ]  |
| ▲▼▶ navega · OK escolhe · Voltar fecha                              |
+--------------------------------------------------------------------+
```

**Decisões**

- **Reusa** `applyPhotoWallpaper()` e o caminho de `MediaStore` já existente; nada de
  biblioteca de imagem.
- Miniaturas: 160×90 `RGB_565`, decodificadas com `inSampleSize` calculado, em thread, com
  `android.util.LruCache<String, Bitmap>` de **12 entradas** (≈ 346 KB) e `recycle()` no
  fechamento. Uma foto aberta em 1280×720 `RGB_565` (1,84 MB) por vez, nunca duas.
- Vídeos: **somente listar** na Fase 1 da superfície. Abrir depende de player compatível
  (não provado) → fica desabilitado com legenda honesta "abrir vídeo: não suportado".
- "Receber do celular": **não duplica** o servidor. Abre o app Música na tela de
  transferência (caminho provado) e volta. A migração do servidor para a Home é trabalho
  separado e só com o `LocalMediaTransferServer` revisado.
- Nada de imagem de rede, nada de miniatura em `ARGB_8888`.

**Contratos**

```java
public final class ImageDecoder {   // extraído de decodeSampledPhoto, uma via só
    public static Bitmap sampled(ContentResolver cr, Uri uri, int w, int h, Bitmap.Config cfg);
}
public final class ThumbCache {     // LruCache<String,Bitmap>, 12, RGB_565
    public Bitmap getOrDecode(String uri, int w, int h); public void clear();
}
public final class GallerySurface { public static Dialog show(Activity a, SurfaceHost host, SurfaceActions actions); }
```

**Custo:** pico ≤ 3 MB, retornando a ≤ 300 KB depois do `clear()`.
**Aceite:** abrir com 0, 1 e 200 fotos; foto 12MP aplicada sem `OutOfMemoryError`; PSS volta
ao baseline após fechar; rolagem sem piscar (thumb em thread com placeholder).

---

### 5.5 Primeira execução & Ajuda do controle — P2

**Frase:** "TV nova (ou formatada) já sai com cidade, Wi-Fi conferido e o controle explicado."

**Problema:** hoje a primeira abertura depende de o usuário descobrir sozinho a cápsula
"Ajustes" → clima → cidade. E não existe nenhuma tela de ajuda: os remapes (A→OK, B→Voltar,
START→MENU, L1/R1→volume, 4 ombros→menu de jogo) estão só na documentação.

**Geometria:** `900 × 560dp`, 3 passos, indicador `● ○ ○`, botão "Pular" sempre visível.

```
+--------------------------------------------------------------+
|  ● ○ ○                                        [ Pular ]      |
|  Bem-vindo à sua TV Philco                                   |
|                                                              |
|  CIDADE DO CLIMA     Joinville, SC            [ Alterar ]    |
|  WI-FI               Conectado · 3/4 barras                  |
|                                                              |
|  CONTROLE                                                    |
|  ▲▼◀▶ mover   OK escolher   Voltar voltar   MENU ajustes     |
|  L1/R1 volume   START menu  4 ombros menu de jogo            |
|                                                              |
|                                    [ Voltar ]  [ Continuar ] |
+--------------------------------------------------------------+
```

**Regras**

- Abre uma única vez (`PREF_ONBOARDING_DONE`), **após** a Home estar desenhada, via
  `decor.post`, e nunca sobre o saver.
- `BACK` = Pular (não prende o usuário). Não pede permissão nova, não liga Wi-Fi, não faz
  rede: cidade usa o fluxo existente (`askForCity`), Wi-Fi só **lê** estado.
- Ajuda reaparece depois em Central de Comando → "Ajuda do controle" (mesma tela, passo 3).
- Sem imagem ilustrativa: só texto e glifos já existentes (`TvGlyphView`).

**Aceite:** instalação limpa → onboarding aparece 1×; reinstalação `install -r` → não
reaparece; "Pular" não deixa estado preso; foco inicial no "Continuar"; 0 FATAL.

---

### 5.6 Guia de canais (EPG) — P3, **bloqueado por evidência**

**Frase:** "O que está passando agora e a seguir."

**Estado real:** **não existe fonte de dados provada.** `TvTuningProfile` só lê imagem/som;
`TvTuningReceiver` faz shell de tuning; não há lista de canais nem grade no app. `TSB_Tv.apk`
existe no aparelho, mas não há evidência de que exponha a grade para outro app (provedor,
`TvManager` ou DB acessível).

**Portão obrigatório (Fase 3.0, só pesquisa, sem UI):**

1. `adb shell service list | grep -i -E "tv|tsb"` e `dumpsys tv` — existe serviço com lista?
2. `adb shell ls /data/data/com.tsb.tv/databases` (root já disponível) — há DB de canais?
3. Tentar via reflection, **em uma classe de diagnóstico**, métodos plausíveis
   (`getChannelList`, `getProgramList`, `getCurrentProgram`) capturando toda exceção.
4. Se nada responder: **encerrar a superfície** e registrar `BLOCKED — sem fonte`. Não
   inventar nomes de programa, não raspar tela do TSB_Tv, não usar API de terceiros.

**Se o portão passar**, a superfície é `1120 × 620dp`: trilho de canais 170dp + linha do
tempo de 3 h com células de 30 min, 5 linhas visíveis, linha "agora" de 2dp, e estado
degradado explícito quando a grade não existir:

```
+-----------------------------------------------------------+
| GUIA DE CANAIS                          21:14  ·  grade —  |
| 2  TV Cultura  |  [ Jornal ]  |  [ Série ]  |  [ Filme ]  |
| 5  Globo       |  [ Novela ]  |  ...                      |
| Sem grade para este canal — o firmware não expõe horários. |
| OK assiste · Voltar fecha                                  |
+-----------------------------------------------------------+
```

**Aceite:** cada célula tem origem rastreável (log da consulta); sem dado → texto honesto;
memória ≤ 1,5 MB; nenhuma busca de rede.

---

## 6. Orçamento de memória e desempenho

### 6.1 Baseline medido (não estimado)

| Data | Cenário | PSS do launcher | Fonte |
|---|---|---|---|
| 21/11 | Home em repouso | 20.712 kB | `AI_TEST_RESULTS.md` |
| 26-28/11 | uso/capturas | 28.706 kB | idem |
| 29/11 | Home após polish | 41.060 kB | idem |
| 29/11 | saver aberto | 25.781 kB | idem |
| 21/11 | sistema | 456.492 kB total, 219.019 kB livres | idem |

A variação 20→41 MB mostra que **comparar PSS exige o mesmo cenário**. Nenhuma afirmação de
"leve" vale sem antes/depois na mesma tela e no mesmo momento.

### 6.2 Budget do pacote

| Item | Em repouso | Aberto | Liberação |
|---|---|---|---|
| `SurfaceHost` + tokens | ~0 (referências) | ~0 | — |
| `NoticeStore` | ≤ 20 KB (strings) | ≤ 40 KB | prefs, sem bitmap |
| Central de Comando | 0 | ≤ 1,5 MB | dismiss |
| Busca | 0 (+ índice ≤ 300 KB por processo) | ≤ 2,5 MB | dismiss; índice fica (barato) |
| Modo Jogos | 0 | ≤ 1 MB | thread cancelada |
| Galeria | 0 | ≤ 3 MB | `ThumbCache.clear()` + `recycle()` |
| Onboarding | 0 | ≤ 800 KB | dismiss |
| **Total em repouso** | **≤ 350 KB** | — | — |
| **Pico simultâneo** | — | **≤ 3 MB** (uma superfície por vez) | — |

### 6.3 Regras de medição (para não repetir "achei que estava leve")

- Antes/depois com `adb shell dumpsys meminfo com.philco.ultra777.home`, mesma tela, 3
  leituras, mediana.
- Repouso: 10 min com a superfície fechada; nenhum log de handler ativo.
- Scroll (busca/galeria): `adb shell dumpsys gfxinfo com.philco.ultra777.home reset` +
  interação + `dumpsys gfxinfo`; registrar número de frames e jank, não "parece fluido".
- Pico: abrir/fechar 20× e conferir que o PSS **retorna** ao valor inicial (± 1 MB).

---

## 7. Fases de implementação

| Fase | Entrega | Arquivos novos | Arquivos tocados | Esforço | Evidência mínima |
|---|---|---|---|---|---|
| **0** | **Parcialmente feita em 30/11 (D-PAD-FIX-01):** roteamento do D-pad e registro de 8 diálogos; **restam** `SurfaceHost`, `SurfaceChrome`, `PhilcoTokens` e a decisão do código morto | `ui/SurfaceHost.java`, `ui/SurfaceChrome.java`, `ui/PhilcoTokens.java` | `MainActivity.java` | S | BUILD passou; falta regressão de foco no device + 0 FATAL |
| **1** | Central de Comando + `NoticeStore` + `SleepTimer` + status row focável com badge | `ui/notice/NoticeStore.java`, `ui/notice/CommandCenterSurface.java`, `ui/timer/SleepTimer.java` | `MainActivity.java` | M | abrir/fechar 20×, aviso persistido, timer de 2 min, PSS delta |
| **2** | Busca universal + teclado + normalizador + histórico | `ui/search/*`, `ui/input/KeypadGrid.java`, `ui/search/TextNormalizer.java` | `MainActivity.java` | L | harness do normalizador (20 casos), busca na TV, sem IME |
| **3** | Modo Jogos + `LatencyProbe` extraído | `ui/games/*` | `MainActivity.java` | M | host real + host inexistente, 0 ANR |
| **4** | Galeria & Recebidos + `ImageDecoder` extraído + `ThumbCache` | `ui/gallery/*` | `MainActivity.java` | L | 0/1/200 fotos, 12MP sem OOM, PSS de volta |
| **5** | Onboarding & Ajuda | `ui/onboarding/*` | `MainActivity.java` | S | instalação limpa 1×, pular, reinstalação |
| **6** | Portão do Guia de canais (pesquisa) e, se aprovado, a superfície | `ui/guide/*` (só após portão) | — | L | log da fonte para cada célula |

**Sequenciamento obrigatório:** todas as fases tocam `MainActivity.java`, que é o arquivo mais
quente do repositório (hoje com outra sessão editando). **Nunca em paralelo.** Fase 0 antes de
qualquer tela. Cada fase termina com `tools/dev/build.sh` + smoke test do plano revisado
(Home abre, Música toca, volume/mute, Standby entra/sai, 30 min sem falha) antes da seguinte.

**Backups:** `cp MainActivity.java MainActivity.java.bak-<tag>-<AAAAMMDD>` antes de cada fase.
Nenhum `reset`, `clean`, `commit` ou `push` sem autorização explícita.

### 7.1 Estado real da Fase 0 em 30/11 (D-PAD-FIX-01)

O dono pediu "conserte o controle remoto"; a correção foi feita **sem** criar o `SurfaceHost`:

- `showModalDialog(final Dialog)` agora aceita `AlertDialog` e `Dialog`; 8 diálogos passaram a
  registrar-se como `activeModalDialog` (Central Remota, seletor de foto, prompt/lançamento do
  Moonlight, "retomar música?", energia ×2, menu de jogo), com limpeza no `onDismiss`.
- `pickDpadWindow()` substituiu a cadeia fixa: escolhe a janela **com foco**; sem foco em
  nenhuma, usa a última registrada e por fim a Home.
- `dialogContent()` + `firstFocusable()` semeiam o foco no primeiro alvo visível do diálogo
  quando `getCurrentFocus() == null` — antes só existia semente na Home/app drawer.
- Ações de energia fecham o Quick Controls antes de abrir o menu/confirmação.
- MENU continua em `launchSettings()` (decisão do dono). Nenhuma tecla foi remapeada.

Evidência: `BUILD SUCCESSFUL` (30/11 03:56), APK versionCode 7778, SHA-256
`4AC9DEFF9A18C857A867107AA3D9539017A10099B57DCCDA8B1910956356B9B9`, backup
`MainActivity.java.bak-dpad-20261130-0355`. **`adb devices` vazio: nada foi validado na TV.**
Isto é um conserto pontual dentro da Fase 0, não a conclusão dela.

**Ordem de valor:** 0 → 1 → 2 → 3 → 4 → 5 → 6. Se for preciso cortar: 4, 5 e 6 saem sem
prejudicar o produto; 1 e 2 são o que o usuário sente.

---

## 8. Riscos e decisões abertas

| Risco | Impacto | Mitigação |
|---|---|---|
| Central com porta de entrada única e discreta | médio — descoberta baixa | badge obrigatório, OK sempre abre, peek opcional; medir em teste com o dono |
| Long-press de MENU descartado deixa o Diagnóstico mais escondido | baixo | chip na Central + "i" no Quick Controls; ambos alcançáveis por D-pad |
| D-pad sintético não roteado para a janela nova | alto — controle mudo na tela | `SurfaceHost.currentWindow()` único + teste de 5 s em cada direção |
| Foco perdido ao esconder pai com filho focado | alto — UI inerte | regra "mover foco antes de GONE"; semente `tile_smarttube` |
| Concorrência de agentes no mesmo `MainActivity` | alto — conflito/perda | fases estritamente sequenciais; `git status` antes de cada edição |
| Bitmap da galeria estourar 512 MB | alto | 12 thumbs, `RGB_565`, 1 preview, `recycle()` |
| Teclado D-pad lento para o usuário | médio — abandono da busca | resultado na 1ª letra, recentes, sem acentos |
| EPG sem fonte | alto — feature inventada | portão da Fase 6; sem fonte, não existe |
| `Dialogs` + `FLAG_FULLSCREEN` do tema | médio — barra/insets | `applyWindow` centralizado, margem segura 48dp |
| Duas Dynamic Bars virando três modelos | médio — inconsistência | `DynamicBarEvent/Arbitrator` como modelo único (§3.7) |

**Decisões abertas**

- **A. MENU:** **resolvida em 30/11** — continua abrindo os Ajustes nativos. Nenhuma alteração
  de tecla neste pacote; a Central entra pelo status row.
- **B. Dynamic Bar v2:** montar atrás de flag ou arquivar? (proposta: montar na Fase 0 só se
  o harness continuar 32/32)
- **C. EPG:** vale o esforço de investigar a fonte (Fase 6) agora, ou fica para depois da
  Fase 1/2?

---

## 9. Fora de escopo / o que **não** construir

- **Um "Hub de Ajustes" novo.** Quick Controls já é o hub (TV, Imagem, Som, Status, Remota,
  Entrada, Energia). Duplicar cria duas verdades e dois caminhos para o Realtek.
- **Servidor de transferência novo/paralelo.** Já existe em `MusicActivity`.
- **Grade de programação inventada.** Sem fonte provada, sem célula.
- **Busca na web / YouTube.** Sem chave, sem rede em background, sem custo previsível.
- **Voz.** Não há reconhecimento offline no firmware; microfone do controle não provado.
- **Notificações do sistema Android.** API 19 sem `NotificationListenerService` acessível.
- **Blur, blur dinâmico, sombra animada, `RenderScript`.** Custo por frame proibido.
- **RecyclerView, ViewPager, ConstraintLayout.** Dependência nova sem justificativa.
- **Tilt 3D nas telas novas.** A árvore suja acabou de remover o tilt (03:40).
- **Firmware, partição, `/system`, `fastboot`, recovery.** Fora do escopo, sempre.

---

## 10. Próximo passo exato

**Dono sugerido:** Codex (implementação Java/Android) na Fase 0, com revisão estática
independente antes da Fase 1.

**Ação exata (atualizada em 30/11):** o trecho de roteamento e registro já foi feito (§7.1)
e compilado, mas **não** foi testado na TV. Antes de criar novas classes: (1) com a TV livre,
instalar o APK e validar o D-pad nos 8 diálogos; (2) só então criar `ui/PhilcoTokens.java`,
`ui/SurfaceHost.java` e `ui/SurfaceChrome.java` e substituir `pickDpadWindow()` por
`surfaceHost.currentWindow()`; (3) backup de `MainActivity.java` antes; (4) build; (5) sem
`install` até nova liberação da TV. Só depois abrir a Fase 1.

**Nota de ambiente:** `tools/dev/build.sh` falha neste Windows; o build válido é o Gradle
direto com `.toolchain/gradle-8.9/bin/gradle.bat assembleRelease --offline` e as variáveis
`JAVA_HOME`/`ANDROID_SDK_ROOT`/`GRADLE_USER_HOME` apontando para `.toolchain/`.

**Não fazer nesta etapa:** nenhuma superfície visível, nenhuma mudança de cor, nenhum
commit.
