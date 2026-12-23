# Builds the signed release APK and copies it to dist\uPod-<version>.apk
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

if (-not (Test-Path 'keystore.properties')) {
    throw 'keystore.properties is missing, so the APK would be unsigned. See "Signing" in README.md.'
}

# Use JAVA_HOME if it is set, otherwise the newest JDK in %LOCALAPPDATA%\Android\jdk.
if (-not $env:JAVA_HOME) {
    $jdk = Get-ChildItem "$env:LOCALAPPDATA\Android\jdk" -Directory -ErrorAction SilentlyContinue |
        Sort-Object Name | Select-Object -Last 1
    if (-not $jdk) { throw 'No JDK found. Install JDK 17 or newer and set JAVA_HOME.' }
    $env:JAVA_HOME = $jdk.FullName
}

& .\gradlew.bat --console=plain assembleRelease
if ($LASTEXITCODE -ne 0) { throw "The build failed (exit code $LASTEXITCODE)." }

$out = 'app\build\outputs\apk\release'
$version = (Get-Content "$out\output-metadata.json" -Raw | ConvertFrom-Json).elements[0].versionName
New-Item -ItemType Directory -Force dist | Out-Null
$apk = "dist\uPod-$version.apk"
Copy-Item "$out\app-release.apk" $apk -Force

$hash = (Get-FileHash $apk -Algorithm SHA256).Hash.ToLower()
Write-Host ''
Write-Host "Built $apk ($([math]::Round((Get-Item $apk).Length / 1MB, 1)) MB)"
Write-Host "SHA-256 $hash"
