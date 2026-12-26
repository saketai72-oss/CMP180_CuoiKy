$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
& (Join-Path $PSScriptRoot "build.ps1")
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$java = if (Get-Command java -ErrorAction SilentlyContinue) { "java" } else { Join-Path $env:USERPROFILE ".jdks\temurin-21\bin\java.exe" }
Set-Location $root
& $java -ea "-Dfile.encoding=UTF-8" -cp (Join-Path $root "out") chess.test.ChessSelfTest
exit $LASTEXITCODE
