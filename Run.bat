@echo off
rem ============================================================
rem  Run the app FROM SOURCE (mvn javafx:run) for development.
rem
rem  >>> Just want to use the app? You do NOT need this. <<<
rem      Download the ready-to-run release instead:
rem      https://github.com/JP-Discoveries/Image-Video-Viewer/releases/latest
rem
rem  This launches the JavaFX app via the bundled Maven Wrapper.
rem  Run install.cmd once first if you have not built before.
rem ============================================================

setlocal enabledelayedexpansion
cd /d "%~dp0"

set "LOG=%~dp0run_log.txt"

rem --- Resolve a JDK: existing JAVA_HOME, then project-local jdk\, then PATH. ---
if defined JAVA_HOME if not exist "%JAVA_HOME%\bin\java.exe" set "JAVA_HOME="
if not defined JAVA_HOME if exist "%~dp0jdk\bin\java.exe" set "JAVA_HOME=%~dp0jdk"
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"

where java >nul 2>&1
if errorlevel 1 (
    echo No Java found. Run install.cmd once first to set up a JDK.
    echo.
    pause
    exit /b 1
)

echo === Image ^& Video Viewer (JavaFX) === > "%LOG%"
echo Started: %DATE% %TIME% >> "%LOG%"
if defined JAVA_HOME echo JAVA_HOME: %JAVA_HOME% >> "%LOG%"
echo. >> "%LOG%"

echo === Image ^& Video Viewer (JavaFX) ===
echo Logging to: %LOG%
echo.

call "%~dp0mvnw.cmd" javafx:run >> "%LOG%" 2>&1
set "EXIT_CODE=%ERRORLEVEL%"

echo. >> "%LOG%"
echo === Done (exit code: %EXIT_CODE%) at %TIME% === >> "%LOG%"

echo.
if %EXIT_CODE% NEQ 0 (
    echo ERROR: build/run exited with code %EXIT_CODE%
    echo.
    echo Last 30 lines of log:
    echo ----------------------------------------
    powershell -NoProfile -Command "Get-Content '%LOG%' -Tail 30"
    echo ----------------------------------------
    echo.
    echo Full log saved to: %LOG%
    echo If Java or Maven was missing, run install.cmd once first.
) else (
    echo Done successfully. Log: %LOG%
)
echo.
pause
