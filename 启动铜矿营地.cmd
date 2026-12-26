@echo off
setlocal
cd /d "%~dp0"
call gradlew.bat --no-configuration-cache -PcopperCamp runObfClient
if errorlevel 1 (
    echo.
    echo Failed to launch the MITE New Era client. See the Gradle output above.
    pause
)
endlocal
