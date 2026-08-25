@echo off
setlocal
rem ============================================================
rem  Build script: assemble release APK and copy it to root
rem  Usage: build.bat    (run from anywhere)
rem ============================================================
set "ROOT=%~dp0"
set "GRADLE=%ROOT%.toolchain\gradle-8.7\gradle-8.7\bin\gradle.bat"

if not exist "%GRADLE%" (
    echo [ERROR] Gradle 8.7 not found: %GRADLE%
    echo Please install Gradle 8.7 or adjust GRADLE path in this script.
    exit /b 1
)

pushd "%ROOT%"
echo Building release APK...
call "%GRADLE%" :app:assembleRelease --console=plain
if errorlevel 1 (
    popd
    echo [ERROR] Build failed.
    exit /b 1
)
popd

set "SRC_APK=%ROOT%app\build\outputs\apk\release\NASvideo.apk"
if not exist "%SRC_APK%" (
    echo [ERROR] APK not found: %SRC_APK%
    exit /b 1
)

copy /Y "%SRC_APK%" "%ROOT%NASvideo.apk" >nul
echo.
echo [DONE] APK copied to: %ROOT%NASvideo.apk
endlocal