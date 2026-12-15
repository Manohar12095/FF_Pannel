@echo off
rem Phase 6 DoD: R8 + resource shrinking, then report the release APK size.
set JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot
cd /d "%~dp0"
call gradlew.bat --console=plain --no-parallel --max-workers=1 :app:assembleRelease > release.log 2>&1
echo RELEASE_EXIT=%ERRORLEVEL% >> release.log
echo RELEASE_DONE >> release.log
