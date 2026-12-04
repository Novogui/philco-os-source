# CONTEXTO DO PROJETO — PHILCOOS ULTRA 777 (LEGADO — 27/11/2026)

> **⚠️ ARQUIVO LEGADO** — Este arquivo é de 27/11/2026 e contém informações desatualizadas
> (modelo "Beam" antigo, commit hashes velhos, SHA-256 antigo, referências a agentes extintos).
> **Use a documentação atual em `docs/`**:
> - `docs/AI_START_HERE.md` — ponto de entrada único
> - `docs/CURRENT_STATE.md` — estado atual real
> - `AGENTS.md` (raiz) — contrato de agentes atual (primário DeepSeek V4.1 Flash; cadeia em `~/.config/opencode/MEMORY.md`)

## 1. O produto
Launcher/Home customizado ("PHILCOOS ULTRA 777") que SUBSTITUI a Home de fábrica
de uma TV Philco. Experiência premium, ultraleve e navegável 100% por controle.
Já em produção NA TV (instalado em /system/app/PhilcoOS.apk + atualizações via
/data/app). Idioma do produto e da equipe: português do Brasil.

## 2. Hardware alvo (único dispositivo suportado)
- TV Philco PH42F10DSGWAVA (modelo smart_tv001), painel 1280x720.
- SoC Realtek RTD2851D, Android 4.4.2 (KitKat, API 19), armeabi-v7a, ~512 MB RAM.
- Controle: ShanWan PS3/PC Wired GamePad (USB), remapeado p/ estilo Xbox One.
- ADB pela rede: 192.168.0.71:5555 (root; adb do Windows em
  C:\PhilcoOS\.toolchain\android-sdk\platform-tools\adb.exe).
- Nós evdev: event0=IR, event1=Vir-mouse, event2=teclado da TV, event3=gamepad
  (eixos/botões), event4=gamepad (interface sem eixos).

## 3. Workspace e build
- Workspace canônico e ÚNICO: C:\PhilcoOS. Git: base c9d0358 + árvore suja —
  NUNCA commitar sem ordem explícita do usuário.
- Fonte do app: source/philco-home/ (pacote com.philco.ultra777.home).
  Principais: MainActivity.java (Home + Dynamic Bar + standby + navegação),
  PadRawInput.java (eixos do gamepad via evdev), MusicActivity.java +
  MusicPlaybackService.java (app Música), PlayerStateRepository.java.
- Build: gradlew.bat assembleRelease lintRelease --offline --no-daemon, com
  JAVA_HOME=C:\PhilcoOS\.toolchain\jdk17\jdk-17.0.21+9,
  GRADLE_USER_HOME=C:\PhilcoOS\.toolchain\gradle-home,
  ANDROID_HOME=C:\PhilcoOS\.toolchain\android-sdk (via cmd.exe).
- Assinatura: philco-release.jks + signing.properties (versionCode 7778 — NÃO mexer).
- APK final atual: SHA-256 bed867c70e97dd7d6279b5d1fff0c72a7788dfde0468a3a38cca2b61c97036e5.

## 4. O que já existe (funcional)
- Home premium: fileira de apps (smarttube, ar, cabo, av, apps, ajustes),
  clima com refresh periódico, relógio, indicadores, papéis de parede com seletor
  melhorado, ícones lua à noite, widget now-playing, stats da TV (diálogo de
  status: temperatura/Uso de CPU/GPU etc.).
- App Música: lista navegável, favoritos, exclusão de música, logo 2D novo.
- Dynamic Bar: barra compacta/expansível de contexto (música/áudio/volume).
- Standby: tela com relógio, data, clima 1 linha, Wi-Fi, now playing, opacidade
  reduzida, dynamic bar discreta com atualizações (clima/fatos do dia).
- Controle (REMAP Xbox): A→DPAD_CENTER, B→BACK, SELECT→BACK, START→MENU,
  X→MENU, L1→VOL-, R1→VOL+. Eixos lidos pelo PadRawInput (evdev).
- Guias instalados: Apollo/Moonlight (mini guia de uso incluído no app).

## 5. Estado técnico recente (rodada 27/11 ~04:50)
- Bug "rapidão" do controle RESOLVIDO: causa = rota dupla de eixos (framework
  entregava settle fantasma (0,0) ~8-20 ms após o evento real, matando hold) +
  ausência de histerese. Correções: rota framework removida
  (dispatchGenericMotionEvent só dá dismiss do saver), histerese no stick
  (entra no limiar 50, solta abaixo de 25), repetição 360/450 ms.
- Validações: pulso = 1 movimento; uso real do usuário = 1 movimento por flick;
  ruído do stick (até ±45) filtrado; volume keyevent 19→20; 0 FATAL/ANR.
- Pós-boot: event3 volta a 660 — aplicar chmod 777 /dev/input/event3 após cada
  boot (adb é root). Instalação (install -r) não reseta.
- Volume: o estado "0 + mudo" morria no reboot; hoje estável (mute count 0).

## 6. Pendências (fila)
1. Confirmação tátil do usuário: hold do stick >450 ms (repetição) e R1/L1
   físicos (volume).
2. Regenerar .bin de teste evdev: struct correta <iiHHi (16 B/evento; os atuais
   têm 36 B e struct errada) e ev_r1 com BTN_TR 0x141 (atual tem BTN_SOUTH 0x131).
3. Lotes do plano GLM (C:\PhilcoOS\output\glm_plan_extracted.txt):
   P0 = favorito pós-seek no app Música; depois Gaming Mode, transferência
   Wi-Fi de arquivos, notícias na dynamic bar do standby, fotos-wallpaper.
   (Miracast foi REMOVIDO do escopo.)

## 7. Armadilhas operacionais (custo alto de redescoberta)
- Shell da sessão executora é WSL: variáveis e loops são descartados; comandos
  individuais, caminhos absolutos, paths /mnt/c/...
- adb é Windows: push/pull não aceitam /mnt/c (usar C:/PhilcoOS/...).
- sleep do toolbox KitKat só aceita INTEIROS ("sleep 0.5" = sleep 0).
- Injeção evdev: dd if=X.bin of=/dev/input/event3 bs=16 count=2 (cat de tamanho
  não múltiplo de 16 dá EINVAL). O pad real reafirma o estado físico ~4 ms após
  injeção — HOLD não é simulável por injeção (só pulso).
- uiautomator dump só funciona com playback pausado.
- Teclas de volume injetadas via input keyevent são consumidas pelo
  PhoneWindowManager (validar volume por dumpsys audio).
- Fileira Paisagens/Ajustes/Standby muda de Y quando o widget now-playing
  aparece/some — navegar por keyevents, não tap por coordenada.
- NÃO mexer em: output/gemini_review/, keystore, versionCode.
- Fontes de verdade: docs/AI_HANDOFF.md, docs/AI_TEST_RESULTS.md,
  docs/AI_DECISIONS.md, AGENTS.md (charter). Atualizar os 3 docs ao fim de cada
  rodada.

## 8. Equipe multi-agente
- Beam: condutor (specs de protótipo HTML: Home/Música/Standby/DynamicBar).
- GLM: planejador (lotes A/B do plano revisado).
- Codex: implementador (branch codex/ui-implementation).
- Gemini: revisor (output/gemini_review/).
- Vibe/Mistral (executor local): implementa, compila, instala e valida na TV.
