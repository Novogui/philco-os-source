# PhilcoOS Ultra 777

Home launcher customizado para a TV Philco PH42F10DSGWAVA (Android 4.4.2 / API 19, plataforma Realtek RTD298X), com UI própria em Views nativas e Canvas, controles de hardware via middleware Realtek e player de música local.

> Documentação principal: `docs/PHILCOOS_ULTRA_777_GLASS_AURORA.md` e `docs/AI_HANDOFF.md`.

## Estrutura

```
├── source/philco-home/     Módulo Android principal (app Home)
│   ├── src/com/philco/ultra777/home/   Código-fonte (inclui player de música em src/.../media/)
│   ├── AndroidManifest.xml
│   ├── build.gradle
│   └── gradlew / gradlew.bat
├── docs/                   Documentação, decisões e evidências
├── scripts/                Utilitários
├── output/                 Artefatos e capturas (parcialmente ignorado pelo git)
└── .toolchain/             JDK/Gradle/SDK locais e material de assinatura (ignorado pelo git)
```

## Requisitos

| Componente | Versão |
|---|---|
| JDK | 17 |
| Gradle | 8.9 (wrapper configurado) |
| Android Gradle Plugin | 8.7.3 |
| Android SDK Platform | 35 (compileSdk) |
| Build Tools | 35.0.0 |

O app tem `minSdk 19` e `targetSdk 19` — isto é deliberado: o dispositivo roda KitKat (Android 4.4.2). O lint tem `ExpiredTargetSdkVersion` desabilitado no `build.gradle` por esse motivo.

## Build

```bash
cd source/philco-home
./gradlew assembleDebug        # Linux/macOS/CI
gradlew.bat assembleDebug      # Windows
```

O APK Debug é gerado em `source/philco-home/build/outputs/apk/debug/`. Não há dependência de assinatura para o build Debug.

Para Release: `./gradlew assembleRelease`. A assinatura v1 usa o keystore `.toolchain/philco-release.jks` com credenciais em `.toolchain/signing.properties`. Ambos ficam **fora do controle de versão** (ver `.gitignore`) — nunca comitar material de assinatura.

## Assinatura e versionamento

- `versionCode`: **7778** — definido em `AndroidManifest.xml` (linha 4) e em `defaultConfig` no `build.gradle`. Manter em sincronia.
- `versionName`: `1.0.0-ultra777`
- Assinatura release: esquema v1 (`enableV1Signing true`), alvo `armeabi-v7a`.
- Atualizações no dispositivo são reinstalação via ADB preservando a identidade de assinatura existente.

## Estado atual (resumo)

- Home, dock, clima, notícias e mini-player estáveis na TV (`DEVICE_VALIDATED`).
- Dynamic Bar: Fase 0 + Fase 1 passo 1 prontos; passo 2 não iniciado.
- Central Remota: 6 correções implementadas e instaladas; falta o teste visual do diálogo.
- Detalhes, APK e tarefas abertas: `docs/CURRENT_STATE.md`.

## Documentação

- Porta de entrada para agentes: `docs/AI_START_HERE.md`.
- Índice curado: `docs/DOCUMENTATION_INDEX.md`.
- Índice completo (70 arquivos): `docs/DOCUMENTATION_FULL_INDEX.md`.
- Saúde da documentação: `docs/DOCUMENTATION_HEALTH.md`.
- Histórico e evidência: `docs/AI_HANDOFF.md`, `docs/AI_DECISIONS.md`, `docs/AI_TEST_RESULTS.md`.
- Spec de produto/UX: `docs/PHILCOOS_ULTRA_777_GLASS_AURORA.md` e `docs/PHILCOOS_ULTRA_777_DESIGN.md`.
- Plano revisado (Lotes A e B): `docs/PHILCOOS_ULTRA_777_PLAN_REVISED.md`.
- Propostas em aberto: `docs/DIAGNOSTICS_PANEL_PROPOSAL.md`, `docs/DYNAMICBAR_PHASE1_PROPOSAL.md`.

> Atenção: os arquivos `AI_HANDOFF.md`, `AI_DECISIONS.md` e `AI_TEST_RESULTS.md`
> na raiz do repositório são cópias antigas e truncadas. A fonte de verdade é a
> pasta `docs/`.

## Ferramentas de desenvolvimento

```bash
tools/dev/build.sh              # assembleRelease offline + SHA-256
tools/dev/build.sh install      # compila e instala na TV
tools/dev/tv.sh connect         # adb connect 192.168.0.71:5555
tools/dev/tv.sh focus           # janela em foco
tools/dev/tv.sh home | music    # abre Home / Música
tools/dev/tv.sh key 20 20 23    # ↑ ↓ ← → OK
tools/dev/tv.sh shot            # screenshot em output/captures/
tools/dev/tv.sh logs            # FATAL/ANR + tags do app
```

Sem os wrappers, use `JAVA_HOME=.toolchain/jdk17/jdk-17.0.21+9`,
`ANDROID_SDK_ROOT=.toolchain/android-sdk`,
`GRADLE_USER_HOME=.toolchain/gradle-home`, Gradle 8.9 em `.toolchain/gradle-8.9`.

## CI

`.github/workflows/android-build.yml` executa `assembleDebug` no GitHub Actions (Ubuntu, JDK 17, SDK 35, Build Tools 35.0.0) e publica o APK Debug como artefato com retenção de 14 dias. O workflow não faz deploy, instalação na TV nem assinatura release.
