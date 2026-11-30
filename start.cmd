@echo off
setlocal
cd /d "%~dp0"
title ClauseLens launcher
set "ROOT=%CD%"

echo.
echo   ClauseLens
echo   ----------
echo   API  http://localhost:8080
echo   UI   http://localhost:3000
echo.

where java >nul 2>nul
if errorlevel 1 goto :no_java
where node >nul 2>nul
if errorlevel 1 goto :no_node
where npm >nul 2>nul
if errorlevel 1 goto :no_npm

if exist "frontend\node_modules" goto :deps_ready
echo   Installing frontend dependencies once with npm ci...
pushd frontend
call npm ci
if errorlevel 1 goto :npm_failed
popd
:deps_ready

echo   First run also downloads Maven dependencies; this can take a few minutes.
echo.

call :port_open 8080
if not errorlevel 1 goto :api_running
echo   Starting the API (Spring Boot, "dev" profile, embedded database)...
start "ClauseLens API" /min /d "%ROOT%\backend" cmd /c ".\mvnw.cmd -q -DskipTests spring-boot:run -Dspring-boot.run.profiles=dev"
call :wait_for "http://127.0.0.1:8080/actuator/health" 300 "API"
if errorlevel 1 goto :failed
echo   API ready.
goto :api_done
:api_running
echo   API already listening on port 8080 - reusing it.
:api_done

call :port_open 3000
if not errorlevel 1 goto :ui_running
echo   Starting the UI (Next.js dev server)...
start "ClauseLens UI" /min /d "%ROOT%\frontend" cmd /c "npx next dev --hostname 127.0.0.1 --port 3000"
call :wait_for "http://127.0.0.1:3000/" 240 "UI"
if errorlevel 1 goto :failed
echo   UI ready.
goto :ui_done
:ui_running
echo   UI already listening on port 3000 - reusing it.
:ui_done

if not defined CLAUSELENS_NO_BROWSER start "" "http://localhost:3000"

echo.
echo   ClauseLens is running.
echo.
echo   UI        http://localhost:3000
echo   API docs  http://localhost:8080/swagger-ui.html
echo   Health    http://localhost:8080/actuator/health
echo.
echo   Data: backend\data (database) and backend\storage (uploads).
echo   Stop: close the "ClauseLens API" and "ClauseLens UI" windows.
echo.
exit /b 0

:wait_for
setlocal
powershell -NoProfile -ExecutionPolicy Bypass -Command "$deadline = (Get-Date).AddSeconds(%~2); while ((Get-Date) -lt $deadline) { try { $response = Invoke-WebRequest -UseBasicParsing -Uri '%~1' -TimeoutSec 3; if ($response.StatusCode -ge 200) { exit 0 } } catch { }; Start-Sleep -Seconds 2 }; exit 1"
set "RESULT=%errorlevel%"
if not "%RESULT%"=="0" echo   [x] %~3 did not answer at %~1 within %~2 seconds.
endlocal & exit /b %RESULT%

:port_open
powershell -NoProfile -ExecutionPolicy Bypass -Command "if (Test-NetConnection -ComputerName 127.0.0.1 -Port %~1 -InformationLevel Quiet -WarningAction SilentlyContinue) { exit 0 } else { exit 1 }"
exit /b %errorlevel%

:no_java
echo   [x] Java 25 or newer is required, but "java" is not on PATH.
goto :failed
:no_node
echo   [x] Node.js 24 or newer is required, but "node" is not on PATH.
goto :failed
:no_npm
echo   [x] npm is required, but it is not on PATH.
goto :failed
:npm_failed
popd
echo   [x] npm ci failed. See the output above.
goto :failed

:failed
echo.
echo   Startup stopped. The console windows that opened above show the reason.
pause
exit /b 1
