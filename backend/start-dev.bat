@echo off
setlocal
cd /d "%~dp0"

set "JAR=runningerrands-server\target\runningerrands-server-1.0-SNAPSHOT.jar"
set "MYSQLD=C:\Program Files\MySQL\MySQL Server 8.4\bin\mysqld.exe"
set "MYSQL_INI=D:\mysql\my.ini"
set "REDIS=D:\Redis\redis-server.exe"

netstat -ano | findstr ":3306" | findstr "LISTENING" >nul
if errorlevel 1 (
  if exist "%MYSQLD%" (
    echo [1/3] Starting MySQL ...
    start "iRun MySQL" /min "%MYSQLD%" --defaults-file="%MYSQL_INI%"
    timeout /t 6 /nobreak >nul
  ) else (
    echo [WARN] mysqld.exe not found at %MYSQLD%
  )
)

netstat -ano | findstr ":6379" | findstr "LISTENING" >nul
if errorlevel 1 (
  if exist "%REDIS%" (
    echo [2/3] Starting Redis ...
    start "iRun Redis" /min "%REDIS%" --port 6379
    timeout /t 2 /nobreak >nul
  ) else (
    echo [WARN] redis-server.exe not found at %REDIS%
  )
)

netstat -ano | findstr ":8080" | findstr "LISTENING" >nul
if not errorlevel 1 (
  echo [ERROR] Port 8080 is already in use. Run stop-dev.bat first.
  pause
  exit /b 1
)

if not exist "%JAR%" (
  echo [INFO] Building backend, please wait...
  call runningerrands-server\mvnw.cmd -q -DskipTests package
  if errorlevel 1 (
    echo [ERROR] Build failed.
    pause
    exit /b 1
  )
)

echo [3/3] Starting backend ...
start "iRun Backend" java -jar "%JAR%"
echo.
echo Admin  : http://localhost:8080/api/login
echo Swagger: http://localhost:8080/api/doc.html
echo Close the "iRun Backend" window to stop the server.
pause
