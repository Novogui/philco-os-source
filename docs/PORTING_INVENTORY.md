# Porting Inventory — Central Remota and Music Player

Generated from a read-only inspection of `source/philco-home`. No source code, build files, manifests, resources, or device state were changed while preparing this document.

## Scope

- In scope: `com.philco.ultra777.home.remote.*`, `com.philco.ultra777.home.media.*`, their manifest declarations, resources actually referenced by those classes, tests, and cross-references from the rest of `philco-home`.
- Out of scope for this inventory: dynbar UI files under `source/philco-ultra-home`, IME implementation details except where the manifest couples them to the same app, and unrelated home/weather/clock modules.
- Source package today: `com.philco.ultra777.home`.
- Intended destination discussed in project history: `com.philco.dynbar` / `source/philco-ultra-home`.

## 1. Central Remota module

### Source files

| File | Class | Type | Size | Role |
|---|---|---|---:|---|
| `source/philco-home/src/com/philco/ultra777/home/remote/RemoteCommandServer.java` | `RemoteCommandServer` (package-private `final class implements Runnable`) | HTTP server | 67,335 bytes | LAN-only HTTP control page and API: PIN/session, volume, music controls, seek, file/music lists, upload/delete, storage, power. Embedded browser UI. |
| `source/philco-home/src/com/philco/ultra777/home/remote/RemoteCommandService.java` | `RemoteCommandService` (`public final class extends Service`) | Android Service | 4,173 bytes | Owns `RemoteCommandServer`, starts/stops it, publishes `ACTION_STATE`, handles inactivity timeout, exposes static `start/stop/isActive/getPin/getAddress/isUploading`. |

### Direct dependencies of Central Remota

`RemoteCommandServer` imports and uses:

- Android framework: `Context`, `Intent`, `ServiceConnection`, `ComponentName`, `IBinder`, `PackageManager`, `AudioManager`, `MediaScannerConnection`, `Uri`, `ContentResolver`, `Environment`, `StatFs`, `MediaStore`, `PowerManager` (via reflection), `NetworkInterface`, `ServerSocket`, `Socket`.
- JSON: `org.json.JSONArray`, `org.json.JSONObject`.
- Java I/O/network/security: `File`, streams, `URLDecoder`, `SecureRandom`, collections, `Locale`.
- Same-app media classes:
  - `com.philco.ultra777.home.media.PlayerController`
  - `com.philco.ultra777.home.media.PlaybackState`
  - `com.philco.ultra777.home.media.VolumeMath`
  - `com.philco.ultra777.home.media.PlayerStateRepository`
  - `com.philco.ultra777.home.media.Track`
- Same-app UI diagnostics:
  - `com.philco.ultra777.home.ui.DiagnosticsPanel.installCrashCounter(this)` in `RemoteCommandService`.

Other notable behavior:

- Fixed HTTP port: `8766`.
- Maximum upload: 250 MB.
- Session PIN: 6 digits.
- Lockout: 5 failed attempts, 60 seconds.
- Idle shutdown: 7 hours.
- Headers timeout: 8 seconds total.
- Binds to `MusicPlaybackService` through `ServiceConnection` and queues player actions until connected.
- Uses `context.getApplicationContext()`.
- Uses `mainHandler` on `Looper.getMainLooper()`.

### Manifest declarations for Central Remota

From `source/philco-home/AndroidManifest.xml`:

Permissions relevant to Central Remota:

- `android.permission.INTERNET`
- `android.permission.ACCESS_WIFI_STATE`
- `android.permission.ACCESS_NETWORK_STATE`
- `android.permission.READ_EXTERNAL_STORAGE`
- `android.permission.WRITE_EXTERNAL_STORAGE`
- `android.permission.DEVICE_POWER` (used for shutdown/reboot path)

Service:

```xml
<service
    android:name=".remote.RemoteCommandService"
    android:exported="false" />
```

No dedicated activity, receiver, layout, or drawable is declared specifically for Central Remota. Its UI is embedded HTML in `RemoteCommandServer`.

### Resources used by Central Remota

No `R.layout`, `R.string`, `R.drawable`, `R.xml`, or `R.id` references were found in the non-backup remote Java files. The browser page is generated in code. Porting therefore requires copying the Java classes and ensuring their package/import paths, not XML resources.

## 2. Music player module

### Source files

