param(
    [string]$Device = '192.168.0.71:5555',
    [string]$VideoId = 'UQPVJVRFaqs',
    [int]$Seconds = 300,
    [string]$ExpectedFormat = '854, 480',
    [string]$Label = '480p30',
    [string]$Out = 'C:\PhilcoOS\output\device\smarttube_480p30_5min'
)

# Measures one SmartTube 720p session without saving tokens.
# No install. No app/kernel/partition change. Filtered logs and metrics only.

$ErrorActionPreference = 'Continue'
$env:TMP = 'C:\PhilcoOS\output\work\adtmp'
$env:TEMP = $env:TMP
$adb = 'C:\PhilcoOS\.toolchain\android-sdk\platform-tools\adb.exe'
$out = $Out
New-Item -ItemType Directory -Force $out | Out-Null

function AdbShell([string]$command) {
    & $adb -s $Device shell $command
}

& $adb kill-server | Out-Null
Start-Sleep -Seconds 2
& $adb start-server | Out-Null
& $adb connect $Device | Out-Null
Start-Sleep -Seconds 2

$report = Join-Path $out 'session_report.md'
$stamp = Get-Date -Format 'yyyy-MM-dd HH:mm'
'# SmartTube ' + $Label + ' single session - ' + $stamp | Out-File -Encoding UTF8 $report
'Video: ' + $VideoId | Out-File -Append -Encoding UTF8 $report
'Device: ' + $Device | Out-File -Append -Encoding UTF8 $report

& $adb -s $Device shell am force-stop org.smarttube.stable | Out-Null
AdbShell 'logcat -c'
Start-Sleep -Milliseconds 500
AdbShell ('am start -a android.intent.action.VIEW -d ' + [char]39 + 'https://www.youtube.com/watch?v=' + $VideoId + [char]39 + ' org.smarttube.stable') | Out-Null

$ready = $false
for ($i = 0; $i -lt 18; $i++) {
    Start-Sleep -Seconds 5
    & $adb -s $Device shell screencap -p /sdcard/_st720_5min_probe.png | Out-Null
    $sizeText = (AdbShell 'wc -c < /sdcard/_st720_5min_probe.png').Trim()
    $size = 0
    [void][int]::TryParse($sizeText, [ref]$size)
    $focus = (AdbShell 'dumpsys window | grep mCurrentFocus') | Out-String
    $focusLine = ($focus -split "`n" | Where-Object { $_ -match 'mCurrentFocus' }) -join ' '
    $proc = (AdbShell 'ps | grep org.smarttube.stable') | Out-String
    $procLine = ($proc -split "`n" | Where-Object { $_ -match 'org.smarttube.stable' }) -join ' '
    $logProbe = (AdbShell 'logcat -v time -d') | Out-String
    $has720 = ($logProbe -match $ExpectedFormat) -or ($logProbe -match 'onOutputFormatChanged') -or ($logProbe -match 'onInputFormatChanged')
    ('startup probe ' + $i + ' bytes=' + $size + ' focus=' + $focusLine + ' proc=' + [bool]$procLine + ' decoder_format=' + [bool]$has720 + ' expected=' + $ExpectedFormat) | Out-File -Append -Encoding UTF8 $report
    if ($has720) { $ready = $true; break }
    if (-not $procLine) { break }
    if ($focusLine -match 'com.philco.ultra777.home') { break }
}

'video_ready=' + $ready | Out-File -Append -Encoding UTF8 $report
if (-not $ready) {
    'SESSION_NOT_READY' | Out-File -Append -Encoding UTF8 $report
    AdbShell 'am force-stop org.smarttube.stable'
    AdbShell 'am start -n com.philco.ultra777.home/.MainActivity'
    AdbShell 'settings put system PlayingSource 17'
    return
}

$start = Get-Date
'measure_start=' + $start.ToString('yyyy-MM-dd HH:mm:ss') | Out-File -Append -Encoding UTF8 $report
& $adb -s $Device shell screencap -p /sdcard/st720_5min_start.png | Out-Null
& $adb -s $Device pull /sdcard/st720_5min_start.png ($out + '\st720_5min_start.png') | Out-Null

