## D-AURORA-HUB-01 — TV Hub do Ambiente com dados reais e sem mocks; OK nos sliders = nudge (06/12 2026)
- **Contexto:** condição 2 do dono (zero mocks) para o porte do `aurora.html`; o TV Hub precisava de entradas de TV, volume, brilho e Central Remota sem inventar estado.
- **Opções:** A) renderizar entradas/estados fixos ("Neon Horizon", "AO VIVO") como no esboço HTML; B) ler tudo de `TvInputController`/`WifiManager`/`RemoteCommandService` e mostrar estado honesto quando o firmware não informa.
- **Escolha:** B — cards usam `TvInputController.NAMES`, badge "Ativa" só quando `readActiveIndex() >= 0`, senão "—" + aviso "Firmware não informou a entrada ativa"; USB mostra "via app de mídia" (o firmware não tem ID de fonte USB); remota reflete `RemoteCommandService.isActive()`.
- **Custo/consequência:** `host.activeInput()` é consultado a cada draw do overlay (binder leve via `Settings.System` + reflexão só no fallback) — aceitável porque o overlay só redesenha em evento de tecla; mesmo padrão de `host.volumePercent()` no Painel rápido.
- **Semântica de OK:** volume/brilho = nudge (+1 passo / +0.1), igual ao Painel rápido; OK na remota alterna o serviço; OK em entrada chama `TvInputController.switchTo` (real, com fallback ao seletor OEM).
- **Contrato preservado:** `HomeSurface.setActiveInput`/`refreshDate` re-adicionados (change-guarded) porque código do AGY os chama; `refreshDate` delega a `refreshClock` (relógio e data atualizam juntos no TIME_TICK).
- **Reversível?** sim — nada commitado; base `bda8b7c`.
- **Fonte:** ordem do dono 06/12 (aurora.html com 4 condições); esboço `prototypes/home-esboco-aurora/aurora.html`.

## PHILCOOS-AERIAL-01 — port Qwen integrado ao módulo oficial, não em projeto autônomo (06/12 2026)
- **Contexto:** o dono pediu para continuar/melhorar o redesign da Home; o port Java do Qwen estava solto em Downloads (`com.philcoos.ultra777.home`) e não compunha com o módulo ativo `com.philco.dynbar`.
- **Opções:** A) criar projeto Gradle autônomo em `redesign home`; B) integrar as partes úteis ao `source/philco-ultra-home` (HEAD `bda8b7c`), preservando o WIP.
- **Escolha:** B, porque o módulo oficial já tem Dynamic Bar, mídia/controles remotos, IME, repouso e catálogo; um projeto paralelo duplicaria tudo e não seria a Home da TV. O HTML fica como referência visual.
- **Custo/consequência:** `AerialWallpapers` (5 papéis 640×360 RGB_565, scrims baked) substitui o `makeWall` do `HomeSurface`; `drawBackdrop` cai para 1 passada; `pendingRecycle` evita reciclar bitmap no draw; receivers de tempo/conectividade/pacotes e `PerformanceMode` entram no ciclo existente.
- **Reversível?** sim — WIP não commitado; HEAD `bda8b7c` recupera o estado anterior.
- **Fonte:** relatório do agente executor + validação AGY em 06/12 11:01–11:03 (build 33 testes, APK `ABA2…EF627`, 0 FATAL/ANR, vision TV→HDMI 1).

---
## DYNBAR-MISSION-02 — Preferências leves, repouso nativo, catálogo sem MATCH_DEFAULT_ONLY e apps oficiais (06/12 2026)
- **Contexto:** Home API 19/512 MB já sem mocks; faltavam controles do dono, proteção de tela, acesso ao diagnóstico e apps de mídia/arquivos.
- **Decisões:**
  1. **Preferências em `SharedPreferences`:** `volume_step` (1–3), `reduce_motion`, `idle_minutes` (0/5/10/15). A barra aceita `setReduceMotion` com override explícito; não foi criado banco, DI ou dependência.
  2. **Repouso:** `IdleView` Canvas puro, com Paints/Typefaces/Shader de campo e nenhuma alocação no `onDraw`; o timer vive no `Handler` da Activity, não na View. 5 min por padrão e qualquer tecla restaura Home/barra.
  3. **Diagnóstico:** reaproveita `DiagnosticsPanel.show(Activity)` já existente; entrada pelo Painel Rápido, sem duplicar coleta nem rodar em background periódico.
  4. **Catálogo:** `queryIntentActivities(..., 0)` porque `MATCH_DEFAULT_ONLY` excluía Kodi/VLC/TC (declaram `CATEGORY_LAUNCHER` sem `CATEGORY_DEFAULT`). A lista continua limitada por `CATEGORY_LAUNCHER`/`LEANBACK_LAUNCHER` e deduplicada por pacote.
  5. **Apps leves:** somente APKs oficiais (Kodi mirror oficial; VLC VideoLAN com `.sha256`; TC no repositório F-Droid oficial do autor). Conferir SHA-256, `apksigner`, `minSdk`, ABI e PSS antes/depois; sem GMS, root ou escrita em `/system`.
  6. **Fixados:** preservar a seleção original e acrescentar Kodi/VLC; Total Commander fica em “Ver todos”. Gravar `pins` + `pins_order` com classes completas, porque `AppEntry.key` usa `pkg/classe` absoluta.
- **Motivo:** manter API 19, baixo custo e comportamento previsível; o catálogo antigo escondia launchers válidos e a seleção automática fixava apps de sistema pouco úteis.
- **Arquivos:** `HomeActivity.java`, `DynamicBarView.java`, `ui/Overlays.java`, `ui/AppCatalog.java`, `ui/IdleView.java` (novo), docs.
- **Riscos:** `screencap` KitKat não captura a superfície nativa do Kodi; VLC `targetSdk 36` abriu em API 19, mas DRM/vídeo não foi testado; Total Commander 3.62d depende de aceite de privacidade; 61,9 MB + 48,0 MB reduziram `/data` livre de 2,3 GB para 1,9 GB.

---
## DYNBAR-MISSION-01 — fonte Realtek por reflexão, remoto opt-in e remoção de mocks (06/12 2026)
- **Contexto:** Home `com.philco.dynbar` em API 19/512 MB; barra ainda tinha defaults fictícios (`Neon Horizon`, `férias_2026.zip`, `Pixel 8`, `120 Hz · VRR`, clima/notícias fixos) e a Central Remota subia HTTP 8766 em todo `onCreate`.
- **Decisões:**
  1. **Entrada Realtek:** `TvInputController` usa `getSystemService("tv")` + `setSource(Integer)` por reflexão (TV=27, HDMI1=18, HDMI2=17, AV=5), persiste `PlayingSource`, emite `com.realtek.TVSignalAlarm.SourceChange` e abre `com.tsb.tv/.Tv_strategy`; falha cai em `com.hikeen.xymenu/.SourceMenu`. O retorno booleano de `setSource` é ignorado como confirmação; vale `PlayingSource`/`getCurLiveSource`.
  2. **Central Remota opt-in:** removido `startService(RemoteCommandService)` do `onCreate`; usuário liga/desliga pelo chip `Central Remota` ou Painel Rápido. A barra lê `isActive/getPin/getAddress` reais.
  3. **Sem mocks:** `DynamicBarModel` usa `Nenhuma música` quando não há fila real; clima/notícias/jogo/transferência não têm provedor real e saíram dos atalhos de teclado do produto (continuam no núcleo/Demo para evolução). `applyInfo` atualiza sem fade para Wi-Fi/PIN não piscarem.
  4. **Ordem de fixados:** `pins_order` em `String` mantém a ordem, porque `StringSet` não garante ordem no Android.
  5. **UI:** anel da entrada ativa na Home, chip Central Remota e estado ativa/desligada no Painel Rápido; sem novos bitmaps/blur ou alocação em `onDraw`.
- **Arquivos:** `TvInputController.java` (novo), `DynamicBarModel.java`, `DynamicBarView.java`, `HomeActivity.java`, `Actions.java`, `AppCatalog.java`, `HomeSurface.java`, `Overlays.java`, `DynamicBarModelTest.java` (novo).
- **Riscos:** `setSource` pode retornar `false` mesmo aplicando a fonte (firmware); reboot/transferência LAN não revalidados; modos sem provedor real não devem ser anunciados como prontos; legado de sistema segue instalado e desabilitado (`enabled=2`).

