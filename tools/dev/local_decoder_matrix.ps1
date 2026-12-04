param(
    [string]$Device = '192.168.0.71:5555',
    [string]$ClipDir = 'C:\PhilcoOS\output\device\local_probe'
)

# Testa matriz local AVC no player nativo da TV usando o MediaBrowser.
# NAO altera app, kernel, partições ou firmware. Apenas envia arquivos de teste
# para /sdcard/Movies/REC, inicia o player e coleta logcat por tentativa.

$ErrorActionPreference = 'Stop'
$env:TMP = 'C:\PhilcoOS\output\work\adtmp'
$env:TEMP = $env:TMP
$adb = 'C:\PhilcoOS\.toolchain\android-sdk\platform-tools\adb.exe'
$outDir = 'C:\PhilcoOS\output\device\local_decoder_matrix'
New-Item -ItemType Directory -Force $outDir | Out-Null

$clips = @(
    'avc_640x360_30_high_l31.mp4',
    'avc_720p30_baseline_l30.mp4',
    'avc_720p30_high_v3.mp4',
    'avc_720p24_high_l31.mp4',
    'avc_720p60_baseline.mp4',
    'avc_1080p30_high_l40.mp4'
)

$summary = foreach ($clip in $clips) {
    $local = Join-Path $ClipDir $clip
    if (!(Test-Path $local)) { Write-Error "missing clip $local"; continue }
    $remote = "/sdcard/Movies/REC/$clip"
    & $adb -s $Device shell "rm -f '$remote'"
    & $adb -s $Device push $local $remote | Out-Null
    & $adb -s $Device shell am force-stop com.rtk.mediabrowser | Out-Null
    & $adb -s $Device shell 'logcat -c'
    Start-Sleep -Milliseconds 700
    & $adb -s $Device shell "am start -n com.rtk.mediabrowser/.VideoBrowser --ei mSwitch 1 --ei mPosition 0 --es videoPath $remote" | Out-Null
    Start-Sleep -Seconds 7

    $focus = (& $adb -s $Device shell 'dumpsys window | grep mCurrentFocus') | Out-String
    $log = (& $adb -s $Device shell 'logcat -v time -d') | Out-String
    Set-Content -Path (Join-Path $outDir "$clip.log") -Value $log
    $screenshotPath = "/sdcard/_decoder_probe.png"
    & $adb -s $Device shell "screencap -p $screenshotPath" | Out-Null
    $sizeText = (& $adb -s $Device shell "wc -c < $screenshotPath").Trim()
    & $adb -s $Device shell input keyevent 4 | Out-Null

    $unsupported = ($log -match 'Video resolution not supported')
    $mpError = ($log -match 'error \(1, 0\)') -or ($log -match 'loadmedia fail')
    $loadMedia = ($log -match 'LoadMedia url')
    $result = 'ERROR'
    if ($unsupported) { $result = 'RESOLUCAO_NAO_SUPORTADA' }
    elseif ($mpError) { $result = 'ERRO_MEDIAPLAYER' }
    elseif ($loadMedia) { $result = 'CARREGOU_SEM_ERRO' }

    "| $clip | $result | carregou=$loadMedia | erro_player=$mpError | resolucao_nao_suportada=$unsupported | screenshot_bytes=$sizeText | foco=$(($focus -split "`n" | Where-Object { $_ -match 'mCurrentFocus' }) -join ' ') | log=`output/device/local_decoder_matrix/$clip.log` |"
}

& $adb -s $Device shell am start -n com.philco.ultra777.home/.MainActivity | Out-Null
& $adb -s $Device shell 'settings put system PlayingSource 17' | Out-Null

@"
## Matriz local AVC no player nativo — $(Get-Date -Format 'yyyy-MM-dd HH:mm')

Origem dos arquivos: `output\device\local_probe`
Cada arquivo tem 6s, áudio AAC e vídeo AVC/yuv420p. Teste feito no `MediaBrowser/RTMediaPlayer` via `VideoBrowser` com `/REC/` no caminho.
**Este teste não substitui o teste `MediaCodec` por API própria.** Ele mostra o que o player nativo aceita.

| Arquivo | Resultado | Carregou | Erro MediaPlayer | Resolução não suportada | Screenshot (bytes) | Foco | Log |
|---|---|---|---|---|---|---|---|
$($summary -join "`n")

Fonte restaurada para `PlayingSource=17` e Home trazida para frente ao final.
"@ | Set-Content -Path 'C:\PhilcoOS\output\device\local_decoder_matrix_20261202.md' -Encoding UTF8