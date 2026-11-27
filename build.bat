@echo off
rem Presented by: Filippo
rem Compiles the game into build\psi-card-game.jar (Windows). Needs Java 17+.
rem If the Kotlin compiler is missing, it is downloaded once into ..\tools.
setlocal
cd /d "%~dp0"

where java >nul 2>nul
if errorlevel 1 (
  echo Java not found. Install a JDK 17 or newer, e.g. https://adoptium.net
  exit /b 1
)

set "KOTLINC="
where kotlinc >nul 2>nul
if not errorlevel 1 set "KOTLINC=kotlinc"
if not defined KOTLINC if exist "..\tools\kotlinc\bin\kotlinc.bat" set "KOTLINC=..\tools\kotlinc\bin\kotlinc.bat"
if not defined KOTLINC (
  echo Kotlin compiler not found: downloading Kotlin 2.2.0 into ..\tools ...
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $ProgressPreference='SilentlyContinue'; [Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; New-Item -ItemType Directory -Force -Path '..\tools' | Out-Null; Invoke-WebRequest -UseBasicParsing -Uri 'https://github.com/JetBrains/kotlin/releases/download/v2.2.0/kotlin-compiler-2.2.0.zip' -OutFile '..\tools\kotlin-compiler.zip'; Expand-Archive -Force -Path '..\tools\kotlin-compiler.zip' -DestinationPath '..\tools'; Remove-Item '..\tools\kotlin-compiler.zip'"
  if errorlevel 1 (
    echo Download failed. Get kotlin-compiler-2.2.0.zip from
    echo https://github.com/JetBrains/kotlin/releases/tag/v2.2.0 and unzip it into ..\tools
    exit /b 1
  )
  set "KOTLINC=..\tools\kotlinc\bin\kotlinc.bat"
)

if not exist build mkdir build
echo Compiling with %KOTLINC% ...
call "%KOTLINC%" src -include-runtime -d build\psi-card-game.jar
if errorlevel 1 (
  echo Build failed.
  exit /b 1
)
echo Built build\psi-card-game.jar
exit /b 0