---
## PHILCOOS-HYDROGEN-01 — keystore único de debug + banner/leanback + remoção do label de data independente (06/12 2026)
- **Contexto:** TV Android 4.4.2/API 19, Home `com.philco.dynbar` ativa. HYDROGEN-01 (Tasks 1–5 + lintfix) precisava de assinatura reprodutível, manifesto de launcher válido e remoção do texto de data que aparecia fora da pílula central-direita. Base `824ad95097ee099153f2ddf48620a69857857d6b`, branch `pad/rev13-close-gaps`; árvore suja preservada, sem commit, sem código.
- **Decisao:** (1) **keystore único** `.toolchain/philco-dynbar-debug.keystore` (cópia de `tmp/android-home/debug.keystore`, SHA-256 `file0A018E25…C7EC`, cert `C7:74` = `c77410bd…0705a`) e `build.gradle` debug `v1=true`/`v2=false`; (2) `tmp/build-install.sh` e `.tmp-adb/init-ime-sign.gradle` canonizados (backups `.bak-HYDROGEN-01-20261206-000628`); (3) manifest `leanback required=false` + `LEANBACK_LAUNCHER` + `android:banner=@drawable/tv_banner`; (4) novo `res/drawable/tv_banner.xml` (261 B) cópia exata do legacy (SHA-256 `06AF3629…8425638`); (5) `HomeSurface` removeu **somente** o canto direito, mantendo `wallCache[5]` lazy 2.304.000 B/recycle; (6) `source/philco-home/` congelado sem diff.
- **Motivo:** assinatura v1 é o único esquema que o API 19 valida; `banner`/`LEANBACK_LAUNCHER` são exigidos para o launcher aparecer na tela inicial Android TV; o `UnusedAttribute` do `banner` (API 21) é benigno em minSdk 19 (só metadata, ignorado em runtime). O rótulo de data independente no canto superior direito era redundante — a data já vive na pílula da Dynamic Bar; removê-lo limpa a UI sem perder informação. `vision` confirmou canto superior direito vazio e data única contida na pílula.
- **Arquivos:** `docs/AI_HANDOFF.md`, `docs/AI_DECISIONS.md`, `docs/AI_TEST_RESULTS.md`, `docs/CURRENT_STATE.md`, `docs/RESPOSTAS_AGENTES.md`; `source/philco-ultra-home/app/src/main/res/drawable/tv_banner.xml` (261 B); `source/philco-ultra-home/app/build.gradle` (debug signing). Evidencias: `output/logs/hydrogen-01-build-install-final-20261206-003446.log`, `output/logs/hydrogen-01-baseline-20261205-234534.log`, `output/captures/hydrogen-01/{home-compact,bar-clock-expanded}.png`.
- **Riscos/mitigacao:** (a) `banner` `UnusedAttribute` (API 21) ignorado em API 19 — benigno, registrado; (b) keystore de debug é **público**, não serve para release (release usa `.toolchain/philco-release.jks`); (c) HOME revertido por `pm disable-user` — reversível por `pm enable-user`; (d) GMS/Netflix não reabertos; (e) incerteza do `vision` é apenas histórico/componente, **não** geometria.

---

## PHILCOOS-CLEANUP-01 — remover 2 apps lixo com backup verificado; concorrência externa registrada, não presumida (05/12 2026)
- **Contexto:** TV Android 4.4.2/API 19, `/data` 2,2G livres, Home dynbar. Dois pacotes sem uso: `com.google.android.youtube` (stub 1.0, 10.322 B, UID de sistema) e `com.android.vending` (33.1.16-19, 27.613.741 B, nao funcional, 49 grants). Base `cee37f14`; HEAD final `74beda78` (commits externos de outros agentes; nenhum nosso).
- **Decisao:** remover **apenas** esses 2 alvos, com **backup previo obrigatorio** em `output/backup/apps-cleanup-20261205-230313/` e conferencia de SHA-256 local == device; sem `su`/root, sem escrita em `/system`/`/vendor`, sem abrir apps, sem outros alvos. Remocao/reinstalacao externa do dynbar observada no log e **registrada como concorrente**, nao atribuida aos nossos comandos.
- **Motivo:** o stub YouTube e lixo de fabrica com UID de sistema; a Play Store nao funciona (sem GMS/GSF, `AuthenticatorException`) e carrega 49 grants privilegiados. Backup com hash verificado permite reverter por reinstalacao manual. Escopo conservador evita remover apps que o dono usa (YouTube TV, Netflix, SmartTube, VLC/Limelight).
- **Arquivos:** `docs/AI_HANDOFF.md`, `docs/AI_DECISIONS.md`, `docs/AI_TEST_RESULTS.md`, `docs/RESPOSTAS_AGENTES.md`. Evidencias: `output/logs/apps-cleanup-20261205-230313.log` (UTF-16LE, 932 linhas), `output/backup/apps-cleanup-20261205-230313/{com.google.android.youtube.apk,com.android.vending.apk}`. Nenhum codigo alterado.
- **Riscos/mitigacao:** (a) restauracao so por `adb install` manual dos backups — documentado; (b) assinaturas antigas inseguras — **nao recomendar restaurar**; (c) arvore/device sob edicao concorrente (dynbar removido e reinstalado por outro agente) — revalidar `pm path`/foco antes de agir; (d) nenhum outro app lixo removido — decisao do dono para etapa 2, sem presumir; (e) `Couldn't delete native library directory` no log e esperado, sem impacto.

---

## PHILCOOS-APPS-01 — Play Store so em user-space e agora DISABLED_USER; sem GMS/GSF; Netflix bloqueado por Widevine, nao por minSdk (05/12 2026)
- **Contexto:** TV Android 4.4.2/API 19/armeabi-v7a, RAM 456492 kB, sem GMS/GSF/Vending e sem Widevine. Tentativa de instalar app oficial de loja e reavaliar Netflix e apps de terceiros sem tocar no firmware. Base da tarefa `db204a54`; HEAD final `72215ad4` (commit externo de outro agente, nao desta tarefa).
- **Decisao:** (1) instalar a Play Store oficial **somente em user-space** (33.1.16-19, minSdk 19, SHA-256 `46754259...d7501e17`), sem GMS/GSF, sem `su`/root explicito, sem escrita em `/system` ou `/vendor`; (2) apos a auditoria do reviewer confirmada pelo tester, **mitigar com `pm disable-user --user 0 com.android.vending`** (`disabled-user`, `enabled=3`, reversivel por `pm enable`), mantendo o APK instalado e integro; (3) **nao instalar GMS/GSF** — decisao final, sem opcao de teste futuro; (4) manter o Netflix instalado (4.8.4 build 9676) apenas como diagnostico, sem tentar APK alternativo como correcao; (5) **nao** habilitar Aptoide TV 2.2.6 como solucao automatica; (6) caminho real para streaming protegido = dongle/box certificado em HDMI; (7) **nao** remover o stub `com.google.android.youtube` (10.322 B, UID de sistema) — exige aprovacao do dono e esta fora do escopo.
- **Motivo:** a loja nao cria janela (`ViewRootImpl 0`), fica com `Accounts 0` e `Finsky AuthenticatorException: bind failure` — o fluxo de conta depende de GMS/GSF, ausentes. O Netflix 4.8.4 instalado declara **minSdk 19 / targetSdk 24** (aapt), logo o bloqueio nao e a versao do Android; o bloqueio medido e a ausencia de Widevine (`/system/lib/drm` so `libfwdlockengine.so`, `/vendor/lib/mediadrm` inexistente, busca por `*widevine*`/`*wvdrm*`/`libwv*` vazia). APK Netflix 4.16.1 build200147 existe para API 19 mas **nao foi instalado/testado** e nao fornece DRM. GMS completo em 456 MB arrisca a Home e o player. O vending **nao e inerte**: 49 `grantedPermissions` (medidos pelo reviewer e confirmados pelo tester), incluindo `INSTALL_PACKAGES`, `DELETE_PACKAGES`, `REBOOT`, `FORCE_STOP_PACKAGES`, `WRITE_SECURE_SETTINGS`, `CHANGE_COMPONENT_ENABLED_STATE`, `MANAGE_USERS`, `PACKAGE_VERIFICATION_AGENT` — por isso `disable-user` (reversivel, preserva o APK e a evidencia) em vez de "deixar parado".
- **Arquivos:** `docs/AI_HANDOFF.md`, `docs/AI_DECISIONS.md`, `docs/AI_TEST_RESULTS.md`, `docs/RESPOSTAS_AGENTES.md`. Evidencias: `output/logs/apps-01-baseline-20261205-2159.log`, `output/logs/apps-01-playstore-20261205-2207.log`, `output/logs/apps-01-playstore-disable-20261205-2238.log`, `output/logs/apps-01-playstore-ui{,-final}.xml`, `output/captures/apps-01-playstore-20261205-2209.png`, `...-2213.png`, `output/captures/netflix_diag.png`. Nenhum codigo alterado; branch `pad/rev13-close-gaps`, base `db204a54`, HEAD final `72215ad4` (externo).
- **Riscos/mitigacao:** (a) **49 grants de sistema** no vending (`INSTALL_PACKAGES`, `DELETE_PACKAGES`, `REBOOT`, `FORCE_STOP_PACKAGES`, `WRITE_SECURE_SETTINGS`, `CHANGE_COMPONENT_ENABLED_STATE`, `MANAGE_USERS`) — mitigado por `disabled-user`, nao eliminado: APK e grants seguem em `/data/app`; (b) GMS/GSF em 456 MB e `/data` 2,2G — **nao instalar**; (c) `adb root`/`/system` `rw` sao pre-existentes e nao foram usados nem alterados nesta tarefa; (d) Widevine: escrever em `/vendor`/`/system` seria tecnicamente possivel pelo root ja existente, mas nao resolve CDM/keybox/provisioning/certificacao — nao recomendado; (e) Aptoide de fabrica desabilitado tem telemetria documentada — nao habilitar; (f) Firefox 68.11 e EOL/touch — nao usar para banco/senhas; (g) VLC 3.7.2 e Total Commander 3.62 tem D-pad nao validado; (h) corrigenda: entradas de 2026-12-01 que diziam "Netflix exige Android 5/minSdk>19" estao erradas por medicao — mantidas como historico, corrigidas nesta entrada; (i) stub `com.google.android.youtube` (10.322 B, UID de sistema) permanece instalado por exigir aprovacao do dono.

---

