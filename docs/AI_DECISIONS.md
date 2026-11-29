# PHILCOOS ULTRA 777 — ARCHITECTURAL & DESIGN DECISIONS LOG

This document records architectural, performance, and design decisions agreed upon by the engineering team (Antigravity & Codex).

---

## DEC-001: Visual Design Framework — Glass & Aurora 2.0 on Android KitKat
- **Date:** 2026-11-21
- **Status:** APPROVED
- **Context:** The target TV runs Android 4.4.2 (API 19) with a PowerVR SGX544MP GPU and 512 MB physical RAM. Modern real-time blur shaders (`RenderScript`, multi-pass Gaussian blur) and VectorDrawable XML resources cause severe frame drops and Dalvik memory allocation overhead.
- **Decision:**
  1. Achieve the "Glassmorphic" look strictly through zero-cost static techniques: semi-transparent XML shape layers (`<layer-list>`), linear alpha gradient ramps, and 1.5dp frosted rim borders.
  2. Base card surfaces use `#14FFFFFF` (8% translucent white), borders use `#29FFFFFF` (16% translucent white), and focused surfaces use `#38FFFFFF` (22% white).
  3. High-contrast selection indicator uses an Electric Cyan border (`#00E5FF`) at 1.045x scale factor, respecting TV overscan safety zones (64dp horizontal margins).
  4. Bitmaps for photo wallpapers are strictly decoded as `RGB_565` (1.84 MB per 1280×720 image instead of 3.68 MB in ARGB_8888) with immediate recycling of unneeded bitmaps.
  5. UI canvas resolution is locked at 1280×720 progressive.
- **Consequences:** Near-zero GPU composition cost, zero GC thrashing during D-pad navigation, high legibility from 3 meters viewing distance.

---

## DEC-002: Iconography Standard — Material Design Symbols Extended
- **Date:** 2026-11-21
- **Status:** APPROVED
- **Context:** PhilcoOS requires clean, recognizable iconography for TV navigation (Live TV, HDMI, AV, Apps, Settings, Quick Controls, Weather).
- **Decision:**
  1. Standardize on Google Material Design Symbols Extended (Apache License 2.0).
  2. Implement icons via procedural path reuse (cached `Path` objects in `TvGlyphView`), optimized 9-patch assets, and vector-compatible color palettes without adding third-party heavy dependencies.
  3. Map symbols:
     - Live TV: `live_tv` / `tv`
     - Inputs: `settings_input_hdmi` (HDMI 1 & 2), `cable` / `settings_input_component` (AV RCA)
     - Apps Drawer: `apps` / `grid_view`
     - Quick Controls: `volume_up`, `volume_off` (mute), `brightness_medium` (picture brightness), `light_mode` (backlight), `tune` (system settings)
     - Weather: `wb_sunny` (clear), `partly_cloudy_day`, `cloud` (neutral fallback), `rainy` / `water_drop`.
- **Consequences:** Consistent, premium visual identity with zero APK bloat and full licensing compliance.

---

## DEC-003: Moonlight Android Client Selection for Game Streaming
- **Date:** 2026-11-21
- **Status:** APPROVED
- **Context:** Moonlight Android dropped support for API 19 (KitKat) in commit `17df152` (May 2023) by setting `minSdk 21`. Newer releases (v11.x, v12.x) fail to parse or install on Android 4.4.2.
- **Decision:**
  1. Target **Moonlight Android v10.11** (or v10.9) as the official compatible candidate (`armeabi-v7a`, `minSdkVersion 19`).
  2. Stream from Sunshine host using the GameStream protocol (RTSP + ENet) with conservative parameters: 1280×720 @ 30fps, H.264 Baseline/Main profile, 5–10 Mbps bitrate.
  3. Avoid HEVC streaming on the TV to minimize VPU decoding latency and buffer underruns.
- **Consequences:** Enables low-latency PC game streaming to the Philco TV without requiring operating system upgrades.

---

## DEC-004: SmartTube 32.80 First-Frame Latency Mitigation Strategy
- **Date:** 2026-11-21
- **Status:** APPROVED
- **Context:** SmartTube 32.80 experiences a 1.5–2 minute delay before visible playback on cold start due to BotGuard JavaScript execution in the legacy KitKat WebView (`PoTokenWebView4`) and subsequent ExoPlayer `dropOutputBuffer` cascading discards.
- **Decision:**
  1. Maintain SmartTube 32.80 Stable (`armeabi-v7a`) as the verified installed baseline.
  2. Do not attempt blind updates to newer experimental builds which may break KitKat WebView compatibility.
  3. Document the root cause: CPU saturation on the Cortex-A7 during BotGuard challenge execution causes video PTS to lag behind the audio clock, triggering `shouldDropOutputBuffer`.
  4. Ensure warm session reuse where possible to prevent re-triggering the 60-second BotGuard attestation penalty.
- **Consequences:** Realistic user expectations set; avoids bricking video playback with incompatible APK updates.

---

## DEC-005: Video Validation Protocol (AVC 720p30 Baseline)
- **Date:** 2026-11-21
- **Status:** APPROVED
- **Context:** Claims of 720p30 video capability must be grounded in physical measurement, not theoretical chipset specs.
- **Decision:**
  1. Stage 1: Local AVC 720p30 MP4 playback benchmark via MediaCodec / Stagefright.
  2. Stage 2: Measure actual rendered FPS and ensure `droppedFrames` rate is below 1%.
  3. Stage 3: Only after local playback passes, test and validate 720p stream profiles in SmartTube (itag 136).
- **Consequences:** Prevents phantom regressions and guarantees reliable multimedia playback.

---

## DEC-006: Realtek Physical Source Switching and OEM TV Activity Handoff
- **Date:** 2026-11-21
- **Status:** DEVICE-VALIDATED FOR ALL FIVE SOURCE ROUTES; EXTERNAL VIDEO SIGNAL NOT VERIFIED
- **Context:** OEM bytecode has more than one source-switch path. `SourceMenu.checkSource` persists `PlayingSource` then launches explicit `com.tsb.tv/.Tv_strategy` with `FLAG_ACTIVITY_NEW_TASK`. `KeyPadService.setSource` calls `TvManager.setSource(id)`, persists `PlayingSource`, then broadcasts `com.realtek.TVSignalAlarm.SourceChange`; the OEM TV app also provides `TvManagerHelper.setInputSource` on a worker thread. There is no single shared sequence in all OEM paths. The launcher combines the observed source call, persistence and source-change broadcast, then launches the explicit OEM activity and verifies `getCurLiveSource()` asynchronously. The reason the OEM activity is needed for visible video remains a hypothesis.
- **Decision:**
  1. For AV=5, HDMI1=18, HDMI2=17, Cable=1 and TV/AIR=27: call `TvManager.setSource(sourceId)`, persist `PlayingSource`, send the OEM source-change broadcast, then launch the resolvable explicit component `com.tsb.tv/.Tv_strategy` with `FLAG_ACTIVITY_NEW_TASK` only. Verify live source after launch without blocking the UI.
  2. Preserve PhilcoOS as persistent HOME and confirm the hardware HOME key returns from `Tv_strategy`.
- **Observed on device (QC05-r3):** All five source IDs were selected separately. `getCurLiveSource()` asynchronous logs and `PlayingSource` matched the requested ID; `Tv_strategy` was resumed. HOME returned to PhilcoOS with `mAlways=true`; final source was HDMI2=17. `TvManager.setSource` returns `false` in this firmware even when the subsequent live-source readback confirms the requested ID; do not interpret that boolean alone as failure.
- **Consequence:** Source routing and activity handoff are confirmed. Actual external picture/signal was not verified; do not claim video output from routing/readback alone.

---

## DEC-007: Realtek Physical Hardware Audio Mute via ApMute and Master Mute (superseded)
- **Date:** 2026-11-21
- **Status:** REJECTED AS A PHYSICAL-MUTE IMPLEMENTATION — API/UI READBACK WAS A FALSE POSITIVE
- **Context:** The original Quick Control Center used `TvManager.setMute(boolean)`. Reverse engineering identified `setApMute(boolean)` as the amplifier mute call. Runtime inspection found that this installed firmware exposes `setApMute` but does not expose `getApMute`; it does expose `AudioManager.setMasterMute(boolean,int)` and `isMasterMute()`.
- **Decision:**
  1. Call `TvManager.setApMute(muted)` and `AudioManager.setMasterMute(muted, 1)` when available; use `setStreamMute(STREAM_MUSIC, muted)` only as fallback. Read actual state back with `AudioManager.isMasterMute()` before updating the UI.
  2. Call `TvManager.setMute(muted)` only for tuner sources (source type 1/27), never as a substitute for the amplifier/system mute. This installed firmware lacks `TvManager.getApMute()`.
  3. Record source volume before/after. If mute changes it, restore with the OEM `AudioManager.setStreamVolumeForL4300` bridge and verify the restored value.
- **Observed on device (QC05-r3):** The quick-control button changed from “Silenciar” to “Ativar som” after `setApMute(true)` and master-mute readback `true`, then returned to “Silenciar” after `setApMute(false)` and readback `false`. Volume read 0 before/after. No audible program was playing, so speaker silence/restoration and nonzero-volume preservation remain acoustically unverified. The volume-restore-on-change path is implemented but was not triggered because volume did not change.
- **Consequence:** Device APIs and UI state are confirmed, but do not claim audible muting until checked with known content at nonzero volume.

### QC05-r4 correction (2026-11-21)
- User confirmed that the physical remote's mute indicator also changes while SmartTube audio remains audible. Therefore `setApMute`/`setMasterMute` state is not evidence of acoustic mute on this route. DEC-007's proposed implementation is superseded; neither method is used by the QCC media mute.

## DEC-009: QCC media-stream mute with saved-index recovery
- **Date:** 2026-11-21
- **Status:** IMPLEMENTED, SOFTWARE-READBACK VALIDATED, AND USER-REPORTED PHYSICALLY WORKING
- **Decision:** Treat mute as a `STREAM_MUSIC` volume-zero alternative, not an amplifier/HAL mute. Persist the exact positive media-stream index synchronously in SharedPreferences before setting zero with the OEM `AudioManager.setStreamVolumeForL4300(streamType=3, ...)` bridge. Do not overwrite the saved index while mute is active. Require exact zero readback before setting the active marker, and require exact saved-index readback before clearing it.
- **Recovery/input:** On Home resume, reapply zero when the active marker is persisted; retain the registered volume-change receiver while the launcher is paused/muted and reapply zero after volume-key changes. Consume volume up/down while the launcher is foreground and mute active so they cannot overwrite the saved value. The saved value survives process death/reboot through SharedPreferences; reboot recovery is implemented but only process termination/relaunch was exercised.
- **Evidence:** `TSB_Tv.apk` calls `setStreamVolumeForL4300` with literal stream type `3`; framework disassembly shows this method resolves the device for the supplied stream and updates its `VolumeStreamState`. Runtime QCC readback went 26→0→26; a volume-up event while muted was forced back to 0 without changing saved 26; after force-stop/relaunch the saved 26 and mute-active state recovered at stream index 0, then unmute restored 26. Final stream index restored to the pretest baseline 25.
- **Limit:** The direct listening condition during the agent-run QCC cycle was interrupted when Home took focus. The user subsequently reported that the volume-zero workaround physically worked. This is user-confirmed behavior, not an instrumented audio measurement; it remains a media-volume mute alternative, not native amplifier mute.

---

## DEC-008: Realtek Hardware Picture & Sound Parameter Integration
- **Date:** 2026-11-21
- **Status:** RESEARCH ONLY — NOT IMPLEMENTED OR DEVICE-VALIDATED
- **Context:** The UI lacked hardware picture (contrast, sharpness, picture modes) and sound controls (bass, treble, sound modes, 7-band EQ).
- **Decision:**
  1. Expose verified Realtek TvManager methods in the Quick Control Center:
     - Picture: `getBrightness()`/`setBrightness(int)`, `getContrast()`/`setContrast(int)`, `getSaturation()`/`setSaturation(int)`, `getSharpness()`/`setSharpness(true, int)`, `getBacklight()`/`setBacklight(int)`, `getPictureMode()`/`setPictureMode(int)`.
     - Sound: `getBass()`/`setBass(int)`, `getTreble()`/`setTreble(int)`, `getBalance()`/`setBalance(int)`, `getSoundMode()`/`setSoundMode(int)`, `getEqualizer(int freqHz)`/`setEqualizer(int freqHz, int val)`.
  2. Implement safe reflection with bounds clamping [0, 100] and hardware read-back validation.
- **Consequences:** Gives the user direct, low-level control of the TV's display and audio processors from the PhilcoOS launcher.

## 2026-11-21 — Compact weather and clock treatment

- Set the Home weather card to 420 × 86dp, right-aligned below system indicators. Keep live temperature, condition, city, and attribution; use a darker glass surface for photo-wallpaper contrast.
- Draw weather states with the existing native Canvas view, including sun, cloud, rain, fog, snow, and storm. Avoid SVG/PNG runtime decoding and new dependencies on API 19.
- Use white 38sp Roboto Light for temperature, 94sp Roboto Light for time, and 20sp Roboto Medium for the date beneath it.


## 2026-11-21 — Home clock and weather typography

Use a bundled static Lato Medium TTF for the Home/saver clock instead of a thin system face. It is a modest-weight display face, readable at TV distance, with no runtime dependency. Keep Android 4.4/API 19 compatibility; avoid newer `TextView` typography APIs. Recompose the weather card around only verified live fields (icon, city, condition, temperature), preserving the provider credit and current focus/click behavior. The style is iOS-inspired but remains integrated with PhilcoOS dark glass and Aurora accents.

## 2026-11-21 — Clock zone and Home alignment

- Use IANA `Etc/GMT+3` for a fixed UTC−3 display on this Android 4.4 TV. The `Etc/GMT` sign is intentionally reversed by IANA. On the actual device, setting `persist.sys.timezone=GMT-03:00` produced UTC+3 and a six-hour error; it was immediately corrected to `Etc/GMT+3`. Keep automatic clock (`auto_time=1`) enabled and automatic timezone (`auto_time_zone=0`) disabled to avoid restoration of the wrong region ID.
- Keep the Home date numeric but spell the weekday fully (`EEEE • dd/MM/yyyy`). Use the same Lato Medium face as the Home time, and optically inset the date by 8dp to align visible glyph edges. Right-align the source/OS label to the same right edge used by actions, status and weather card.
- Use the official Google Material Symbols Rounded SVG artwork rasterized as 96×96 transparent PNG for the seven WMO icon families used by this client. Preserve the original SVGs and Apache 2.0 license in `docs/assets/material-weather-reference/`. Source: https://github.com/google/material-design-icons.

## 2026-11-21 — Screensaver optical alignment

When a user reports the screensaver date/weather as visually right-shifted, apply an 8dp left optical correction to both rows while keeping the large time fixed. Permit child drawing beyond the centered content bounds to prevent clipping. The r3.10 attempt lacked that clip allowance and clipped the first date glyph; r3.11 corrects it. Keep both APKs preserved and treat r3.11 as current installed candidate.

## Idle policy decision — 2026-11-23
- Keep screensaver at 5 min. At idle 15/30 min set Realtek backlight to absolute 40/20, saving the original value once and restoring that same value on wake. Begin the 30-second warning at 59:30 so, without music, Realtek standby is requested at 60 minutes total.
- Do not request standby while the in-process music repository reports `PLAYING`; defer and show a fresh 30-second warning after playback ends if the one-hour idle deadline has passed. This uses the existing service/repository and adds no dependency.
- Physical timing/brightness and standby behavior remain unproven until observed on hardware. Never copy this Conscrypt-dependent APK into `/system`; package persistence after a prior power loss/reboot remains an open device-level issue.

## DEC-2026-11-23 — Restore the last TV input after boot

- Keep the feature opt-out from Quick Control Center, enabled by default. Save only a Realtek source ID confirmed by `getCurLiveSource()`; current valid IDs are 1, 5, 17, 18, and 27.
- At `BOOT_COMPLETED`, use the app's existing Realtek `TvManager.setSource()` bridge with delayed, bounded read-back retries. Do not launch `com.tsb.tv/.Tv_strategy` from the receiver, because the PhilcoOS Home must remain visible.
- This is a reversible app-level change; it does not modify firmware or partitions. Actual input restoration across a real reboot is still an open validation item, especially due to historical `/data/app` update fallback after reboot.

## DEC-2026-11-23 — Power controls require hardware-granted privilege

- Do not expose app-level shutdown/reboot actions unless the installed firmware grants the required protected permission or a documented OEM service accepts the request.
- Evidence: `DEVICE_POWER` is `signature|system`; the signed PhilcoOS APK requests it, but the PackageManager did not grant it on the updated system package; `pm grant` is explicitly disallowed. Prior `TvManager.standBy()` returned false. Therefore PowerManager reflection and UI actions remain unavailable; never present API invocation as physical success.
- The custom release was promoted to the existing `/system/app/PhilcoOS.apk` slot using the same signing certificate, with the previous APK backed up locally and on-device. No other firmware component was changed.


## TV_INPUT hold menu — offline candidate — 2026-11-23

