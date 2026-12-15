@echo off
rem Android gate: build + unit tests + lint (see docs/BUILD_PLAN.md).
set JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot
cd /d "%~dp0"
call gradlew.bat --console=plain --no-parallel --max-workers=1 :app:assembleDebug :app:testDebugUnitTest :app:lintDebug > build.log 2>&1
echo BUILD_EXIT=%ERRORLEVEL% >> build.log
echo GATE_DONE >> build.log
type build.log
