# Build Script: Paketkan Orb menjadi native Windows app + single-file Installer & Uninstaller
# Output: dist\OrbSetup-1.0.0.exe

$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $ProjectRoot

Write-Host "=== [1/3] Compiling and packaging JAR + dependencies ===" -ForegroundColor Cyan
mvn clean package
if ($LASTEXITCODE -ne 0) { throw "Maven package failed." }

Copy-Item 'target\orb-1.0.0-SNAPSHOT.jar' 'target\jpackage-input\' -Force

Write-Host "=== [2/3] Building native Windows app-image via jpackage ===" -ForegroundColor Cyan
if (Test-Path 'target\app-image') {
    Remove-Item 'target\app-image' -Recurse -Force
}
jpackage `
    --type app-image `
    --name Orb `
    --app-version 1.0.0 `
    --vendor "Orb Team UPNVJ" `
    --description "Orb - Windows Assistive Touch Utility" `
    --input target\jpackage-input `
    --main-jar orb-1.0.0-SNAPSHOT.jar `
    --main-class com.orb.Main `
    --icon src\main\resources\icons\orb.ico `
    --dest target\app-image `
    --add-modules java.base,java.desktop,java.datatransfer,java.logging,java.prefs,java.xml,jdk.unsupported `
    --java-options "--enable-native-access=ALL-UNNAMED"
if ($LASTEXITCODE -ne 0) { throw "jpackage app-image failed." }

Write-Host "=== [3/3] Compiling single-file Windows Installer (Inno Setup 6) ===" -ForegroundColor Cyan
$isccCandidates = @(
    "C:\DevelopmentTools\Inno Setup 6\ISCC.exe",
    "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe",
    "C:\Program Files (x86)\Inno Setup 6\ISCC.exe",
    "C:\Program Files\Inno Setup 6\ISCC.exe"
)
$iscc = $isccCandidates | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $iscc) {
    $cmd = Get-Command iscc.exe -ErrorAction SilentlyContinue
    if ($cmd) { $iscc = $cmd.Source }
}
if (-not $iscc) {
    throw "Inno Setup 6 (ISCC.exe) belum terpasang. Pasang dengan: winget install JRSoftware.InnoSetup"
}

& $iscc "$ProjectRoot\installer\orb-installer.iss"
if ($LASTEXITCODE -ne 0) { throw "Inno Setup compilation failed." }

$installerFile = Join-Path $ProjectRoot 'dist\OrbSetup-1.0.0.exe'
$sizeMb = [Math]::Round((Get-Item $installerFile).Length / 1MB, 2)
Write-Host "=== DONE! Installer ready: $installerFile ($sizeMb MB) ===" -ForegroundColor Green
