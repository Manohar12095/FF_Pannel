@echo off
rem Backend gate: typecheck + unit/integration tests + build.
setlocal
cd /d "%~dp0"
call npm.cmd run typecheck
echo TYPECHECK_EXIT=%ERRORLEVEL%
call npm.cmd test
echo TEST_EXIT=%ERRORLEVEL%
call npm.cmd run build
echo BUILD_EXIT=%ERRORLEVEL%
echo GATE_DONE
