param(
    [string]$Device = '192.168.0.71:5555',
    [string]$VideoId = 'UQPVJVRFaqs',
    [int]$Seconds = 300,
    [string]$Label = 'test',
    [int]$PerfMode = 0  # 0=off, 1=on, 2=reduced_cycles
)

# Measures one SmartTube session with Performance Mode state.
# No install. No app/kernel/partition change. Filtered logs and metrics only.

$ErrorActionPreference = 'Continue'
$env:TMP = 'C:\PhilcoOS\output\work\adtmp'
$env:TEMP = $env:TMP
$adb = 'C:\PhilcoOS\.toolchain\android-sdk\platform-tools\adb.exe'
$out = "C:\PhilcoOS\output\device\smarttube_${Label}_5min"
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
'# SmartTube ' + $Label + ' single session - ' + (Get-Date -Format 'yyyy-MM-dd HH:mm') | Out-File -Encoding UTF8 $report
'Video: ' + $VideoId | Out-File -Append -Encoding UTF8 $report
'Device: ' + $Device | Out-File -Append -Encoding UTF8 $report
'PerfMode: ' + $PerfMode | Out-File -Append -Encoding UTF8 $report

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
    $mem = ((AdbShell 'dumpsys meminfo org.smarttube.stable') | Select-String -Pattern 'TOTAL') | Out-String
    $memLine = ($mem -split "`n" | Where-Object { $_ -match 'TOTAL' }) -join ' '
    $free = ((AdbShell 'free | head -2') | Out-String)
    $freeLine = ($free -split "`n" | Where-Object { $_ -match 'Mem:' }) -join ' '
    $cpuRaw = ((AdbShell 'top -n 1') | Select-String -Pattern 'org.smarttube.stable|Home|surfaceflinger') | Out-String
    $cpuLine = ($cpuRaw -split "`n" | Where-Object { $_ -match '.' }) -join ' | '

    '' | Out-File -Append -Encoding UTF8 $report
    ('## Sample ' + $i + ' ' + (Get-Date -Format 'yyyy-MM-dd HH:mm:ss')) | Out-File -Append -Encoding UTF8 $report
    ('focus=' + $focusLine) | Out-File -Append -Encoding UTF8 $report
    ('proc=' + $procLine) | Out-File -Append -Encoding UTF8 $report
    ('mem=' + $memLine) | Out-File -Append -Encoding UTF8 $report
    ('free=' + $freeLine) | Out-File -Append -Encoding UTF8 $report
    ('cpu=' + $cpuLine) | Out-File -Append -Encoding UTF8 $report

    # Performance Mode actions
    if ($PerfMode -eq 1) {
        # Mode ON: reduce cycles
        AdbShell ('settings put global' + [char]39 + 'dyn_bar_autohide' + [char]39 + ' 1') | Out-Null
        AdbShell ('settings put global' + [char]39 + 'pref_performance_mode' + [char]39 + ' 1') | Out-Null
    } elseif ($PerfMode -eq 2) {
        # Reduced cycles: faster reduction
        AdbShell ('settings put global' + [char]39 + 'dyn_bar_autohide' + [char]39 + ' 1') | Out-Null
        AdbShell ('settings put global' + [char]39 + 'pref_performance_mode' + [char]39 + ' 1') | Out-Null
        AdbShell ('settings put global' + [char]39 + 'performance_mode' + [char]39 + ' 1') | Out-Null
    }

    if ($i -lt 17) {
        if ($PerfMode -eq 0) { Start-Sleep -Seconds 45 }
        elseif ($PerfMode -eq 1) { Start-Sleep -Seconds 55 }
        elseif ($PerfMode -eq 2) { Start-Sleep -Seconds 35 }
    }
}

'measure_end=' + (Get-Date).ToString('yyyy-MM-dd HH:mm:ss') | Out-File -Append -Encoding UTF8 $report
& $adb -s $Device shell screencap -p /sdcard/st720_5min_${Label}_end.png | Out-Null
& $adb -s $Device pull /sdcard/st720_5min_${Label}_end.png ("$out\st720_5min_${Label}_end.png") | Out-Null

$raw = (& $adb -s $Device shell 'logcat -v time -d')
$lines = $raw -split "`r?`n" | Where-Object {
    $_ -notmatch 'PoToken|potoken|BotGuard|botguard|Generated poToken|identifier=|Authorization'
}
$filteredPath = Join-Path $out 'smarttube_${Label}_5min_logcat_filtered.txt'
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