@echo off
rem Runs the game on Windows (Presented by: Filippo), rebuilding first if a source file changed.
rem Examples:
rem   run.bat                      the menu (also works with a double click)
rem   run.bat play hard            play against the computer (easy, normal or hard)
rem   run.bat sim heuristic random 2000
rem   run.bat test
setlocal
cd /d "%~dp0"
set "JAR=build\psi-card-game.jar"

where java >nul 2>nul
if errorlevel 1 (
  echo Java not found. Install a JDK 17 or newer, e.g. https://adoptium.net
  pause
  exit /b 1
)

rem Rebuild when the jar is missing or any .kt file is newer than it.
set "NEED_BUILD=0"
if not exist "%JAR%" set "NEED_BUILD=1"
if "%NEED_BUILD%"=="0" (
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$jar=(Get-Item 'build\psi-card-game.jar').LastWriteTime; if (Get-ChildItem -Path src -Recurse -Filter *.kt | Where-Object { $_.LastWriteTime -gt $jar }) { exit 1 } else { exit 0 }"
  if errorlevel 1 set "NEED_BUILD=1"
)
if "%NEED_BUILD%"=="1" (
  call build.bat
  if errorlevel 1 (
    pause
    exit /b 1
  )
)

java -jar "%JAR%" %*
exit /b %ERRORLEVEL%
