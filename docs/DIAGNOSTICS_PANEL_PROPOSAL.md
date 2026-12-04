# PhilcoOS Ultra 777 — Painel de Diagnóstico (proposta)

**Data:** 28/11/2026
**Status:** PROPOSTA — nenhum código alterado. Aguardando autorização para implementar.
**Base:** `docs/AI_START_HERE.md`, `docs/PHILCOOS_ULTRA_777_PLAN_REVISED.md`,
`docs/DYNAMICBAR_AUDIT_20261128.md`, leitura de `MainActivity.java`,
`AndroidManifest.xml`, `build.gradle` e `InputRestoreReceiver.java`.
**Branch:** `main` (base `fd028dba97adf67e04c5181fcbddacc124d75bee`, árvore suja com trabalho preexistente).
**Restrições:** API 19, Java 8, views/Canvas nativas, zero dependências novas,
sem tocar em firmware, sem `TvManager.standBy()` (removido por segurança de wake).

---

## 1. Objetivo

Transformar afirmações como "está leve" ou "não travou" em números reproduzíveis,
sem depender de PC e sem exigir `adb` na hora do teste. O painel é uma ferramenta
de evidência, não um feature de entretenimento: ele deve ser discreto, aberto sob
demanda e fechado sem deixar estado.

**Frase de produto:** "Um 'i' escondido que responde: qual APK está rodando, há
quanto tempo, com quanta memória, em qual fonte e com quantas quedas registradas."

---

## 2. O que já existe e serve de base (ANALYZED)

| Dado | Fonte real no projeto | Observação |
|---|---|---|
| Versão do app | `build.gradle` `versionCode 7778`, `versionName 1.0.0-ultra777`; `AndroidManifest.xml:4-5` | Também disponível via `PackageManager.getPackageInfo()` em runtime |
| Assinatura SHA-256 do APK | `tools/dev/build.sh` já imprime o hash | O painel pode recalcular em runtime e servir como conferência cruzada |
| Fonte ativa do Realtek | `Settings.System.getInt(cr, "PlayingSource", -1)` em `MainActivity.java:3599` e `InputRestoreReceiver.java:32` | IDs já provados: AR=27, CABO=1, AV=5, HDMI1=18, HDMI2=17 |
| Wi-Fi | `WifiManager.getConnectionInfo()` + `calculateSignalLevel(rssi, 4)` em `MainActivity.java:4432-4437` | Permissão `ACCESS_WIFI_STATE` já declarada (`AndroidManifest.xml:20`) |
| Escrita de arquivo | `WRITE_EXTERNAL_STORAGE` já declarada (`AndroidManifest.xml:25`) | Pasta atual de mídia: `/sdcard/PhilcoOS` |
| Overlay dentro da Home | `showQuickControls()` / `dismissQuickControlsForStandby()` (`MainActivity.java:636`, `:4049`) | Reutilizar o padrão; **não** criar Activity nova |
| Tecla MENU | `MainActivity.java:5155` hoje chama `launchSettings()` | O firmware entrega MENU ao app (diferente de volume/mute, que ele consome) |
| Desligamento da tela | `MainActivity.java:4706` usa `PowerManager.goToSleep` | `TvManager.standBy()` foi desativado de propósito; não reativar |

**Permissões novas necessárias:** nenhuma. Em especial, **não** pedir `READ_LOGS`:
no API 19 ela não é concedida a app normal. Quedas serão contadas pelo próprio
app (ver §3.4), e não lidas do logcat.

---

## 3. Conteúdo do painel

### 3.1 Linha 1 — Identidade do build

| Rótulo | Valor | Origem |
|---|---|---|
| App | `com.philco.ultra777.home` | `getPackageName()` |
| Versão | `7778 · 1.0.0-ultra777` | `PackageInfo.versionCode` / `versionName` |
| ABI | `armeabi-v7a` | `Build.CPU_ABI` (API 19) |
| APK SHA-256 | 64 hex, quebrado em 2 linhas de 32 | `MessageDigest.getInstance("SHA-256")` sobre `ApplicationInfo.sourceDir`, em `Thread` de fundo, uma vez por abertura |

Regra: nunca exibir chave de assinatura, só o hash público do arquivo. O hash é
informativo; a assinatura v1 continua preservada pelo build.

### 3.2 Linha 2 — Tempo e fonte

| Rótulo | Valor | Origem |
|---|---|---|
| Ligado há | `dd h HH:mm` | `SystemClock.elapsedRealtime()` (inclui deep sleep; rotular como "tempo ligado", não "tempo ativo") |
| Fonte | `HDMI 2 (17)` / `AR (27)` / `—` | `Settings.System`, "PlayingSource" |
| Backlight | `40` ou `—` | Somente se já houver leitura segura via reflection; falha silenciosa vira `—` |

### 3.3 Linha 3 — Memória (o coração do painel)

