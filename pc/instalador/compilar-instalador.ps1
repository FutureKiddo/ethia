# Crea «Instalar Kosmia.exe» (el instalador común de la familia, %USERPROFILE%\instalador-comun) con Kosmia para
# Windows dentro. NO lo ejecutes sin turno: compila con Gradle (pesado) y luego con dotnet.
#   powershell -NoProfile -ExecutionPolicy Bypass -File <carpeta de kosmia>\pc\instalador\compilar-instalador.ps1 [-Salida <carpeta>]
# 1. ..\gradlew -p pc createDistributable: la carpeta con Kosmia.exe, su Java (solo los módulos que usa) y la app;
# 2. instalador-comun\build.ps1 con instalador\kosmia.json, el icono y esa carpeta.
# Kosmia se instala en %LOCALAPPDATA%\Programs\Kosmia (sin pedir administrador); sus datos, en %APPDATA%\Noche Confy\Kosmia.
param([string]$Salida = '')
$ErrorActionPreference = 'Stop'
$pc = Split-Path $PSScriptRoot -Parent          # ...\kosmia\pc (rutas absolutas: build.ps1 las necesita así)
$raiz = Split-Path $pc -Parent                  # ...\kosmia
$version = ((Get-Content (Join-Path $pc 'build.gradle.kts') -Raw) | Select-String 'packageVersion = "([^"]+)"').Matches[0].Groups[1].Value
if (-not $Salida) { $Salida = Join-Path $pc 'build\instalador' }
New-Item -ItemType Directory -Force $Salida | Out-Null

if (-not $env:JAVA_HOME) { $env:JAVA_HOME = 'C:\Program Files\Microsoft\jdk-17.0.20.8-hotspot' }
Write-Host "1/2 Kosmia $version para Windows (Gradle)..."
Push-Location $raiz
try {
    & .\gradlew.bat -p pc createDistributable --max-workers=2 -q
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo compilar Kosmia para Windows' }
} finally {
    & .\gradlew.bat -p pc --stop | Out-Null
    Pop-Location
}
$carpeta = Join-Path $pc 'build\compose\binaries\main\app\Kosmia'
if (-not (Test-Path (Join-Path $carpeta 'Kosmia.exe'))) { throw "No está $carpeta\Kosmia.exe" }

Write-Host '2/2 El instalador...'
$exe = Join-Path $Salida 'Instalar Kosmia.exe'
& powershell -NoProfile -ExecutionPolicy Bypass -File "$env:USERPROFILE\instalador-comun\build.ps1" `
    -Manifest (Join-Path $PSScriptRoot 'kosmia.json') -Files $carpeta `
    -Ico (Join-Path $pc 'icono.ico') -Picture (Join-Path $pc 'src\main\resources\icono.png') `
    -Out $exe -Version $version
if ($LASTEXITCODE -ne 0) { throw 'No se pudo crear el instalador' }
Write-Host "Listo: $exe"