| File | Class | Type | Size | Role |
|---|---|---|---:|---|
| `source/philco-home/src/com/philco/ultra777/home/media/MusicPlaybackService.java` | `MusicPlaybackService` (`public final class extends Service implements AudioManager.OnAudioFocusChangeListener`) | Android Service | 23,189 bytes | MediaPlayer owner, queue, audio focus, restore-attempt logic, Visualizer/audio levels, state publishing. |
| `source/philco-home/src/com/philco/ultra777/home/media/MusicActivity.java` | `MusicActivity` (`public final class extends Activity`) | Android Activity | 168,135 bytes | Full music UI built in code, wallpaper selection, favorites, transfer dialog, seek, volume, tuning-related actions. |
| `source/philco-home/src/com/philco/ultra777/home/media/LocalMediaTransferServer.java` | `LocalMediaTransferServer` (package-private `final class implements Runnable`) | HTTP server | 17,582 bytes | Short-lived LAN receiver for music/photo files while transfer dialog is open; port 8765, PIN lockout. |
| `source/philco-home/src/com/philco/ultra777/home/media/PlayerController.java` | `PlayerController` | Binder helper | 1,862 bytes | Binds/starts `MusicPlaybackService`. |
| `source/philco-home/src/com/philco/ultra777/home/media/PlayerStateRepository.java` | `PlayerStateRepository` | Observer repository | 896 bytes | Singleton state publisher for `PlaybackState`. |
| `source/philco-home/src/com/philco/ultra777/home/media/PlaybackState.java` | `PlaybackState` | Data class | 603 bytes | Status, track, position, duration. |
| `source/philco-home/src/com/philco/ultra777/home/media/Track.java` | `Track` | Data class | 2,497 bytes | URI, title, artist, album, genre, albumId. |
| `source/philco-home/src/com/philco/ultra777/home/media/PlaybackQueue.java` | `PlaybackQueue` (package-private) | Queue logic | 2,996 bytes | Repeat/shuffle/history navigation, host-testable. |
| `source/philco-home/src/com/philco/ultra777/home/media/PlayerFormatter.java` | `PlayerFormatter` | Pure formatter | 979 bytes | `mm:ss` time and percent formatting. |
| `source/philco-home/src/com/philco/ultra777/home/media/MusicLibraryRepository.java` | `MusicLibraryRepository` | MediaStore query | 1,070 bytes | Loads audio tracks from `MediaStore.Audio.Media.EXTERNAL_CONTENT_URI`. |
| `source/philco-home/src/com/philco/ultra777/home/media/MusicLevels.java` | `MusicLevels` | Audio levels | 2,907 bytes | Real Visualizer levels with synthetic fallback for Realtek HALs lacking Visualizer. |
| `source/philco-home/src/com/philco/ultra777/home/media/TvTuningProfile.java` | `TvTuningProfile` (package-private) | Realtek tuning | 10,038 bytes | One-shot reversible picture/audio tuning through system service `"tv"`. |
| `source/philco-home/src/com/philco/ultra777/home/media/TvTuningReceiver.java` | `TvTuningReceiver` (`public final class extends BroadcastReceiver`) | Shell-only receiver | 998 bytes | Receives inspect/apply/restore tuning broadcasts. |
| `source/philco-home/src/com/philco/utra777/home/media/VolumeMath.java` | `VolumeMath` | Pure math | 754 bytes | Percent/index/step/clamp conversion. **Path typo:** directory is `utra777`, but its package declaration is `com.philco.ultra777.home.media`. |

### Manifest declarations for music player and related tuning

Permissions relevant to music player:

- `android.permission.MODIFY_AUDIO_SETTINGS`
- `android.permission.READ_EXTERNAL_STORAGE`
- `android.permission.WRITE_EXTERNAL_STORAGE`
- `android.permission.INTERNET` (transfer/remote LAN and optional weather)
- `android.permission.ACCESS_WIFI_STATE`
- `android.permission.ACCESS_NETWORK_STATE`

Components:

```xml
<service
    android:name=".media.MusicPlaybackService"
    android:exported="false" />

<activity
    android:name=".media.MusicActivity"
    android:exported="false" />

<receiver
    android:name=".media.TvTuningReceiver"
    android:enabled="true"
    android:exported="true"
    android:permission="android.permission.DUMP">
    <intent-filter>
        <action android:name="com.philco.ultra777.home.action.TV_TUNING_INSPECT" />
        <action android:name="com.philco.ultra777.home.action.TV_TUNING_APPLY" />
        <action android:name="com.philco.ultra777.home.action.TV_TUNING_RESTORE" />
    </intent-filter>
</receiver>
```

Also present in the same manifest but not part of the two requested modules:

- `com.philco.ultra777.home.ime.PhilcoQwertyIme` service with `BIND_INPUT_METHOD`, metadata `@xml/method`.
- `com.philco.ultra777.home.InputRestoreReceiver` for `BOOT_COMPLETED`.
- `com.philco.ultra777.home.PackageReplacedReceiver` for `MY_PACKAGE_REPLACED`.
- `com.philco.ultra777.home.MainActivity` home launcher.

