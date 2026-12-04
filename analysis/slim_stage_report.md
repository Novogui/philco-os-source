# PhilcoOS slim stage report

Generated UTC: 2026-11-21T02:47:01.4263871Z
Baseline: `C:\PhilcoOS\build\system_stage`
Working copy: `C:\PhilcoOS\build\system_stage_slim`
Official image: `original\PH42F10DSGWAVA8GB.img`; TAR bundle, source SHA-256 documented as `9BCEF48B439998947C2AC64E2C127D7A83D7FBF2FC9F2EB0579ED4C8D7EAFFC0`.
Package layout: outer POSIX TAR; `package4/system.emmc.tar` is the ext4 `/system` tree payload; `config.txt` also directs raw kernel/audio/video firmware and bootloader writes. `secure_boot=0` is in config; recorded member hashes are integrity checks, not a vendor signature verification.
Recovery path identified: boot rescue kernel `0.vmlinux.rescue.bin`, then Realtek `install_a` USB installer. Installer recreates/formats partitions and can overwrite bootloader/kernel/microcode. Recovery path has not been physically tested; no recovery success is claimed.

Baseline file bytes: 564152451; slim file bytes: 521666181; estimated net storage reduction including injected launcher: 42486270 bytes. Tier 1 removals alone: 43685674 bytes. Runtime RAM savings: unmeasured; disk size does not establish PSS reduction.
Launcher injected: `app\PhilcoUltra777\PhilcoUltra777.apk`; SHA-256 `A56C3D7D370D83FC3AEC652F9AC14E024CBD9341466737291AB8983B59AA7374`; zipalign 4 verified; intended archive mode `0644` (repacker default for new regular files). OEM `LancherProject2995.apk` retained as fallback.
Previously stated known-good SHA-256: `8D555DB8AA3F2BDEC8CF549DD2626A66F1E515135867ABDD5213E12B47A78CC4`. Local release matches that hash: `False`. The local release was independently verified as v1-signed for API 19, but this hash mismatch means it is a different artifact than the stated known-good build.
Current `MainActivity.java` SHA-256: `E9C4FE5D5AA5DE9A78B4FC75A220C6120E8D2B2E66EE4D160D365260956ABB07`. Current APK DEX contains `org.smarttube.stable` and `getLaunchIntentForPackage`: `True`. This proves the SmartTube package route is in the local artifact; it does not prove byte-for-byte reproducible build provenance for the different APK hash.

## Installed-TV versus official-package build

Installed-TV evidence sources: `analysis\tv_build_info.txt` and `analysis\tv_info.txt`. Fingerprint: `realtek/rtd298x_tv001/rtd298x_tv001:4.4.2/KOT49H/eng.wubf.20170531.092306:eng/test-keys`. Kernel: `Linux version 3.7.2-298x (wubf@hikeen-255) (gcc version 4.8.3 (Realtek ASDK-4.8.3p1 Build 2003) ) #192 SMP PREEMPT Wed May 31 10:03:26 CST 2017`.
Official-package evidence source: `build\system_stage\build.prop` and extracted main kernel. Fingerprint: `realtek/rtd298x_tv001/rtd298x_tv001:4.4.2/KOT49H/eng.wubf.20170816.163001:eng/test-keys`. Kernel: `Linux version 3.7.2-298x (wubf@hikeen-ubt1) (gcc version 4.8.3 (Realtek ASDK-4.8.3p1 Build 2003) ) #172 SMP PREEMPT Wed Aug 16 17:19:41 CST 2017`.
Both report Android 4.4.2 / API 19 / KOT49H / rtd298x, but the build identifiers and kernel builds differ. The captured TV build is 2017-05-31 with kernel #192; the package stage is 2017-08-16 with kernel #172. The available TV capture has no full `/system` backup or installed-package inventory, so exact file-by-file `/system` differences cannot be asserted. The stock stage remains based on the August 2017 package.

## Runtime memory evidence

