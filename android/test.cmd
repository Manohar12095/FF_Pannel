@echo off
set JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot
cd /d "%~dp0"
call C:\dev\gradle-8.11.1\bin\gradle.bat --console=plain --daemon --max-workers=1 -Dorg.gradle.parallel=false :app:testDebugUnitTest > test.log 2>&1
echo TEST_EXIT=%ERRORLEVEL% >> test.log
echo TEST_DONE >> test.log
