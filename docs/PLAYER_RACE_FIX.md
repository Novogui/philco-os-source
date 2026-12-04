# Patch — Race CRÍTICA do `MusicPlaybackService` (pronto para aplicar + testar na TV)

**Status:** PREPARADO, **NÃO aplicado** — requer validação em device (KitKat/PH42F10DSGWAVA). Compilar não valida reprodução de áudio.
**Arquivo:** `source/philco-home/src/com/philco/ultra777/home/media/MusicPlaybackService.java`
**Achado:** reviewer (crítico) — `player`, `prepared`, `status`, `track`, `queue` lidos/escritos de 4 origens sem sincronia:
binder (`play/pause/resume/stop/seekTo/snapshotState/isPlaying/setQueue/playQueueIndex/skip*`), `onAudioFocusChange` (thread do sistema), callbacks `MediaPlayer`/`Visualizer`, e `restorePersistedPlayback`→`play` (thread de fundo).
Risco concreto: `release()` (linha ~337) põe `player=null` enquanto outra thread chama `player.isPlaying()`/`pause()` → **NPE / use-after-release no MediaPlayer nativo**.

---

## Abordagem escolhida: **monitor único** (menor risco que reescrita por thread)

Um `HandlerThread` isolado (alternativa) exige transformar getters em post+wait e muda em qual thread os callbacks rodam — arriscado sem device. O monitor único **preserva a semântica síncrona atual** (baixo risco de regressão) e só adiciona exclusão mútua. Monitores Java são **reentrantes**, então chamadas aninhadas entre métodos guardados (`onAudioFocusChange`→`pause`) não travam.

Regras:
1. Um `private final Object lock = new Object();`.
2. Envolver em `synchronized (lock)` **todo** trecho que lê/expõe `player/prepared/status/track/queue/visualizer`.
3. **NÃO fazer I/O dentro do lock**: `publish()`, `persistPlaybackSnapshot()` (prefs) e `audio.abandonAudioFocus()` rodam **depois** de sair do `synchronized`.

### Esqueleto (aplicar método a método)

```java
// campo (junto aos outros)
private final Object lock = new Object();

public void pause() {
    boolean changed = false;
    synchronized (lock) {
        if (player != null && prepared && player.isPlaying()) { player.pause(); status = PlaybackState.Status.PAUSED; changed = true; }
    }
    if (changed) publish();               // prefs repo FORA do lock
}

public boolean isPlaying() {
    synchronized (lock) { return player != null && prepared && player.isPlaying(); }
}

public PlaybackState snapshotState() {
    int pos = 0, dur = 0;
    synchronized (lock) {
        try { if (prepared && player != null) { pos = player.getCurrentPosition(); dur = player.getDuration(); } }
        catch (Exception e) { Log.w(TAG, "snapshotState nao pode posicao/duracao", e); }
    }
    return new PlaybackState(status, track, pos, dur);   // status/track lidos apos o lock (snapshot consistente)
}

public void release() {                    // prepara=false + null no player, serializado
    synchronized (lock) { prepared = false; if (player != null) { player.release(); player = null; } releaseVisualizer(); MusicLevels.clear(); }
}

public void play(Track item) {
    synchronized (lock) {
        previousRestartPending = false;
        release();                          // reentrante, ok
        track = item; status = PlaybackState.Status.PREPARING;
        if (item != null) {
            player = new MediaPlayer(); final MediaPlayer target = player;
            attachVisualizer(target);
            try {
                target.setAudioStreamType(AudioManager.STREAM_MUSIC);
                target.setOnPreparedListener(mp -> { synchronized (lock) {
                        if (mp != player) return;
                        prepared = true;
                        if (audio.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) startLocked(); else failLocked();
                }});
                target.setOnCompletionListener(mp -> { boolean done = false; synchronized (lock) {
                        if (mp != player) return;
                        if (playbackQueue.repeatMode() == PlaybackQueue.REPEAT_TRACK && playbackQueue.current() >= 0) { int i = playbackQueue.current(); if (i >= 0) playQueueIndex(i, false); return; }
                        if (skipNextLocked()) return;
                        status = PlaybackState.Status.COMPLETED; done = true;
                } if (done) { publish(); audio.abandonAudioFocus(this); } });
                target.setOnErrorListener((mp, what, extra) -> { synchronized (lock) {
                        if (mp != player) return true; failLocked(); return true; }});
                target.setDataSource(this, item.uri); target.prepareAsync();
            } catch (Exception e) { synchronized (lock) { failLocked(); } }
        }
    }
    publish();
}
```

Helpers internos a extrair (rodam **já sob lock**, nunca chamam o lock de novo):
- `private void startLocked()` — corpo do `start()` sem o `synchronized`.
- `private void failLocked()` — corpo do `fail()` sem `publish`/`abandonAudioFocus`.
- `private boolean skipNextLocked()` / `skipPreviousLocked()` — corpos de `skipNext/skipPrevious` sem `publish`.

Os públicos `start()/fail()/skipNext()/skipPrevious()/seekTo()/resume()/stop()/setQueue()/playQueueIndex()/onAudioFocusChange()` ficam como fachadas: bloco `synchronized (lock){ ...Locked(); }` + `publish()`/`abandonAudioFocus()` fora do lock, na ordem atual.

**NÃO** mover `publishWaveform/publishFft/attachVisualizer` para o lock de forma pesada: `MusicLevels` já é um publicador entre threads; apenas garanta que a troca de `visualizer` ocorra sob lock (o `release()` acima já cobre `releaseVisualizer()`).

---

## Checklist de aceite (device)
1. `tools/dev/build.sh install` na TV.
2. Tocar faixa longo; **pause/resume/next/previous** estáveis (sem crash, sem travar).
3. Stress: girar faixa várias vezes rápido (play/release concorrente) → 0 `ANR`/`FATAL` no `tools/dev/tv.sh logs`.
4. Trocar de faixa durante `prepareAsync` (antes de `onPrepared`) → sem `IllegalStateException`/NPE.
5. `onAudioFocusChange`: receber ligação/notificação → pausa; retorno → resume correto.
6. Reboot da TV com música tocando → `restorePersistedPlayback` retoma (snapshot consistente).
7. Deixar 30 min tocando + navegar Home/Música → sem leak/`OOM` (meminfo estável).

## Reversão
Commit único; `git revert <hash>` restaura o comportamento device-validado atual. **Não promover para `main` sem os 7 itens acima verdes.**