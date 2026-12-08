# Design — Pacote Visual PhilcoOS (fontes, ícones, clima, wallpapers, descanso, barra)

**Data:** 2026-12-07 · **Branch:** pad/rev13-close-gaps · **Status:** APROVADO pelo dono ("Só vai!!! Autorização total.")
**Revisão obrigatória:** aprovado COM MODIFICAÇÕES por 2 arquitetos + 2 revisores (`_evidence/arch-plan-visual-20261207.md`, `_evidence/review-plan-visual-20261207.md`).

## Intent e porquê
Dono: "instale fontes da samsung... deixe top" → Pacote visual com **Google Sans Flex** (OFL), **Material Symbols** (Apache 2.0), **clima real de Joinville SC** com menu de cidades, **wallpapers** (20 existentes + download remoto opcional), **descanso** repaginado e **submenus da Dynamic Bar minimalistas**.

## Goals / Non-goals / Anti-goals
- Goals: tipografia e ícones unificados; clima real e selecionável; wallpaper manual + download (se TLS permitir); descanso com wallpapers+clima; barra minimalista.
- Non-goals: não redesenhar o modelo de foco (focoRow/focoCol + nextFocusDownId); não substituir SvgIcons por completo; não tocar no middleware Realtek; não commitar (só ordem do dono).
- Anti-goals: regressão de foco; ANR (rede/decode na main); estouro de memória; APK > ~8MB; qualquer API 21+.

## Constraints
API 19 estrita (lint NewApi fatal) · Java 7 subset · ~512MB (PSS meta < 50MB) · zero alocação em onDraw · D-pad only · árvore suja compartilhada (1 dono por arquivo; Vibe: HomeSurface/AppCatalog) · offline build (.toolchain) · Modo Desempenho preservado.

## Modificações obrigatórias (dos revisores)
1. **Fase 0 — infra TLS**: Conscrypt (`org.conscrypt:conscrypt-android:2.5.2`) NÃO está no build ativo (só junit) → portar `Tls12SocketFactory` + `res/raw/{isrg_root_x1,digicert_global_root_g2}.pem` do legado. Verificar artifact no cache do Gradle antes (build offline).
2. **Ícones por CODEPOINT PUA** (U+E000+) — ligaduras NÃO funcionam na API 19 (sem GSUB). SvgIcons (Path) continua base; Material entra como complemento. Validar no device antes de aplicar em massa.
3. **Fontes**: Google Sans *clássica* é proprietária → usar **Google Sans Flex** (OFL) instanciada em 400/500 (API Google Fonts CSS ou fonttools local). `Theme.init(Context)` idempotente com fallback não-null para typefaces do sistema; nunca Typeface em onDraw.
4. **Wallpapers**: decode OFF-main, LruCache 2–3 bitmaps, recycle diferido (padrão pendingRecycle); 15 JPEG em res/drawable-nodpi + 5 Aerial = 20 locais; download remoto só se o TLS ao raw.githubusercontent passar na TV (senão: manifesto local em assets; download remoto = fase futura).
5. **Rede**: nunca na main thread — AsyncTask + WeakReference + timeout 5s + cancel no pause (padrão legado NewsRepository).
6. **IdleView**: Handler próprio com removeCallbacks em onDetachedFromWindow (hoje sem timer por design).
7. **Preferências**: 7ª linha ("Cidade") → ajuste de espaçamento (62→56) para não cobrir a dica do rodapé.
8. **Tela Sobre/Licenças real** (OFL.txt + atribuição Apache) — não é toast.
9. **Entrega fase a fase** com build+install+DEVICE_VALIDATED por fase; 1 dono por arquivo; aviso em RESPOSTAS_AGENTES antes de tocar arquivo compartilhado.

## Fases (ordem e conteúdo)
- **F0 — Infra TLS**: conscrypt no build.gradle + Tls12SocketFactory (com.philco.dynbar) + PEMs em res/raw. Compila; device usa em B/C.
- **A — Fontes/Ícones**: assets/fonts (Google Sans Flex 400/500 + Material Symbols estático); Theme.init; aplicar em Theme/LIGHT..BOLD; PUA nos ícones dos submenus da barra; revalidação visual (métricas mudam).
- **B — Clima+cidade**: weather/WeatherRepository (portar WeatherFormatter tal e qual; fetch Open-Meteo async, cache prefs ~15min); preencher bar.info em syncBarInfo; chip no topo da HomeSurface (após checkpoint Vibe); overlay CIDADE (menu D-pad ~25 cidades, lat/lon embutido, Joinville SC default); linha "Cidade" nas Preferências.
- **C — Wallpapers**: ui/WallpaperStore; ensureWall cobre 0–4 (Aerial) + 5–19 (JPEG) + 20+ (baixados); WALL reformulado (grade, OK aplica, MENU baixar/remover); download via manifesto JSON (repo raw) se F0/B provar TLS.
- **D — Descanso**: IdleView com Handler + rotação de wallpapers (cache 2, crossfade alpha sem Animator, respeita reduceMotion) + clima + Google Sans.
- **E — Barra minimalista**: drawSheet/sheetHeight (1 card, ícone+título, dicas menores) — por último, depende A+B.

## Reaproveitamento do legado
Portar tal e qual: WeatherFormatter, Tls12SocketFactory, PEMs, readHttps/fetchWeather. Adaptar: AuroraBackdropView → ensureWall/WallpaperStore. Reescrever: UI de clima/cidade (Canvas, não XML).

## O que NÃO fazer (transversal)
Rede na main · decodificar JPEG na main · ligaduras/variable font em runtime · Typeface sem fallback · container focável full-screen · editar arquivo da Vibe sem aviso · commitar · prometer VISUALLY_CONFIRMED sem captura revisada.

## Entrega
Por fase: implementação (delegada) → reviewer → tester (build+install+device: foco D-pad, PSS, gfxinfo quando exposto, 0 FATAL/ANR) → docs (AI_HANDOFF/TEST_RESULTS/DECISIONS). Rótulos só até o que a evidência sustentar.