| Rótulo | Valor | Origem |
|---|---|---|
| PSS do processo | `XX,X MB` | `ActivityManager.getProcessMemoryInfo(new int[]{myPid})[0].getTotalPss()` (API 19) → KB / 1024 |
| PSS dalvik / native / other | `X,X / X,X / X,X MB` | mesmos campos do `Debug.MemoryInfo` |
| Heap Java | `usado / max MB` | `Runtime.getRuntime().totalMemory() - freeMemory()` e `.maxMemory()` |
| Heap nativo | `X,X MB` | `Debug.getNativeHeapAllocatedSize()` |
| Memória livre do sistema | `X MB` + selo `lowMemory` | `ActivityManager.MemoryInfo` |
| Temperatura | `41 °C` ou `—` | `/sys/class/thermal/thermal_zone0/temp` **se existir**; nunca inventar |

**Uso correto:** registrar PSS antes/depois de uma ação, na mesma tela, com a
mesma faixa. Um pico temporário não é vazamento. O painel não faz juízo — ele
só mostra número e hora da leitura.

### 3.4 Linha 4 — Saúde do app

| Rótulo | Valor | Origem |
|---|---|---|
| Quedas registradas | `N` | Contador em `SharedPreferences`, incrementado por um `UncaughtExceptionHandler` instalado no `MainActivity` e nos serviços do app; **sempre encadear para o handler anterior** para não esconder o crash real |
| Última queda | `28/11 15:42` ou `—` | Timestamp salvo junto com o contador; **sem** stack trace e sem dado pessoal |
| Widgets ativos | Sim/Não | Estado já existente do_remote/do mini-player (opcional na Fase 1) |

Rótulo obrigatório no rodapé: `"Quedas contadas pelo app; não é logcat do sistema."`

### 3.5 Linha 5 — Rede (sem dado pessoal)

| Rótulo | Valor | Origem |
|---|---|---|
| Wi-Fi | `Conectado · 3/4 barras · -61 dBm` ou `Desconectado` | `WifiManager`, já usado na Home |
| IP da LAN | `192.168.x.x` ou `—` | `getConnectionInfo().getIpAddress()` formatado; **nunca** MAC |
| SSID | **não exibir** | Evitar informação de rede doméstica no documento/export |

### 3.6 Botões

- `Exportar` — grava `/sdcard/PhilcoOS/diagnostics/diag-<AAAAMMDD-HHMMSS>.txt` com
  o mesmo texto exibido, mais a hora da leitura. Nome sanitizado, sem segredos.
- `Fechar` — faz `dismiss`, remove handlers/callbacks e devolve o foco ao controle
  que estava focado antes da abertura.

---

## 4. Interação e visual (Glass & Aurora, 1280×720)

### 4.1 Como abrir

1. **Primário:** pressionar e segurar **MENU** por ~600 ms.
   - Hoje MENU abre Ajustes no `ACTION_DOWN` (`MainActivity.java:5155`).
   - Mudança proposta: `event.startTracking()` no DOWN; `onKeyLongPress(MENU)`
     abre o painel; Ajustes continua no `ACTION_UP` quando **não** houve long-press.
2. **Alternativo (obrigatório para teste sem controle IR):** um ícone `i` discreto
   dentro do Quick Controls, ao lado de "Paisagens / Ajustes / Standby",
   alcançável por D-pad.

Se o firmware engolir o long-press MENU, o caminho alternativo continua válido e
a funcionalidade não fica refém de hardware que o usuário não tem em mãos.

### 4.2 Layout

- Overlay dentro da própria Home, largura `760dp`, altura `560dp`, centrado.
- Fundo `TOKEN_PANEL_FILL #12171D` com stroke `#3A424B`, raio `26dp`, alpha `0.97`,
  sem blur em tempo real.
- Título 24sp `sans-serif-medium`; rótulos 18sp `TOKEN_TEXT_DIM`; valores 18sp
  `TOKEN_TEXT_WHITE`, monoespacial apenas no hash; rodapé 15sp.
- Linhas em `LinearLayout` vertical, 6 linhas, scroll só se o painel transbordar.

### 4.3 Armadilhas de foco — proibido repetir o bug do mini-player

- O **container não é focável**. Quem navega são os filhos: `Exportar` e `Fechar`.
- `nextFocusDown` explícito de `Exportar` → `Fechar` e `nextFocusUp` de `Fechar`
  → `Exportar`. Sem `dispatchKeyEvent` sintético.
- O painel herda `focusable=false` / `clickable=false` nas linhas de texto.
- Abrir o painel com o app em standby, tela desligada ou Dynamic Bar em evento
  não deve roubar foco: checar `getWindow().getCurrentFocus()`.
- Fechar em `ACTION_SCREEN_OFF` e no `onPause`, reaproveitando
  `dismissQuickControlsForStandby()` como padrão.
- Animação de entrada/saída: `alpha` 160/180 ms, `ViewPropertyAnimator`, uma vez.
  **Sem** animação contínua e sem atualização periódica enquanto o painel estiver
  fechado (custo zero em repouso).

---

## 5. Critérios de aceitação

