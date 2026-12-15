@echo off
chcp 65001 >nul
setlocal
rem ============================================================
rem  构建脚本：只负责编译 release APK，不做任何复制/分发
rem  用法：build.bat    （可在任意目录调用）
rem
rem  产物路径：app\build\outputs\apk\release\观匣.apk
rem  后续的复制分发（根目录、Z 盘等）由调用方自行处理。
rem ============================================================
set "ROOT=%~dp0"
set "GRADLE=%ROOT%.toolchain\gradle-8.7\gradle-8.7\bin\gradle.bat"

if not exist "%GRADLE%" (
    echo [ERROR] 未找到 Gradle 8.7: %GRADLE%
    echo 请安装 Gradle 8.7，或修改本脚本中的 GRADLE 路径。
    exit /b 1
)

pushd "%ROOT%"
echo 正在构建 release APK...
call "%GRADLE%" :app:assembleRelease --console=plain
if errorlevel 1 (
    popd
    echo [ERROR] 构建失败。
    exit /b 1
)
popd

set "SRC_APK=%ROOT%app\build\outputs\apk\release\观匣.apk"
if not exist "%SRC_APK%" (
    echo [ERROR] 未找到构建产物: %SRC_APK%
    exit /b 1
)

echo.
echo [DONE] 构建完成，产物位于:
echo        %SRC_APK%
endlocal
