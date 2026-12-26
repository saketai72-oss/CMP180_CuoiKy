param(
    [int]$TcpPort = 5050,
    [int]$RmiPort = 1099,
    [string]$ServerName = "Phong Co CMP180 LAN"
)

$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
$outDir = Join-Path $root "out"
if (-not (Test-Path $outDir)) {
    & (Join-Path $PSScriptRoot "build.ps1")
}

$java = if (Get-Command java -ErrorAction SilentlyContinue) { "java" } else { Join-Path $env:USERPROFILE ".jdks\temurin-21\bin\java.exe" }
Set-Location $root
& $java "-Dfile.encoding=UTF-8" -cp $outDir chess.server.ChessServer $TcpPort $RmiPort $ServerName