### Resources used by music player

Direct resource references found in non-backup media Java files:

- `R.drawable.wallpaper_01` through `R.drawable.wallpaper_15` in `MusicActivity`.
- `android.R.attr.state_focused`, `android.R.attr.state_selected`, `android.R.attr.state_pressed`.
- `android.R.id.background`, `android.R.id.progress` for LayerDrawable IDs.

No `R.layout`, `R.string`, `R.xml`, `R.anim`, `R.raw`, or `R.id` (app-level) references were found in the non-backup media Java files. `MusicActivity` builds its UI programmatically.

Relevant resource files to copy if porting the current music UI:

- `source/philco-home/res/drawable-nodpi/wallpaper_01.jpg` through `wallpaper_15.jpg`
- `source/philco-home/res/drawable/bg_wallpaper_cinematic.xml`
- `source/philco-home/res/xml/method.xml` only if the IME is also ported; it is not used by Central Remota/music player.

No string resources are directly referenced by these modules.

## 3. Internal same-app dependencies

### Central Remota depends on music player

`RemoteCommandServer` directly imports:

- `com.philco.ultra777.home.media.PlayerController`
- `com.philco.ultra777.home.media.PlaybackState`
- `com.philco.ultra777.home.media.VolumeMath`
- `com.philco.ultra777.home.media.PlayerStateRepository`
- `com.philco.ultra777.home.media.Track`

### Music player depends on other same-app classes

- `MusicActivity` imports:
  - `com.philco.ultra777.home.PadRawInput`
  - `com.philco.ultra777.home.R`
- `MusicPlaybackService` calls:
  - `com.philco.ultra777.home.ui.DiagnosticsPanel.installCrashCounter(this)`
- `RemoteCommandService` calls:
  - `com.philco.ultra777.home.ui.DiagnosticsPanel.installCrashCounter(this)`
- `MusicActivity` and `RemoteCommandServer` use `VolumeMath`, whose source is in the typo path `source/philco-home/src/com/philco/utra777/home/media/VolumeMath.java` but whose package is `com.philco.ultra777.home.media`.

### Other classes that reference these modules

From `source/philco-home`:

- `MainActivity` references:
  - `MusicActivity`
  - `MusicPlaybackService`
  - `PlaybackState`
  - `PlayerFormatter`
  - `PlayerStateRepository`
  - `VolumeMath`
  - `RemoteCommandService`
- `AuroraDynamicBarView` references:
  - `com.philco.ultra777.home.media.MusicLevels`

## 4. External / TV-specific dependencies

No third-party Java libraries were found in the inspected modules. Dependencies are Android framework plus TV firmware/Realtek-specific behavior:

- `AudioManager`, `MediaPlayer`, `Visualizer` for playback and levels.
- `MediaStore`, `ContentResolver`, `ContentUris` for library scanning.
- `Environment`, `StatFs`, `MediaScannerConnection` for file transfer/storage.
- `ServerSocket`, `Socket`, `NetworkInterface`, `InetAddress` for LAN HTTP.
- `PowerManager` methods `reboot` and `goToSleep` invoked by reflection in `RemoteCommandServer`.
- Realtek TV service obtained through `context.getSystemService("tv")` in `TvTuningProfile`; methods invoked reflectively (`getPictureMode`, `setBrightness`, etc.).
- `AudioManager.OnAudioFocusChangeListener` in `MusicPlaybackService`.
- SharedPreferences for player state and tuning backup.
- Android permissions listed above.

Realtek-specific notes:

- `MusicLevels` explicitly falls back from real `Visualizer` to synthetic levels because many Realtek HALs do not provide Visualizer.
- `MusicPlaybackService` has comments noting some Realtek devices do not support certain audio features.
- `TvTuningProfile` and `TvTuningReceiver` are entirely Realtek `TvManager` integration and must not be removed or disabled by name.

## 5. References to `com.philco.ultra777.home`

References found in the requested modules and tests include:

- Package declarations in all remote/media Java files.
- `com.philco.ultra777.home.PadRawInput` in `MusicActivity`.
- `com.philco.ultra777.home.R` in `MusicActivity`.
- `com.philco.ultra777.home.media.*` imports inside `RemoteCommandServer`.
- `com.philco.ultra777.home.ui.DiagnosticsPanel` in `MusicPlaybackService` and `RemoteCommandService`.
- Action strings:
  - `com.philco.ultra777.home.remote.STATE`
  - `com.philco.ultra777.home.media.action.TUNING_APPLY`
  - `com.philco.ultra777.home.media.action.TUNING_INSPECT`
  - `com.philco.ultra777.home.media.action.TUNING_RESTORE`
  - `com.philco.ultra777.home.action.TV_TUNING_APPLY`
  - `com.philco.ultra777.home.action.TV_TUNING_INSPECT`
  - `com.philco.ultra777.home.action.TV_TUNING_RESTORE`
