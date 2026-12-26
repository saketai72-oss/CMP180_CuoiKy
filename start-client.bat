@echo off
chcp 65001 >nul
set "APP_DIR=%~dp0"

set "JAVAW_EXE=javaw"
where javaw >nul 2>nul
if errorlevel 1 (
    if exist "%USERPROFILE%\.jdks\temurin-21\bin\javaw.exe" (
        set "JAVAW_EXE=%USERPROFILE%\.jdks\temurin-21\bin\javaw.exe"
    ) else if exist "\\vmware-host\Shared Folders\JDK21\bin\javaw.exe" (
        set "JAVAW_EXE=\\vmware-host\Shared Folders\JDK21\bin\javaw.exe"
    ) else (
        echo [LOI] Khong tim thay Java. Vui long cai JDK 17/21.
        pause
        exit /b 1
    )
)

if not exist "%APP_DIR%out\chess\client\ui\ChessClientApp.class" (
    echo Dang bien dich ma nguon...
    powershell -ExecutionPolicy Bypass -File "%APP_DIR%scripts\build.ps1"
    if errorlevel 1 (
        pause
        exit /b 1
    )
)

start "" "%JAVAW_EXE%" "-Dfile.encoding=UTF-8" -cp "%APP_DIR%out" chess.client.ui.ChessClientApp