## 2026-12-05 — Time de agentes vive no OpenCode (plugin Claude Code removido)
**Contexto:** o time estava duplicado: a definicao viva em `opencode.json` + `prompts/` (OpenCode) e um plugin Claude Code em `plugins/philcoos-team` — que o dono nao usa (nao tem Claude Code).
**Decisao:** a fonte unica e o OpenCode: agentes em `opencode.json` + `prompts/`, skills em `~/.config/opencode/skills`, comandos em `~/.config/opencode/commands`. O plugin Claude Code (`plugins/`, `.claude-plugin/`) foi removido do working tree e do indice (recuperavel no commit `76b7eee`).
**Motivo:** manter dois artefatos para um harness inexistente so gera drift e ambiguidade.
**Custo/consequencia:** o conteudo exclusivo do plugin (agente `simplifier` e 8 comandos) foi portado para o OpenCode; nada se perdeu.
**Reversivel?** sim — `git checkout 76b7eee -- plugins .claude-plugin`.
**Fonte:** pedido do dono (2026-12-05) + analise do architect/reviewer.

---

## 2026-12-04 — CLOSE-GAPS-13: monitor unico na race do player (vs HandlerThread)
**Decisao:** aplicar a correcao da RACE CRITICA do `MusicPlaybackService` com **monitor unico** (`private final Object lock`), nao com `HandlerThread` isolado.
**Motivo:** o `HandlerThread` exigiria transformar getters em post+wait e mudaria em qual thread os callbacks rodam — arriscado sem device. O monitor unico preserva a semantica sincrona atual (baixo risco de regressao) e so adiciona exclusao mutua; monitores Java sao reentrantes, entao chamadas aninhadas (`onAudioFocusChange`->`pause`) nao travam. Regra: nada de I/O dentro do lock (`publish()`/prefs/`abandonAudioFocus` rodam depois).
**Estado:** APLICADO (`e18c772`) + COMPILADO + 126 testes JVM verdes, mas **DEVICE-PENDENTE** — depende dos 7 itens de `docs/PLAYER_RACE_FIX.md` na TV (PH42F10DSGWAVA) com 0 ANR/FATAL.
**Rejeitado:** `HandlerThread` (muda semantica de thread dos callbacks, arriscado sem validacao em device).

---

## 2026-12-04 — CLOSE-GAPS-13: extracoes stateful (News/Volume cores) por delegacao, validacao em device pendente
**Decisao:** extrair os nucleos stateful de noticias e volume da `MainActivity` para classes puras/testaveis — `NewsController` (estado/navegacao das manchetes, `093dcb7`), `NewsNavigator` (`42daa13`/`7930015`) e `VolumeMath` (percent/indice/step, `d234f68`) — feitas **por delegacao** (subagentes), com sujeito a revisao.
**Motivo:** reduzir a `MainActivity` (6555 -> ~6130 linhas) e criar rede de protecao JVM (126 testes, 0 falhas) sem alterar comportamento visivel. As suites sao JVM puras, validam a logica isolada, mas nao substituem a prova integrada na Home.
**Estado:** APLICADO + COMPILADO + OFFLINE_VALIDATED (testes JVM), mas **DEVICE-PENDENTE** — o comportamento integrado (ciclo de noticias, ajuste de volume na barra) carece de teste na TV.
**Rejeitado:** deixar os nucleos na `MainActivity` (monolito) e extrair sem testes (sem rede de regressao).

---

## 2026-12-03 — D1: Forma da barra é HÍBRIDO (decidido pelo usuário)
**Decisão:** pílula de 396 px sempre visível + as 6 zonas atuais (volume, Wi-Fi, sistema, clima, relógio) como cards dentro da folha expandida.
**Motivo:** a barra de produção tem 1176 px (MATCH_PARENT − dp(56) − dp(48)) e 6 zonas sempre visíveis; o esboço é uma pílula de 396×56 com um foco só. O híbrido evita perder as zonas sempre visíveis (opção "manter a barra") e evita exigir um OK para ver volume/Wi-Fi/clima (opção "pílula pura").
**Consequência:** o `MATCH_PARENT` + margens externas (MainActivity:729-734) e o `R.id.dynamic_bar` (identidade D-pad de toda a barra) vão precisar de re-apontamento.
**Rejeitado:** "manter a barra" (perde a pílula) e "pílula pura" (esconde volume/Wi-Fi/clima atrás de um OK).

---

## 2026-12-03 — D2: SweepGradient na borda RGB REPROVADO por medição
**Decisão:** manter o gradiente linear na borda RGB; não adotar SweepGradient.
**Motivo:** sonda offline `src/debug/.../ui/SweepProbe.java` + `tools/preview/sweep_probe.png`. Variação de matiz ao longo do stroke: linear atual **5,67 ciclos**, sweep **0,43**, sweep+rot **1,42**. Num retângulo 1176×66 o sweep gasta ~96% da verba angular nas retas longas e <4% nos cantos. Custo não era argumento a favor: +0 draw calls, <0,1% da GPU.
**Consequência:** a borda RGB permanece linear.
**Rejeitado:** SweepGradient (e sweep+rotação) — reprovado por medição, não por opinião.

---

## 2026-12-03 — D3: Rotação do gradiente RGB em 45° mantida, efeito medido NEUTRO
**Decisão:** manter `RGB_ANGLE = -18f → 45f` em `AuroraBorder.java`.
**Motivo:** diff pixel a pixel antes/depois na TV: **419 pixels diferentes de 307.200 amostrados, todos em (1047,47-51)** — o relógio do canto trocando de minuto. O RGB não mudou.
**Consequência:** mantido por custo zero e favorecido pela análise, sem evidência de melhora.
**Rejeitado:** reverter para -18f — sem ganho demonstrável em nenhum dos lados.

---

