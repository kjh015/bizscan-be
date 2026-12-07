@echo off
rem Runs load-test\run.ps1. Usage: lt smoke (PowerShell: .\lt smoke). See load-test\README.md
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0load-test\run.ps1" %*
