# Mede o custo REAL da Dynamic Bar na TV e guarda screenshot.
# Uso:  powershell -File tools/deploy/measure-bar.ps1 -Label "baseline"
param([string]$Label = "medicao")

$adb  = "C:/PhilcoOS/.toolchain/android-sdk/platform-tools/adb.exe"
$pkg  = "com.philco.ultra777.home"
$log  = "C:/PhilcoOS/tools/deploy/measure.log"
$shot = "C:/PhilcoOS/tools/deploy/shots/measure-$Label-$(Get-Date -Format 'HHmmss').png"

$env:TEMP = "C:/PhilcoOS/.tmp-adb"
$env:TMP  = "C:/PhilcoOS/.tmp-adb"

function Clean($s) { return ($s -replace '\s+', ' ').Trim() }

$mem    = & $adb shell dumpsys meminfo $pkg 2>&1
$hits   = @($mem -match '^\s*TOTAL\s+\d')
$total  = if($hits.Count -gt 0){ Clean $hits[0] } else { "n/a" }
$hits   = @($mem -match '^\s*Dalvik Heap\s')
$dalvik = if($hits.Count -gt 0){ Clean $hits[0] } else { "n/a" }
$hits   = @($mem -match '^\s*Native Heap\s')
$native = if($hits.Count -gt 0){ Clean $hits[0] } else { "n/a" }

$gfx = & $adb shell dumpsys gfxinfo $pkg 2>&1
$fx  = @($gfx -match 'Total frames|Janky|janky')
$fpsLine = if($fx.Count -gt 0){ Clean $fx[0] } else { "n/a" }

& $adb shell screencap -p /sdcard/s.png 2>&1 | Out-Null
New-Item -ItemType Directory -Force -Path (Split-Path $shot) | Out-Null
& $adb pull /sdcard/s.png $shot 2>&1 | Out-Null

$entry = @"

=== $Label :: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss') ===
PSS     : $total
DALVIK  : $dalvik
NATIVE  : $native
GFX     : $fpsLine
SHOT    : $(if(Test-Path $shot){"$shot (" + [math]::Round((Get-Item $shot).Length/1KB) + " KB)"}else{"FALHOU"})
"@
Add-Content -Path $log -Value $entry -Encoding UTF8
$entry