Historical TV snapshot in `analysis/tv_info.txt`: `MemTotal 456492 kB`, `MemFree 47532 kB`, `Active(anon) 171228 kB`. Historical `docs/PHILCOOS_ULTRA_777_GLASS_AURORA.md` reports active custom launcher total PSS `11471 kB`; that is not a current post-slim measurement. Stock launcher PSS and per-process `top` data are absent. Current ADB collection could not connect to the local ADB daemon, so current before/after RAM and process rankings remain unavailable; removal sizes are storage savings, not measured RAM savings.

## APK inventory and service classification

| Classification | APK | Package | Declared services |
|---|---|---|---|
| BLOATWARE_TIER1_REMOVED | `system/app/BasicDreams.apk` | `com.android.dreams.basic` | Colors |
| BLOATWARE_TIER1_REMOVED | `system/app/Galaxy4.apk` | `com.android.galaxy4` | .Galaxy4Wallpaper |
| BLOATWARE_TIER1_REMOVED | `system/app/LiveWallpapersPicker.apk` | `com.android.wallpaper.livepicker` | â€” |
| BLOATWARE_TIER1_REMOVED | `system/app/NoiseField.apk` | `com.android.noisefield` | .NoiseFieldWallpaper |
| BLOATWARE_TIER1_REMOVED | `system/app/PhotoTable.apk` | `com.android.dreams.phototable` | PhotoTableDream; FlipperDream |
| BLOATWARE_TIER1_REMOVED | `system/app/SelfTest.apk` | `com.hikeen.selftest` | â€” |
| BLOATWARE_TIER1_REMOVED | `system/priv-app/aptoide.apk` | `cm.aptoidetv.pt.changhong_philco_44` | cm.aptoidetv.pt.service.AccountAuthenticatorService; cm.aptoidetv.pt.controller.SpicedHttpService; cm.aptoidetv.pt.service.RemoteInstallationService; com.google.android.gms.auth.api.signin.RevocationBoundService; com.liulishuo.filedownloader.services.FileDownloadService$SharedMainProcessService; com.liulishuo.filedownloader.services.FileDownloadService$SeparateProcessService |
| BLOATWARE_TIER1_REMOVED | `system/priv-app/OneClickCleaner.apk` | `com.cvte.taskmanager` | â€” |
| BLOATWARE_TIER1_REMOVED | `system/priv-app/QjyBrowser.apk` | `com.qjy.browser` | org.chromium.content.app.SandboxedProcessService0; org.chromium.content.app.SandboxedProcessService1; org.chromium.content.app.SandboxedProcessService2; org.chromium.content.app.SandboxedProcessService3; org.chromium.content.app.SandboxedProcessService4; org.chromium.content.app.SandboxedProcessService5; org.chromium.content.app.SandboxedProcessService6; org.chromium.content.app.SandboxedProcessService7; org.chromium.content.app.SandboxedProcessService8; org.chromium.content.app.SandboxedProcessService9; org.chromium.content.app.SandboxedProcessService10; org.chromium.content.app.SandboxedProcessService11; org.chromium.content.app.SandboxedProcessService12 |
| CRITICAL_KEEP | `system/app/com.cvte.keyservice.apk` | `com.cvte.keyservice` | .KeyService |
| CRITICAL_KEEP | `system/app/DownloadProviderUi.apk` | `com.android.providers.downloads.ui` | â€” |
| CRITICAL_KEEP | `system/app/KeyChain.apk` | `com.android.keychain` | com.android.keychain.KeyChainService |
| CRITICAL_KEEP | `system/app/LancherProject2995.apk` | `com.haiersoft.launcherproject2995hk` | com.haiersoft.lancherproject.activity.MyService |
| CRITICAL_KEEP | `system/app/PackageInstaller.apk` | `com.android.packageinstaller` | â€” |
| CRITICAL_KEEP | `system/app/Provision.apk` | `com.android.provision` | â€” |
| CRITICAL_KEEP | `system/app/SourceMenu.apk` | `com.hikeen.xymenu` | com.hikeen.xymenu.MyService; com.hikeen.xymenu.KeyPadService |
| CRITICAL_KEEP | `system/app/TelephonyProvider.apk` | `com.android.providers.telephony` | â€” |
| CRITICAL_KEEP | `system/app/TSB_Tv.apk` | `com.tsb.tv` | .SleepService; .ModeStore |
| CRITICAL_KEEP | `system/priv-app/DefaultContainerService.apk` | `com.android.defcontainer` | .DefaultContainerService |
| CRITICAL_KEEP | `system/priv-app/DownloadProvider.apk` | `com.android.providers.downloads` | .DownloadService |
| CRITICAL_KEEP | `system/priv-app/ExternalStorageProvider.apk` | `com.android.externalstorage` | â€” |
| CRITICAL_KEEP | `system/priv-app/InputDevices.apk` | `com.android.inputdevices` | â€” |
| CRITICAL_KEEP | `system/priv-app/Keyguard.apk` | `com.android.keyguard` | .KeyguardService |
| CRITICAL_KEEP | `system/priv-app/MediaProvider.apk` | `com.android.providers.media` | MediaScannerService; MtpService |
| CRITICAL_KEEP | `system/priv-app/RTKSettings.apk` | `com.android.settings` | .bluetooth.DockService; .deviceinfo.UpdateService |
| CRITICAL_KEEP | `system/priv-app/SettingsProvider.apk` | `com.android.providers.settings` | â€” |
| CRITICAL_KEEP | `system/priv-app/SystemUI.apk` | `com.android.systemui` | SystemUIService; .screenshot.TakeScreenshotService; .LoadAverageService; .ImageWallpaper; .DessertCaseDream |
| UNCERTAIN_KEEP | `system/app/CertInstaller.apk` | `com.android.certinstaller` | â€” |
| UNCERTAIN_KEEP | `system/app/Development.apk` | `com.android.development` | BadBehaviorActivity$BadService |
| UNCERTAIN_KEEP | `system/app/DocumentsUI.apk` | `com.android.documentsui` | â€” |
| UNCERTAIN_KEEP | `system/app/HTMLViewer.apk` | `com.android.htmlviewer` | â€” |
| UNCERTAIN_KEEP | `system/app/LatinIME.apk` | `com.android.inputmethod.latin` | LatinIME; .spellcheck.AndroidSpellCheckerService; com.android.inputmethod.dictionarypack.DictionaryService |
| UNCERTAIN_KEEP | `system/app/MediaBrowser.apk` | `com.rtk.mediabrowser` | .PlayService; .PlayService_tsb |
| UNCERTAIN_KEEP | `system/app/PacProcessor.apk` | `com.android.pacprocessor` | .PacService |
| UNCERTAIN_KEEP | `system/app/PicoTts.apk` | `com.svox.pico` | .PicoService |
| UNCERTAIN_KEEP | `system/app/RealtekCamera.apk` | `com.realtek.camera` | â€” |
| UNCERTAIN_KEEP | `system/app/RTKMiracast.apk` | `com.rtk.android.miracast` | .FileTransferService |
| UNCERTAIN_KEEP | `system/app/SpeechRecorder.apk` | `com.android.speechrecorder` | â€” |
| UNCERTAIN_KEEP | `system/app/UserDictionaryProvider.apk` | `com.android.providers.userdictionary` | â€” |
| UNCERTAIN_KEEP | `system/app/WAPPushManager.apk` | `com.android.smspush` | .WapPushManager |
| UNCERTAIN_KEEP | `system/priv-app/BackupRestoreConfirmation.apk` | `com.android.backupconfirm` | â€” |
| UNCERTAIN_KEEP | `system/priv-app/CalendarProvider.apk` | `com.android.providers.calendar` | .EmptyService; .CalendarReceiver$RemoveScheduledAlarmsEmptyService; CalendarProviderIntentService |
| UNCERTAIN_KEEP | `system/priv-app/calendarSync.apk` | `com.google.android.syncadapters.calendar` | CalendarSyncAdapterService; CalendarSyncAdapterIntentService |
| UNCERTAIN_KEEP | `system/priv-app/ContactsProvider.apk` | `com.android.providers.contacts` | VoicemailCleanupService |
| UNCERTAIN_KEEP | `system/priv-app/FusedLocation.apk` | `com.android.location.fused` | com.android.location.fused.FusedLocationService |
| UNCERTAIN_KEEP | `system/priv-app/OTAupdate.apk` | `com.hikeen.otaupdate` | com.hikeen.otaupdate.OtaAutoQueryupdateService; com.hikeen.otaupdate.DownloadService |
| UNCERTAIN_KEEP | `system/priv-app/ProxyHandler.apk` | `com.android.proxyhandler` | .ProxyService |
| UNCERTAIN_KEEP | `system/priv-app/RTK_engineer_menu.apk` | `com.rtk.engmenu` | â€” |
| UNCERTAIN_KEEP | `system/priv-app/SharedStorageBackup.apk` | `com.android.sharedstoragebackup` | .ObbBackupService |
| UNCERTAIN_KEEP | `system/priv-app/Shell.apk` | `com.android.shell` | â€” |
| UNCERTAIN_KEEP | `system/priv-app/TeleService.apk` | `com.android.phone` | NetworkQueryService; ClearMissedCallsService; BluetoothPhoneService; EmergencyCallbackModeService; TelephonyDebugService; HfaService |
| UNCERTAIN_KEEP | `system/priv-app/VpnDialogs.apk` | `com.android.vpndialogs` | â€” |
| UNCERTAIN_KEEP | `system/priv-app/WallpaperCropper.apk` | `com.android.wallpapercropper` | â€” |

