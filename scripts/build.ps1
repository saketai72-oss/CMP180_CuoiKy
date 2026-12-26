$ErrorActionPreference = "Stop"

function Resolve-JdkBin {
    if (Get-Command javac -ErrorAction SilentlyContinue) {
        return Split-Path (Get-Command javac).Source -Parent
    }
    $portable = Join-Path $env:USERPROFILE ".jdks\temurin-21\bin"
    if (Test-Path (Join-Path $portable "javac.exe")) {
        return $portable
    }
    throw "Khong tim thay javac. Vui long cai JDK 17/21 va them vao PATH."
}

$jdkBin = Resolve-JdkBin
$javac = Join-Path $jdkBin "javac.exe"
$root = Split-Path $PSScriptRoot -Parent
$outDir = Join-Path $root "out"

if (Test-Path $outDir) { Remove-Item -Recurse -Force $outDir }
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

$sources = Get-ChildItem -Path (Join-Path $root "src") -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
Write-Host "Bien dich $($sources.Count) file Java bang $javac ..."
& $javac -encoding UTF-8 -d $outDir @sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Write-Host "Bien dich thanh cong -> $outDir" -ForegroundColor Green
