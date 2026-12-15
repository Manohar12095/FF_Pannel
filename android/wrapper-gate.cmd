@echo off
rem Verify that the committed Gradle wrapper runs the full gate (same as gate.cmd, no build.log).
set JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot
cd /d "%~dp0"
call gradlew.bat --console=plain --no-parallel --max-workers=1 :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
echo WRAPPER_GATE_EXIT=%ERRORLEVEL%
echo WRAPPER_GATE_DONE