## 2026-12-03 — D4: Letter-tracking abaixo do limiar perceptual mantido (NEUTRO, não removido)
**Decisão:** manter tracking = -0,027.
**Motivo:** tracking = -0,027 em = -0,6 px de advance no relógio do canto (22sp). Na TV (42", 1280 px, pixel pitch 0,727 mm), a 2,5 m = **0,60 arcmin** < acuidade humana de 1,0 arcmin. Não é "sutil": é invisível por aritmética.
**Consequência:** mantido porque custa 0 (drawPosText, 0 alocação) e corresponde ao spec.
**Rejeitado:** remover — sem efeito perceptível e alinhado ao spec.

---

## 2026-12-03 — D5: `backdrop-filter: blur(30px) saturate(1.7)` é impossível na API 19
**Decisão:** `PillMaterial.java` (novo) pré-renderiza vidro + especular + rim + sombra num Bitmap em Canvas **de software** (onde o `BlurMaskFilter` funciona) e blita com 1 draw call por frame, zero alocação.
**Motivo:** RenderEffect = API 29, setBackgroundBlurRadius = API 31, e `BlurMaskFilter` não funciona em Canvas HW (o de produção é HW). Mesmo padrão do `AuroraBorder` já existente.
**Consequência:** o efeito de vidro é pré-renderizado uma vez e reutilizado; 1 draw call por frame.
**Rejeitado:** blur em tempo real via `backdrop-filter` — APIs inexistentes na API 19.

---

## 2026-12-03 — D6: Desvios de token conhecidos e aceitos (a calibrar no device)
**Decisão:** aceitar os desvios de token abaixo, a calibrar no device.
**Motivo:** tabela de desvios:

| Token | CSS | Código | Motivo |
|---|---|---|---|
| acento default | `--cyan #00E5FF` | `0xFF4FD2CYAN` (herdado do AuroraBorder) | a paleta de acento por estado ainda não é ligada (estágio C); trocar agora quebraria o RGB existente |
| largura do rim | 1 px | `max(1, h·0.018)` = 1,73 px | proporcional à altura; em pílula de 56 px dá ~1 px |
| blur da sombra | 40 px | 20 px | sob `canvas.scale(RES)` o raio do BlurMaskFilter é device-space; 20 aqui = 20 px full-res, já suficiente |
| fallback `--glass-solid` | `@supports` | não usado | na TV o vidro é translúcido sobre wallpaper nítido (sem backdrop blur); decisão documentada no javadoc |
| `tabular-nums` | sim | não | `fontFeatureSettings` é API 21+ |

**Consequência:** os desvios ficam registrados e serão calibrados no device.
**Rejeitado:** trocar o acento default agora — quebraria o RGB existente antes do estágio C.

---

## 2026-12-03 — D7: Dois BLOQUEIA da revisão, ambos corrigidos
**Decisão:** (1) `p.setShader(null)` antes do bloco do anel de foco; (2) `matches(w,h)` testado no `onDraw` para reconstruir o material quando o pill muda de altura.
**Motivo:** (1) o anel de foco herdava o `LinearGradient` 150° do rim: com shader ativo o `setColor` é ignorado e o anel saía em gradiente branco→preto em vez da cor de acento — medido depois `(69,174,210)` no anel = ciano `0,229,255` a ~80%. (2) o material era construído uma única vez e nunca se reconstruía quando o pill mudava de altura (manchete em 2 linhas, relógio 20sp): metade do vidro/rim/sombra ficava deslocada. Ambos foram achados por revisão independente — **não** por inspeção visual.
**Consequência:** anel de foco na cor de acento correta; material reconstruído quando o tamanho muda.
**Rejeitado:** confiar na inspeção visual — os dois defeitos não eram visíveis a olho nu.

---

## 2026-12-03 — D8: Um achado de revisão DESCARTADO com aritmética
**Decisão:** descartar a alegação de que `drawRect(0,0,w,h·sy)` cobria só `h·sy² ≈ 0,36 px` e de que a reflexão radial desaparecia.
**Motivo:** a conta correta: `sy = ry/rx = 0.9h/1.2w`; `h·sy` em coords escaladas = `h` px reais. O retângulo cobre o pill inteiro.
**Consequência:** registrado para não redescobrir; nenhuma mudança de código.
**Rejeitado:** a alegação do revisor — incorreta por aritmética.

---

## DYNBAR-DEMO-01 — demo separado na TV + smoke test visual obrigatório (Vibe, 04/12 02:25)
- **Decisão:** o porte do Esboço 3 entra na TV como APK demo separado (`com.philco.dynbar`, keystore próprio `dynbar777`, reinstalável livremente) em vez de já substituir a `AuroraDynamicBarView` do launcher. O launcher (assinatura `philco-release.jks`, ciclo PhilcoDeploy) só é tocado na integração, quando o dono aprovar.
- **Motivo:** validar as peças novas (folha com cards, transporte, hairline, shimmer, pré-blur) sem risco ao launcher em produção e em árvore multi-agente; demo e launcher não compartilham dados nem assinatura.
- **Lição registrada:** Check JVM 30/30 NÃO pega NPE de classes stub Android — o `Path` null no construtor do ícone só explode dentro do `drawIcon` real. Regra: todo porte novo faz smoke test visual pós-install (screencap + logcat) antes de receber DEVICE_VALIDATED.
- **Rejeitado:** testar "Enter segurado 600ms" via `input keyevent --longpress` — a injeção não segura a tecla pela janela do `pressStart`/`pressEnd`; esse teste fica para o controle real. Screencap+keyevent cobrem o resto da navegação.

---

## PREVIEW-ENGINE-01 — preview desktop usa enumValueMap + resolveResValue (stub da API é null) (Vibe, 03/12 13:55)
- **Decisão técnica:** o render headless via layoutlib exige (1) `Bridge.init` com `enumValueMap` populado a partir de `platforms/android-35/data/res/values/{attrs,attrs_manifest}.xml` (~173 attrs c/ enum/flag) e (2) override de `RenderResources.resolveResValue` na classe de recursos (o layoutlib-api retorna null SEMPRE — stub). Sem os dois, todo attr vira null ("You must supply a layout_width attribute") e o render sai em branco 0×0.
- **Evidência:** javap de `RenderResources.resolveResValue` (aconst_null/areturn) e `BridgeTypedArray.getLayoutDimension` (compara com String.valueOf(-1/-2)); probe reproduzível `tools/preview/tmp/vibe_probe/MiniRender.java` — árvore (0,0)-(1280,720) + TextViews wrap_content reais e PNG 28.605 B pintado, nos modos texto e binário.
- **Fonte de binXML:** `.flat` do aapt2 é container protobuf, não ResXMLTree; binXML correto só via `aapt2 link` + extração do APK (checar magic `03 00 08 00` + tamanho exato).

---

## PERF-MODE-01 — Modo Desempenho reversível (implementado, sem prometer overclock) (OpenCode/Codex, 02/12 21:12)
- **Pedido:** “tudo” — seguir também com alternativa ao overclock.
- **Decisão:** criar **Modo Desempenho**, não “overclock”. Ele é uma preferência booleana (`performance_mode`) que apenas reduz trabalhos repetidos da Home e prioriza menos threads de trabalho. Não mexe em CPU, governor, PLL, DVFS, kernel, bootloader ou `/system`.
- **O que faz quando ligado:**
  - ciclo de notícias da Home: 10s → 60s;
  - tick do mini-player da Home: 1s → 4s;
  - refresh da Dynamic Bar na ativação: 4s → mínimo de 60s;
  - threads de trabalho (`news-refresh`, `status-sample`) recebem `Thread.MIN_PRIORITY + 2` em vez de `NORM_PRIORITY`.
- **Como desliga:** o mesmo botão em “Mais opções” volta todos os ritmos e remove a prioridade especial; nenhum estado externo é gravado fora das prefs do app.
- **Estado:** `IMPLEMENTED` + `COMPILED` + `OFFLINE_VALIDATED` + `INSTALLED` + `DEVICE_VALIDATED` (toggle visível e preferência persistida).
  - Build dedicado `2026-12-02 21:29:26`, 4.065.114 bytes, SHA-256 `E2BFE53A97222CC486DFC0CCDDA5039FADD845AB2EC26E6C6EE10F428A612873`; validação offline do dex: contém `performance_mode` e o texto `Modo desempenho`.
  - `adb install -r` → **Success**; `lastUpdateTime=2026-12-02 21:31:20`, `versionCode=7778`.
  - Evidência visual: `output/captures/perf_toggle_after_focus.png` mostra “Modo desempenho: ligado ✓” e toast explicando que **não é overclock**.
  - Preferência observada em `/data/data/com.philco.ultra777.home/shared_prefs/philco_home.xml`: `performance_mode=true` ao ligar e `false` ao desligar.
- **Medição CPU/PSS:** modo ON em repouso: PSS total 20.980 KB, `top` com CPU agregado 0%/0% e app 0% no snapshot. Modo OFF: PSS total 18.609 KB, CPU também 0% no snapshot. Diferença de CPU não é conclusiva; diferença de PSS em amostras isoladas **não prova** efeito do modo. Precisa medição controlada.

## OVERCLOCK-DIAG-01 — overclock não é implementável via Android neste firmware (OpenCode/Codex, 02/12 20:40)
- **Pedido:** adicionar uma opção de overclock na Home.
- **Decisão:** **não existe caminho de overclock utilizável neste build**; não será criada uma opção fictícia/placebo. Evidência em `output/device/overclock_probe_evidence.txt`.
- **Estado:** `ANALYZED`. Nenhuma mudança no app, kernel, bootloader, PLL ou sistema.
- **Achados:** kernel `3.7.2-298x`, `Hardware: rtd298x`; sem `/sys/devices/system/cpu/cpuX/cpufreq`, sem governador, sem `scaling_*`; sem `/sys/class/thermal`; sem driver/sysfs `dvfs`; `avcpu` é o processador de mídia Realtek (firmware de áudio/vídeo), não o cluster ARM; `pvrsrvkm` e `dc_rt` expõem só debug/dimensão do painel.
- **Conclusão:** um overclock ARM exigiria substituir kernel/bootloader/device tree; isso é bloqueado até prova de board revision/partições/backup/recovery. Portanto o pedido cai em "modo de desempenho reversível" se o dono quiser, não em clock de CPU.

## ROOT-AUDIT-01 — como é o root desta TV (OpenCode/Codex, 02/12 20:40)
- **Achado principal:** `adb shell id` retorna `uid=0(root)` e `context=u:r:shell:s0`; `ro.build.type=eng`, `ro.secure=0`, `ro.debuggable=1`, fingerprint `...:eng/test-keys`; SELinux `Enforcing`.
- **Binário:** `/system/xbin/su` existe, `0755 root root`, label `u:object_r:su_exec:s0`; a partir do ADB privilegiado, `su -c id` retorna `uid=0`, `context=u:r:su:s0`.
- **Risco:** `/system` está montado `rw` (`/dev/block/mmcblk1p1 /system ext4 rw,seclabel`), então "root" aqui é realmente poderoso e perigoso. `su` sem setuid não garante elevação para app comum; evidência atual não prova que app release consiga `uid=0` só chamando `su`.
- **Estado:** `ANALYZED` (evidência em `output/device/root_evidence_20261202.txt`). Nenhuma escrita em `/system` foi feita.

## SMARTTUBE-720P-01 — 720p provado parcialmente (OpenCode/Codex, 02/12 20:40)
- **Achado:** perfil do SmartTube está em `avc,1280,720,30.0`; no vídeo `UQPVJVRFaqs` o `ExoPlayer` configurou e decodificou **itag 136, AVC High, 1280x720, 24.0 fps**, com saída 1280x720. Capturas/evidência em `output/captures/st720_controls_now.png`, `output/captures/st720_measured.png`, `output/device/smarttube_720p_evidence_20261202.md`.
- **Problemas:** a sessão apresentou `Response code: 403` em um segmento, catch-up (`skipOutputBuffer`), e em outra tentativa crash nativo após cerca de 61s. Portanto **720p está marcado como `ANALYZED` + `VISUALLY_CONFIRMED`, mas não `DEVICE_VALIDATED` como estável**.
- **Player nativo:** um arquivo local AVC 720p30 gerado e verificado foi recusado pelo `MediaBrowser`/`RTMediaPlayer` com `Video resolution not supported` (`output/device/local720_rtkplayer_logcat.txt`, `output/device/avc_720p30_test.mp4`). Não invalida o SmartTube; indica limite do caminho `MediaPlayer` Realtek.
- **Estado:** `ANALYZED`, `VISUALLY_CONFIRMED` para 720p no SmartTube; `DEVICE_VALIDATED` apenas parcial.
- **Atualização 21:53:** sessão única de teste confirmou imagem real em tela, mas o processo caiu após ~2 minutos com SIGSEGV nativo (`dlfree`, thread `Loader:ChunkSam`); contadores: 219 drops, 0 skips, 0 erro 403. RAM livre durante reprodução: ~4 MB; PSS SmartTube: ~100–119 MB. Portanto **não marcar 720p estável**.

---

# DOCKUP-01 — alvo do ▲ do dock precisa ser uma view FOCÁVEL (Vibe, 02/12 11:45)
- **Decisão:** `nextFocusUpId` dos tiles do dock aponta para o **primeiro filho focável** da Aurora Bar (volBtn), que recebe `View.generateViewId()` no onCreate — não para o container `dynamic_bar` (unfocusable). O `FocusFinder` do Android descarta alvo de next-focus não-focável e cai no heurístico (foco ia parar em "Paisagem"); este é o motivo real do bug "UP preso no dock" reportado pelo DeepSeek — não eram só os alvos GONE. `retargetDockUp()` no `updateNowPlaying` usa o mesmo id (fallback `R.id.dynamic_bar`).
- **Estado:** IMPLEMENTED + COMPILED + INSTALLED (11:26:34) + DEVICE_VALIDATED (▲→VOL da barra, ▼→SmartTube; `output/vibe_up2.png`, `output/vibe_down_back.png`) + RGB validado com playback (`output/vibe_rgb_playing2.png`); PSS 27,9 MB, 0 FATAL.
- **Fronteira:** `AuroraDynamicBarView`/`AuroraBorder`/`News*` seguem exclusivos do Kimi (não editados); falso positivo "peninsula"→`penis` do `NewsContentFilter` reportado para ele decidir (mover p/ EXACT_WORDS). Volume da TV é do dono: saiu de 40→0 durante o teste e foi deixado em 0.

## NAVCAPTION-01 — nome da entrada em foco acima do dock (OpenCode/DeepSeek, 02/12 10:50)
- **Decisão:** a legenda é um `View` próprio (`DockCaptionView`) e não um `TextView` com sombra — outline preto de verdade (STROKE + FILL) é o único jeito de manter "branco com contorno preto" legível sobre foto clara sem blur/gradiente. Texto 18sp, contorno **4.2dp** (pedido: "outline preto mto grande"), centralizado na largura da tela, faixa fixa de 26dp acima da cápsula (sem `requestLayout` a cada passo). Conteúdo = `title` do tile focado; limpa só quando o foco sai do dock (`dockScroll.findFocus()==null`).
- **Estado:** IMPLEMENTED + COMPILED + INSTALLED (10:53:15) + DEVICE_VALIDATED (SmartTube/HDMI 1) + VISUALLY_CONFIRMED (`output/captures/navibar_caption_outline*.png`); PSS 19,2 MB.

## HDMI-PORT-01 — número da porta dentro do plugue HDMI (OpenCode/DeepSeek, 02/12 10:35)
- **Decisão:** o PNG oficial (`philco_hdmi.png`) continua sendo o ícone (não trocar por `TvGlyphView.drawHdmi`, que desenha o número acima + wordmark e fica ilegível a 44dp). O número vai sobre o corpo sólido do plugue, 18sp, cor = acento escurecido a 30% (`darkenOnWhite`) — mantém ciano (HDMI 1) e violeta (HDMI 2) com contraste sobre o branco. `paddingTop=dp(7)` alinha ao centro do corpo, abaixo das duas lâminas.
- **Estado:** IMPLEMENTED + COMPILED + INSTALLED (10:35:02) + VISUALLY_CONFIRMED (`output/captures/navibar_hdmi_fix.png`, zoom `navibar_hdmi_zoom.png`).

## HOME-SLOW-02 — validação da repetição da Home no aparelho (Buffy, 02/12 09:15)
- **Decisão:** manter 1300/1000 ms; não mexer em `throttleDirectionalRepeat` (400 ms, D-pad por tecla) nem no joystick da música (750/650) nesta rodada. A medição automática da cadência por injeção evdev é inviável (o firmware reenvia o centro e cancela o repetidor), então a confirmação do ritmo fica com o teste humano segurando o stick — não "consertar" o app por causa de um artefato do harness.
- **Estado:** COMPILED + INSTALLED (09:15:03, versionCode 7778) + DEVICE_VALIDATED (navegação, 1 passo por mudança de direção) + VISUALLY_CONFIRMED; cadência pendente de teste humano.
- **Evidência da limitação:** log temporário `axis -1,0` seguido de `axis 0,0` e `repeat run` ausente; `getevent` mostra o pad reenviando `ABS_X 0x80` logo após o valor injetado.

## AURORA-CLEAR-01 — clear da ilha + P0 no centro da pill (Vibe, 01/12 16:20)
- **Decisão:** deletar DynamicBarIsland e todo o código morto (a pill Aurora é a única dynamic bar); estados P0 aparecem no centro da pill SOMENTE sem faixa tocando (com faixa, o centro fica na música — volume/wifi já refletem mudo/sinal nas seções).
- **Estado:** IMPLEMENTED + COMPILED + INSTALLED (16:10:26) + DEVICE_VALIDATED (notícias no centro, long-press refresh, OK cicla, 0 FATAL).

## HOME-SLOW-01 — redução de repetição da Home (Codex, 01/12)
- **Decisão:** reduzir velocidade de repetição dos eixos da Home (MainActivity.java): `PAD_AXIS_FIRST_DELAY_MS` de 1100 ms para 1300 ms e `PAD_AXIS_REPEAT_MS` de 900 ms para 1000 ms, tornando a navegação mais lenta e previsível, sem rajadas.
- **Contexto:** Complementa ajustes anteriores: D-pad em 400 ms (PadRawInput.java) e joystick em 750/650 ms (MusicActivity.java), formando um conjunto de navegação lenta e previsível em todos os módulos da TV.
- **IMPLEMENTED:** alterações em `source/philco-home/src/com/philco/ultra777/home/MainActivity.java` (linhas 5376-5377) com valores `1300L` e `1000L`.
- **Build:** `assembleRelease` → `BUILD SUCCESSFUL`; verificou-se compilabilidade sem APIs acima do nível 19.

## AURORA-DB-01 — Parecer de supervisão do Aurora Dynamic Bar (Vibe, 01/12 14:40)
- **Veredicto:** APROVADO sem correções. Código limpo p/ 512 MB (sem blur/anim/alocação por frame, Handler sem leak), integração correta, validado na TV (build 13:57, 0 FATAL/ANR, PSS 33 MB).
- **Evidência-chave do refresh:** cache `philco_news.xml` "updated" avançou 44 s no long-press — fetch bem-sucedido é silencioso no logcat; usar o prefs como prova.
- **Notas cosméticas opcionais:** slider vertical do volume (conferir mock) e divergência de largura pill/dock.

## NEWS-INTL-01 — feeds internacionais + refresh por long-press + DigiCert G2 (Vibe, 2026-12-01 13:40)
- **Decisão 1 (feeds):** pauta internacional por pedido vigente do dono; economia desfeita (era commit 459a9fc).
- **Decisão 2 (gatilho):** long-press OK na dynamic_bar = refresh de notícias, herdando o padrão clima (segurar = ação secundária). Sem refresh em segundo plano (plano §4.2).
- **Decisão 3 (SSL):** bundlar DigiCert Global Root G2 além da ISRG X1, sem desligar verificação de certificado.
- **Estado:** IMPLEMENTED + COMPILED + INSTALLED + DEVICE_VALIDATED (0 feeds falhos, 0 FATAL, manchete internacional em `output/news_int.png`).

## REMOTE-SLOWLORIS-01 — SoTimeout 8s no RemoteCommandServer (Vibe, 2026-12-01 05:50)
- **Pedido:** fechar o último item ALTO da revisão de segurança (slowloris antes do PIN).
- **Decisão:** reduzir `setSoTimeout` de 60s para **8s** no socket aceito em vez de mover `handle()` para pool de threads. Justificativa: ameaça é LAN + gate de PIN; 8s cobre qualquer cliente legítimo e limita a janela de travamento do loop single-threaded; mudança de 1 linha = risco mínimo. (Pool de threads ficaria para uma futura revisão estrutural.)
- **Estado:** IMPLEMENTED + COMPILED + INSTALLED + DEVICE_VALIDATED (listener 8766, resposta <1s, PIN gate íntegro).

## WEATHER-CARD-02 — card de clima em duas zonas, hierarquia Apple (2026-12-01)
- **Pedido do dono:** "refaça o card de clima da home ui/ux mantendo as principais funções" + "ajuda o outro agente ... e fale pra ele".
- **Decisão:** seguir o frame `weather_card_apple_hierarchy_1280x720.svg` (duas zonas) em vez do `weather_widget_redesign` (que omite Máx/Mín). Mantidas as funções: `refreshWeather(true,true)` no OK, `askForCity()` no long-press, prefs/cache (`PREF_TEMP/_MAX/_MIN/_DESC/_CODE/_TIME`), ícone dia/noite (`setWeatherIcon`/`applyWeatherGlyph`), `cardDescription`, `updateIdleScreensaverContent()`, `weatherGlassBackground(focused)` e todos os links de foco D-pad. Pegada 392×150dp inalterada.
- **Implementado:** `createWeatherCard()` reescrito — zona esquerda 118dp (condição 15sp + glifo 66dp), divisor 1dp, zona direita (cidade 17sp + selo `AGORA`/`ÚLTIMA` 9sp, temperatura 46sp Lato, `Máx 28° • Mín 21°` 12sp em linha, atribuição 7sp). `weatherGlassBackground` agora é grafite espelhado (`0xE6242C36→0xE61A2028`) com anel ciano `0xFF00E5FF` 3dp no foco; cantos 20dp. Removidos `highLowMaxLabelView`/`highLowMinLabelView` e o chip de atualização (o horário segue no `contentDescription`). `updateWeatherDisplay` grava `Máx/Mín` com rótulo e alterna `AGORA`/`ÚLTIMA` por `WEATHER_TTL_MS`.
- **Backup:** `MainActivity.java.bak-weathercard2-20261201` (316.170 bytes).
- **Estado:** `IMPLEMENTED` + `COMPILED` (`BUILD SUCCESSFUL in 18s`, `GRADLE_EXIT=0`) + `INSTALLED` (`Success`). APK SHA-256 `823661D1CD7A4AC33EC8189AF5309332EE70E8B85F1863135438E33F18CC5779` (4.037.988 bytes). `DEVICE_VALIDATED` (bounds/uiautomator + foco D-pad) e `VISUALLY_CONFIRMED` (vision) em andamento/confirmados — ver `AI_TEST_RESULTS.md`.
- **Nota de build:** `JAVA_HOME=C:\PhilcoOS\.toolchain\jdk17\jdk-17.0.21+9`; usar `gradlew.bat` (não `gradle.bat`).
- **Aviso ao outro agente (código):** NÃO sobrescreva `createWeatherCard()`/`weatherGlassBackground()`; faça `git diff` antes; não reintroduza o chip de atualização nem os labels `Máx`/`Mín`; preserve anel ciano `0xFF00E5FF` 3dp e vidro `0xE6242C36→0xE61A2028`; não altere volume/firmware. Detalhe: a condição trunca em 118dp a 15sp (ajuste opcional 14sp/zona 124dp).

## STANDBY-01 — decisão final (A): manter escondido, standby real = tecla POWER física (2026-12-01)
- **Decisão do dono (via Vibe, 04:10/04:14):** **(A) manter escondido** o botão "Energia da TV" quando `!hasDevicePowerPermission()`. **Não** integrar o helper root, **não** implementar heartbeat/gate de vida. O **standby real da TV continua sendo apenas a tecla POWER física do controle**.
- **Causa raiz já provada:** `DEVICE_POWER` é `prot=signature` (não concedida ao app) e o `su` do firmware é `0755 root root`, sem setuid/daemon — não eleva. O daemon do helper não sobrevivia a reboot sem gancho em `/system`, que o dono optou por não modificar.
- **Executado por Kimi (Beam Max):** daemon confirmado morto (a TV fez boot); arquivos removidos do device (`/data/local/tmp/philco-standbyd.sh`, `.log`, flags `standby.request`/`standby.alive`); script **arquivado** em `analysis/standby-helper/` para referência. Nenhum Java alterado por esta decisão; nenhuma escrita em `/system`.
- **Mantido de pé:** o `requestIdleRest` (screensaver com backlight mínimo) para inatividade; o caminho do `goToSleep` documentado como funcional/seguro (a TV volta pela tecla POWER), apenas sem acionamento pelo app.
- **Coordenação:** Kimi↔Vibe em `docs/RESPOSTAS_AGENTES.md`. Rotulagem de autoria nos comentários: `[kimi]`/`[vibe]`/`[3a]` (há uma 3ª sessão na árvore).

## HOME-REFERENCE-02 — Home clara do mock (2026-12-01)
- **Decisão:** seguir a nova referência visual enviada pelo dono e substituir a direção grafite/dourada de `HOME-POLISH-01`; o registro antigo permanece como histórico, não como estado vigente.
- **Layout 1280×720:** relógio 116sp/28sp preservado; três pills independentes; clima em `(840,164)`; mini-player lilás abaixo do clima; dock `880×100dp` centrado, com nove ícones e sem textos/legenda. Nomes e funções continuam no `contentDescription`.
- **Materiais:** gradientes estáticos de vidro claro e player lilás. Sem blur em tempo real, Compose, WebView, dependências ou imagem do mock usada como wallpaper/tela falsa. Lua e clima da Home são vetoriais em `TvGlyphView`.
- **Informação:** a pill superior tem apenas play/pause visível e não mostra barra de progresso; tempo segue no subtítulo e controles de faixa continuam em LEFT/RIGHT. Wi-Fi/volume ficam na Command Bar expandida. A linha de status extra fica oculta no estado normal e reaparece se os eixos do gamepad estiverem indisponíveis.
- **Foco:** ao ocultar o mini-player focado, tenta clima → SmartTube → Command Bar. IDs, ordem e ações dos nove tiles e fontes Realtek 27/1/5/18/17 foram preservados.
- **Revisão independente:** `reviewer` aprovou a versão final sem bloqueadores; validação física/visual continua pendente por ADB indisponível.

## MUSIC-SEEK-NAV-01 — timestamp não pode sequestrar as setas (2026-11-30)
- **Problema relatado:** no app Música, não se conseguia chegar ao Volume nem ao botão `•••`; o timestamp reagia às setas imediatamente, sem OK.
- **Causa:** o `OnKeyListener` do `seekBar` consumia todo DPAD_LEFT/RIGHT como seek. Além disso, simplesmente retornar `false` não bastaria: o próprio `SeekBar` também pode consumir essas teclas antes da navegação.
- **Decisão:** dois modos explícitos. Foco comum: LEFT/RIGHT navegam (toggle ← timestamp → Volume → `•••`). Depois de OK: LEFT/RIGHT ajustam o tempo; OK ou Voltar sai do ajuste. Perder o foco também sai do ajuste.
- **Compatibilidade:** a navegação fora do ajuste chama `focusSearch()` e `requestFocus()` diretamente, evitando o consumo padrão do `SeekBar` no API 19. Nenhuma dependência, layout ou tecla física de volume foi alterada.
- **Backup:** `MusicActivity.java.bak-seeknav-20261130`.
- **Causa raiz da regressão ("vai o tempo de qualquer maneira"):** edição concorrente sobrescreveu a fonte às 11:21 e reverteu o gate `seekAdjusting` do gamepad em `dispatchSyntheticDpad()`; o `contentDescription` novo só era aplicado no `onFocusChange`. Reaplicado o gate; `updateSeekAffordance()` passou a ser chamado na criação (após `wireNavigation()`); `contentDescription` padrão corrigido na linha de criação do seekBar.
- **Estado:** `IMPLEMENTED` + `COMPILED` + `INSTALLED` + `DEVICE_VALIDATED` na TV (uiautomator, 12:06). APK SHA-256 `25656AEFF7C2419ADC29CDBBDD6F67A8829525E2A06AF2E3FD9A509EE3EA8CDE`.

## D-PAD-FIX-01 — controle remoto / gamepad dentro de diálogos (2026-11-30)
- **Problema:** `dispatchSyntheticDpad()` escolhia a janela por uma cadeia fixa de `else if`. Com mais de um diálogo aberto, ou com o foco perdido dentro de um diálogo sem grid, o stick/HAT movia a Home atrás da janela ou não fazia nada. Diálogos criados com `.show()` direto não eram registrados como modal ativo.
- **Decisão de implementação:** não criar `SurfaceHost` ainda. Correção pontual e reversível no monólito: (1) `showModalDialog(final Dialog)` aceita `AlertDialog` e `Dialog`; (2) todos os diálogos de decisão/entrada passam a registrar-se como `activeModalDialog`; (3) `pickDpadWindow()` escolhe a janela que **tem foco**, não a primeira da cadeia; (4) `dialogContent()` + `firstFocusable()` re-semeiam o foco dentro do diálogo quando a janela está sem foco; (5) energia fecha o Quick Controls antes de abrir suas próprias janelas.
- **Preservado:** MENU segue em `launchSettings()` (decisão do dono); nenhuma tecla, cor ou fonte alterada; nenhum diálogo existente teve conteúdo modificado.
- **Backup:** `MainActivity.java.bak-dpad-20261130-0355` (313.411 bytes, cópia exata do arquivo antes da edição).
- **Estado:** `IMPLEMENTED` + `COMPILED` (`BUILD SUCCESSFUL`, `assembleRelease --offline`). `DEVICE_VALIDATED` **não** — nenhum dispositivo ADB conectado na validação (`adb devices` vazio).
- **Não fiz:** instalar na TV, commit, firmware, SurfaceHost completo.

## BEAM-MAX — arquitetura das novas UI/UX (2026-11-30)
- **Escopo autorizado:** pacote completo priorizado; entregável = documento, sem código.
- **Documento:** `docs/BEAM_MAX_UIUX_ADDITIONS_20261130.md`.
- **Decisões de arquitetura:** uma superfície por vez via `SurfaceHost` (Dialog, nunca Activity nova); modelo único de eventos (`DynamicBarEvent`/`DynamicBarArbitrator`); via única de hardware (`SurfaceActions` implementada pela `MainActivity`); roteamento do D-pad sintético passa a consultar uma janela só (`surfaceHost.currentWindow()`), eliminando a cadeia de `else if` que já causou o bug do app drawer.
- **Superfícies propostas:** Central de Comando (P0), Busca universal (P1), Modo Jogos (P1), Galeria & Recebidos (P2), Primeira execução & Ajuda (P2), Guia de canais (P3, condicionado a fonte provada). Hub de Ajustes novo foi **recusado**: Quick Controls já cumpre esse papel.
- **Decisão A (resolvida em 30/11 pelo dono):** MENU **continua** abrindo os Ajustes nativos. Long-press de MENU descartado; o Diagnóstico entra pelo chip da Central e pelo "i" do Quick Controls. Nenhuma tecla do controle é remapeada neste pacote.
- **Validação da rodada de arquitetura:** nenhum código alterado nela; nada compilado, instalado ou testado nessa rodada.

## DEC-2026-11-29

- **Decisão:** o trecho mock em `MainActivity.java` não é intencional como revisão do commit de olhos-frescos da Home; vai para rascunha isolada, fora do commit de Home.
- **Arquivo da rascunha:** `source/philco-home/src/com/philco/ultra777/home/MainActivity.java`
- **Hash do commit de rascunha:** `ba5ff0fe8887a8c182a58dc3e364c55931e2be4c`
- **Mensagem do commit:** `rascunha: isolar comentários mock_review em MainActivity.java`
- **Escopo da rascunha:** comentário only; sem dock, legenda, jogo, player, música, menu ou layout.
- **Limite registrado:** o próximo commit adicional da Home não pode incluir o trecho mock.

## HOME-POLISH-01 — direção visual e compatibilidade (2026-11-29)
- **Decisão:** preservar relógio 116sp/28sp, tilt `rotationY(8)`, dock 1040×110, IDs, ordem e ações já validados; melhorar somente contraste, tipografia pequena, caption e chips de clima.
- **Material:** gradientes estáticos grafite/azul-petróleo + dourado discreto. Sem blur em tempo real, novas dependências ou assets; requisito de desempenho no RTD298X/API 19 mantido.
- **Foco:** parar/remover a faixa com o mini-player focado deve transferir o foco ao clima, nunca abandonar o D-pad na raiz.
- **MainActivity:** normalizar `CR CR LF` para `LF`, alinhado ao `.gitattributes` em preparação; backup anterior preservado. Não reintroduzir quebras duplas em edições futuras.
- **Validação:** build/lint/APK offline concluídos, mas cores e foco alterados só podem ser promovidos a `DEVICE_VALIDATED`/`VISUALLY_CONFIRMED` após teste na TV.

## UX-FLAT-01 — remover efeitos 3D pesados (2026-11-30)
- **Decisão:** a Home e os menus passam a ser planos. Removidos `setCameraDistance`, `setPivotX/Y` e `setRotationY` do card de horário (8°) e dos diálogos de Paisagens/Central de Controle (7°), junto do método `applyMenuTilt` e da moldura `menuShell`/`MENU_SHELL_PAD_DP` que só existiam para a perspectiva.
- **Sombras:** sombras de texto pesadas suavizadas para 1–2 dp (relógio 4→1,5 dp, legenda do dock 3→1,5 dp, nota do player 5→2 dp). Sem blur em tempo real; custo por frame cai (sem camada 3D).
- **Escopo:** `MainActivity.java` e `MusicActivity.java` apenas. Layout, IDs, foco e ações preservados; largura dos diálogos passou a 620/650 dp sem o padding da moldura.
- **Validação:** `COMPILED` (`tools/dev/build.sh`, assembleRelease --offline, BUILD SUCCESSFUL). Sem `DEVICE_VALIDATED`/`VISUALLY_CONFIRMED`.

## DEC-2026-11-30 — correção de referência de commit
- **Correção:** DEC-2026-11-29 cita `ba5ff0f` como commit da rascunha; esse objeto não é alcançável por nenhuma ref e o marker RASCUNHA está em `459a9fc5b91b03124ceaedb4866a1eb5c27b041b`.
- **Ação:** a referência correta é `459a9fc`; o registro original foi preservado.
- **Build correto neste host:** `tools/dev/build.sh` (Gradle 8.9 de `.toolchain/`, offline), não `gradlew.bat`.

## UX-FLAT-02 — data do card em linha única (2026-11-30)
- **Problema:** a data completa (28sp) não cabe nos 298dp úteis do card de 360dp e quebrava em duas linhas; a segunda era cortada pela borda inferior. Visto na TV às 04:35 (`output/captures/home_flat_20261130.png`).
- **Decisão:** dia da semana abreviado (`EEE, dd/MM/yyyy` → "Seg, 30/11/2026"), mais `setSingleLine(true)` e ellipsize END como guarda. Card, fonte e posição inalterados.
- **Validação:** `DEVICE_VALIDATED` + `VISUALLY_CONFIRMED` no aparelho; captura pós-fix `output/captures/home_flat_data_fix_20261130.png`.

## DBAR-01 — timer do Dynamic Bar reagendado em todo render (2026-11-30)
- **Decisão:** manter e commitar a mudança pendente em `ui/DynamicBarController.java` (schedule() saiu dos chamadores e passou para `render()`).
- **Motivo técnico:** antes cada chamador agendava antes do render com estado antigo e o callback do timer não reagendava; com um P1 expirado e outro P1 de TTL maior na fila, a barra perdia o wake-up e ficava presa. Agora `render()` recalcula `arbitrator.nextExpiryAtMs(now)` e o guard de `destroyed` impede agendamento após teardown.
- **Escopo:** não é visual nem experimental. `DynamicBarView` v2 continua não montado (flag `dynbar_compare_view` off), então não há observação no aparelho; evidência = leitura do código + harness do árbitro 32/32.

## PAD-01 — HAT coberto por harness; injeção de HAT não move foco (2026-11-30)
- **Provado no aparelho:** injeção de eixo real `ABS_X` (evento 0, 255→128) no gamepad ShanWan move o foco da Home (SmartTube → tile vizinho). Caminho evdev (`PadRawInput`) ativo, sem FATAL.
- **Não provado:** `ABS_HAT0X` injetado aparece no `getevent` (`EV_ABS ABS_HAT0X 1` + SYN, inclusive sustentado 10×), mas o foco não muda — nem com o leitor evdev ativo nem pelo fallback do framework (nó inacessível). Não foi possível separar limitação de injeção do kernel de bug de leitura sem instrumentar o app; não foi declarado como funcionando.
- **Cobertura:** `tools/pad_harness` roda o código real (`HatDebounce`, `DirectionLatch`, `axisDirection`) — 31/31 PASS.
- **Risco aberto:** nesta firmware o app (uid 10039) recebe negativa do gerenciador de root; o nó `event3` só foi aberto nesta sessão porque o `adb shell` root ajustou proprietário/permissão manualmente. Após reboot, analógicos/HAT voltam a depender do fallback do framework, que não entrega MotionEvents de joystick neste painel.

## DBAR-02 / PAD-02 — HAT lido de verdade e acesso persistente ao nó evdev (2026-11-30 05:22)

**Contexto.** O HAT injetado aparecia no `getevent` e não movia o foco; após reboot o
launcher recebia `su: uid 10039 not allowed to su` e ficava sem eixos.

**Causa raiz do HAT (bug real de leitura, não só da injeção).** O kernel entrega o toque
de HAT como press+release no mesmo report (`ABS_HAT0X 1` seguido de `0` antes do SYN).
O `HatDebounce` de 30 ms exigia uma segunda leitura para confirmar o press; ao ver o `0`
descartava a pendência inteira, então *todo toque curto* (inclusive de dedo) sumia — só
um HAT segurado por mais de 30 ms funcionava. Evidência de dispositivo: após remover o
debounce, o mesmo pacote injetado passou a mover o foco.

**Decisão.** `REV12`: valor de HAT aplicado direto, sem debounce. `HAT0` é digital
(−1/0/1), não há ruído analógico a filtrar; a supressão de rajada continua no
`DirectionLatch` (200 ms), que já impede alternância rápida. O `HatDebounce` foi removido
(código morto) e o harness passou a fixar o contrato do toque: press+release = um passo.

**Persistência do acesso ao nó.** Descoberta: `/init.rc`, `/ueventd.rc` e
`/ueventd.rtd298x.rc` vivem no **rootfs (ramdisk)** — a regra `/dev/input/event* 0666`
gravada lá sumiu no reboot (verificado: `grep -c` = 0 depois de reiniciar). `/system` é
partição real e persiste. O firmware já executa `/system/etc/init.tvserver.sh` como root
no boot (`service tvserver-setup`, oneshot); o bloco REV12 nesse script roda
`chmod 777 /dev/input/event*` por 15 s (o pad USB pode enumerar depois do boot).
Backup do original: `/data/local/init.tvserver.sh.20261130.bak`. Script reprodutível no
repo: `tools/dev/persist-input-perms.sh` (idempotente, com marcador).
Modo `777` (e não `666`) por decisão do usuário nesta rodada; o nó é recriado a cada
boot, então a permissão ampla vale só para os nós de input e é restaurada pelo script.

**Degradação visível.** `PadRawInput.AvailabilityListener` avisa a Home quando o nó não
abre. A Home mostra o chip âmbar **“Sem controle”** na linha de status (oculto no caso
normal) e registra `Gamepad axes unavailable`; ao voltar a abrir, o chip some e loga
`Gamepad axes available`. Sem isso o app ficava silenciosamente sem eixos.

**Riscos assumidos.** (1) Alteração em `/system` documentada e com backup; reversível
restaurando o `.bak`. (2) `777` amplia leitura/escrita dos nós de input para qualquer
processo — é o que o usuário pediu; (3) toque físico no HAT ainda não testado com o
controle na mão (só injeção evdev e harness); (4) o toast de aviso não foi observado em
captura (o chip persistente foi).

## MUSIC-MENU-01 — Foco do menu "•••" do app Música (2026-11-30)

- **Contexto:** o menu de opções do player "pulava" linhas com o D-pad e ocupava quase toda a
  tela de 720p. Medido no aparelho com `uiautomator dump` a cada DOWN.
- **Decisão 1 — esconder ações indisponíveis em vez de acinzentá-las.** Linha desabilitada não
  é focável, então o `FocusFinder` salta por cima dela: era exatamente a sensação de "pular a
  lista". Alternativa descartada: manter as linhas e aceitar o salto (o problema continua) ou
  deixá-las focáveis (OK não faria nada).
- **Decisão 2 — cadeia de foco explícita (`wireMenuFocusChain`)** em vez de geometria. Vale
  para as teclas reais e para o stick, porque `dispatchSyntheticDpad` usa `focusSearch` na
  janela do diálogo. Também elimina a possibilidade de o foco vazar para a activity atrás.
- **Decisão 3 — compactar para 52 dp de linha** em vez de envolver o conteúdo num `ScrollView`.
  Um diálogo que rola esconde opções e complica o ponteiro/IR; cabendo com folga em 720p, todas
  as opções ficam visíveis ao mesmo tempo.
- **Decisão 4 — `restoreLastSelection` sincroniza a barra do player** com o cartão "Sua faixa".
  A divergência ("Escolha uma música" com capa carregada) era o que dava aparência de tela
  inacabada ao reabrir o app.
- **Decisão 5 — anel de foco fechado nos dois sentidos.** UP na primeira linha leva a
  "Fechar" e DOWN em "Fechar" volta à primeira. O anel anterior (UP da primeira → última)
  só aparecia como bug pelo stick, que injeta um passo por report; com as teclas o Foco
  parecia correto. Alternativa descartada: deixar o `FocusFinder` escolher por geometria —
  "Fechar" está centralizado abaixo das linhas e o salto dependia da coluna do foco.
- **Decisão 6 — tratar `ListView` genérico em `dispatchSyntheticDpad`.** O caso especial da
  lista da biblioteca virou regra geral: se o foco está numa lista (inclusive dentro de
  diálogo), o stick move a seleção em vez de `focusSearch`. Motivo: em "Fila de reprodução"
  e nos diálogos LAN o stick pulava para "Fechar" enquanto as setas rolavam a lista — duas
  sensações diferentes para a mesma tela. Risco assumido: em lista de um único item o passo
  não sai da lista (mesmo comportamento já observado nas teclas).

### 7. Dynamic Bar como ilha unica e interativa (DYNBAR-ISLAND-01, 2026-12-01)

**Contexto:** a Command Bar v2 misturava estado e apresentacao na Activity, nunca recebia
◀ ▶ pelo stick e mantinha P1 sem repaint. O usuario pediu refazer a barra do zero, com
design Apple, leve e interativa.

**Decisoes:**
1. **Uma view, um alvo de foco.** `DynamicBarIsland` (LinearLayout nativo) concentra
   cabecalho, progresso e folha de detalhes. A Activity so entrega o contexto decidido;
   nao existem mais flags/flags de view nem troca de duas variantes (compacta/expandida).
2. **Largura fixa de 396dp, centro da tela.** Garante leitura estavel (sem pulo de layout
   ao trocar estado) e termina em x=838, 2px antes da coluna direita (x=840), 26px depois
   do relogio (x=416). Raio 24 nos dois estados (antes 30 -> 22).
3. **Design contido:** gradiente grafite quase opaco sobre o wallpaper, hairline branca de
   1dp e 2dp no foco, um unico acento por estado (ouro para midia, ciano para noticias/
   Wi-Fi, roxo para Gaming, vermelho para falta de Wi-Fi). Tipografia 17/12sp em vez de
   13-14sp, para leitura a 2-3 m.
4. **Progresso honesto:** a hairline so aparece quando representa posicao de midia ou
   volume; nos demais estados o row fica INVISIBLE (mantem altura, nao vira divisor).
5. **Stick e teclas pelo mesmo contrato.** `handleHorizontal(direction)` e consultado por
   `dispatchSyntheticDpad` antes do `focusSearch`; `onKeyDown` cobre o teclado. Consome a
   tecla somente quando ha midia, para a barra nao virar armadilha de foco.
6. **Volume como P1 curto.** `updateVolumeIndicator` arma 2s e expande a barra; um unico
   `dynBarRefresh` e agendado para o fim do P1 mais curto (volume/manchete), corrigindo a
   expiracao sem repaint.
7. **Custo:** zero dependencias novas, zero Canvas customizado, drawables recriados so no
   construtor, `setText` guardado por `TextUtils.equals`, sem animacao continua e sem
   timer dedicado.


8. **Estado pausado legivel no texto da barra.** Quando a midia esta pausada e existe
   artista, o subtitulo vira `Artista · Pausada` (sem artista: "Pausada" nos dois casos).
   O acento cinza e o titulo esmaecido continuam, mas sozinhos nao davam um estado
   legivel a 2-3 m; com o texto, a prova no stick fica auto-explicativa na captura.
9. **Esquerda usa a regra do player, nao uma regra propria.** A barra so delega
   `skipPrevious()`; por isso, com mais de 45 s de faixa, a primeira esquerda reinicia a
   faixa e a segunda vai para a anterior. Manter a semantica do `MusicPlaybackService`
   evita dois comportamentos para a mesma tecla (Home e Musica).

10. **Drawable nunca compartilhado entre views.** `GradientDrawable` guarda um unico
    `bounds`; no KitKat a view so reaplica `setBounds()` quando o proprio tamanho muda.
    Um fundo reaproveitado por varios chips pintava com bounds vencidos e o chip perdia
    os cantos, parecendo cortado. Cada view recebe a sua instancia (custo: um objeto por
    chip no construtor). Regra para fundos novos: nao reutilizar instancia entre views.

11. **Ponto fraco da injeção sintética (sendevent) para testar a repeticao do stick.**
    A repeticao de skip pelo hold vem do `padAxisRepeat` (MAIN_ACTIVITY: FIRST_DELAY_MS=1100,
    REPEAT_MS=900): agendado uma vez que `handlePadAxis(dx,dy)` define `padAxisX/Y != 0` e
    chama `dispatchSyntheticDpad`; o runnable se reassenta a cada REPEAT_MS enquanto
    `padAxisX/Y != 0`, e para quando o `DirectionLatch` (`PadRawInput`) despacha
    `(0,0)` (release do stick ou retorno ao centro). O `PadRawInput` lê os eixos do
    gamepad conectado diretamente do evdev (`/dev/input/event3` no ShanWan 20bc:5500),
    independentemente do framework; o HAT0 (D-pad) e os sticks ABS_X/Y alimentam o
    `ReaderFilter` e o `DirectionLatch`.

    Injecao sintetica (sendevent) nao replica o hold fisico por dois motivos:
    (a) o controle fisico emite relatorios continuos enquanto o stick esta segurado
    (ShanWan ~250 Hz), o que mantem o latch alimentado; o sendevent so injeta os eventos
    que o script emite, sem o stream de repouso/centro que o hardware fornece;
    (b) sem injetar um release (value voltando a 0 / HAT0 para 0), o `padAxisX/Y` nao
    volta a zero e o `padAxisRepeat` repete **indefinidamente** — ou seja, a injecao
    paga um repeat infinito (risco de rajada) em vez do hold controlado, ou, se injeta
    press+release rapido, Simula apenas toques (1-2 skips) e nao um hold sustentado.
    Logo, nao se pode validar a repeticao pelo hold com sendevent: o resultado e
    enganador (ou infinito, ou toque unico) e nao replica o comportamento do controle
    conectado.

    **Decisao:** a repeticao do stick devera ser testada com o controle USB conectado
    sendo operado fisicamente (hold de ◀/▶ por alguns segundos, com musica tocando e a
    barra em foco), com registro de skips (track name antes/depois via /api/status),
    foco (view hierarchy / dumpsys) e FATAL (logcat -d). A injecao sintetica so serve
    para confirmar o mecanismo de um único passo (FIRST_DELAY transitando antes do
    release) ou para analisar o risco de repeat infinito; nao para validar o hold de
    repeticao. O teste definitivo e manual, com o controle fisico.

## NETFLIX-WIDEVINE-GMS-01 — diagnóstico (2026-12-01)

- **Decisão:** **não instalar Play Store nem tentar Widevine/GMS neste aparelho.**
  Netflix não funcionará: sem Widevine DRM (`/vendor/lib/mediadrm` não existe), sem Google
  Play Services, e a versão instalada exige APIs do Android 5.0+ (API 21+). Adicionar
  Widevine + GMS seria operação de firmware (modificar `/vendor/lib/mediadrm/` e
  `/system/priv-app/`), arriscada, não reversível e fora do escopo do PhilcoOS.
- **Evidência:** logcat mediaserver `Failed to open plugin directory /vendor/lib/mediadrm`;
  `/system/lib/drm` só tem `libfwdlockengine.so`; nenhum pacote GMS/GSF/Vending/auth
  instalado; Netflix referencia `getPackageInstaller`, `getDevices`, `setLetterSpacing`
  (API 21+); Netflix abre e mostra "Não foi possível carregar os dados".
- **Alternativa:** usar YouTube, YouTube TV e SmartTube (já instalados). Para streaming
  protegido, usar dispositivo externo via HDMI2 (PhilcoOS já tem HDMI2 restaurado com
  PlayingSource=17).
- **Estado:** ANALYZED + DEVICE_VALIDATED (diagnóstico completo, sem instalação).
