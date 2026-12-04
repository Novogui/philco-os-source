# AGENTS.md — `prototypes/dynbar-esboco3-android/`

> Complemento ao `AGENTS.md` da raiz (que continua valendo: rótulos de validação, `docs/` como fonte de verdade, sem commit).
> Escopo: porte do protótipo HTML **"Dynamic Bar Esboço 3"** (12 modos) para Java/Canvas API 19.
> **Dono da sessão que reconstruiu:** Vibe. Leia `docs/RESPOSTAS_AGENTES.md` → `[VIBE] 2026-12-03 22:35` (checklist de review completa).

## Estado
- Demo `com.philco.dynbar` **v0.4 (versionCode 2)** instalado na TV 192.168.0.71:5555 — package SEPARADO do launcher (`com.philco.ultra777.home`, versionCode 7778, que NÃO deve ser tocado daqui).
- Validado: Check JVM 30/30; 6 estados na TV; BACK recolhe (2× sai); 0 FATAL.
- Keystore do demo: `build/demo.keystore` (alias `dynbar`, senha `dynbar777`) — só demo, self-signed, não usar para nada release.

## Regras desta pasta
1. **NÃO editar os fontes sem antes reportar o achado em `docs/RESPOSTAS_AGENTES.md`** — quem aplica é o dono da sessão (multi-agente, árvore compartilhada).
2. **NADA de `git commit`/`git push`** — o sistema da raiz já bloqueia; proponha diff.
3. Se for criar branch de trabalho: `codex/ui-implementation` (convenção da raiz).

## Compilar e validar offline
```bash
JDK="C:/PhilcoOS/.toolchain/jdk17/jdk-17.0.21+9/bin"
cd C:/PhilcoOS/prototypes/dynbar-esboco3-android
"$JDK/javac.exe" --release 8 -encoding UTF-8 -Xlint:-options -cp android19.jar -d out app/src/main/java/com/philco/dynbar/*.java   # exit 0
"$JDK/javac.exe" --release 8 -cp android19.jar -d out check/Check.java && "$JDK/java.exe" -cp out Check   # 30/30
```
Valores esperados do Check: EASE .25=0.779 / .5=0.955 / .75=0.992 · EASE_OUT(.5)=0.685 · xfer clampa 100 · fmt(214)=3:34 · eventos=57.

## Rebuild do APK (pipeline offline, sem Gradle)
```bash
BT="C:/PhilcoOS/.toolchain/android-sdk/build-tools/35.0.0"
"$BT/aapt2.exe" link -o build/demo-base.apk -I android19.jar --manifest app/src/main/AndroidManifest.xml --version-code 2 --version-name 0.4
"$JDK/java.exe" -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 19 --lib android19.jar --output build/dex $(find out -name "*.class")
"$JDK/jar.exe" uf build/demo-base.apk -C build/dex classes.dex
"$JDK/jarsigner.exe" -keystore build/demo.keystore -storepass dynbar777 -keypass dynbar777 build/demo-unsigned.apk dynbar
"$BT/zipalign.exe" -f 4 build/demo-unsigned.apk PhilcoDynBar-demo.apk
```
- **Gotcha:** sem `--version-code/--version-name` no aapt2 → versionCode 0 → `INSTALL_FAILED_VERSION_DOWNGRADE`.
- **Bump versionCode a cada build nova** (2 → 3 → ...) para poder reinstalar com `-r`.
- Install: `MSYS_NO_PATHCONV=1 MSYS2_ARG_CONV_EXCL='*'` + `TEMP/TMP='C:\PhilcoOS\.tmp-adb'` (regra da raiz).

## Checklist de fidelidade (resumo — lista completa na caixa, [VIBE] 22:35)
- Compara com `prototypes/dynbar-esboco3/app.js`: reducer (bump/restore, wrap negativo, xfer +1.4), hairline com reset instantâneo, sheet width 100%, swap 90ms.
- `DynamicBarView.onDraw`: **zero alocação** (Paint/Path/Shader/RectF campos final); sem BlurMaskFilter; backdrop pré-borrado uma vez (320×180).
- Tokens contra `PORT_MAP.md` no zip original / `README-PORT.md` aqui.
- API 19 estrito (d8 `--min-api 19 --lib android19.jar`).

## Não vale como bug (decisões intencionais)
- Dados fake (NEWS/TR/SRC) — é demo visual.
- Teclas R/N e dígitos são de TECLADO; o controle remoto navega pelo D-pad/dock.
- VOLUME_UP/DOWN (24/25) e mudo (164) **não chegam ao app** — firmware com.tsb.tv consome e mostra OSD (armadilha já documentada na raiz).
- Notícias avançam sozinhas a cada 9s (comportamento do protótipo original).
- Demo não toca áudio.
