@echo off
chcp 65001 >nul
title CMP180 Chess Server
pushd "%~dp0"

set "JAVA_EXE=java"
where java >nul 2>nul
if errorlevel 1 (
    if exist "%USERPROFILE%\.jdks\temurin-21\bin\java.exe" (
        set "JAVA_EXE=%USERPROFILE%\.jdks\temurin-21\bin\java.exe"
    ) else if exist "\\vmware-host\Shared Folders\JDK21\bin\java.exe" (
        set "JAVA_EXE=\\vmware-host\Shared Folders\JDK21\bin\java.exe"
    ) else (
        echo [LOI] Khong tim thay Java. Vui long cai JDK 17/21.
        pause
        popd
        exit /b 1
    )
)

if not exist "out\chess\server\ChessServer.class" (
    echo Dang bien dich ma nguon...
    powershell -ExecutionPolicy Bypass -File "scripts\build.ps1"
    if errorlevel 1 (
        pause
        popd
        exit /b 1
    )
)

echo Khoi dong CMP180 Chess Server...
"%JAVA_EXE%" "-Dfile.encoding=UTF-8" -cp "out" chess.server.ChessServer 5050 1099 "Phong Co CMP180 LAN"
pause
popd
