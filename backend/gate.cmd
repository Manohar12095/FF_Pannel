@echo off
rem Backend gate (same as verify.cmd; kept for the name used in docs/DECISIONS.md).
call "%~dp0verify.cmd" %*
