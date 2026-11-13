@echo off
setlocal
cd /d "%~dp0"
if not defined JAVA_HOME (
    for /d %%J in ("%USERPROFILE%\.jdks\*25*") do (
        if exist "%%~J\bin\java.exe" set "JAVA_HOME=%%~J"
    )
)
if not defined GRADLE_USER_HOME set "GRADLE_USER_HOME=%USERPROFILE%\.gradle"
if exist "storage\mysql-local\client.ini" (
    powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0tools\start-local-mysql.ps1"
    if errorlevel 1 (
        pause
        exit /b 1
    )
)
call gradlew.bat bootRun
if errorlevel 1 pause
