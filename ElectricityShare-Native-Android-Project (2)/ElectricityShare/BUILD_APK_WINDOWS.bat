@echo off
setlocal
where gradle >nul 2>nul
if errorlevel 1 (
  echo Gradle is not installed or not on PATH.
  echo Open the ElectricityShare folder in Android Studio and use:
  echo Build ^> Build Bundle(s) / APK(s) ^> Build APK(s)
  pause
  exit /b 1
)
gradle --version | findstr /C:"Gradle 8.9" >nul
if errorlevel 1 echo Warning: Android Gradle Plugin 8.7.3 is designed for Gradle 8.9.
gradle assembleDebug
if errorlevel 1 exit /b 1
echo.
echo APK created at: app\build\outputs\apk\debug\app-debug.apk
pause
