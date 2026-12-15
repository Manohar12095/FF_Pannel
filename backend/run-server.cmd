@echo off
rem Runs the licence API detached from any terminal (dev helper).
cd /d "%~dp0"
set PORT=8787
node "%~dp0dist\index.js" >> "%~dp0server.log" 2>&1
