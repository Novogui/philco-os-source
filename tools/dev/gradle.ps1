#!/usr/bin/env pwsh
# Gradle local do PHILCOOS ULTRA 777.
#
# Resolve os 2 bloqueios de AMBIENTE deste host (Windows), que nao tem nada a ver
# com o projeto e quebram qualquer `gradle`/`gradlew` chamado sem este wrapper:
#
#  1. `java.nio.file.AccessDeniedException` em C:\Users\<user>\AppData\Local\Temp
#     -> o Windows REDIRIGIONA esse caminho (pasta de pacote/AppContainer) e o
#        Gradle nao consegue criar o tempdir. Nao adianta rodar como admin.
#     Solucao: TEMP/TMP apontando para dentro do repo.
#
#  2. `AccessDeniedException` em C:\Users\<user>\.android\debug.keystore.lock
#     -> o Android User Home padrao tambem e inacessivel.
#     Solucao: ANDROID_USER_HOME local.
#
# NAO use ANDROID_SDK_HOME: ele sobrescreve o caminho do SDK e quebra o
# `AndroidLocationsBuildService` ("Failed to apply plugin com.android.internal.application").
#
# Uso:
#   pwsh tools/dev/gradle.ps1 assembleDebug
#   pwsh tools/dev/gradle.ps1 assembleRelease --offline
#   pwsh tools/dev/gradle.ps1 clean
#
# Os diretorios criados ficam em C:\PhilcoOS\tmp\ (nao rastreado).

$ErrorActionPreference = 'Stop'

$root    = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$tmp     = Join-Path $root 'tmp\gradle-tmp'
$android = Join-Path $root 'tmp\android-home'

New-Item -ItemType Directory -Force -Path $tmp     | Out-Null
New-Item -ItemType Directory -Force -Path $android | Out-Null

$env:TEMP = $tmp
$env:TMP  = $tmp
$env:ANDROID_USER_HOME = $android
Remove-Item Env:ANDROID_SDK_HOME -ErrorAction SilentlyContinue

$env:JAVA_HOME        = Join-Path $root '.toolchain\jdk17\jdk-17.0.21+9'
$env:ANDROID_SDK_ROOT = Join-Path $root '.toolchain\android-sdk'
$env:GRADLE_USER_HOME = Join-Path $root '.toolchain\gradle-home'

$gradle = Join-Path $root '.toolchain\gradle-8.9\bin\gradle.bat'
$module = Join-Path $root 'source\philco-home'

Push-Location $module
try {
    & $gradle --console=plain @args
    $code = $LASTEXITCODE
} finally {
    Pop-Location
}
exit $code