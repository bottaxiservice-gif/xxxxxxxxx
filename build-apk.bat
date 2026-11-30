@echo off
echo Building WhatsApp Sound Sticker Maker APK...
call gradlew.bat assembleDebug
if %ERRORLEVEL% NEQ 0 (
    echo Build failed. Make sure Android Studio / Android SDK and JDK 17 are installed.
    pause
    exit /b %ERRORLEVEL%
)
echo.
echo SUCCESS! APK generated at:
echo app\build\outputs\apk\debug\app-debug.apk
pause
