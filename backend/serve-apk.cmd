@echo off
rem Dev helper: serve the debug APK folder over HTTP (port 8899) detached, logging to server-apk.log.
cd /d "%~dp0"
node scripts\serveApk.mjs "%~dp0..\android\app\build\outputs\apk\debug" 8899 >> "%~dp0server-apk.log" 2>&1