- **Goal:** on the targeted `Smart_TV_Keypad` scan code `549` / keycode `TV_INPUT`, consume the OEM event before SourceMenu; on release inject one `DPAD_CENTER`, or after a held 5,000 ms open the PhilcoOS control menu once. Other keycodes/devices pass through unchanged.
- **Implemented:** policy copy adds the early `PhoneWindowManager.interceptKeyBeforeDispatching()` hook, exact device/scan-code checks, repeat/cancel handling, pending callback cancellation, short-click OK injection through the API 19 `InputManager`, and long-press launch of `MainActivity` with the menu extra. The app menu exposes Home; shutdown/restart rows are visibly unavailable because `DEVICE_POWER` was not granted and no OEM power mechanism is validated.
- **Artifacts:** `output/candidates/android.policy-tvinput-control-menu-20261123.jar` SHA-256 `B85A2771616C621AA321D39EA4D2D4BEDC355E4ACA3465B2095664A646F6C6AC`; `output/candidates/philco-home-tvinput-control-menu-20261123.apk` SHA-256 `BC5D6EFF14B059B0076C841D9DFF2179811227796D642DFA61540AA8A1E1FD94`. Original policy backup remains `output/backups/joystick-policy-baseline-20261123/android.policy.jar` SHA-256 `58CC4324C7F7AD44C5198747A3423D742B6517B45A8A6CAFCE709E9D1D44EC2E`.
- **Validation labels:** ANALYZED, IMPLEMENTED, COMPILED, OFFLINE_VALIDATED. Policy DEX assembled to version 035 and round-tripped through disassembly; required API signatures were found in the TV's Android 4.4 framework. APK `assembleRelease` succeeded, API 19 metadata, v1 signature and zip alignment verified. No device test was run.
- **Device/SCM:** no TV writes, installs, reboots, shutdown calls, or source changes in this task. Last documented TV state is PhilcoOS Home/system package, `PlayingSource=27`; live state not queried this task. Git branch/commit unavailable (workspace has no `.git`).
- **Risk/next action:** this changes boot-critical `android.policy.jar` behavior and is only a review candidate. Before installation, independently review the DEX diff, verify framework build correspondence and recovery procedure, then arrange a controlled device test. Do not install until recovery is proven. Physical validation is still required for immediate OK, five-second hold, menu, OEM selector suppression, and unaffected directions. Power-off/restart remain disabled.


## TV_INPUT candidate — final static review — 2026-11-23

