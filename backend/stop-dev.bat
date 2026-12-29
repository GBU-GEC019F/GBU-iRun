@echo off
setlocal
set "FOUND="

for /f "tokens=5" %%p in ('netstat -ano ^| findstr ":8080" ^| findstr "LISTENING"') do (
  set "FOUND=1"
  taskkill /PID %%p /F >nul 2>&1
)

if defined FOUND (
  echo Backend on port 8080 has been stopped.
) else (
  echo No process is listening on port 8080.
)
pause