| Critério | Como medir |
|---|---|
| Abrir e fechar 20 vezes seguidas sem perder foco nem travar | D-pad na TV + contador de quedas do próprio painel permanece igual |
| Nenhum container de janela inteira focável | Inspeção de `focusSearch`/captura com o destaque visível |
| PSS exibido confere com `dumpsys meminfo com.philco.ultra777.home` | Diferença aceitável documentada; números diferentes são explicados, não escondidos |
| SHA-256 do painel confere com o SHA do `build.sh` | Mesmo APK instalado |
| Export gera arquivo legível em `/sdcard/PhilcoOS/diagnostics/` | `adb pull` + inspeção; arquivo sem PIN, cookie, SSID, MAC, token ou stack trace |
| Sem permissão nova no manifest | Diff do `AndroidManifest.xml` vazio |
| Sem crédito indevido de "0 FATAL" | Rodapé explica que a contagem é interna |
| Painel invisível em repouso | Nenhum handler ativo com painel fechado (verificar por código + 10 min sem log) |

---

## 6. Plano de validação por rótulos

1. **ANALYZED** — esta proposta + tabela de fontes (§2).
2. **IMPLEMENTED** — novo `DiagnosticsPanel.java` (ou `ui/DiagnosticsPanel.java`),
   hooks em `MainActivity` (MENU long-press, ícone `i`, dismiss) e instalador do
   contador de quedas nos serviços. **Backup antes:** `cp MainActivity.java MainActivity.java.bak-diag-<AAAAMMDD-HHMM>`.
3. **COMPILED** — `tools/dev/build.sh` → BUILD SUCCESSFUL; conferir versionCode 7778
   e assinatura v1 preservados.
4. **OFFLINE_VALIDATED** — harness pequeno (padrão `tools/dynbar_harness`) para:
   formatação de MB, máscara/omissão de SSID e MAC, mapeamento de IDs de fonte,
   sanitização do nome do arquivo. Nenhum teste de UI automatizado é prometido.
5. **INSTALLED** — `tools/dev/build.sh install` (`install -r`), sem FATAL no logcat.
6. **DEVICE_VALIDATED** — com a TV livre (`tools/dev/tv.sh focus`):
   abrir por MENU long-press e pelo `i`; conferir cada linha; D-pad entre os dois
   botões; exportar; fechar; repetir 20×; checar que o contador de quedas não mudou.
   **Não injetar teclas se o usuário estiver assistindo.**
7. **VISUALLY_CONFIRMED** — captura 1280×720 em
   `output/captures/diagnostics-20261128/`, anexada ao `AI_HANDOFF.md`.

Evidência mínima a registrar no handoff: commit/branch, SHA-256 do APK, estado da
TV, fonte selecionada, launcher padrão, valores de PSS antes/depois e o caminho
do arquivo exportado (com conteúdo redactado).

---

## 7. Riscos e limites conhecidos

- **Custo do hash em runtime:** ler ~3,5 MB do APK pode travar a UI se feito na
  thread principal. Fazer em `Thread`, cachear no campo da Activity, calcular só
  na abertura. Se falhar, mostrar `—` e seguir.
- **Contador de quedas:** se o handler não encadear para o padrão, o app parecerá
  "sem crashes" enquanto esconde a falha. Encadear é obrigatório.
- **MENU long-press:** pode ser consumido pelo firmware ou interpretado como
  Ajustes. Por isso o ícone `i` no Quick Controls é parte da Fase 1, não "nice to have".
- **`getTotalPss()` / `Debug.MemoryInfo`:** existem no API 19, mas compileSdk é 35;
  revisar lint para não introduzir API mais nova por acidente.
- **Temperatura:** `/sys/class/thermal/...` pode não existir neste RTD298X. `—` é
  resultado válido; nunca deduzir temperatura de outro SoC.
- **CPU %:** fora da Fase 1. Medir com `dumpsys cpuinfo` externo até existir
  necessidade real; amostragem de 1 s só entraria na Fase 2.
- **Nenhuma mudança de hardware:** o painel apenas lê estado. Brightness/backlight
  continuam somente no Quick Controls, com as APIs já provadas.

---

## 8. Fora de escopo desta proposta

- Exportar logcat completo (exigiria `READ_LOGS`, indisponível).
- Enviar diagnóstico pela Central Remota (a superfície HTTP já tem PIN e não deve
  ganhar leitura de memória sem uma decisão de segurança separada).
- Gráficos, histórico contínuo, alertas ou "limpeza de RAM".
- Qualquer alteração de firmware, boot, HAL, OMX ou partição.

---

## 9. Próximo owner e ação exata

**Next owner:** Codex (implementação Java/Android), com Antigravity revisando
estática e contraste visual.
**Next exact action:** após autorização explícita, criar `DiagnosticsPanel.java`
e aplicar os hooks em `MainActivity.java` com backup, mantendo os demais arquivos
sujos intocados; rodar `tools/dev/build.sh` e parar antes do `install` até a TV
estar livre.