- **Original vs candidate:** DEX dump of the preserved original and candidate shows `interceptKeyBeforeDispatching()` grew from 5,026 to 5,046 code units. The new guard is at method entry, before the existing OEM branch. `com.hikeen.xymenu.MyService.Start` occurs once in each DEX; the candidate consumes the exact targeted key event before reaching that existing OEM call. This rules out a second explicit SourceMenu start path in this policy DEX, not every possible external listener in the firmware.
- **No duplicate OK:** the handler has one `injectPhilcoOk()` call, reachable only on ACTION_UP after a held DOWN. It resets the held flag before injection; repeat DOWN events are consumed; cancelled UP and UP after long-press suppress OK. UP removes the pending callback. The 5,000 ms callback opens the menu and has no OK injection path. Static checks passed; simultaneous input/handler timing and physical behavior are not device-tested.
- **APK/JAR compatibility:** APK package/version is `com.philco.ultra777.home`, versionCode 777, target/min API 19. MainActivity is exported and `singleTask`. The APK DEX contains the exact menu extra used by the policy DEX. APK v1 signature verifies; certificate SHA-256 `b52e3604deca330788c71cca8031b25b4208a7b9af6f521ff162634e14f2f9aa`. Candidate policy JAR ZIP CRC and DEX 035 passed. Build already completed successfully; no source/build rerun was needed.
- **Recovery assessment:** original `android.policy.jar` is backed up locally at `output/backups/joystick-policy-baseline-20261123/android.policy.jar` (SHA-256 `58CC4324C7F7AD44C5198747A3423D742B6517B45A8A6CAFCE709E9D1D44EC2E`). A recovery path for a failure before Android/ADB becomes available has not been proven; correct on-device file ownership, mode and SELinux context have not been collected for a restore. Therefore the candidate is **not safe to install yet**. First validate a recovery route (for example, the device's supported USB recovery) and preserve the exact restore commands/metadata. No write/install/reboot was done.


## Recovery readiness for TV_INPUT policy candidate — 2026-11-23

- **Device evidence (read-only):** device `smart_tv001`, Android 4.4.2 fingerprint `realtek/rtd298x_tv001/...20170531.092306`; current `/system/framework/android.policy.jar` SHA-256 exactly matches local original backup `58CC4324C7F7AD44C5198747A3423D742B6517B45A8A6CAFCE709E9D1D44EC2E`. Live attributes from `ls -lZ`: mode 0644, owner/group shown as `bluetooth:bluetooth`, SELinux `u:object_r:unlabeled:s0`. Do not substitute staging metadata: factory archive metadata describes a different JAR (115,643 bytes, mode 0664, uid/gid 1006 `wubf`, different SHA-256).
- **Official USB availability:** Philco's official driver index has a software package under the exact `PH42F10DSGWA` model directory: https://drivers.philco.com.br/TV/CHANGHONG/PH42F10DSGWA/. The local firmware bundle includes `0.vmlinux.rescue.bin` and `install_a`; the inspected installer formats/recreates system/data and writes kernel/boot/microcode. This is broad firmware recovery/update, not a validated single-file rollback. A rehosted copy of the described original manual reports a Settings > Software Update (USB) route, but no update/recovery procedure was run.
- **Recovery mode:** `/system/bin/recovery` exists in the factory baseline; `/system/recovery-from-boot.p` and `/system/bin/fastboot` were absent on the live device. These facts do not prove how to enter recovery, whether it exposes ADB, or whether it can mount and restore one JAR. No recovery reboot was attempted.
- **ADB resilience:** live `adbd` is `/sbin/adbd`, started as an init service; `init.svc.adbd=running`, `sys.usb.config=adb`, and ADB over TCP is currently connected. Because adbd is an init process separate from SystemUI/system_server, it is likely to remain available for a SystemUI-only failure, and may remain during a framework crash while init/network/adbd survive. This was not fault-tested; loss of boot, Wi-Fi/network, init or adbd means ADB cannot be relied on.
- **Restore requirements:** the only empirically grounded attributes for this build are the current live values above; numeric UID/GID were not resolved and `/file_contexts` has no explicit `framework` mapping. A future restore must preserve the exact installed JAR bytes and its live metadata/context, not use values from the August staging archive. Those values alone do not establish a recovery command or safe offline restore mechanism.
- **Conclusion:** official USB firmware exists, but no official or tested file-level recovery path has been established. Do not install the policy candidate until a separate recovery method is verified (including entry procedure and ability to restore the original JAR when normal Android is unavailable). No writes, install, reboot or standby action occurred; TV remains on its existing PhilcoOS/system baseline.


## Rear physical D-pad event audit — STOPPED before patch — 2026-11-23

- **Identified nodes:** live `/dev/input/event2` is `Smart_TV_Keypad` (virtual input device, bus 0006, sysfs `/devices/virtual/input/input2`) with EV_KEY directions, POWER, MENU and code `0x225`. Separate `/dev/input/event0` is `venus_IR_input` (IR receiver, `/devices/virtual/input/input0`). The user has no functional remote, so event0 was not physically pressed. These are different devices; both keylayouts map Linux key code 549 to TV_INPUT, but event2 uses Generic.kl fallback (no `Smart_TV_Keypad.kl` found) while event0 has `venus_IR_input.kl`. `Realtek_Keypad_Device.kl` is a third named mapping and is not the live event2 name.
- **Code terminology:** live event2 reports EV=3 (EV_SYN + EV_KEY), not EV_MSC. The trace showed `EV_KEY 0225` DOWN/UP; 549/0x225 is the Linux EV_KEY code mapped by the keylayout to `KEYCODE_TV_INPUT`, not a separately observed hardware `MSC_SCAN` value.
- **Partial raw evidence:** `output/captures/rear-dpad-event-capture-20261123.txt` records event2 KEY_LEFT, KEY_DOWN, `0225`, and KEY_POWER events. The capture did not reliably mark which physical action produced every line; KEY_UP/RIGHT were not captured. During the user's requested central long press the TV powered off; `KEY_POWER` DOWN/UP appeared in the same trace. Do not repeat a long press to reproduce this.
- **OEM behavior:** exact current installed policy JAR is backed up and its SHA matches the TV. Its policy DEX has an OEM `com.hikeen.xymenu.MyService.Start` branch for TV_INPUT. The earlier candidate checks `Smart_TV_Keypad` and keycode 549 before that branch, so it targets event2 rather than the separate IR node. However, it does not intercept a `KEY_POWER` event. It therefore cannot yet be considered safe or sufficient for the rear joystick's hold behavior; the observed power-off path may bypass its TV_INPUT handler.
- **Status after user powered TV back on:** read-only ADB confirms boot complete; PhilcoOS MainActivity resumed, PackageManager path `/system/app/PhilcoOS.apk`, `PlayingSource=17` (HDMI 2). No source, system file, APK/JAR, or firmware was written; no build or install occurred. Previous candidates/backups remain unchanged.
- **Decision/next exact action:** no new candidate is generated. Before any implementation, capture a phase-marked **short central click only** on event2 to identify its event sequence without another long hold; then review policy handling of the observed KEY_POWER path. Up/right mappings also remain to be captured individually if needed. Until that evidence exists, preserve the current firmware behavior and do not install the earlier TV_INPUT candidate for this use case.


## Rear D-pad short-click / KEY_POWER analysis — 2026-11-23

- **Existing capture:** `output/captures/rear-dpad-event-capture-20261123.txt` is partial and has no action markers. It records event2 pulses for `KEY_LEFT`, `KEY_DOWN`, `EV_KEY 0x225`, and `KEY_POWER`; timestamps alone do not prove which events belong to one gesture. No `EV_MSC/MSC_SCAN` appeared. The user reports the TV turned off during that physical sequence; do not repeat a hold.
- **Live system confirmed read-only:** Android 4.4.2 KOT49H build 20170531; `/system/framework/android.policy.jar` hash matches the preserved original. `Generic.kl` maps EV_KEY 549→TV_INPUT and 116→POWER. event2 `Smart_TV_Keypad` has no matching named keylayout, so Generic.kl applies; `venus_IR_input` event0 is a separate IR device with its own layout, also mapping 549→TV_INPUT. The active input process is `/system/bin/keypad`; `com.cvte.keyservice` is separate.
- **OEM keypad evidence:** a read-only pull of the live 9,728-byte `/system/bin/keypad` (SHA-256 `FE908E30623A8B7CD2A9176CBDFD0219E6897AA41594FC15688C1963B81EF429`) contains strings `Smart_TV_Keypad`, `PIN_KEYPAD_SOURCE`, `PIN_KEYPAD_PWR`, and directional/menu pins. This supports native keypad handling but strings alone do not establish how a center hold maps to SOURCE or PWR. Live keyservice APK SHA-256 `157C87737441719CDF593831F10711D577329567E0862A3037045F5E75EFA236`; its DEX has no matching printable mapping strings.
- **Ordering / power route:** exact installed policy is the preserved DEX (`android.policy.jar` SHA noted above). Input policy calls `interceptKeyBeforeQueueing()` before `interceptKeyBeforeDispatching()`. Queueing handles Android keycode 26 (`KEY_POWER`) via the standard power-key state and `interceptPowerKeyDown/Up`; it schedules the resource-defined power-long-press callback. For `KEY_POWER` it also checks Realtek `GetBurnMode` and may send `com.hikeen.powerkey`, then checks TV scan/record/timeshift and CEC power options. This handling is earlier than the old TV_INPUT hook in `interceptKeyBeforeDispatching`, so that hook cannot prevent an earlier POWER action. The keylayout has no 5-second gesture mapping.
- **OEM shutdown association:** observed KEY_POWER pulses plus the user's report make the power path a concrete risk. Static evidence does not yet prove which center gesture generated those pulses or whether the native keypad service itself emits them after a hold. No global KEY_POWER suppression is acceptable.
- **Implementation decision:** no new candidate and no source changes. If the short-click trace confirms distinct event2 code(s), the possible safe design is a narrowly device-scoped early queueing filter for only the proven center gesture, while leaving IR and all directions alone; exact ability to infer a five-second hold depends on the raw event sequence and must be proven first.
- **Current state:** after the user powered the TV back on, read-only ADB confirmed boot complete, PhilcoOS MainActivity resumed, `/system/app/PhilcoOS.apk`, `PlayingSource=17` (HDMI 2). No device writes, install or reboot occurred.
- **Next test, pending explicit user confirmation:** start a timestamped `getevent -lt /dev/input/event2` capture, record the initial activity/source, ask for exactly one center tap with immediate release (no hold), stop capture immediately, then read final activity/source. No artificial input or IR event will be sent. Do not run until the user confirms.

### Captura autorizada: um toque curto no centro — 2026-11-23
- Arquivo: `output/captures/rear-dpad-short-center-20261123.txt`.
- Somente leitura em `/dev/input/event2` (`Smart_TV_Keypad`); captura limitada e encerrada após inatividade. Um toque breve produziu `EV_KEY 0225 DOWN` em `1795457876.153197` e `EV_KEY 0225 UP` em `1795457876.153253`, com `SYN_REPORT` após cada evento. Não houve `KEY_POWER` nem `EV_MSC` nesta captura.
- Leitura final da janela: `com.philco.ultra777.home/.MainActivity`; TV permaneceu online e `PlayingSource=17` (HDMI 2). Nenhum evento artificial, escrita na TV, instalação ou reboot.
- `Generic.kl` mapeia código Linux 549/`0x225` para `KEYCODE_TV_INPUT`. Assim, o toque central curto foi identificado no nível de entrada, mas **não foi convertido nem validado como OK/ENTER**. A janela Home em foco não comprova comportamento de OK nem exclui overlay OEM não refletido por esse campo.
- A associação de `KEY_POWER` vista na captura parcial anterior continua indeterminada. Não houve pressão longa e não se deve repeti-la nesta investigação.
- Próximo passo: revisar a implementação OEM a partir dessas evidências; qualquer captura adicional de interação física exige instrução específica. Nenhuma alteração/candidato de framework foi feito.

## Revisão estática do desenho de pressão longa — 2026-11-23
- **Artefato revisado, não instalado:** `output/work/tv-input-policy/smali/com/android/internal/policy/impl/PhoneWindowManager.smali` e `PhoneWindowManager$TvInputLongPress.smali`; candidato JAR `output/candidates/android.policy-tvinput-control-menu-20261123.jar`. O código local detecta `keyCode=TV_INPUT (0xB2)`, `isKeyPad()` pelo nome `Smart_TV_Keypad` e `scanCode=0x225`; intercepta em `interceptKeyBeforeDispatching()` antes do ramo OEM que inicia `com.hikeen.xymenu.MyService.Start`.
- **Fluxo proposto:** DOWN inicial agenda callback de 5000 ms; repetições são consumidas; UP cancela o callback e injeta um par `KEYCODE_DPAD_CENTER` (0x17) somente se não cancelado e o callback não marcou long press; callback verifica `held`, marca `longPressed` e abre uma vez a MainActivity com extra `JOYSTICK_CONTROL_MENU`. O evento original é consumido. Não há alteração explícita das quatro direções nem do ramo `KEY_POWER`.
- **Limitações estáticas:** não se demonstrou que uma pressão longa do hardware gere apenas `TV_INPUT`. `KEY_POWER` é processado em `interceptKeyBeforeQueueing()`, antes do gancho em dispatch; se o keypad emitir um evento POWER independente, esse desenho não o suprime por projeto. A captura autorizada de toque curto mostrou somente `0x225` DOWN/UP, portanto não resolve o comportamento de hold. Também não há validação de execução do timer, injeção de OK ou abertura do menu no aparelho. O ramo que consome DOWN sem agendar caso `mHandler` seja nulo pode perder um toque; deve ser revisto no diff final. A fronteira exata de 5 s depende da disputa entre callback e UP e não foi testada.
- **Conclusão:** a arquitetura é coerente para distinguir DOWN/UP de `TV_INPUT` sem atrasar o clique depois da soltura e bloquear o seletor OEM nesse ramo. Ainda não é seguro afirmar que cumpre o requisito de não desligar: isso depende de evidência de que o hold não gera `KEY_POWER`. Sem executar hold, essa evidência precisa vir de análise estática conclusiva do produtor OEM do evento; caso não seja possível, manter a instalação bloqueada.
- Nenhum arquivo Java, Smali, JAR, APK ou TV foi modificado nesta revisão; sem build, instalação, reboot ou teste físico. `git status` não está disponível porque `C:\PhilcoOS` não contém repositório Git (`fatal: not a git repository`).


## Análise estática do produtor OEM de teclas — 2026-11-23
- Artefato: cópia local somente leitura de `/system/bin/keypad`, ELF32 ARM little-endian, 9.728 bytes, SHA-256 `FE908E30623A8B7CD2A9176CBDFD0219E6897AA41594FC15688C1963B81EF429`. Tem imports dinâmicos, mas não símbolos completos nem fonte; não há driver `.ko`, fonte GPIO ou imagem de kernel/firmware correspondente entre os artefatos locais examinados.
- O binário contém strings `/dev/uinput`, `Smart_TV_Keypad`, `/dev/mem`, `/sys/realtek_boards/pcb_enum`, `PIN_KEYPAD_SOURCE`, `PIN_KEYPAD_PWR` e logs de repetição. Imports incluem `ioctl`, `write`, `mmap` e `usleep`. O código cria eventos uinput (`UI_DEV_CREATE`) e possui rotinas que escrevem pares EV_KEY DOWN/UP; uma usa Linux key code `0x74` (KEY_POWER), outra `0x225` (Generic.kl→Android TV_INPUT). Isso aponta fortemente para `/system/bin/keypad` como produtor do dispositivo virtual e eventos. Não prova qual configuração de pino chama cada rotina nem que segurar SOURCE vira POWER.
- O binário contém `Repeat_Count`, comparações/counters e `usleep` (incluindo 100 µs, 50.000 µs e 13.000 µs nos trechos examinados). Não foi possível associar limiar temporal a `PIN_KEYPAD_SOURCE`→`KEY_POWER`; não há prova de threshold de 5 s. O fluxo de configuração de pinos não ficou demonstrado de ponta a ponta. Esses sleeps/counters não provam duração de hold.
- A captura curta `output/captures/rear-dpad-short-center-20261123.txt` mostra `0x225` DOWN/UP separados por 56 µs. A captura anterior contém pulsos `KEY_POWER` e `0x225` em event2, mas sem marcadores de gesto. A duração do KeyEvent não representa comprovadamente o tempo físico pressionado. Assim, o timer candidato de 5 s iniciado no DOWN e cancelado no UP não está validado e provavelmente perderia o hold se o daemon continuar emitindo pulsos.
- Caminho Android: D-pad/pinos da placa → acesso OEM a GPIO/registradores (o daemon referencia `/dev/mem` e enumeração Realtek; driver/pino exato indisponível) → `/system/bin/keypad` escreve EV_KEY em `/dev/uinput` no `Smart_TV_Keypad` → kernel expõe evdev (`event2`) → EventHub → InputReader aplica Generic.kl (549→TV_INPUT/178; 116→POWER/26) → InputDispatcher chama `interceptKeyBeforeQueueing()` e depois `interceptKeyBeforeDispatching()`. TV_INPUT é interceptável antes do ramo SourceMenu em dispatch; KEY_POWER entra no tratamento de energia na fila.
- Em princípio, interceptar sem afetar outras fontes é possível em `interceptKeyBeforeQueueing()`, condicionado ao device ID/nome `Smart_TV_Keypad`, código de POWER e uma sequência central reconhecida; IR/outros dispositivos ficam fora. Hoje não há correlação segura demonstrada entre sequência do centro e POWER. Um filtro prematuro poderia suprimir um desligamento legítimo do keypad ou deixar passar o POWER do hold. Não alterar KEY_POWER até esclarecer o produtor.
- Decisão: causa temporal exata permanece não determinada; instalação de candidato segue bloqueada. Nenhum teste físico, escrita na TV, alteração de candidato, build ou reboot nesta etapa.


### Complemento: cópias de firmware e validade da análise — 2026-11-23
- A cópia lida da TV (`output/work/rear-dpad-audit-20261123/keypad`) tem SHA-256 `FE908E30623A8B7CD2A9176CBDFD0219E6897AA41594FC15688C1963B81EF429`. A baseline extraída e os dois estágios locais (`extracted/factory_baseline/system/bin/keypad`, `build/system_stage/bin/keypad`, `build/system_stage_slim/bin/keypad`) têm 9.728 bytes, mas SHA diferente e idêntico entre si: `A49D4456DDDD073714292596A0BC9691AB2B081C37BB24A9FA050C9EB302BB61`. As strings são semelhantes, mas não se deve transferir conclusões de temporização entre essas imagens e o executável instalado.
- Há também `CVTEkeypad` (9.752 bytes), com mensagens `press pwr`, `press Source` e `PIN_KEYPAD_PWR2`; seu hash é igual entre baseline e staging. Não foi encontrado script de inicialização textual que prove que esse binário é executado. `top` arquivado no diagnóstico anterior mostrou `/system/bin/keypad` ativo (PID 1801); não foi feita nova consulta ao dispositivo.
- O `system.emmc.tar` local contém ambos os executáveis. A busca por definições legíveis de `PIN_KEYPAD_SOURCE/PWR` encontrou referências nos binários `keypad`, `CVTEkeypad` e `TvServer`, sem arquivo textual de configuração/pinos identificado. `TvServer` contém strings de pins e `POWER_EN`, mas isso não demonstra que ele gere os eventos uinput do event2.
- Consequência: o caminho provável do produtor instalado é `keypad` → uinput → event2; criação do dispositivo e writes EV_KEY são sustentados pelo ELF instalado. O vínculo concreto entre registro/pino SOURCE ou PWR, gesto físico e código emitido segue não comprovado. Também não foi localizado o driver GPIO ou fonte correspondente ao build instalado; cópias de módulo/kernel do staging não substituem esses artefatos.
- Alternativas: (A) modificar `keypad` seria a camada que ainda pode ler pinos/estado, mas requer binário/fonte/configuração exatos, fluxo e recuperação; não recomendada agora. (B) framework só recebe os pulsos já sintetizados; filtro condicional no início de `interceptKeyBeforeQueueing()` poderia capturar POWER de event2, mas falta identificar uma sequência central estável para não suprimir energia legítima. (C) serviço Android comum recebe eventos já roteados e não tem um canal exclusivo do GPIO; não distingue a duração física sem interface OEM específica. **Recomendação:** nenhuma implementação até conseguir a correspondência da imagem instalada com a fonte/configuração do keypad ou um protocolo OEM documentado que preserve estado do botão.
- Sem teste físico, escrita na TV, edição/geração de candidatos, build ou instalação. Artefatos existentes preservados.


### Consulta read-only da configuração efetiva da placa — 2026-11-23
- ADB `192.168.0.71:5555` estava `device`; não houve interação física. `/system/bin/keypad` estava ativo (PID 1797) e `TvServer` ativo (PID 2037).
- `/sys/realtek_boards/pcb_enum` é uma **pasta** de parâmetros da placa, não um arquivo. Leituras efetivas: `PIN_KEYPAD_PWR=0x400000001`, `PIN_KEYPAD_UP=0x41f000001`, `PIN_KEYPAD_DOWN=0x427000001`, `PIN_KEYPAD_LEFT=0x408000001`, `PIN_KEYPAD_RIGHT=0x530000001`. Não existe entrada `PIN_KEYPAD_SOURCE` nem `PIN_KEYPAD_MENU` nesse diretório. Os valores são códigos opacos do firmware; não os decodificar como GPIO/registrador sem formato OEM.
- `/sys/class/gpio` não existe. `/sys/devices/platform/Venus GPIO` existe, mas a listagem mostrou apenas `modalias`, `uevent`, `driver`, `subsystem` e `power`, sem atributo de estado de pino. `/sys/devices/virtual/input/input2/uevent` identifica `Smart_TV_Keypad`; `MODALIAS` inclui key bits `0x74` e `0x225`. Isso expõe capacidades do dispositivo virtual, não estado elétrico atual. A leitura anterior de `/sys/realtek_boards/pcb_enum` como arquivo falhou porque era diretório; esta consulta corrigiu isso.
- Evidência combinada: a configuração da placa define um pin `PWR` e os quatro direcionais, enquanto o event2 virtual oferece `KEY_POWER` e `TV_INPUT`; o clique central curto observado ainda emite `0x225`. É plausível que o daemon interprete o pin PWR/centro e sintetize código conforme estado/repetição, mas a associação efetiva PWR→SOURCE/POWER e a duração do hold **continuam não comprovadas**. Não há interface sysfs encontrada para ler continuamente o nível físico do pino.
- O daemon tem thread de keypad, `usleep` e contadores `Repeat_Count`, compatíveis com leitura periódica/repetição; a implementação exata e o limiar não foram estabelecidos por causa do binário parcialmente stripped e falta de documentação da codificação `pcb_enum`.
- Decisão mantém bloqueio: não interceptar `KEY_POWER` até correlacionar a sequência física/origem; não modificar o daemon. Próximo passo estático necessário: documentação/formato Realtek de `pcb_enum` para este build ou fonte/mapa de placa correspondente ao firmware instalado, além do fluxo de estado/repeat do ELF live. Nenhum teste físico, escrita, instalação, build ou alteração de candidato.


## Comparação do keypad instalado com a baseline de firmware — 2026-11-23
- **TV (ADB, leitura):** fingerprint `realtek/rtd298x_tv001/rtd298x_tv001:4.4.2/KOT49H/eng.wubf.20170531.092306:eng/test-keys`; build date 31/05/2017; `ro.cvte.boardstr=TP.RT2984T.PB801`.
- **Baseline local mais próxima:** `extracted/factory_baseline/system/build.prop` e `firmware/package4/system.emmc.tar`, target `rtd298x_tv001`; build 4.4.2/KOT49H de 16/08/2017; `ro.cvte.boardstr=TP.RT2984T.PB801`. `firmware/config.txt` deixa `modelname`, `version` e `releaseDate` vazios. Mesmo board string/plataforma, porém baseline é posterior em ~11 semanas e não é o firmware instalado exato.
- **Comparação binária:** `/system/bin/keypad` lido da TV = 9.728 bytes, SHA-256 `FE908E30623A8B7CD2A9176CBDFD0219E6897AA41594FC15688C1963B81EF429`; daemon na baseline `A49D4456DDDD073714292596A0BC9691AB2B081C37BB24A9FA050C9EB302BB61`, também 9.728 bytes. Só 5 bytes diferem: um byte em offset `0x20a8` (na `.data`, palavra inicializada: instalado `5`, baseline `0`) e quatro bytes `0x2122–0x2125` no CRC de `.gnu_debuglink`. As seções `.text` e `.rodata` são idênticas byte a byte; portanto código/instruções e strings são iguais, mas o estado global `.data` diferente impede afirmar equivalência funcional até descobrir seu uso.
- O binário `build/system_stage/bin/keypad` e `build/system_stage_slim/bin/keypad` são idênticos à baseline A49D, não ao daemon instalado FE90. `CVTEkeypad` é outro executável; não há prova de que esteja ativo.
- **Configuração de placa instalada:** consulta anterior encontrou `PIN_KEYPAD_PWR=0x400000001`, UP `0x41f000001`, DOWN `0x427000001`, LEFT `0x408000001`, RIGHT `0x530000001`; `PIN_KEYPAD_SOURCE` não está presente. O arquivo de firmware local não fornece uma tabela legível que decodifique esses valores ou prove a mesma configuração para maio/2017. `board_id` exposto pela TV é `0`, insuficiente para derivar o mapa.
- **Conclusão:** baseline é um comparador forte para a implementação do daemon porque o código executável é igual, mas não substitui o build de maio/2017. O produtor parece ter a mesma lógica de código; o efeito da palavra `.data` diferente e a configuração GPIO efetiva do build instalado permanecem desconhecidos. Próximo trabalho estático: encontrar xref/uso da global inicializada em `0x20a8` e uma tabela de placa correspondente ao build de maio, ou outra imagem oficial exata. Sem alterações/candidato/build/instalação.


## ELF .data xref + firmware de maio — continuação estática — 2026-11-23
- **Endereçamento corrigido:** no ELF32, `.data` tem VA `0x3000`, file offset `0x2000`, tamanho `0xb0`. A palavra distinta começa em VA `0x30a8`, offset de arquivo `0x20a8`: `5` no daemon lido da TV e `0` na cópia 16/08. `.gnu_debuglink` CRC difere em `0x2122–0x2125`. `.text` (`VA/file 0x7d8`, `0xc48` bytes) e `.rodata` são idênticas.
- **Referências:** o ELF não tem `.symtab` completo. A análise Capstone das funções delimitadas pelo `.ARM.exidx` não encontrou referência PC-relative direta à VA `0x30a8`; o fluxo usa PIC/GOT e globals acessadas indiretamente (ex.: em `0xa28–0xa8a` há `SB` inicializado PC-relativamente e stores a globals `.bss`). Não foi possível provar que o inteiro `.data` em `0x30a8` seja variável lida/escrita, estrutura ou configuração, nem localizar todas referências indiretas com o ELF stripped. **Efeito sobre repetição, tempo, pinos, POWER/TV_INPUT e inicialização: não comprovado.** Não atribuir sem mais símbolos/mapa de relocação ou código-fonte.
- **Firmware exato:** arquivos locais de firmware identificáveis são da baseline 16/08/2017 (`rtd298x_tv001`, `TP.RT2984T.PB801`); nenhum pacote/imagem de 31/05/2017 correspondente foi encontrado. O metadata `firmware/config.txt` da baseline deixa modelo/versão/data de release vazios. O binário original May permanece sendo a cópia read-only coletada da TV, não uma imagem oficial May completa.
- **TvServer:** há uma cópia local coletada da TV (`.toolchain/tmp/TvServer-installed-20170531.bin`) e a variante de agosto no firmware. Strings de `TvServer` citam `PIN_KEYPAD_PWR` e direções; isso não prova que inicie/controla `/system/bin/keypad` nem que forneça os valores. Nenhum script de boot ou protocolo/socket/Binder compartilhado com o daemon foi confirmado nesta rodada. Os valores live `pcb_enum` continuam: PWR `0x400000001`, UP `0x41f000001`, DOWN `0x427000001`, LEFT `0x408000001`, RIGHT `0x530000001`; SOURCE/MENU ausentes. Significado/codificação permanecem desconhecidos.
- **Respostas:** byte `.data` influência D-pad — **não comprovada**; significado do PWR codificado — **não comprovado**; componente que associa pino a keycode — `/system/bin/keypad` é **provável** produtor uinput, associação pino→código exata não comprovada; duração física observável pelo daemon — **provável** no ponto de polling/memória mapeada, mas duração capturada no Android é apenas pulso; interface contínua de estado — não encontrada em sysfs padrão nem no nó `Venus GPIO`; timer OEM cinco segundos — não localizado/provado. Modificar framework ou daemon não é recomendado ainda.
- **Falta concreta:** fonte/símbolos do `/system/bin/keypad` instalado, mapa de hardware/decodificação `pcb_enum` para boardstr `TP.RT2984T.PB801` no build 20170531 e configuração de inicialização que vincule `TvServer` ao daemon. Sem isso, as relações solicitadas permanecem indeterminadas. Sem interação física, escrita, alteração de candidato, build ou instalação.


## Achado novo: TvServer instalado e decisão de camada — 2026-11-23
- **Artefato exato do build da TV já local:** `.toolchain/tmp/TvServer-installed-20170531.bin` (33.318.520 bytes, SHA-256 `9C6D30EE1E3B79BCC590FC374355EDA0B1CDFD098C4A10E6D7C6B5FD1EAB5F50`). É diferente da baseline de agosto (`77FAAB5D4B731AD147E6AB395E37427B87B5C033A4071DAABCBD7F2ED91223B2`).
- Strings internas do TvServer instalado incluem `KEYPAD_PARM%u=0x%8x`, `Valid keypad paramteter`, `powerMgr_setup_keypad_multi(unsigned int, long long unsigned int*)`, `PIN_KEYPAD_PWR` e direções, além de `/dev/venus_gpio`, `int getGPIO(int)`, `int setGPIO(int)`, chamadas/logs de debounce e interrupção GPIO e `TV_INPUT`. Isso confirma que o TvServer contém subsistema/configuração OEM de keypad/GPIO. **Não comprova** que ele inicia `/system/bin/keypad`, passa a configuração a esse processo, lê o centro continuamente ou oferece essa API via Binder/RPC ao app; não foi localizado um canal/export público.
- **Byte `.data`:** VA `.data=0x3000`, byte/palavra em VA `0x30a8` (offset `0x20a8`), valor 5 instalado/0 baseline. `.text`/`.rodata` idênticas. O ELF não tem `.symtab`; análise direta das referências PC-relative não achou xref para `0x30a8`. O código tem PIC/GOT e acesso indireto a globais/BSS; portanto isso **não é prova de que o campo não seja lido**. Significado e influência permanecem não comprovados. Evidência reproduzível: seções ELF (`readelf` equivalente), relocations `.rel.dyn` cobrem GOT em `0x2f80` e entradas `0x3008...`; nenhuma relocação aponta a `0x30a8`.
- **Hipóteses atualizadas:** (1) daemon lê o parâmetro PWR/GPIO e transforma nível/duração em pulsos TV_INPUT/POWER — provável, ainda sem fluxo de dados que ligue parâmetro a code emitter; (2) TvServer configura/consome parte do keypad via `KEYPAD_PARM` e `venus_gpio` — provável subsistema, integração com event2 não comprovada; (3) outro driver da placa produz eventos — possível, mas o event2 virtual e o processo `keypad` ativo favorecem daemon. Nenhuma hipótese foi eliminada por completo.
- **Decisão de arquitetura:** framework é inadequado para medir duração física no padrão já observado (DOWN/UP TV_INPUT de 56 µs); só poderia classificar uma sequência de pulsos depois de conhecer a cadência e POWER gerado. Serviço Android ordinário não tem acesso contínuo ao pino; TvServer pode ter acesso nativo GPIO, mas não foi identificada API autorizada/exportada. A camada mais apropriada para um timer confiável é a que lê o nível GPIO (provavelmente keypad/TvServer), mas ainda não se pode escolher entre patch do daemon ou interface do TvServer sem mapear `KEYPAD_PARM` e fluxo de inicialização/configuração.
- **Futuro menor conjunto de mudanças, condicional:** depois de comprovar o produtor e a configuração exatos, interceptar somente a tecla central na camada de origem, atrasar o evento curto até UP, ao atingir 5 s emitir uma ação/menu apenas uma vez e suprimir o POWER derivado do mesmo gesto; deixar os 4 direções e POWER de outras origens inalterados. Nenhum patch foi feito nesta rodada.
- **Risco restante / artefato que bloqueia decisão:** falta o mapa/schema OEM de `KEYPAD_PARM`/`pcb_enum` para `TP.RT2984T.PB801` build 20170531 e uma referência de fluxo que conecte esse parâmetro e estado do pino aos eventos `0x225`/`0x74` (fonte, mapa de símbolos ou descompilação conclusiva do produtor). Sem isso, a arquitetura de origem é preferível em princípio, mas o componente exato não pode ser selecionado com segurança.
- Sem interação física, escrita na TV, modificação de código/candidato, build ou instalação.

## Evidência nova: KeypadService e xrefs Thumb — 2026-11-23
- Init instalado confirma KeypadService /system/bin/keypad em class core, root/shell e ativo. TvServer é processo separado iniciado pelo oneshot tvserver-setup; comunicação entre ambos não foi demonstrada.
- Thumb do daemon confirma parser de /sys/realtek_boards/pcb_enum (0x118c), mmap de /dev/mem (0x132c), wrappers de leitura/escrita (0x140c/0x13f8) e loop de sete registros (0xa28, stride 0x18) antes da emissão em uinput. A duração física pode ser medida na camada daemon.
- .data VA 0x30a8 é lida: campo cmd (+0x10) da linha PWR em 0x3098; instruções 0xac8, 0xad2, 0xb26. No dispatcher 0xc3a, cmd 5→TV_INPUT 0x225, cmd 1→POWER 0x74; SOURCE e PWR contêm 5. A transição de hold para cmd 1 não foi provada.
- **Decisão:** reconhecer hold no produtor que amostra o estado, não no framework que recebe o pulso de 56 µs. **Bloqueio:** falta schema/código OEM que mapeie pcb_enum/KEYPAD_PARM ao pino central da placa/build e explique eventual transição para cmd 1. Não bloquear POWER globalmente.

## Decisão: origem do estado contínuo do PWR — 2026-11-23
A análise do ELF instalado identificou o caminho `pcb_enum` → descritor da linha PWR → amostra periódica em `/dev/mem` → campo cmd da tabela → dispatcher uinput. Para PWR, o cmd é 5/TV_INPUT e o modo é 0. O ramo `counter > 119` apenas grava o marcador global `0x3514`; não altera o cmd para 1 nem chama o dispatcher. A taxa nominal de retorno do loop é 13 ms, então esse marcador não corresponde a 5 s. O caso genérico cmd1→KEY_POWER não é alcançável a partir dos sete cmd estáticos instalados no fluxo analisado.

**Decisão:** não produzir candidato nem interceptar/bloquear KEY_POWER. A amostragem do daemon é o ponto tecnicamente mais adequado para uma futura medição monotônica, mas só após obter o kernel/mapa de hardware exato e identificar a origem do desligamento anterior. A hipótese de ADC ladder é apenas provável. Relatório e endereços: `docs/REAR_DPAD_KEYPAD_REVERSE_ENGINEERING_20261123.md`.

## KEY_POWER pelo hold central: status após análise dos produtores — 2026-11-23
A rota PWR→cmd1 existe comprovadamente no ELF legado `CVTEkeypad`, mas sua execução na TV não está comprovada e não há serviço local apontando para ele. No `/system/bin/keypad` ativo, PWR→cmd5 e o marcador após 119 amostras não chega a um consumidor nem emite cmd1. A captura parcial event2 registra KEY_POWER e a TV desligou, portanto o risco é real, porém a origem/gesto permanecem desconhecidos. **Manter qualquer bloqueio/instalação suspenso** até obter o kernel de maio com símbolos/fonte do driver e rastrear o produtor ativo.

## DEC-2026-11-23 — Home edge navigation to Music
- **Status:** Implemented in a local candidate; device validation pending.
- **Decision:** Keep the eight-card Home dock unchanged. When Ajustes has focus, RIGHT opens the existing full-screen MusicActivity; repeated RIGHT events are consumed, the center button still opens Quick Controls, and returning from Music restores focus to Ajustes. The Ajustes subtitle shows → Música as a compact cue.
- **Reason:** This gives Music a second-page feel without adding a ninth card, shrinking the established tiles, or changing the Home layout. It stays in the app layer and uses the existing API 19-compatible Activity.
- **Evidence/limit:** candidate output/releases/philco-home-home-music-right-page-20261123.apk; SHA-256 7D28138D73CEEA1CF6F36CE0D9EC7F27AEDAFD86F58B49F0DDC14FE685F68513. Build, v1 signature and zip alignment passed. Navigation has not yet been tested on the TV.
### DEC-2026-11-23 refinement — transition motion
The user clarified that RIGHT from focused Ajustes must feel like paging horizontally into Music. The existing Activity route is retained, with paired 260 ms decelerating translations (Home left / Music from right; reverse on Back). This is a brief transition only; no always-running animation or blur is introduced. Device appearance remains unverified.
## DEC-2026-11-23 — Lightweight Home Dynamic Bar
- **Status:** Implemented and compiled locally; TV installation pending because ADB went offline.
- **Decision:** Show a small graphite/gold now-playing row below the Home weather card only while the playback repository reports PLAYING or PAUSED. Include a 2D music glyph, truncated track title and state. Hide it when inactive. Reuse PlayerStateRepository.Observer, subscribe only while MainActivity is resumed, and perform no periodic UI polling or album-art decoding.
- **Reason:** Adds the useful “now playing” affordance of newer TV interfaces while keeping the resource cost small for this Android 4.4.2 device. Existing Wi-Fi, volume and weather indicators remain in place.
- **Evidence/limit:** candidate output/releases/philco-home-dynamic-bar-20261123.apk, SHA-256 77BA251A817EA92EFE5F452D215B155EBA69DA31557BAE9949E20ECF65B9CC0B; compile and package checks passed. ADB was offline before install, so visual appearance and observer behavior are not device-validated.
## DEC-2026-11-23 — instalar Music slide + Dynamic Bar
- **Decisão:** atualizar o app do sistema usando o mecanismo normal de instalação de APK, mantendo `/system/app/PhilcoOS.apk` intocado. A assinatura do candidato corresponde à instalação prévia.
- **Resultado:** instalação `adb install -r` concluída. APK ativo em `/data/app/com.philco.ultra777.home-1.apk`, SHA-256 `77BA251A817EA92EFE5F452D215B155EBA69DA31557BAE9949E20ECF65B9CC0B`, igual ao candidato local.
- **Recuperação preservada:** APK anterior em `output/backups/PHILCOOS_DYNAMIC_BAR_DEPLOY_20261123/PhilcoOS-installed-before-update.apk` (SHA-256 `8958C7A896E191ADB63D55D3E74B31B7C64F27ED96A86229BF53D53E38A4934F`).
- **Limite:** confirmar instalação não confirma visualmente o comportamento. Navegação, barra em PLAYING/PAUSED e composição na tela aguardam validação no aparelho.

## DEC-2026-11-23 — Music UI r2, foco TV
- **Decisão:** reorganizar Música em faixa atual compacta à esquerda, biblioteca à direita e player unificado no rodapé; manter a lista local e os comandos já existentes.
- **Referência de hierarquia:** Apple Music na TV prioriza “Now Playing” e acesso às faixas; Spotify na TV organiza conteúdo para navegação à distância. A adaptação evita dependências visuais ou APIs dessas plataformas.
- **Restrições aplicadas:** Java/Views API 19, capa fallback 2D em gradiente, sem blur, PNG novo, animação contínua ou biblioteca extra. A navegação com D-pad foi preservada e visualmente verificada.
- **Resultado:** candidato `output/releases/philco-home-music-ui-redesign-r2-20261123.apk`, SHA-256 `6F2B844069BA318B3C231346722D55BF55709339637A018DDB4B4D4259F403FD`; instalado e confirmado por hash. Evidências visuais em `output/captures/philcoos-music-ui-redesign-r2-20261123.png` e `output/captures/philcoos-music-back-home-20261123.png`.
- **Limite registrado:** capas reais de álbum ainda não são carregadas; integrar uma única miniatura RGB_565 redimensionada será tarefa separada, caso necessária.

## PHILCO-MUSIC-GLASS-003 — adaptação da referência Dribbble — 2026-11-23
- **IMPLEMENTED / COMPILED / INSTALLED:** adaptei a linguagem de vidro translúcido à página Música: wallpaper visível através de scrim mais leve, cartões fumê com borda fina e controles transparentes. Mantive somente a biblioteca local real e a faixa atual; não adicionei recomendações, artistas seguidos ou catálogo fictício. API 19/Views nativas; sem blur.
- APK `output/releases/philco-home-music-glass-r3-20261123.apk`, SHA-256 `83EEF63CE2C23100B1BA855057F04E649C120B54EFD984E19F1ADA5A80BBAFF6`; `adb install -r` retornou Success. Captura na TV: `output/captures/philcoos-music-glass-r3-20261123.png` (1280×720), TV acordada.
- **VISUALLY_CONFIRMED:** o fundo da paisagem agora aparece através dos painéis e o texto permanece legível. Backup prévio do r2 permanece em `output/backups/PHILCOOS_MUSIC_UI_REDESIGN_20261123/PhilcoOS-installed-music-redesign-r2.apk`.


## DEC-2026-11-23 — cores e atualização da tela Música
- Manter identidade dourada com dourado champanhe (`#E5C36B`) e dourado claro de foco (`#F3DA88`), sobre superfícies navy/grafite translúcidas. O dourado fica em acentos, foco e ícone; evitar painéis dourados extensos.
- Aumentar rótulos pequenos dos controles para leitura a distância. O símbolo musical usa a fonte padrão do Android para evitar falta do glifo da fonte de título.
- Atualizar seekbar/estado a cada 1 s enquanto Música está ativa, em vez de 500 ms. O callback é cancelado no `onStop`; manter playback e biblioteca sem alterações.
- Resultado r7 instalado e visualmente confirmado; sem medição comparativa de CPU ou RAM, portanto não alegar ganho quantificado. APK SHA-256 `E3127E2ED293A007163A22134EC97A8F54F9C5A845499458CD8A7521B9C65EF0`.

## PHILCO-MUSIC-REFERENCE-UI-005 — reprodução da referência — 2026-11-24
- **IMPLEMENTED / COMPILED:** adaptei a tela existente com cabeçalho PHILCOOS Música, abas, cartões translúcidos sobre o wallpaper já usado, faixa atual, lista real da biblioteca e faixa inferior de reprodução. Busca filtra MediaStore; recomendações fictícias foram substituídas por atalhos de faixas locais reais. D-pad tem ligações explícitas entre abas, lista, cartões e player.
- Reprodução, serviço e controlador foram preservados. `PlayerController.java` SHA-256 `79FCE90283DCCF7EBAD0F8160130150A62D00C70665ABECF4ED26459357DE8E1`; `MusicPlaybackService.java` SHA-256 `55741EE121725E55EC0B46188ABAC7DE9BFBE11DEA025133C0158361DE67881F`.
- Controle de volume usa AudioManager e integração Realtek já existente; ícone vetorial leve muda de um arco para dois em 50% e mostra mudo. Relógio real atualiza por eventos do sistema. Sem assets de fundo novos, blur ou dependências novas.
- **COMPILED:** APK `output/releases/philco-home-music-reference-20261124.apk`, 1.894.589 bytes, SHA-256 `3C216E85EB6FCA75807375211429D7FCD48DDA7AFBDA56D264ED454CECBDB092`; pacote/versionCode existentes, minSdk/targetSdk 19. `assembleRelease --offline`, zipalign e verificação da assinatura v1 passaram; certificado PhilcoOS existente. `lintVitalRelease` passou durante o build.
- Backup do fonte anterior: `output/backups/PHILCO_MUSIC_REFERENCE_UI_20261124/MusicActivity.java.before-final-ui`, SHA-256 `944A090453F8588A7610855A3745489599546DF3CE33C95D649E1EF17E2BFFCE`.
- **Não instalado:** sem validação visual ou funcional na TV. Reprodução, foco remoto, busca e volume precisam de confirmação no aparelho; a compilação não prova comportamento físico.

## PHILCO-MUSIC-REFINE-006 — geometria e estados da biblioteca — 2026-11-24
- Abas calculadas para x=356–924 na tela 1280×720/160 dpi; início dos painéis y=141; cards y=567–609; player y=609–687. Painéis mantêm proporção 43/57. `recTitle` agora mede 88 dp, com 78 dp de conteúdo interno e folga de 10 dp. Cards ficaram compactos (42 dp) para cumprir a restrição de não sobrepor o player; são menores que na referência.
- Biblioteca agora distingue carregamento, vazio, busca sem resultados e falha do MediaStore. Cursor é fechado em `finally`; consulta nula/erros são exibidos como falha e dados parciais descartados.
- Nenhuma mudança no backend, serviço, manifesto, build.gradle ou launcher. Backup do fonte anterior: `output/backups/PHILCO_MUSIC_SURGICAL_REFINEMENT_20261124/MusicActivity.java.before-refinement`, SHA-256 `6447FC287EB19F3D5F376FDC95CA79323DCFDC282684F406063AF0FFB91975A6`.
- APK `output/releases/philco-home-music-refined-20261124.apk`, 1.894.941 bytes, SHA-256 `522EC416A1DE12F12CB8445F7728ADD9962C4E95B242634C9F78243F864C1D77`. Build offline, `lintVitalRelease`, zipalign, assinatura v1, package/minSdk/targetSdk e equivalência do `classes.dex` ao intermediário atual verificados.
- Não instalado nem capturado na TV. A versão visual ainda precisa de comparação física; cards compactos são a diferença intencional principal.

## 2026-11-24 — refinamento final do player e recuperação Home
- Decisão: manter MediaStore/MediaPlayer e os serviços atuais; corrigir somente a camada de apresentação e interação em `MusicActivity`.
- D-pad/setas no seek controlam imediatamente a posição; volume permanece na tela Música e não exibe sobreposição cobrindo a interface. Nível final solicitado: 7.
- A recuperação de substituição do pacote é tratada dentro do próprio app; não altera HOME preferido, Haier, system_server nem partições. A retomada OEM do Haier durante indisponibilidade temporária do HOME é hipótese apoiada pelo histórico, não causa definitiva comprovada.
- Sem integração de catálogo/contas Spotify, Apple Music ou Amazon: escopo validado é reprodução da biblioteca local.

## DEC-2026-11-24 — integração do Philco Music Pro
- Reutilizar `MusicPlaybackService`/`PlayerStateRepository` para a barra inferior e o mini-player da Home; manter uma única fonte de estado de reprodução.
- Adotar as melhorias compatíveis do código revisado: filtro sem diacríticos, atualização da biblioteca com observador debounced, snapshots imutáveis para a UI, favoritos e histórico simples. Não copiar estrutura de streaming online, gerar recomendações fictícias, adicionar dependências ou redesenhar o backend.
- O visual premium é voltado ao controle remoto em 1280×720/API 19; animações e decorações contínuas ficam limitadas. A lista real continua baseada em MediaStore.
- Build e instalação do candidato passaram. A validação visual e funcional na TV está pendente após ADB encerrar a conexão; não alegar aprovação de UI/controles.

## DEC-2026-11-24 — integração seletiva do diff Qwen
- Aplicar as correções de lifecycle/estado do player e do foco Home que foram confirmadas contra os fontes locais. Preservar o backend e `MediaStore`.
- Manter o timer visual em 1 s para reduzir wakeups; não adotar a versão 500 ms sem medição que demonstre necessidade.
- Não usar `unbindService()` quando `bindService()` informa falha: sem vínculo válido, a chamada apenas lança `IllegalArgumentException`, que seria ignorada; não corrige vazamento.
- Não alterar configuração de orientação/`configChanges` no manifesto, pois não foi demonstrada necessidade e o layout TV já está em paisagem.
- Código compilado e APK assinado/alinhado. Sem validação de dispositivo; preparar testes antes de instalação.

## DEC-2026-11-24 — Volume + deve sair do mute persistido
- A Home consumia Volume + e Volume − durante mute persistido e o receiver forçava `STREAM_MUSIC=0` após mudanças de volume. Esse ciclo podia impedir o áudio de voltar.
- Decisão: o primeiro Volume + restaura o nível pré-mute; após confirmação, limpa o mute persistido. Repetições e soltura dessa tecla são consumidas. Volume − não altera o valor salvo.
- Um volume positivo recebido durante a tela do player também é tratado como saída explícita do mute; a Home restaura o nível salvo e remove o estado para não silenciar novamente.
- A recuperação do mute ao iniciar/reabrir o app permanece. A instalação e validação física desta correção ficam para etapa autorizada.

## DEC-2026-11-24 — integração seletiva de PHILCO_MUSIC_refeito
- Integrar album/genre/tags e fallback de metadados na biblioteca existente, sem substituir o serviço de reprodução nem introduzir dependências.
- Evitar o custo do ZIP recebido que tentava abrir um `MediaMetadataRetriever` por faixa: ler tags incorporadas apenas quando título/artista/álbum faltarem; construir o índice de gênero em lote pelo MediaStore.
- Corrigir o fallback do artista para nome de arquivo independentemente de o título já estar preenchido.
- Preservar funcionamento se tabela de gênero ou metadados incorporados não estiverem disponíveis. A busca continua usando os campos presentes.
- API 19 checada na tabela local de versões de API; compilado e validado offline, sem instalação na TV.

## DEC-2026-11-24 — restauração segura do volume no player r5
- Guardar o último volume audível em preferência própria do player, além da preferência temporária de mute; isso permite recuperar um nível conhecido mesmo se o estado de mute for perdido entre telas ou reinicialização do processo.
- Quando o volume atual for zero, Volume+ restaura o valor conhecido; o ajuste positivo limpa o mute persistido. Valor máximo continua limitado pelo AudioManager.
- O player/service original permanece como backend. A implementação foi compilada, atualizada com `adb install -r` e validada de 0 para volume 7. O mute acionado pelo botão gráfico não foi confirmado com o teste disponível.

## DEC-2026-11-24 — Music UI r6: separar volume, busca e transporte
- Não misturar teclas de volume com navegação do foco. Consumir o primeiro DOWN de Volume+/− no dispatcher; não solicitar foco no slider a cada mudança.
- Abrir o slider por um controle explícito e deixar BACK fechar esse painel. No slider, esquerda/direita ajustam volume; no seekbar, esquerda/direita continuam fazendo seek.
- Botões de reprodução usam ícone e rótulo lado a lado em tamanho de leitura à distância. Fila, aleatório, repetição, detalhes e favorito ficam agrupados no menu “Mais”, sem ícones pouco claros na barra principal.
- Capas consultadas por albumId e metadados embutidos apenas na arte principal; execução assíncrona, RGB_565 e LRU de até 3 MiB. Serviço/backend preservados.
- r6 compilado e assinado, porém não instalado: ADB da TV caiu. Validar layout, volume e custo das capas na TV antes de declarar conclusão visual/funcional.

## DEC-2026-11-24 — manutenção direcionada do Music r6.1
- Corrigir o loader para sempre tentar arte do MediaStore; `allowEmbeddedMetadata` controla apenas o fallback de imagem embutida.
- Incluir tamanho solicitado na identidade da entrada de cache para que arte de 120/160 px não seja reutilizada em 480 px.
- Limitar pedidos pendentes de capa a 16 numa única thread; descartar o pedido mais antigo em sobrecarga para proteger a responsividade em hardware de pouca memória.
- Proteger callbacks completion/error com identidade de instância, como o callback prepared já fazia.
- Manter `MusicPlaybackService` e a lógica de reprodução existentes; r6.1 deve ser atualização do app e precisa de validação física antes de considerar resolvido.

## DEC-2026-11-24 — dispensar Central de Controle no standby
- Manter uma referência ao diálogo da Central de Controle e fechá-lo em `ACTION_SCREEN_OFF`, `Activity.onPause()`, antes do `TvManager.standBy()` automático e antes das ações de energia PowerManager da Home.
- `onPause` é fallback para mudanças de atividade; `ACTION_SCREEN_OFF` cobre tela apagada sem mudança de Activity. As rotas próprias fecham antes da chamada do middleware.
- Não chamar `goToSleep()` adicionalmente, não mudar a tecla de energia e não alterar HOME.
- Atualização instalada com backup/hash preservados. O evento de standby físico não foi provocado; validar no próximo ciclo natural antes de chamar `DEVICE_VALIDATED`.

## 2026-11-25 — Philco Music: decisões básicas de usabilidade
- **Fila única no serviço:** escolhida para Home e MusicActivity controlarem a mesma sequência sem recriar players nem depender de a Activity estar visível. O serviço mantém tracks atuais, shuffle/repeat e histórico curto em memória.
- **Faixa anterior:** posição real `MediaPlayer` é a fonte. `<45.000 ms` volta à faixa anterior; `>=45.000 ms` reinicia; pressionar novamente após reinício vai à anterior. A flag pendente cobre a latência assíncrona do seek.
- **Seek:** foco navega com esquerda/direita; OK entra em modo de ajuste, cima/baixo alteram ±10 s, BACK sai e retorna ao controle de origem. Isso evita scrubbing acidental.
- **Áudio:** não aplicar pré-amplificação. Reassumir Audio Focus e limpar atenuação temporária na retomada; a diferença em relação a HDMI requer teste acústico controlado.
- **Reversão local:** fontes anteriores copiadas para `output/backups/PHILCO_MUSIC_BASIC_UX_20261125/source-before/`; hashes constam nos resultados. Sem edição de sistema e sem instalação.

## 2026-11-25 — revisão da fila do Philco Music
- A lógica pura `PlaybackQueue` foi separada do serviço para permitir testes determinísticos da fila e do histórico sem Android.
- A integração mantém a API pública do serviço/controlador e o limiar de 45 s para “Anterior”. A proposta externa de 3 s foi rejeitada por contrariar a regra funcional vigente.
- Não integrar cache de metadados nem auto-skip nesta mudança: são alterações de comportamento/armazenamento fora do mínimo necessário.
- TV não foi consultada nem alterada; o APK novo é apenas candidato local.

## 2026-11-25 — revisão dos patches Qwen
- Aplicar somente correções confirmadas na fonte atual; não trocar arquivos completos por versões que precedem a fila atual.
- A fila é copiada pelo serviço para armazenamento próprio; uma cópia extra na Activity não corrige alias no código atual.
- Mantido o limiar anterior de 45 s. O serviço Qwen com 3 s foi rejeitado.
- Corrigidos volume repetido ao segurar, persistência da faixa após troca de estado, saída do modo seek, seleção da primeira faixa e foco acima da lista. Relógio da Music sincronizado com UTC−03:00 da Home; volume exibido em porcentagem.
- Métodos auxiliares não removidos nesta etapa: não havia evidência de defeito ativo que justificasse refatoração.

## 2026-11-25 — redesenho visual da tela Música
- Direção visual: usar o wallpaper como atmosfera com escurecimento suficiente para leitura; cartões em carvão translúcido com contorno dourado discreto; ouro restrito a foco/ação primária; a biblioteca e a faixa atual recebem prioridade sobre decoração.
- Navegação mostra apenas destinos implementados: Ouvir agora, Biblioteca e Tocando. Não exibir abas de conteúdo que não existe.
- Barra inferior usa transporte visual sem texto minúsculo abaixo dos botões, seek amplo e volume/opções à direita.
- Mudanças limitadas à `MusicActivity`; backend, permissões, sistema, firmware e dependências não alterados.
- O candidato ainda requer revisão visual real em 1280×720 antes de ser tratado como concluído.

## 2026-11-25 — patches visuais Qwen para Philco Music
- Os onze arquivos recebidos incluem snippets independentes; não substituir a Activity inteira por versões de outra paleta.
- Adaptar o gradiente/capa para uma amostra pequena da arte hero, escurecida e aquecida com dourado PhilcoOS. Atualizar também quando a arte vier do cache ou thread de trabalho, e resetar quando faltar capa para evitar cor residual.
- Exibir o thumb do seek somente quando focado ou em modo de ajuste. Separador reduzido para não competir com conteúdo.
- Lógica de biblioteca/player/volume da versão Qwen não trouxe correção confirmada acima do código atual; backend mantido.

## 2026-11-25 — validação de instalação Qwen UI fixes
- Atualização por `adb install -r` autorizada e concluída; hash verificado antes. Sem limpar dados ou alterar preferência HOME.
- Após instalar, confirmar `mAlways=true` para PhilcoOS e deixar MusicActivity aberta. Captura real 1280×720 salva em `output/captures/philco-music-qwen-visual-fixes-device-20261125.png`.
- Não iniciar faixa nem mudar volume durante o teste visual. Se não houver faixa ativa, seek fica desabilitado e seu thumb não pode ser validado ainda.
- Nenhuma mudança de backend é justificada pelo teste visual isolado.

## 2026-11-25 — música, wallpapers, transferência e ajuste Realtek
- Buscar recebe foco explícito à direita de Tocando e mostra preenchimento dourado claro. A linha da biblioteca selecionada fica sobre carvão aquecido com contorno dourado e texto claro; evita texto preto sobre fundo escuro e não usa animação de cor.
- O menu de três pontos contém “Receber do celular”. Foi preferido um receptor HTTP pequeno, com código temporário, limite de tamanho, tipos e extensões permitidos, gravação apenas em pastas públicas de música/foto e servidor encerrado ao fechar o diálogo. Nenhum APK de terceiros foi instalado. A versão atual de LocalSend não suporta API 19; não depender de builds espelhadas sem assinatura/origem verificável.
- Dez fotos fornecidas foram otimizadas para 1280×720/JPEG qualidade 87 e adicionadas às cinco já existentes. Manter uma imagem RGB_565 ativa; Home ambiente roda a cada 7 min e Música a cada 10 min.
- A barra ambiente mostra faixa, artista, estado e progresso durante playback/pausa. É parte do screensaver luminoso, não do standby elétrico com tela apagada.
- EQ User moderado: +8 a +11 pontos em presença/agudos (3–10 kHz) e treble 58, graves 52, balance intocado. Picture mode User 0 com brilho 50, contraste 55, saturação 52, nitidez 12. Não alterar backlight. Reverter apenas pelo snapshot salvo via ação RESTORE; retorno ainda não foi executado nesta etapa.
- Não alterar `PlayerController` nem `MusicPlaybackService`; não adicionar biblioteca/dependência.

## DEC-2026-11-26 — REV8: gamepad Xbox One + eixos via evdev
- Não insistir no caminho de MotionEvents do framework: neste firmware Realtek 4.4.2 o InputReader não entrega joystick MotionEvents a apps (comprovado por instrumentação); ler EV_ABS direto do /dev/input (PadRawInput) e publicar {dx,dy} no handler da Activity.
- Navegação de foco por eixos é feita com focusSearch+requestFocus direto, não com DPAD sintético via dispatchKeyEvent (no KitKat a busca direcional vive no ViewRootImpl e só atua em eventos reais do pipeline).
- Remapeamento estilo Xbox One deve valer no sistema inteiro: keylayout de vendor (Generic.kl modificado) em /system/usr/keylayout/Vendor_20bc_Product_5500.kl, com cópia em /data/system/devices/keylayout. 305=BACK, 306=MENU, 310=VOLUME_DOWN, 311=VOLUME_UP, 314=BACK, 315=MENU; 304 mantido BUTTON_A; demais códigos preservados. O remapeamento dentro do app (mapGamepadKey) fica como fallback.
- Eixos exigem nós de input legíveis pelo app: chmod 777 via ADB a cada boot até persistir no init.rc (pendente de autorização).
- Y e THUMBL/R deliberadamente sem função; não adicionar funções especulativas.
- Backups pré-REV8: output/backups/PAD_RAW_XBOX_20261126/{MainActivity,MusicActivity}.java.bak.

## 2026-11-26 — MÚSICA FASE 1: exclusão segura + gamepad em diálogos
- Exclusão só pelo menu, com diálogo próprio: título da faixa visível (conferência visual obrigatória antes de confirmar) e foco inicial em CANCELAR (ação destrutiva).
- Arquivo físico só é apagado dentro de `/Music/`; fora dela apenas a linha do MediaStore é removida e o usuário é avisado — protege Downloads e arquivos compartilhados. URIs sem `_id` numérico são recusadas com toast.
- `KEYCODE_MENU` (START/X do gamepad) abre as opções de música como o botão •••; com diálogo ativo o MENU é ignorado (não empilhar janelas). Necessário porque sair da lista pela última linha muda a seleção — o fluxo "selecionar com o stick → START → Excluir selecionada" evita tocar em faixa real.
- `dispatchSyntheticDpad` navega a janela com foco de input (janela do diálogo ativo quando houver): o stick do gamepad não passa pelo InputDispatcher, e navegar só a janela da Activity deixava o stick morto sobre o menu/diálogo (comprovado neste ciclo).
- Nó correto dos eixos: `event3` (ShanWan interface 0, ABS=30627); `event4` (interface 1) não tem ABS e o kernel descarta EV_ABS injetado nele. chmod dos nós: 777 (666 abolido a pedido do usuário).
- Teste de exclusão usa exclusivamente `AAA_Test_Delete.wav` (_id=341); verificação separada de linha do MediaStore × arquivo físico × diff de snapshot; faixas reais jamais alvo.

## DEC-2026-11-26 — Fase 4/5 (spec "melhorar e corrigir 4.txt"): foco e timers
- Auto-hide de UI NUNCA deve ser re-agendado por um loop de refresh: o timer de 4 s do popover de volume era reiniciado a cada `updateVolumeUi()` do `refresh` de 1 s e nunca expirava. Regra: re-agendar apenas em mudança real de estado (guarda `lastVolumeUiIndex`). Loops periódicos só pintam; não gerenciam timers de ociosidade.
- Nesta plataforma (ListView API 19 com linhas focusable), o FOCO de navegação fica no container e as linhas ficam no estado `selected` — `setNextFocusDownId` na lista não é honrado no fim da lista porque o AbsListView consome o DOWN. Correção no ponto do consumo: `onKeyDown` da subclasse da lista entrega o foco ao alvo pretendido (seekBar). Não confiar em ids de próximo-foco entre AdapterView e vizinhos; validar por dump.
- Dump de UI em tela de mídia exige playback PAUSADO (`input keyevent 127`): o refresh de 1 s impede o idle state do uiautomator. Alterna pausa/dump/retomada em vez de navegar às cegas.
- `input tap` não é confiável como "só mover foco": em linha de lista ele executou clique (trocou a faixa). Em teste, prefira DPAD por keyevent; use tap apenas quando o alvo não é alcançável e confirme o resultado.
- Foco da home: o card do clima sobe para Paisagens (atalhos), nunca direto ao Standby — o Standby deve ser alcançável, mas não capturar o UP do fluxo principal (comprovado por dump).
- Expansão da Dynamic Bar passa a ser atada ao `onResume` com playback ativo (rota reprodutível); tecla de volume como gatilho permanece inviável por injeção (PhoneWindowManager consome) e só poderá ser validada com remoto IR físico.


## DEC-2026-11-27 — Reconstrução da Dynamic Bar, Standby Minimalista e Correções de Navegação/Lifecycle
- **Dynamic Bar:** Deve exibir apenas contexto não duplicado (música ou entrada ativa + saída de áudio no compacto; volume + saída + Wi-Fi + faixa no expandido), sem relógio/clima repetidos e sem abrir automaticamente no `onResume()`.
- **Standby Screen:** Remover barra inferior duplicada (`saverStandbyBar` / trivia) e views fantasma de volume; manter apenas relógio, data, clima conciso (1 linha), glifo Wi-Fi e Now Playing/Countdown quando ativos, e pular atualizações quando invisível.
- **Gamepad em diálogos:** `dispatchSyntheticDpad()` na `MainActivity` e `MusicActivity` deve priorizar a janela do diálogo ativo visível antes da janela da Activity.
- **PadRawInput:** Filtrar nós `/dev/input/event*` que possuem `B: ABS=` não-nulo em `/proc/bus/input/devices` para evitar bloqueio em interfaces sem eixos.

## DEC-2026-11-27 (validação espec 5) — Foco em container full-screen é beco sem saída
- Um view group que ocupa a JANELA INTEIRA e está `focusable` (ex.: o root do `createHome()` com `setFocusableInTouchMode(true)`) é um sumidouro de foco: ao recebê-lo, `FocusFinder` não encontra candidato em nenhuma direção (só procura FORA dos próprios limites) e toda a navegação morre — comprovado ao vivo (`ui_f5_a.xml`, foco preso no FrameLayout [0,0][1280,720] com a Home inteira visível). Regra: containers de layout nunca recebem `setFocusable*`; quem é focável na Home são tiles, botões e cards.
- `dispatchSyntheticDpad()` deve se auto-curar de dois estados provados: foco `null` (antes pedia foco ao decor — outro full-screen — e descartava o movimento) e foco em view full-screen (`swallowsWindowFocus()`). Nos dois casos: realinhar em `tile_smarttube` e aplicar o movimento na mesma chamada. A condição de resgate EXIGE view full-screen para não transformar fronteira legítima em movimento fantasma (invariante hom_f5_03).
- Restauração pós-saver continua por `findViewById(focusBeforeSaver)` com fallback `tile_smarttube` — funcionou nas duas rotas (tecla e toque), foco de volta no botão Standby.
- Backlight do saver: `getBacklight` no RTD2851D leu 0 como "original" (02:03:58) e o readback validou 0==0; valor aparentemente no-op neste painel, mas o par gravar/ler não garante realce real — se um dia a tela escurecer de vez, limpar `PREF_SAVER_BACKLIGHT_ORIGINAL` e rever a fonte do valor original.

## DEC-2026-11-27 (controle rapidão) — Fonte única de verdade para eixos = PadRawInput
- O framework KitKat entrega MotionEvents de joystick ESPARSOS e com settle (0,0) fantasma (~8–20 ms após o evento real, comprovado em logcat 04:35:48). Qualquer consumidor de eixos no dispatchGenericMotionEvent é envenenado por esse settle: a direção zerava no meio do hold e matava a repetição. REGRA: eixos de gamepad são lidos SOMENTE pelo PadRawInput (evdev, que vê o stream cru e completo); dispatchGenericMotionEvent fica restrito a dismiss do saver e return true.
- Histerese do stick é obrigatoria neste pad: o poll USB do ShanWan (~250 Hz) entrega ruído de repouso até offset ±45 — a deadzone 50 filtra a entrada, e STICK_RELEASE=25 impede que o valor fique oscilando na borda do limiar (que era a origem da sensação de "rapidão" junto com a rota dupla).
- Injeção evdev NÃO simula hold neste hardware: o driver reafirma o estado físico do stick no poll ~4 ms após o write injetado (getevent .446101 ABS_X=200 → .450246 ABS_X=128). Testes de eixo por injeção servem só para pulso; hold/repeat exigem mãos reais ou um ganho de teste in-process.
- Arsenal de teste evdev: arquivos .bin legados têm 36 bytes (struct '<iiHHHi' = 18 B/evento, errada) e ev_r1_press.bin contém BTN_SOUTH (0x131) em vez de BTN_TR (0x141). Regenerar com '<iiHHi' (16 B/evento) e injetar com dd bs=16 count=2; cat de tamanho não múltiplo de 16 devolve EINVAL (o kernel pode descartar tudo).
- Toolbox do KitKat: sleep aceita só inteiros ("sleep 0.5" = sleep 0) — sleeps de teste fracionários aceleram silenciosamente a sequência e corrompem o desenho do experimento (foi a metade da explicação do "fantasma de 8 ms").

## DEC-2026-11-27 (REV9 gamepad) — Reconhecimento Xbox 360/PS3 e faixa de eixo inferida em PadRawInput
- **Nomes:** `findGamepadNodes()` aceita famílias (case-insensitive): GamePad, Controller, Joystick, Xbox/X-Box, PLAYSTATION, Microsoft, Sony, Wireless. Gate de segurança obrigatório além do nome: precisa ter ABS_X/ABS_Y ou HAT0 **e** bloco BTN_JOYSTICK/BTN_GAMEPAD (word do bitmap KEY cobrindo bits 288-319) ou HAT0 — rejeita touchpad/airmouse ("Wireless Air Mouse", ABS_X/Y + BTN_TOUCH) e teclado sem fio. A exigência REV8 (interface precisa ter `B: ABS=` não-nulo) foi mantida — event4 (iface sem ABS) continua descartado.
- **Faixa de eixo:** não há absinfo em /sys nesta kernel (comprovado; só `capabilities/abs`) → inferência em runtime. Semente pelo nome: drivers xpad/Xbox = -32768..32767 centro 0 (amplitude mínima 8192); DInput/PS3/genérico = 0..255 centro 128 (amplitude mínima 128). Extremos observados só AMPLIAM a amplitude (nunca encolhem). Deadzone/release = 50/25 proporcional à amplitude real: na meia-escala 128 do ShanWan validado reproduz exatamente os constantes antigos — equivalência bit a bit provada por harness (`output/work/padraw-test-20261127/`), então o ruído de repouso ±45 continua filtrado e o pad genérico NÃO muda de comportamento.
- **Flip de perfil (unsigned→signed):** amostra negativa em eixo semeado unsigned vira perfil signed (re-centra em 0). Assinatura definitiva (eixo 0..255 jamais emite negativo) e sem risco: cobre pads tipo "Wireless Controller" (-32768..32767) que o nome não delata. O flip REVERSO foi avaliado e REJEITADO: re-centrar um eixo signed em 128 sem conhecer o repouso real produz drift permanente (a mesma classe de bug que se quer corrigir); o pior caso sem flip é pad inerte (seguro), resolvido com um `getevent -p` quando o hardware estiver presente.
- **Um leitor por nó:** o loop antigo abria os nós em sequência com read BLOQUEANTE — com dois pads conectados, só o primeiro nó da lista era servido. Agora o scanner mantém um thread leitor por nó (histerese independente por pad); dois gamepads (Xbox 360 + PS3) funcionam ao mesmo tempo. Semântica de generation/stop preservada (interrupt não quebra read bloqueado; leitor antigo sai no próximo evento — pré-existente e tolerado).
- **D-pad em EV_KEY (Fix C) — verificado, ZERO mudança de código:** KEY_UP/DOWN/LEFT/RIGHT → DPAD_* via Generic.kl (linhas 103/105/106/108 confirmadas); `mapGamepadKey` repassa D-pad intacto e a navegação ocorre no pipeline nativo (mesma rota comprovada do IR). PadRawInput continua processando SOMENTE EV_ABS — nada duplicado. BTN_DPAD_* (544-547) NÃO tem mapeamento no Generic.kl do KitKat: pads que só emitem BTN_DPAD precisariam de .kl de vendor em /system (mudança de sistema = fora de escopo, exigiria autorização).
- **Operacional:** chmod 777 dos nós de gamepad (`/dev/input/event3 event4` e os novos de Xbox/PS3) continua necessário após cada boot (boot 07:33 reverteu a 660). ADB disponível neste ambiente em `C:/Users/novog/Downloads/platform-tools/adb.exe` (o registro anterior de "ADB indisponível" do Lote A não se aplica mais).

## DEC-2026-11-27 (REV10 finalização) — D-pad injetado é impossível neste hardware; validação do HatDebounce exige mãos reais
- **Diagnóstico de bancada (REV10, ShanWan event3):** qualquer pulso injetado de HAT0X é anulado pelo driver em ~4 ms (reassert do centro físico, já provado em DEC-2026-11-27 "controle rapidão" para o stick), e o dedup do kernel (`input_get_disposition`) descarta envios consecutivos idênticos — por isso rajadas de N eventos idênticos (sendevent ou dd/cat) entregam UM único evento ao leitor. Com isso, a pendência de 30 ms do `HatDebounce` (REV10) é zerada pelo reassert ANTES do tick rodar: pulso injetado de HAT0 NUNCA despacha (0/5 a 0,4 s, 0/6 a 0,7 s, 0/1 segurando 3 s sem release). Isso é LIMITAÇÃO DE BANCADA, não regressão do código — o stick (ABS_X) continua 100% testável por injeção porque despacha no próprio evento, sem dependência do tick.
- **Consequência de projeto a monitorar com mãos reais:** o tick do HatDebounce roda no Handler principal (`foregroundHandler`). Se a latência da main thread for maior que a duração do toque real do usuário, o release chega primeiro, zera a pendência e o toque é descartado. Se confirmado com mãos, o ajuste recomendado é confirmar a pendência no próprio release (flush por idade, espelhando `DirectionLatch`: pressão >= FLUSH_MIN_MS despacha junto com o retorno a zero) — mantendo a confirmação por 2 leituras/tick só para ruído. NÃO aplicar sem evidência de mãos reais.
- **Regra de teste REV10:** injeção evdev valida ANALÓGICO (repouso, deadzone, 1 passo por pulso) e estabilidade (0 FATAL/ANR). D-pad REV10 (HAT0 com debounce) SÓ é validável com o pad nas mãos — não repetir matriz de injeção de HAT0 e não interpretar fracasso de injeção como bug do debounce.
- **Quirk tile_hdmi (pré-existente, registrado):** 1 passo em cada ~6 não é aplicado quando o foco ACABA de chegar em tile_hdmi (reproduzido com hold 0,4 s e 1 s; a tentativa seguinte sai normal). Suspeita: corrida com animação/layout da dock no `focusSearch`/`requestFocus`. Fora do escopo desta rodada (MainActivity intocada por determinação da spec).

## DEC-2026-11-27 (UI003) — Home Fase A: só valores, helpers compartilhados preservados
- **Decisão:** aplicar a spec UI003 exclusivamente como mudanças de valores numéricos em `MainActivity.java`. A lógica de `createHome()`, navegação, hardware e os `nextFocus*` ficaram intocados — o diff completo contra `.bak-ui003-20261127-0847` contém apenas literais numéricos, strings de texto e um `setAllCaps(true)`.
- **Radius do clima (20→22) e do mini-player (16→17)** foram alterados nos helpers `weatherGlassBackground()` e `createNowPlayingBar()`: ambos são usados apenas pelos respectivos componentes (nenhum outro chamador), então o ajuste não vazou para outras telas — verificado por grep antes de editar.
- **Radius do dock (22→23)** foi alterado nos três pontos de `addTile()` (background inicial, `focusListener` e listener de foco com animação) para manter estado normal/focado consistente. O focus scale 1.045 foi mantido conforme spec.
- **Interpretações da spec:** "padding 12/16" do clima = vertical 12 / horizontal 16; "gap 10" do mini-player = topMargin sobre o clima; "gap 28" do status = margem esquerda do ícone de volume. Uppercase do brand garantido com `setAllCaps(true)` (API 14+, seguro no 19) sobre texto já literal em caixa alta.
- **Ferramental:** `cmd.exe /c` a partir do Git Bash falha silenciosamente (MSYS converte `/c` em path — o log só contém o banner do cmd); a forma que funciona é `cmd.exe //c` com o `gradle.bat` do toolchain e caminhos literais. Registro aqui para não repetir o erro.
- **Não commitado** (pedido do usuário); árvore suja acumulada com REV9/REV10/LoteA aguarda decisão de integração.

## DEC-2026-11-27 — UI004 Música Fase B: mapeamento da spec e escopo do dourado
- **`createMusic()` não existe** em `MusicActivity.java` (nem em nenhum arquivo do launcher); o método principal de layout é `buildUi()`. Os 8 itens da spec foram mapeados para `buildUi()`/helpers sem reescrever lógica.
- **"Song row 69dp" mapeado para `TrackRow.setMinimumHeight(68→69)`** (linhas da lista da biblioteca); "Continue row 75dp" para o card de atalho (`218x74→218x75`); "Playback bar 87dp" para os `playerParams` (88→87).
- **Now-playing 44%:** card 0.43→0.44 E rótulos "TOCANDO AGORA"/"SUA BIBLIOTECA" 0.43/0.57→0.44/0.56 — sem isso o rótulo dessincronizava 1% do card abaixo dele. Soma preservada em 1.0.
- **Dourado #d9b45e:** aplicado à constante `GOLD` (progress/seek, números, status) e aos literais idênticos `0xffd9ad55`/`0x59d9ad55` do `MusicLogoView` + mix RGB do `dominantWarmColor` (tint do header). NÃO foi aplicado a `GOLD_FOCUS` (ffd985), foco de pills (e6c878/f0d36b), chips (d4b365) e "d9b96b" — são tons de foco/contraste com função distinta e contraste validado sobre dourado sólido (texto 0xff211b12). Não há protótipo HTML de Música no repositório (nenhuma ocorrência de "d9b45e" nem HTML de música em docs/) — o tom foi aplicado conforme a spec textual, verificação visual humana pendente.
- **Ferramental:** além do `cmd.exe //c`, o Git Bash também converte `/c` dentro de `cmd.exe /c "..."` para `C:\` — usar `MSYS_NO_PATHCONV=1` (funcionou para o build); o mesmo vale para paths `/sdcard` no `adb shell` (screencap/rm).
- **Não commitado**; árvore suja acumulada (REV9/REV10/LoteA/UI003/UI004) aguarda decisão de integração.

DEC-2026-11-27 UI005 — Escopo de valores do standby: a spec pedia "manter" o gradiente `0xBF0B0E15→0xCF05070B` e o clima 18sp; ambos já estavam exatamente nesses valores no código, então os itens 3 e 5 foram tratados como no-op (nenhuma edição), alterando apenas relógio (148→150sp) e data (19→24sp). Justificativa: diff mínimo, sem risco de regressão; registrada para evitar interpretação futura de que o gradiente deveria mudar.
DEC-2026-11-27 UI005 — Validação do screensaver sem atalho: não existe broadcast/intent de depuração para forçar o idle screensaver, então o teste na TV usou o ciclo real (5 min de idle + monitor de 15 s). Duas tentativas: a 1ª foi dispensada por uso físico da TV (Moonlight aberto no ambiente); a 2ª confirmou render e estabilidade. Nenhuma constante de idle foi alterada para acelerar o teste (não ampliar escopo).

## DEC-2026-11-27 — UI006 Dynamic Bar Fase D: mapeamentos de layout (árvore suja, sem commit)
- **Max-width 650 da compacta:** `LinearLayout` não tem max-width. Teto implementado via `dynCompactLabel.setMaxWidth(dp(574))` — 14 (padding esq.) + 38 (ícone) + 8 (margem do label) + 574 (label) + 16 (padding dir.) = 650. O label é o único filho elástico da pill, então isso limita a largura total a ~650. Min-width via `setMinimumWidth(dp(260))` (API 1+, seguro).
- **db-icon 38x38 radius 12:** o glyph compacto (TvGlyphView MUSIC) virou tile de 38dp com fundo `GradientDrawable` radius 12 (`barPanel(0x14FFFFFF, 0, dp(12), 0)` — helper existente, strokeWidth 0). O glyph se redesenha proporcional ao tamanho da view (desenho vetorial em Canvas), então nenhum asset novo foi necessário.
- **db-actions 39x39 radius 13 = N/A:** a Dynamic Bar atual não tem botões de ação (handoff já registrava "actions 39 → (n/a)"). Criá-los exigiria lógica de interação/foco nova, proibida pela spec ("não reescrever lógica", "não ampliar escopo"). Pendente de spec futura se o protótipo exigir os botões.
- **Expandida width 570:** largura fixa via LayoutParams; radius 22 já era o valor atual (no-op). Risco conhecido: se volume/saída/Wi-Fi atingirem os maxWidth simultaneamente o conteúdo pode clipar (não ocorreu no teste; textos reais são curtos).
- **Teclas de volume injetadas não expandem a Dynamic Bar:** descoberto no teste — `input keyevent 24/25` altera o volume (HUD do firmware aparece) mas NÃO chega ao `onKeyDown` do launcher, então `expandDynamicBar()` não dispara por esse caminho. Comportamento pré-existente do firmware Realtek, não relacionado ao UI006. A expansão foi validada pela transição PAUSED→PLAYING via tap no mini-player do Home (homeActive=true), que é o segundo gatilho legítimo do código.
- **Ferramental adicional:** `cmd.exe /c "..."` a partir do Git Bash abre o cmd interativamente sem executar o comando (variação do problema já registrado) — solução robusta: escrever um `.bat` com os `set` do toolchain e chamar `cmd.exe //c arquivo.bat` (usado em `output/work/build_ui006/build_ui006.bat`).
- **Não commitado;** árvore suja acumulada (REV9/REV10/LoteA/UI003/UI004/UI005/UI006) aguarda decisão de integração.

## DEC-2026-11-27 — APPS-FOCUS: registro do drawer de Apps como modal do D-pad sintético (árvore suja, sem commit)
- **Alargamento do campo `activeModalDialog` (`AlertDialog`→`Dialog`):** o drawer de Aplicativos é um `Dialog` puro, não um `AlertDialog` — atribuí-lo ao campo original era impossível sem a mudança de tipo. `Dialog` é a superclasse (API 1, segura no 19) e `dismissDialogSafely()` já recebia `Dialog`; `showModalDialog(AlertDialog)` e os demais usos continuam compilando sem alteração. Via mínima para cumprir o item 1 da spec.
- **Exclusividade de modal estendida ao drawer:** `showAppDrawer()` agora faz `dismissDialogSafely(activeModalDialog)` antes de registrar, espelhando `showModalDialog()`. Efeito colateral desejável: abrir Apps fecha qualquer modal anterior; registrado porque é uma mudança de comportamento, não apenas de foco.
- **Registro após `dialog.show()`:** se `show()` lançar (ex.: bad token), o catch existente trata e `activeModalDialog` não fica apontando para um diálogo que nunca abriu. O listener de dismiss usa guarda de identidade (`if (activeModalDialog == dialog)`), padrão dos outros dialogs.
- **Novo campo `GridLayout appDrawerGrid` para re-semeadura:** item 3 da spec previa fallback "primeiro item do grid se foco nulo". Implementado no branch `focused == null` de `dispatchSyntheticDpad()` apenas quando a janela alvo não é a principal; o campo é zerado no dismiss para não reter views destacadas. Cobertura defensiva — foco nulo não foi observado no teste device.
- **Item 4 da spec (`setFocusable(false)` no container raiz): N/A.** O `panel` do drawer é um `LinearLayout` sem `setFocusable(true)` em nenhum lugar — nunca pôde capturar foco — e nenhum outro dialog do launcher (ex.: `showQuickControls()`) aplica o call. Adicioná-lo seria código morto; registrado para evitar reinterpretação da spec.
- **Ferramental de teste:** `PadRawInput` lê eixos de `/dev/input/event3` (interface input0/js1, ABS_X/Y), não de `event4` como sugeria o conhecimento anterior — corrigido aqui com evidência do log `Reading axes from /dev/input/event3`. Para o stick ShanWan (0..255, centro 128): `sendevent` valor 0 = esquerda, 255 = direita; retornar a 128 encerra a direção.
- **Não commitado;** árvore suja acumulada (REV9/REV10/LoteA/UI003/UI004/UI005/UI006/APPS-FOCUS) aguarda decisão de integração.

## DEC-2026-11-27 — SEEK-SPEED: seek direto por D-pad + repeat rate do gamepad (árvore suja, sem commit)
- **A spec pedia "adicionar setOnKeyListener" ao seekBar, mas o código atual já o possui** (implementado em sessão posterior à spec que a originou): fora do modo de ajuste ele transferia o foco (LEFT→Faixa anterior, RIGHT→Volume) — exatamente o sintoma descrito ("o foco vai para outra view em vez de seek"). Decisão: adaptar o branch existente para seek direto em vez de acrescentar um segundo listener (`setOnKeyListener` substitui o anterior; duplicar seria código morto). Mudança mínima, sem refatoração.
- **Step do seek direto = max(5000 ms, 5% da duração):** conforme a spec ("5000 ms ou 5% da duração, o que for maior"), implementado em `seekStepDirect()` (helper novo, 3 linhas). Para durações < 100 s o piso de 5000 ms domina; para faixas longas (28:35 → ~86 s/passo) a proporção de 5% domina.
- **Modo de ajuste (OK) preservado:** a escalada 10/20/30 s (`seekStepForRepeat`/`SEEK_STEP_MS` = 10000) é comportamento já existente e validado; a spec não pedia alterá-lo, e o charter manda preservar funcionalidade comprovada. O 5000 ms da spec aplica-se somente ao novo caminho direto (fora do modo de ajuste).
- **Repeat rates 360L→600L e 450L→750L:** apenas os dois literais dentro de `padAxisRepeat`/`handlePadAxis` do `MainActivity`. O 360L do fade do screensaver (linha ~978) NÃO foi tocado (homônimo, função diferente). Histerese do `PadRawInput` e limiar de eixo intocados, conforme spec.
- **Ferramental:** `MSYS_NO_PATHCONV=1` necessário tanto para `cmd.exe /c` (build) quanto para paths `/sdcard` em `adb shell` (o Git Bash converte `/c`→`C:\` e `/sdcard`→`C:\Program Files\Git\sdcard`).
- **Não commitado;** árvore suja acumulada (REV9/REV10/LoteA/UI003–UI006/APPS-FOCUS/SEEK-SPEED) aguarda decisão de integração.


## DEC-2026-11-27 — Player: seleção → OK → controles, e limites do timestamp (árvore suja, sem commit)
- **Causa do "não mexe na música":** `rebuildRecommendations()` religava `list.setNextFocusDownId(firstCard.getId())`, então DOWN na biblioteca caía em "Continue ouvindo" em vez de ir ao player; além disso, a lista começava sem item selecionado e o primeiro OK era consumido no vazio. Decisão: (1) `list.setSelection(0)` quando o adapter é definido e ainda não há seleção; (2) `onKeyDown` do ListView intercepta DPAD_DOWN com item selecionado e entrega o foco a `playbackToggle`; (3) `playAt()` marca `playerFocusPending` e `startTrack()` faz `post()` para focar `playbackToggle` depois que a UI assenta. Nenhuma lógica de reprodução foi alterada — apenas foco e seleção.
- **Rota horizontal do timestamp:** `toggle → próxima → seekBar`. O RIGHT dentro do SeekBar já era consumido como seek (SEEK-SPEED), mas `next.setNextFocusRightId(volumeButton)` deixava a rota antiga chegar a volume/••• por outros caminhos. Ajuste: `next.setNextFocusRightId(seekBar.getId())`. Volume e ••• continuam acessíveis pelas teclas de volume/MENU, mas o RIGHT do player não derrapa mais para eles, conforme pedido do usuário.
- **BACK no modo de ajuste:** `onKeyDown(KEYCODE_BACK)` já desativava `seekAdjustMode` e restaurava `seekReturnFocusId`. Reforço: se o foco anterior for `volumeButton`, `volumeControl` ou `moreButtonView`, o retorno é descartado e o foco vai para `playbackToggle` — "voltar" nunca devolve o usuário à ilha de volume/•••. `moreButtonView` é um campo novo só para essa guarda de identidade; o botão continua o mesmo da UI.
- **Validação com volume 0:** por pedido do usuário, nenhum teste com áudio audível foi executado; `settings put system volume_music 0` + 30× `input keyevent 25` mantiveram `STREAM_MUSIC` em 0. A validação foi de foco/estado (uiautomator), não sonora.

## DEC-2026-11-27 (REV11) — chmod 777 do evdev: implementado no app, root negado, regra ueventd inviável
- **Pedido literal do usuário:** "coloque chmod 777, não 666". `PadRawInput.ensureAccess()` usa `su -c chmod 777 <no>` (nunca 666) somente para nós que passaram no filtro de gamepad, com `SU_TIMEOUT_MS = 3000`, log de exit/stdout/stderr e `File.canRead()` como curto-circuito. Nenhum nó genérico `/dev/input` é alterado.
- **Evidência da negação:** ao rodar o app (uid 10039), `su` responde `su: uid 10039 not allowed to su` (exit 1, `readable=false`). `/system/xbin/su` não tem banco de política, não há pastas `/system/su.d`, `/data/su.d` ou app SuperSU instalado; a string `not allowed to su` é a única regra relevante no binário. `adb shell` já nasce root (`uid=0(root) context=u:r:shell:s0`) e `ro.adb.secure=1`, então o caminho "app → adb client → su" também não é confiável sem chaves adb na TV.
- **Regra persistente aprovada e descartada com evidência:** o usuário aprovou editar `ueventd.rc`, mas a linha real está em `/ueventd.rtd298x.rc` na **rootfs**, não em `/system/etc`. `/proc/mounts` mostra `rootfs / rootfs ro,relatime 0 0`; `cp` e `sed -i` falharam com `Read-only file system`. Além disso, rootfs é reconstruída no boot — mudança ali não persistiria. Backup local foi salvo em `output/device/ueventd.rtd298x.rc.bak-20261127`; **nenhum byte do sistema foi alterado**. Não prosseguir com boot.img sem autorização explícita e processo completo de backup/recovery.
- **Estado operacional:** analógicos funcionam nesta sessão com `chmod 777 /dev/input/event3` aplicado via ADB root; after reboot é necessário reaplicar. `event4` tem apenas EV_KEY (sem ABS) e continua descartado pelo `PadRawInput` — o D-pad nativo segue pelo pipeline de teclado do framework, sem duplicação de eventos.
- **Dois shells em background** (`sh_21daf6b04001VUGY531p4ejZfL`, `sh_21db44fc60018nYqnins6KVz0Y`) ficaram presos em `su --help` (o binário não imprime ajuda nem retorna); foram encerrados via `Stop-Process`. Não produziram alterações nem devem ser reexecutados.
- **Não commitado;** árvore suja acumulada (REV9/REV10/LoteA/UI003–UI006/APPS-FOCUS/SEEK-SPEED/PLAYER-FLOW/EVDEV-CHMOD) aguarda decisão de integração.


## DECISÃO FINAL DO USUÁRIO — 27/11/2026 (~17:10)
- Para a persistência do `chmod 777` do analógico, o usuário escolheu **reaplicação manual via ADB após cada reboot** (opção recomendada), mantendo o `su -c chmod 777 <no>` no `PadRawInput` apenas como melhor esforço (bloqueado pelo SuperSU: `uid 10039 not allowed to su`).
- **Não** foi autorizado repack/flash de `boot.img`; nenhuma partição, HAL, kernel ou arquivo de `/system`/rootfs foi alterado. Backup local em `output/device/ueventd.rtd298x.rc.bak-20261127` permanece apenas como referência.
- Comando de reaplicação após boot: `adb -s 192.168.0.71:5555 shell su -c "chmod 777 /dev/input/event3"`. Confirmar com `adb -s 192.168.0.71:5555 shell ls -l /dev/input/event3` → `crwxrwxrwx`.
- Estado final inalterado: Home do PhilcoOS em foco, volume 0, APK `A7364B3F97CE939D866EA3049D55045797B631FD00C45C35A80531C1C8584F06`, HEAD `dee120f`, nada commitado.
## ETAPA 4 — Home: reordenação, card Música e faixa de notícias (27/11/2026 ~18:00–19:30)
## Current state
- **Task identifier:** PHILCOOS-HOME-ETAPA4. **Agente/role:** Beam (execução direta). **Branch:** `main`. **Base commit:** `dee120f`. Árvore suja preservada; **nada commitado**.
- **APK version:** versionCode `7778` / versionName `1.0.0-ultra777`, 3.536.265 bytes, SHA-256 `05C57F2F44054EA5E431E88F91B5B57A0B289612ABEA78DCD77FF1C8497C4A9D`. **Build:** COMPILED — `assembleRelease lintRelease --offline --no-daemon` BUILD SUCCESSFUL, `$LASTEXITCODE=0`.
- **Device state:** TV `192.168.0.71:5555` online ao final; Home do PhilcoOS em foco; volume 0 (preservado); `/dev/input/event3` em 0777 nesta sessão; firmware intacto.
- **Selected source:** não consultado/alterado nesta rodada (HDMI2=17 preservado). **Home launcher state:** padrão, foco em SmartTube ao abrir.

## Completed work
- Reordenação do dock: SmartTube → Música → Jogos → AR → Cabo → AV → HDMI1 → HDMI2 → Apps. Música e Jogos agora visíveis sem scroll; array `ids[]` de navegação atualizado.
- Card Música (nowPlayingBar) virou focável/clicável com id `music_card`, focus up/down encadeado com weather_box e news_strip; visibilidade dinâmica já existente preservada.
- Faixa de notícias: novo `NewsRepository.java` (RSS G1 via TLS 1.2, XmlPullParser, stream limitado a 256 KB, cache em SharedPreferences, sem imagens/páginas inteiras). Strip focável com OK=atualizar (manual), ←/→ troca manchete, cache offline + aviso "sem cache".
- Dynamic Bar agora gira em torno das notícias: P1 (3 s) no refresh (glifo ciano + manchete), P2 ocioso exibe a manchete quando não há música; prioridade P0>P1>P2 preservada.
- Higiene do repositório: `.gitignore` ampliado, `.gitattributes` criado, `git add --renormalize .`, `remote/` e `.github/workflows/` agora rastreados, 19 `.bak-*` e `prompts/MusicPlaybackService.java` obsoleto movidos para `output/backups/` (nada apagado, nada commitado).

## Files modified
- `source/philco-home/src/com/philco/ultra777/home/MainActivity.java` — dock, ids[], Dynamic Bar P1/P2 notícias, nowPlayingBar/music_card, createNewsStrip/renderNews/refreshNews, focus wiring.
- `source/philco-home/src/com/philco/ultra777/home/NewsRepository.java` — novo.
- `source/philco-home/res/values/ids.xml` — `music_card`, `news_strip`.
- `.gitignore`, `.gitattributes` — higiene.

## Tests executed
- Build offline com lint: `assembleRelease lintRelease --offline --no-daemon` → BUILD SUCCESSFUL, `$LASTEXITCODE=0`.
- Instalação: `adb install -r` → Success (dados preservados).
- Home: uiautomator confirmou 7 tiles visíveis (SmartTube, Música, Jogos, AR, Cabo, AV, HDMI1) + `news_strip` em [856,351][1216,403].
- News refresh: OK na faixa → headline atualizada ("Notícias · Byron Lasserre, ...") e Dynamic Bar compacto exibiu a mesma manchete (P2). Cache carregado no boot (estado "sem cache" inicial).
- Logcat: 0 FATAL EXCEPTION / 0 ANR; weather refresh OK; nenhum erro de NewsRepository.

## Problems found
- `music_card` (nowPlayingBar) fica `GONE` sem música, então não é alcançável por D-pad quando não há faixa — intencional (card só faz sentido com música ativa), mas a navegação direta weather→news ignora-o até haver track.
- HDMI2 e Apps seguem fora da dobra do dock (scroll horizontal), comportamento herdado.
- A persistência do `chmod 777` do analógico continua manual pós-reboot (decisão do usuário).

## Risks
- Baixo: mudanças confinadas a layout/foco e a um repositório novo de notícias; API 19 preservada; sem dependências novas.
- A faixa usa a rede no clique (thread dedicada), com stream limitado a 256 KB; offline mostra cache + aviso.

## Next owner
Codex/usuário.

## Next exact action
Validar com o controle na mão: D-pad na Home (tiles, news strip ←/→, OK refresh), Dynamic Bar P0/P1/P2, e abrir Música pelo card. Depois retomar Etapa 6 (Gaming Mode) ou fechar a integração Git (commit autorizado). Nada commitado (HEAD = dee120f).

## DEC 2026-11-27 14:05 — Mute na Central remota e pacote do Moonlight
- `AudioManager.isStreamMute()` é @hide no KitKat (pública só na API 23): no device-alvo lança NoSuchMethodError em runtime. Padrão adotado: helper `isMusicMuted()` = `getStreamVolume(STREAM_MUSIC)==0` (o KitKat implementa setStreamMute como volume 0 + último valor audível). Não usar isStreamMute/isMasterMute neste projeto sem reflexão com fallback.
- O Moonlight na TV usa o applicationId histórico **com.limelight** (v11.0); `com.moonlightstream.moonlight` não existe. Qualquer launcher/tile deve usar com.limelight.
- Nota operacional: nesta firmware o `su -c` do SuperSU recusa `chmod` com múltiplos argumentos, mas o adb shell já é root — aplicar o chmod pós-boot DIRETO (`adb shell chmod 777 /dev/input/event3`).
## ETAPA 6 — Gaming Mode (Lote A) — núcleo (27/11/2026 ~20:00–21:30)
## Current state
- **Task identifier:** PHILCOOS-GAMING-MODE-001. **Agente/role:** Beam (execução direta). **Branch:** `main`. **Base commit:** `dee120f`. Árvore suja preservada; **nada commitado**.
- **APK version:** versionCode `7778` / versionName `1.0.0-ultra777`, 3.539.438 bytes, SHA-256 `7BD48F49D6FCE7C775BAAB31DC1889BD4BA6A059B959E7845D5A11F0C8763AA3`. **Build:** COMPILED — `assembleRelease lintRelease --offline --no-daemon` BUILD SUCCESSFUL, `$LASTEXITCODE=0`.
- **Device state:** TV `192.168.0.71:5555` online ao final; Home do PhilcoOS em foco; volume 0 (preservado); firmware intacto; Moonlight (com.limelight) instalado na TV.
- **Selected source:** não consultado/alterado. **Home launcher state:** padrão, foco em SmartTube.

## Completed work
- `launchMoonlight()` virou `startGamingMode()`: salva estado da música (URI/posição/wasPlaying em prefs), pausa se tocando, marca Gaming Mode ativo, liga chip P0 "GAMING · Moonlight" na Dynamic Bar.
- IP do host informado pelo usuário via diálogo (PhilcoOS não lê configs do Moonlight); armazenado em prefs (`gaming_host_ip`).
- Teste TCP 47989 com 3 amostras (timeout 1,5 s), classifica bom/aceitável/ruim (limiares 20/50 ms); resultado via toast; nunca bloqueia a abertura.
- Abertura do Moonlight por intent explícita (`getLaunchIntentForPackage("com.limelight")`).
- Retorno à Home: `checkGamingModeResume()` exibe "Retomar música?" (10 s auto-dismiss); se confirmar, `resume()` + `seekTo(posição salva)`; em qualquer caso limpa estado salvo.
- App morto/reboot: `onCreate` limpa marca stale (`PREF_GAMING_MODE_ACTIVE`) — não retoma sozinho.
- `cleanupGamingMode()` centraliza a limpeza (estado, prefs, chip).

## Files modified
- `source/philco-home/src/com/philco/ultra777/home/MainActivity.java` — Gaming Mode núcleo: campos, prefs, startGamingMode, saveAndPauseMusicForGaming, promptGamingHostIp, runGamingTcpTestAndLaunch, tcpTestGamingHost, cleanupGamingMode, checkGamingModeResume, resumeMusicAfterGaming, clearGamingSavedMusic, onCreate stale cleanup, onResume hook.

## Tests executed
- Build offline com lint: `assembleRelease lintRelease --offline --no-daemon` → BUILD SUCCESSFUL, `$LASTEXITCODE=0`.
- Instalação: `adb install -r` → Success.
- TV: toque no tile Jogos abriu o diálogo "Modo jogo — host Moonlight" com campo de IP e botões "Testar e jogar"/"Cancelar". Cancelar limpou o chip (Dynamic Bar voltou ao estado ocioso). 0 FATAL/ANR.
- Host IP não foi informado (sem PC disponível); teste TCP e abertura do Moonlight não exercitados nesta rodada.

## Problems found
- `resume()` do serviço depende do player ainda estar preparado (pause não libera). Se o serviço foi destruído durante o jogo, a retomada falha silenciosamente — aceitável (usuário pode tocar play manualmente).
- O teste TCP usa `InetSocketAddress` com timeout de conexão 1,5 s por amostra (total ~5 s); pode parecer lento, mas informa sem bloquear.

## Risks
- Médio: Gaming Mode não foi validado com sessão real de Moonlight (H.264 HW, 10 min) — pendente de hardware/PC do usuário (host DellG15 deu 403 anteriormente).
- Baixo de código: mudanças confinadas a MainActivity; API 19 preservada; sem dependências novas.

## Next owner
Codex/usuário.

## Next exact action
Fornecer IP do PC com Moonlight e validar: TCP 47989 (3 amostras), abertura do Moonlight, pausa/retomada da música, chip "GAMING" na Dynamic Bar, retorno sem restos. Depois validar sessão real de 10 min (H.264 HW) conforme plano. Nada commitado (HEAD = dee120f).
## UX — Auto-rotação da faixa de notícias (27/11/2026 ~22:00)
## Current state
- **Task identifier:** PHILCOOS-UX-NEWS-CYCLE. **Agente/role:** Beam (execução direta). **Branch:** `main`. **Base commit:** `dee120f`. Árvore suja preservada; **nada commitado**.
- **APK version:** versionCode `7778` / versionName `1.0.0-ultra777`, 3.539.687 bytes. **Build:** COMPILED — `assembleRelease --offline --no-daemon` BUILD SUCCESSFUL, `$LASTEXITCODE=0`.
- **Device state:** TV `192.168.0.71:5555` online; Home focada; volume 0; firmware intacto.

## Completed work
- Faixa de notícias agora avança automaticamente a cada 10 s (Handler postDelayed) enquanto a Home está ativa e a faixa não tem foco. Pausa durante idle screensaver e quando o usuário foca a faixa (controle manual via ←/→ preservado).
- Dynamic Bar compacto acompanha a rotação (P2 ocioso exibe a manchete corrente).
- Sem animação contínua: apenas troca discreta de texto a cada 10 s (performance preservada).

## Files modified
- `source/philco-home/src/com/philco/ultra777/home/MainActivity.java` — `newsCycleRunnable`, `scheduleNewsCycle()`, chamadas em `onResume`/`onPause`.

## Tests executed
- Build offline: `assembleRelease --offline --no-daemon` → BUILD SUCCESSFUL, `$LASTEXITCODE=0`.
- Instalação: `adb install -r` → Success.
- TV: após 12 s, a manchete da faixa avançou automaticamente ("Notícias · Agropecuarista …"). 0 FATAL/ANR.

## Next owner
Codex/usuário.

## Next exact action
Validar com o controle na mão a UX completa da Home (tiles, news cycle, Dynamic Bar, Quick Controls). Nada commitado (HEAD = dee120f).
## LOTE B 4.3 — Fotos próprias como papel de parede (27/11/2026 ~23:00)
## Current state
- **Task identifier:** PHILCOOS-WALLPAPER-PHOTO-001. **Agente/role:** Beam (execução direta). **Branch:** `main`. **Base commit:** `dee120f`. Árvore suja preservada; **nada commitado**.
- **APK version:** versionCode `7778` / versionName `1.0.0-ultra777`. **Build:** COMPILED — `assembleRelease lintRelease --offline --no-daemon` BUILD SUCCESSFUL, `$LASTEXITCODE=0`.
- **Device state:** TV `192.168.0.71:5555` online; Home focada; volume 0; firmware intacto.

## Completed work
- `AuroraBackdropView`: adicionados `setPhotoBitmap(Bitmap)`, `clearPhoto()`, `hasPhoto()`. onDraw prefere foto sobre a cena; onDetachedFromWindow recicla a foto.
- `MainActivity`: `PREF_WALLPAPER_PHOTO_URI`, `loadPhotoWallpaper()` (decode amostrado 1280x720 RGB_565 em thread dedicada), `showPhotoPicker()` (consulta MediaStore.Images off-main-thread, lista até 60 fotos), `applyPhotoWallpaper()` (aplica + persiste URI), botões "Fotos da galeria"/"Limpar foto" no seletor de paisagens.
- Decodificação com inSampleSize (sem estourar memória), RGB_565 (1.84 MB por 1280x720).

## Files modified
- `source/philco-home/src/com/philco/ultra777/home/AuroraBackdropView.java` — suporte a foto.
- `source/philco-home/src/com/philco/ultra777/home/MainActivity.java` — loadPhotoWallpaper, showPhotoPicker, applyPhotoWallpaper, decodeSampledPhoto, botões no seletor, imports.

## Tests executed
- Build offline com lint: `assembleRelease lintRelease --offline --no-daemon` → BUILD SUCCESSFUL, `$LASTEXITCODE=0`.
- Instalação: `adb install -r` → Success.

## Problems found / not validated
- Miniaturas no seletor não foram implementadas (apenas nomes) — polish pendente.
- Photo picker não foi exercitado na TV (sem fotos de teste confirmadas no dispositivo); código compila e a lógica é sound.

## Risks
- Baixo: mudanças confinadas ao backdrop e ao seletor; API 19 preservada; sem dependências novas; decodificação em thread dedicada.

## Next owner
Codex/usuário.

## Next exact action
Exercitar o seletor de fotos na TV (Paisagens → Fotos da galeria), validar decode/apply/memória e capturar 1280x720. Nada commitado (HEAD = dee120f).

## 28/11/2026 05:15 â€” Politica editorial de noticias (PhilcoOS Ultra 777)
- Decisao: feeds exclusivamente internacionais (G1 Mundo, BBC Brasil, DW Brasil),
  intercalados nessa ordem; filtro editorial normalizando acentos descarta fofoca,
  celebridade, reality/novela/BBB, conteudo indecente (sexo/nudes/porno/erotico/
  pelada/seio/traicao), virais (tiktok/meme/viral), polemica/vazou e junk de feed.
- Autor: Vibe (pedido explicito do usuario: "sem fofoca nem pecado, mais internacionais").
- Consequencia: curiosidades leves de portais (ex.: leilao BBC) podem ser descartadas;
  a fonte exibida no strip lista apenas feeds que responderam.

## 28/11/2026 07:40 — Geometria do dock, anel de foco e feeds de mercado (Buffy)
- **Dock:** tiles 160x170dp -> **112x134dp, gap 16dp**. Justificativa: 9 tiles de 160dp somam 1600dp num viewport de 1280 (dump provou overflow e corte do SmartTube/Musica). 9*112+8*16 = 1136dp cabe na area segura de 64dp e nos 158dp de altura do dock. O design doc (124x134 para 8 tiles) foi adaptado porque agora existem 9 tiles.
- **Anel de foco:** `addTile` passa a usar a ordem visual e **bordas param no proprio tile** (sem wrap circular). Antes o array estava fora de ordem e o tile Jogos era alcancavel so por LEFT em AR.
- **Dynamic Bar:** ancorada em `TOP|LEFT` com leftMargin 352dp em vez de centralizada na tela; larguras maximas reduzidas (label 340, expandida 440, labels de saida/wifi 96). Motivo: manchete longa empurrava a pilula sobre o botao "Paisagens".
- **Velocidade do stick:** Home 900/750 ms, player 450/320 ms, em constantes nomeadas usadas nos dois caminhos (evdev e fallback do framework). O auto-repeat do D-pad real continua sendo do framework — o app nao o redefine.
- **Noticias:** somente mercado. Money Times Mercados + InfoMoney (feed geral, filtrado) + Valor via endpoint final `http://pox.globo.com/rss/valor`. Descartados: feeds por categoria do InfoMoney (200 sem `<item>`), Investing.com (so propaganda do InvestingPro), G1 Economia (pauta misturada), Exame (BBB/Libertadores).
- **Filtro:** `isNoise()` ganhou listas de politica partidaria, crime/golpe/gore, loteria/apostas e promocao. Nomes de autoridades ficam de fora de proposito (aparecem em manchete de dolar/juros).
- **Foco do Moonlight:** flag `returnFocusToGames` marcada no botao "Abrir Moonlight"; `onResume` devolve o foco ao tile Jogos e, se a Home voltar sem foco, reassenta em `tile_smarttube`.
- **Favorito:** a correcao anterior nao foi alterada. Registrada a inconsistencia pill-vs-lista quando o player esta vazio como pendencia (nao corrigida para nao arriscar o bug recem-corrigido).

## DEC 2026-11-28 08:05 — Dynamic Bar: achados da Fase 0 (sem alteracao de codigo)
- **Flags mortas identificadas:** `setDynP0Muted`, `setDynP0WifiOff`, `setDynP1Music`, `setDynP1Volume` nao possuem chamadores no repositorio (grep integral); `dynClockLabel` nunca e lido. **Decisao:** NAO corrigir agora — a auditoria e somente leitura e a correcao pertence ao redesign (Fase 2+), que deve possuir esses eventos em vez de remendar os setters atuais.
- **Expansao unica:** `expandDynamicBar()` so e chamado na transicao PAUSED/IDLE -> PLAYING com `homeActive` (`homePlaybackObserver`, MainActivity ~318). P0/P1 nunca expandem. **Decisao:** registrar como limitacao de projeto; a politica de expansao sera definida na Fase 1.
- **P0 exclusivo por `if/else`:** dois P0 simultaneos (ex.: GAMING + Central remota) exibem apenas o primeiro. Limpar um nao remove o outro (flags independentes), mas nao ha composicao de estados. **Decisao:** a Fase 1 deve explicitar se havera composicao ou prioridade unica.
- **Discrepancia documental:** `AI_HANDOFF` (UI006) registra compacta max 650 (`maxWidth 574`) e expandida 570; o codigo atual usa `maxWidth 340` e largura fixa 440. **Decisao:** prevalece a medicao no device (300/440) e o codigo atual; o registro UI006 fica marcado como desatualizado, sem reescrever historico.
- **Z-order preservado:** `backdrop -> content -> dynamicBar -> muteOverlay -> idleScreensaver`. Qualquer DynamicBarView nova deve entrar na mesma posicao para nao cobrir mute/saver.

## DEC 2026-11-28 11:35 — Mini-player: o card nao pode ser alvo de foco (Buffy)
- **Decisao:** `nowPlayingBar` (`music_card`) deixa de ser focavel; quem navega sao `music_open` (♫), `music_prev`, `music_play`, `music_next`.
- **Motivo:** regra ja registrada nesta sessao para containers — uma view focavel cujo foco e pedido "engole" a busca direcional, porque o `FocusFinder` so procura candidatos fora do proprio retangulo. O mini-player tinha exatamente esse padrao: card focavel + botoes filhos, resultado "o destaque fica no centro e nao entra nos botoes".
- **Consequencia aceita:** OK no card nao abre mais a Musica; abrir o app passou a ser `♫` + OK. A rota anterior era redundante com o tile Musica do dock e com DIREITA no tile Ajustes, ambas preservadas.
- **Ids estaveis:** `music_card/music_open/music_prev/music_play/music_next` em `res/values/ids.xml` — substituem `View.generateViewId()` para que `nextFocus*` possam ser referenciados na criacao da faixa de noticias e do clima sem depender de ordem de construcao.
- **Nao aplicado:** os `nextFocus` das noticias continuam apontando para `music_play` quando o card esta GONE; o FocusFinder cai na busca geometrica padrao, mesmo comportamento de antes (o alvo antigo, `music_card`, tambem estava GONE).

## DEC 2026-11-28 11:46 — Central Remota: sessao de servidor em vez de PIN cego (Buffy)
- **Decisao:** o navegador passa a validar a sessao com `GET /api/ping` (publico, sem efeito colateral) antes de mandar o PIN; `sessionId` e aleatorio por sessao de servidor e nao e segredo.
- **Motivo:** com `if(pin)start()` o navegador reaproveitava PIN morto e cada recarga apos reiniciar a TV consumia uma das 5 tentativas, trancando o usuario por 60 s sem ele digitar nada. O ping tambem separa "TV desligada" de "codigo errado".
- **Nao renovar inatividade no ping:** o timeout de 30 min continua contando so atividade autenticada/util; ping de pagina aberta nao mantem o servidor vivo de graca.
- **Textos:** mensagens agora vivem no card de login (`loginErr`) e no dialogo da TV (`buildRemoteInfo`), que escuta `ACTION_STATE` — o PIN exibido e sempre o do servidor vivo.
- **Rejeitado:** trocar `pin.equals` por `MessageDigest.isEqual` — com 6 digitos, 5 tentativas e lockout, ataque de tempo nao e vetor real; seria complexidade sem ganho.

## DEC 2026-11-28 11:49 — Mini-player: foco e visibilidade andam juntos (Buffy)
- **Decisao:** `updateNowPlaying` so chama `setVisibility` quando a visibilidade realmente muda e devolve o foco ao filho que estava focado antes do GONE.
- **Motivo:** `setVisibility(GONE)` num pai limpa o foco do filho; a troca de faixa publica um estado sem `track` e o D-pad caia em "Paisagens" no meio do uso.
- **Limite conhecido:** se o servico publicar GONE e VISIBLE em chamadas separadas, o foco ainda se perde. Solucao proposta: campo `lastMusicFocus` + devolver foco apenas quando `getWindow().getCurrentFocus()` for nulo/decor.

## HOME-MOCK-01 - Decisoes de UI e navegacao (2026-11-29)
- **Mudanca mais recente (commit d03d175):** dock 1040x110dp com cards 112x134dp e legenda centralizada do card focado (`dockCaptionView`); card de musica com vidro gradiente em dourado e paineis de menu com bordas douradas. O comportamento prova foco/legenda e o commit vale, incluindo: commit d03d175 (dock/cores), commit d34c894 (musica), commit 85f1d99 (standby+menus+clima).
- **Revisao de olhos frescos (11/29):** comecar nessa celula.
- **Card de musica como alvo unico de foco:** OK pausa/retoma, esquerda/direita troca faixa, segurar OK abre o player. Elimina os quatro botoes internos que faziam o foco "parar no centro" e casa com o mock.
- **Dock somente com icones + legenda no foco:** libera area vertical, mantem descoberta do atalho e reduz o numero de textos pequenos na tela.
- **Dynamic Bar centralizada e compacta (max ~350dp):** evita cobrir o relogio e o botao Paisagens em manchetes longas.
- **Noticias fora da Home:** `SHOW_NEWS_STRIP=false`; a Dynamic Bar continua exibindo manchetes de mercado/bolsa. Os feeds e o filtro editorial ja estavam corretos.
- **Glass escuro para weather/music:** texto branco mantem contraste; sem blur em tempo real, sem alocacao por frame.
- **Velocidade do stick:** intervalos maiores (Home 1100/900 ms; player 600/520 ms) e debounce de direcao 200 ms; teclas reais preservadas.
- **Marquee do saver:** `MarqueeTextView` (trabalho concorrente no working tree) foi preservado e corrigido; o override `isFocused()` deve ser validado no device por risco de afetar a travessia de foco.
## HOME-MOCK-02 - Repeat de seta controlado no app (2026-11-29)
- **Problema:** o repeat de seta vem do driver/kernel (~50 ms) e nao e ajustavel pelo app; segurar a direcao movia varios tiles por segundo.
- **Solucao:** `PadRawInput.throttleDirectionalRepeat()` consome repeats direcionais mais rapidos que 250 ms em `dispatchKeyEvent` da Home e do player. Primeiro toque, KEY_UP e todas as teclas nao direcionais passam intactas; na busca do player o repeat nativo e preservado.
- **Por que no dispatch e nao no onKeyDown:** o foco e movido pelo framework em `super.dispatchKeyEvent`, entao o filtro precisa estar antes dele.
## DOC-CONSOLIDATION-01 - Consolidacao documental (2026-11-29)
- **Decisao:** criar docs/CURRENT_STATE.md e docs/DOCUMENTATION_INDEX.md, atualizar README.md e docs/AI_START_HERE.md, e marcar as copias antigas da raiz (AI_HANDOFF.md, AI_DECISIONS.md, AI_TEST_RESULTS.md) como descontinuadas sem apagar o conteudo original.
- **Motivo:** evitar que agentes leiam copias truncadas da raiz em vez da fonte de verdade em docs/, e reduzir o tempo de onboarding com um resumo curto e um indice.
- **Preservacao:** nenhum arquivo de evidencia foi sobrescrito; as copias da raiz receberam um banner e mantiveram os bytes originais apos o banner.
- **Rejeitado:** reescrever/normalizar os grandes arquivos de handoff/decisoes/testes para UTF-8 - risco de corromper evidencia e diff gigantesco sem ganho real.
- **Proximo passo:** manter docs/CURRENT_STATE.md atualizado quando o estado do produto mudar de forma relevante.
## DOC-CONSOLIDATION-02 - Indice completo e saude documental (2026-11-29)
- **Decisao:** gerar docs/DOCUMENTATION_FULL_INDEX.md (todos os 70 .md fora de .toolchain) e docs/DOCUMENTATION_HEALTH.md, e corrigir o unico titulo faltante em prompts/tarefa.md.
- **Motivo:** aplicar a mesma melhoria de navegacao/qualidade a todo o conjunto de Markdown, sem reescrever arquivos de evidencia.
- **Rejeitado:** adicionar H1 aos arquivos .vibe/KNOWLEDGE.md, pois usam front matter YAML e nao sao documentacao de produto.


## MUSIC-SUPERVISION-01 - Revisao de problemas menores da Music App (2026-11-29)
- **Item 1 (RemoteCommandServer):** removido o fallback `?pin=` da query string; o PIN agora e aceito apenas no header `X-Philco-Pin`. Decisao de seguranca (evita vazamento em logs/historico do navegador). Clientes/links antigos que passavam `?pin=` deixam de funcionar; documentado aqui como quebra intencional.
- **Item 2 (MusicActivity):** o foco agora e movido para `playbackToggle` ANTES de `setEnabled(false)`/`setFocusable(false)` do seek bar, evitando salto inesperado de foco quando a faixa sem duracao desabilita o controle.
- **Item 3 (MainActivity):** quando `dynProgressRow.getWidth()==0` na primeira renderizacao, um unico `post()` reagenda `updateDynamicBar()` apos o layout, evitando barra de progresso presa em 0.
- **Item 4 (MainActivity):** `decodeSceneBitmap` (cena de clima do standby, 720p RGB_565) agora roda em thread de fundo; a aplicacao do bitmap volta para a UI thread com verificacao de stale (`targetRes != saverSceneRes`).
- **Item 5 (NewsRepository):** o join dos workers de feed agora usa orcamento global (`JOIN_BUDGET_MS` total) em vez de `JOIN_BUDGET_MS` por thread, evitando espera de ate 3x o prazo.
