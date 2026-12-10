@echo off
chcp 65001 >nul
setlocal
set "ADB="
set "APK=%~dp0release\暂放-Stow-v1.0.3-release.apk"

if not exist "%APK%" (
    echo [错误] 未找到安装包：%APK%
    pause
    exit /b 1
)

rem 优先使用 PATH 中的 adb，再检查 Android SDK 环境变量和默认安装目录。
where adb >nul 2>nul
if not errorlevel 1 set "ADB=adb"

if not defined ADB if defined ANDROID_SDK_ROOT if exist "%ANDROID_SDK_ROOT%\platform-tools\adb.exe" set "ADB=%ANDROID_SDK_ROOT%\platform-tools\adb.exe"
if not defined ADB if defined ANDROID_HOME if exist "%ANDROID_HOME%\platform-tools\adb.exe" set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"
if not defined ADB if defined LOCALAPPDATA if exist "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" set "ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe"

if not defined ADB (
    echo [错误] 未找到 adb.exe。
    echo 请安装 Android SDK Platform-Tools，并将 platform-tools 添加到 PATH，或设置 ANDROID_SDK_ROOT 环境变量。
    pause
    exit /b 1
)

echo 正在检测已连接的安卓设备（请确保手机已开启 USB 调试）...
"%ADB%" devices
if errorlevel 1 (
    echo [错误] adb 无法启动或设备检测失败，请检查 Android SDK Platform-Tools。
    pause
    exit /b 1
)
echo.
echo 正在安装「暂放 Stow v1.0.3」到手机...
"%ADB%" install -r "%APK%"
if errorlevel 1 (
    echo.
    echo [提示] 安装未完成，请检查手机是否已允许 USB 调试安装，或直接将 release 目录下的 APK 传到手机点击安装。
    pause
    exit /b 1
)

echo.
echo [成功] 已安装完成！可在手机桌面找到「暂放」图标，也可长按桌面添加「暂放快捷卡」4x2 微件。
pause
