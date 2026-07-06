@echo off
rem ============================================================
rem  Image & Video Viewer - build-from-source first-time setup.
rem
rem  >>> If you only want to RUN the app, you do NOT need this. <<<
rem      Download the ready-to-run release instead:
rem      https://github.com/JP-Discoveries/Image-Video-Viewer/releases/latest
rem
rem  This script is for DEVELOPERS building from the source tree.
rem  It ensures a JDK 21 is available (installing one if missing),
rem  then builds the project with the bundled Maven Wrapper.
rem  You only need to run it once per PC.
rem
rem  Robustness notes (same approach as the Zephyr installer):
rem    - Relaunches once under cmd /k so the window stays OPEN even
rem      if something fails early.
rem    - Writes install-log.txt from the first step, so the last
rem      line always shows where it stopped.
rem ============================================================

if not defined _IVV_STAYOPEN (
    set "_IVV_STAYOPEN=1"
    cmd /k "%~f0"
    exit /b
)

setlocal enabledelayedexpansion
cd /d "%~dp0"

set "LOG=%~dp0install-log.txt"
set "JDK_DIR=%~dp0jdk"
set "ADOPTIUM_API=https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse?project=jdk"

> "!LOG!" echo Image ^& Video Viewer install log
>> "!LOG!" echo script = %~f0
>> "!LOG!" echo folder = %CD%
>> "!LOG!" echo [step] start

echo ============================================
echo    Image ^& Video Viewer - source build setup
echo ============================================
echo.
echo Just want to RUN the app? You do not need this script -
echo download the ready-to-run release instead:
echo   https://github.com/JP-Discoveries/Image-Video-Viewer/releases/latest
echo.
echo This installs a JDK 21 (if missing) and builds from source.
echo You only need to run it once per PC.
echo.
>> "!LOG!" echo [step] intro shown

rem --- Look for a usable JDK (needs javac to compile). ---
>> "!LOG!" echo [step] detecting a JDK
call :detect_jdk
if defined JAVA_HOME (
    echo Found a JDK at: !JAVA_HOME!
    >> "!LOG!" echo [ok] JDK at !JAVA_HOME!
    goto :have_jdk
)
if defined JAVAC_ON_PATH (
    echo Found javac on PATH - using it.
    >> "!LOG!" echo [ok] javac on PATH
    goto :have_jdk
)

echo No JDK found. Installing one...
>> "!LOG!" echo [step] no JDK found - installing

rem --- Preferred: winget (if it exists on this PC). ---
where winget >nul 2>&1
if errorlevel 1 (
    echo winget is not available - will download a portable JDK instead.
    >> "!LOG!" echo [info] winget not found
    goto :portable_jdk
)

echo Installing Eclipse Temurin 21 via winget...
>> "!LOG!" echo [step] winget install Temurin 21
winget install --id EclipseAdoptium.Temurin.21.JDK -e --accept-source-agreements --accept-package-agreements
>> "!LOG!" echo [step] winget exit = !errorlevel!

rem winget updates machine PATH/JAVA_HOME, but this session won't see
rem it, so locate the freshly installed JDK directly.
for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\jdk-21*") do set "JAVA_HOME=%%D"
if defined JAVA_HOME if exist "!JAVA_HOME!\bin\javac.exe" (
    echo Installed JDK at: !JAVA_HOME!
    >> "!LOG!" echo [ok] winget JDK at !JAVA_HOME!
    goto :have_jdk
)

echo winget install did not yield a usable JDK - falling back to a portable one.
>> "!LOG!" echo [warn] winget JDK not usable - falling back
set "JAVA_HOME="

:portable_jdk
echo.
echo Downloading a portable Temurin 21 JDK (no admin needed)...
>> "!LOG!" echo [step] downloading portable JDK
set "JDK_ZIP=%TEMP%\temurin21-jdk.zip"
set "JDK_TMP=%TEMP%\ivv-jdk-extract"
powershell -NoProfile -Command "try { Invoke-WebRequest -Uri '%ADOPTIUM_API%' -OutFile '%JDK_ZIP%' -UseBasicParsing } catch { exit 1 }"
if errorlevel 1 (
    echo ERROR: JDK download failed. Check your internet connection.
    echo Or install a JDK 21 yourself from https://adoptium.net/ and re-run.
    >> "!LOG!" echo [error] JDK download failed
    goto :done
)

echo Extracting JDK...
>> "!LOG!" echo [step] extracting portable JDK
if exist "%JDK_TMP%" rmdir /s /q "%JDK_TMP%"
powershell -NoProfile -Command "Expand-Archive -Path '%JDK_ZIP%' -DestinationPath '%JDK_TMP%' -Force"
if errorlevel 1 (
    echo ERROR: JDK extraction failed.
    >> "!LOG!" echo [error] JDK extraction failed
    goto :done
)

rem The zip contains a single jdk-21.x subfolder; move it to jdk\.
if exist "%JDK_DIR%" rmdir /s /q "%JDK_DIR%"
for /f "delims=" %%D in ('dir /b /ad "%JDK_TMP%"') do move "%JDK_TMP%\%%D" "%JDK_DIR%" >nul
rmdir /s /q "%JDK_TMP%" 2>nul
del /q "%JDK_ZIP%" 2>nul

if not exist "%JDK_DIR%\bin\javac.exe" (
    echo ERROR: portable JDK looks wrong - bin\javac.exe not found.
    >> "!LOG!" echo [error] portable JDK missing javac
    goto :done
)
set "JAVA_HOME=%JDK_DIR%"
echo Portable JDK ready at: !JAVA_HOME!
>> "!LOG!" echo [ok] portable JDK at !JAVA_HOME!

:have_jdk
if defined JAVA_HOME set "PATH=!JAVA_HOME!\bin;!PATH!"
rem Record the JDK so Run.bat finds the SAME one in a fresh shell. This
rem matters most for the winget case: its JDK is not on this session's
rem PATH, and setx only takes effect in terminals opened afterward.
if defined JAVA_HOME >"%~dp0.jdk_home" echo !JAVA_HOME!
if defined JAVA_HOME setx JAVA_HOME "!JAVA_HOME!" >nul 2>&1
if defined JAVA_HOME >> "!LOG!" echo [step] recorded JAVA_HOME = !JAVA_HOME!
echo.
echo === Building the app (first run downloads Maven + dependencies) ===
>> "!LOG!" echo [step] mvnw -B package
echo.
call "%~dp0mvnw.cmd" -B package
set "BUILD_RC=!errorlevel!"
>> "!LOG!" echo [step] build exit = !BUILD_RC!

echo.
if not "!BUILD_RC!"=="0" goto :build_failed

echo ============================================
echo    Setup complete!
echo ============================================
echo.
echo To launch the app, run:  Run.bat
echo.
>> "!LOG!" echo [done] setup complete
goto :done

:build_failed
echo === Build FAILED - exit code !BUILD_RC! ===
echo See install-log.txt and the output above.

:done
>> "!LOG!" echo [step] end
echo.
echo A full log was saved to: %LOG%
echo.
pause
exit /b

rem ------------------------------------------------------------
rem  :detect_jdk  - sets JAVA_HOME (to a JDK home) or JAVAC_ON_PATH.
rem ------------------------------------------------------------
:detect_jdk
set "JAVAC_ON_PATH="
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" exit /b 0
set "JAVA_HOME="
if exist "%JDK_DIR%\bin\javac.exe" (
    set "JAVA_HOME=%JDK_DIR%"
    exit /b 0
)
where javac >nul 2>&1
if not errorlevel 1 set "JAVAC_ON_PATH=1"
exit /b 0