## Removed files

- `app\BasicDreams.apk`
- `app\Galaxy4.apk`
- `app\LiveWallpapersPicker.apk`
- `app\NoiseField.apk`
- `app\PhotoTable.apk`
- `app\SelfTest.apk`
- `priv-app\OneClickCleaner.apk`
- `priv-app\QjyBrowser.apk`
- `priv-app\aptoide.apk`
- `lib\libwechatvoicereco.so`
- `lib\libwechatvoicesilk.so`
- `lib\libwechatvoicesilk_v5.so`
- `lib\libwechatvoicesilk_v7a.so`

## Retained critical firmware components

- Realtek TV stack: `TSB_Tv.apk`, `SourceMenu.apk`, `RTKSettings.apk`, `com.cvte.keyservice.apk`, `/system/rtk_rootfs`, `/system/vendor`, HALs, kernel modules, `etc/init.tvserver*.sh`, tuner tables and firmware.
- Core Android providers, package installer, keychain, input devices, Keyguard, SystemUI, storage/media/download providers and LatinIME remain.
- OEM fallback launcher `LancherProject2995.apk` remains unchanged.
- All other APKs and services are `UNCERTAIN_KEEP` pending runtime dependency and boot testing.

## Launcher promotion A57

- Previous staged A56 SHA-256: `A56C3D7D370D83FC3AEC652F9AC14E024CBD9341466737291AB8983B59AA7374`; preserved at `C:\PhilcoOS\output\releases\philco-home-A56-A56C3D7D.apk`.
- A57 SHA-256: `13BADB2D4A823E9D960D32E9721E634450E39953D34BE742BCC460A639928676`; archived at `C:\PhilcoOS\output\releases\philco-home-A57-13BADB2D.apk` and promoted to `build\system_stage_slim\app\PhilcoUltra777\PhilcoUltra777.apk`.
- Stage remains a working copy only; no firmware package was created and no partition was written.

## Launcher promotion EB256

- EB256 passed visual validation on the physical TV and is archived at `C:\PhilcoOS\output\releases\philco-home-visual-polish-EB256CA3.apk` (SHA-256 `EB256CA3E7A7131E212EA3CF9C1700581A4AC3EDEF95438582ECD54EB38628E2`).
- A57 remains preserved for rollback at `C:\PhilcoOS\output\releases\philco-home-A57-13BADB2D.apk` (SHA-256 `13BADB2D4A823E9D960D32E9721E634450E39953D34BE742BCC460A639928676`).
- EB256 was promoted into `build\system_stage_slim\app\PhilcoUltra777\PhilcoUltra777.apk`; the staged hash was verified after copy.
- This updates only the local working stage. No firmware package, TV /system, partition, or bootloader was changed.