- Manifest `applicationId` and `namespace`: `com.philco.ultra777.home`.
- `MainActivity` and `AuroraDynamicBarView` references listed in section 3.

`VolumeMath` is declared in package `com.philco.ultra777.home.media` but physically stored under `com/philco/utra777/home/media` (missing `l` in `ultra`). This must be corrected during any move.

## 6. Tests

| Test file | Class | Covers |
|---|---|---|
| `source/philco-home/src/test/java/com/philco/ultra777/home/media/PlaybackQueueTest.java` | `PlaybackQueueTest` | Queue navigation. |
| `source/philco-home/src/test/java/com/philco/ultra777/home/media/PlaybackStateTest.java` | `PlaybackStateTest` | Playback state. |
| `source/philco-home/src/test/java/com/philco/ultra777/home/media/PlayerFormatterTest.java` | `PlayerFormatterTest` | Time/percent formatting. |
| `source/philco-home/src/test/java/com/philco/ultra777/home/media/PlayerStateRepositoryTest.java` | `PlayerStateRepositoryTest` | State repository. |
| `source/philco-home/src/test/java/com/philco/utra777/home/media/VolumeMathTest.java` | `VolumeMathTest` | Volume math; path has the same `utra777` typo. |
| `source/philco-home/src/test/java/com/philco/ultra777/home/remote/RemoteCommandServerPageTest.java` | `RemoteCommandServerPageTest` | Embedded remote page markup/guards. |

## 7. Blockers and hidden dependencies for later porting

1. **Package rename is pervasive.** Every remote/media class is in `com.philco.ultra777.home...`; action strings and manifest components also use that package. A port must update imports, action constants, manifest entries, and tests together.
2. **Hidden same-app helpers.** `MusicActivity` needs `PadRawInput`; `MusicPlaybackService` and `RemoteCommandService` need `ui.DiagnosticsPanel`. These are not in `remote/` or `media/` but must be carried or replaced.
3. **VolumeMath path typo.** `VolumeMath.java` and `VolumeMathTest.java` are physically under `utra777` while declaring package `ultra777`. This can confuse file moves and IDE refactors; normalize paths during porting.
4. **Large procedural UI.** `MusicActivity` is about 168 KB and builds UI in code with 15 wallpaper bitmaps. Porting it is not a simple manifest/resource copy and has memory implications on a 512 MB TV.
5. **Central Remota is large and embedded.** `RemoteCommandServer` is about 67 KB and contains an embedded web UI plus file/power handling. It depends on the music player classes and must be ported with them.
6. **Realtek integration must be preserved.** `TvTuningProfile`, `TvTuningReceiver`, and `MusicLevels` contain Realtek-specific behavior and fallbacks. Do not remove them as obsolete.
7. **No layouts/strings for these modules.** Except wallpapers and IME `method.xml`, there are few XML resources. Most UI behavior is code-generated, so visual parity work is manual.
8. **Manifest merging.** Services, activity, and receiver declarations plus permissions must be merged into the destination app manifest. The destination dynbar manifest currently has different package and launcher setup.
9. **No build or device validation was performed for this inventory.** This document is based on source reading only, as requested. Before porting, run the existing philco-home build/tests and validate on the TV.
10. **Destination scope unknown.** The dynbar app may not need all modules (for example TV tuning or embedded web remote). Decide scope before copying 168 KB of music UI and 67 KB of remote server.

## 8. Suggested porting order (not implemented)

1. Copy pure/testable helpers first: `PlaybackState`, `Track`, `PlayerFormatter`, `PlaybackQueue`, `VolumeMath` (fixing path typo), `PlayerStateRepository`.
2. Copy playback core: `MusicPlaybackService`, `PlayerController`, `MusicLibraryRepository`, `MusicLevels`.
3. Copy transfer server: `LocalMediaTransferServer`.
4. Copy Realtek tuning: `TvTuningProfile`, `TvTuningReceiver`.
5. Copy `MusicActivity` UI and wallpaper drawables.
6. Copy Central Remota: `RemoteCommandServer`, `RemoteCommandService`, then update its media imports.
7. Carry/replace `PadRawInput` and `DiagnosticsPanel`.
8. Merge manifest components/permissions and tests.
9. Build and TV-validate; do not disable Realtek by name.

## Verification notes

- This file was created with `write_file`; no source files were edited.
- No Gradle/build command was run for this task.
- No ADB/device connection was made for this task.
- Inventory content is based on file listing, grep, sed inspection, and manifest/resource inspection.