@echo off
setlocal EnableExtensions EnableDelayedExpansion
cd /d "%~dp0"

set "ROOT_DIR=%cd%"
set "BACKEND_DIR=%ROOT_DIR%\backend"
set "FRONTEND_DIR=%ROOT_DIR%\frontend"
set "REDIS_HOST=192.168.18.32"
set "REDIS_PORT=6379"
set "MYSQL_HOST=192.168.18.32"
set "MYSQL_PORT=3306"
set "BACKEND_URL=http://localhost:8081/api/posts/600519"

title Stock-BBS One-Click Start

echo ========================================
echo   Stock-BBS One-Click Start
echo ========================================
echo Project Dir: %ROOT_DIR%
echo.

if not exist "%BACKEND_DIR%\pom.xml" (
  echo [ERROR] backend\pom.xml not found
  pause
  exit /b 1
)

if not exist "%FRONTEND_DIR%\package.json" (
  echo [ERROR] frontend\package.json not found
  pause
  exit /b 1
)

where java >nul 2>nul
if errorlevel 1 (
  echo [ERROR] Java not found. Please install JDK 17.
  pause
  exit /b 1
)

where mvn >nul 2>nul
if errorlevel 1 (
  echo [ERROR] Maven not found. Please install Maven 3.6+.
  pause
  exit /b 1
)

where node >nul 2>nul
if errorlevel 1 (
  echo [ERROR] Node.js not found. Please install Node.js 18+.
  pause
  exit /b 1
)

where powershell >nul 2>nul
if errorlevel 1 (
  echo [ERROR] PowerShell not found.
  pause
  exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -Command "$client = New-Object System.Net.Sockets.TcpClient; try { $client.Connect('%REDIS_HOST%', %REDIS_PORT%); if ($client.Connected) { exit 0 } else { exit 1 } } catch { exit 1 } finally { if ($client) { $client.Close() } }"
if errorlevel 1 (
  echo [ERROR] Cannot connect to Redis %REDIS_HOST%:%REDIS_PORT%
  pause
  exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -Command "$client = New-Object System.Net.Sockets.TcpClient; try { $client.Connect('%MYSQL_HOST%', %MYSQL_PORT%); if ($client.Connected) { exit 0 } else { exit 1 } } catch { exit 1 } finally { if ($client) { $client.Close() } }"
if errorlevel 1 (
  echo [ERROR] Cannot connect to MySQL %MYSQL_HOST%:%MYSQL_PORT%
  echo [ERROR] Check whether MySQL is running and whether the port is reachable.
  pause
  exit /b 1
)

echo [1/4] Dependency checks passed
echo.

if not exist "%FRONTEND_DIR%\node_modules" (
  echo [2/4] Installing frontend dependencies...
  pushd "%FRONTEND_DIR%"
  call npm install
  if errorlevel 1 (
    popd
    echo [ERROR] npm install failed
    pause
    exit /b 1
  )
  popd
) else (
  echo [2/4] Frontend dependencies already installed
)

echo.
echo [3/4] Starting backend on 8081...
start "Stock-BBS-Backend" cmd /k "cd /d ""%BACKEND_DIR%"" && mvn spring-boot:run"

set /a BACKEND_WAIT_COUNT=0
:wait_backend
timeout /t 3 /nobreak >nul
curl -s "%BACKEND_URL%" >nul 2>&1
if not errorlevel 1 goto backend_ready
set /a BACKEND_WAIT_COUNT+=1
if !BACKEND_WAIT_COUNT! GEQ 30 goto backend_timeout
goto wait_backend

:backend_timeout
echo [ERROR] Backend did not become ready within 90 seconds.
echo Check the Stock-BBS-Backend window for details.
pause
exit /b 1

:backend_ready
echo [4/4] Starting frontend on 5173...
start "Stock-BBS-Frontend" cmd /k "cd /d ""%FRONTEND_DIR%"" && npm run dev"

echo.
echo ========================================
echo   Started successfully
echo   Frontend: http://localhost:5173
echo   Backend : http://localhost:8081
echo   Redis   : %REDIS_HOST%:%REDIS_PORT%
echo   Press any key here to stop services
echo ========================================
echo.

timeout /t 2 /nobreak >nul
start "" "http://localhost:5173"

pause >nul
taskkill /FI "WINDOWTITLE eq Stock-BBS-Backend*" /F >nul 2>&1
taskkill /FI "WINDOWTITLE eq Stock-BBS-Frontend*" /F >nul 2>&1
endlocal
