# Installed TV baseline artifacts

- Device build fingerprint: `realtek/rtd298x_tv001/rtd298x_tv001:4.4.2/KOT49H/eng.wubf.20170531.092306:eng/test-keys`
- Build date: `Wed May 31 09:24:26 CST 2017`
- Source: read-only ADB pull from `192.168.0.71:5555`; no TV settings changed.
- Binder `tv` is registered; `/sys/class/backlight` is absent. `/system/bin/TvServer` is absent at that exact path. `services.jar`, `framework.jar` and `framework2.jar` contain `classes.dex`.
- Adjacent `services.odex`, `framework.odex`, and `framework2.odex` were not present at the checked paths. This does not exclude optimized code elsewhere.

| Pulled file | Device source | Bytes | SHA-256 |
|---|---|---:|---|
| `framework.classes.dex` | `Derived from pulled archive` | 9430604 | `CC04E79E75BCDD1A0B87FEEB02325B302447D1D3FE55B87D19A61CC575CB1AE9` |
| `framework.jar` | `/system/framework/framework.jar` | 3839252 | `624DFD27FE24468AF7D99A1093A947D163A29C80E55C6BD31B4810BE254D2E02` |
| `framework2.jar` | `/system/framework/framework2.jar` | 591538 | `C266BFFB849EAB235B4E5DBB3A27D4DE481CA0F3F47E67CD60FD2C946EFCD036` |
| `libandroid_servers.so` | `/system/lib/libandroid_servers.so` | 135132 | `F8E4E9AA3E66A6E51BF0C9670B4A901BE2DFBE2E07A64188E6AE6FF7CB81D4AC` |
| `services.classes.dex` | `Derived from pulled archive` | 3406800 | `225F67A2D49808FA821194CD6DA4707D5A04B67D415B840F4828C6F86A878269` |
| `services.jar` | `/system/framework/services.jar` | 1520689 | `83435A97E642AF9BA80E0BBA2788026999F0AD678ED2979DB24909291A234517` |
| `SourceMenu.apk` | `/system/app/SourceMenu.apk` | 314131 | `5DC1B81029D367222B5D82E9F46866EDED712D0C8F3B558E3810EC29C89ED2D8` |
| `TSB_Tv.apk` | `/system/app/TSB_Tv.apk` | 3346687 | `6723826EEA638CE787A3D4B40CD5FD385012198CC9BD6BABA2001B00B675104A` |
| `TSB_Tv.classes.dex` | `Derived from pulled archive` | 1235312 | `D3B6BCCF90A807947407A97A7991A1086D36712947A6E4D5B556E7CA246C5B18` |
