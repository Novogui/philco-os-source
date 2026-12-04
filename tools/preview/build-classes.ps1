# Compila as fontes do PhilcoOS direto para o preview desktop (so classes Java).
# Usar apenas barras normais: backslash neste shell vira caracteres de controle.
$jdk   = "C:/PhilcoOS/.toolchain/jdk17/jdk-17.0.21+9"
$sdk   = "C:/PhilcoOS/.toolchain/android-sdk/platforms/android-35"
$src   = "C:/PhilcoOS/source/philco-home/src"
$out   = "C:/PhilcoOS/tools/preview/out"
$rjar  = "C:/PhilcoOS/source/philco-home/build/intermediates/compile_and_runtime_not_namespaced_r_class_jar/debug/processDebugResources/R.jar"
$consc = "C:/PhilcoOS/.toolchain/gradle-home/caches/8.9/transforms/8b7758cd10957d86dd47485f5aa387d1/transformed/conscrypt-android-2.5.2-runtime.jar"
$classesDir = "$out/appclasses"
$jarFile   = "$out/app.jar"

$files = Get-ChildItem "$src/com", "$src/debug/java" -Recurse -Filter "*.java" -ErrorAction SilentlyContinue |
    ForEach-Object { $_.FullName }
"fontes: $($files.Count)"

Remove-Item $jarFile -ErrorAction SilentlyContinue
if (Test-Path $classesDir) { Remove-Item $classesDir -Recurse -Force }
New-Item -ItemType Directory -Force -Path $classesDir | Out-Null

& "$jdk/bin/javac.exe" -encoding UTF-8 -nowarn -source 8 -target 8 -cp "$sdk/android.jar;$consc;$rjar" -d $classesDir @files
if ($LASTEXITCODE -ne 0) {
    "JAVAC_FALHOU exit=$LASTEXITCODE"
    exit 1
}
"javac OK"

# SEM passo de jar: o launcher (PhilcoPreview.cs) aponta o classpath direto
# para $classesDir. Este script existe apenas como rebuild manual/fallback.
exit 0