$stopAt = $start.AddSeconds($Seconds)
$sample = 1
while ((Get-Date) -lt $stopAt) {
    $stampNow = (AdbShell 'date +%F_%H:%M:%S')
    $focus = (AdbShell 'dumpsys window | grep mCurrentFocus') | Out-String
    $focusLine = ($focus -split "`n" | Where-Object { $_ -match 'mCurrentFocus' }) -join ' '
    $proc = ((AdbShell 'ps | grep org.smarttube.stable') | Out-String)
    $procLine = ($proc -split "`n" | Where-Object { $_ -match 'org.smarttube.stable' }) -join ' '
    $mem = ((AdbShell 'dumpsys meminfo org.smarttube.stable') | Select-String -Pattern 'TOTAL') | Out-String
    $memLine = ($mem -split "`n" | Where-Object { $_ -match 'TOTAL' }) -join ' '
    $free = ((AdbShell 'free | head -2') | Out-String)
    $freeLine = ($free -split "`n" | Where-Object { $_ -match 'Mem:' }) -join ' '
    $cpuRaw = ((AdbShell 'top -n 1') | Select-String -Pattern 'org.smarttube.stable|Home|surfaceflinger') | Out-String
    $cpuLine = ($cpuRaw -split "`n" | Where-Object { $_ -match '.' }) -join ' | '

    '' | Out-File -Append -Encoding UTF8 $report
    ('## Sample ' + $sample + ' ' + $stampNow) | Out-File -Append -Encoding UTF8 $report
    ('focus=' + $focusLine) | Out-File -Append -Encoding UTF8 $report
    ('proc=' + $procLine) | Out-File -Append -Encoding UTF8 $report
    ('mem=' + $memLine) | Out-File -Append -Encoding UTF8 $report
    ('free=' + $freeLine) | Out-File -Append -Encoding UTF8 $report
    ('cpu=' + $cpuLine) | Out-File -Append -Encoding UTF8 $report

    $sample++
    if ((Get-Date) -lt $stopAt) { Start-Sleep -Seconds 45 }
}

'measure_end=' + (Get-Date).ToString('yyyy-MM-dd HH:mm:ss') | Out-File -Append -Encoding UTF8 $report
& $adb -s $Device shell screencap -p /sdcard/st720_5min_end.png | Out-Null
& $adb -s $Device pull /sdcard/st720_5min_end.png ($out + '\st720_5min_end.png') | Out-Null

$raw = (& $adb -s $Device shell 'logcat -v time -d')
$lines = $raw -split "`r?`n" | Where-Object {
    $_ -notmatch 'PoToken|potoken|BotGuard|botguard|Generated poToken|identifier=|Authorization'
}
$filteredPath = Join-Path $out 'smarttube_720p_5min_logcat_filtered.txt'
$lines | Select-String -Pattern 'dropOutputBuffer|skipOutputBuffer|onPlayerError|PlaybackException|Response code|Fatal signal|invalid address|onInputFormatChanged|configureCodec|onOutputFormatChanged|TrackingService.*position|Process org.smarttube' | Out-File -Append -Encoding UTF8 $filteredPath

$dropCount = ($lines | Select-String 'dropOutputBuffer').Count
$skipCount = ($lines | Select-String 'skipOutputBuffer').Count
$error403 = ($lines | Select-String 'Response code: 403').Count
$fatal = ($lines | Select-String 'Fatal signal').Count
('drops=' + $dropCount + ' skips=' + $skipCount + ' errors403=' + $error403 + ' fatal=' + $fatal) | Out-File -Append -Encoding UTF8 $report

AdbShell 'am force-stop org.smarttube.stable'
AdbShell 'am start -n com.philco.ultra777.home/.MainActivity'
AdbShell 'settings put system PlayingSource 17'
'state_restored=true' | Out-File -Append -Encoding UTF8 $report