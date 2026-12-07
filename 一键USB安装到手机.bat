@echo off
chcp 65001 >nul
setlocal
set "ADB=D:\AndroidToolchain\sdk\platform-tools\adb.exe"
set "APK=%~dp0release\暂放-Stow-v1.0.0-release.apk"

if not exist "%APK%" (
    echo [错误] 未找到安装包：%APK%
    pause
    exit /b 1
)

echo 正在检测已连接的安卓设备（请确保手机已开启 USB 调试）...
"%ADB%" devices
echo.
echo 正在安装「暂放 Stow v1.0.0」到手机...
"%ADB%" install -r "%APK%"
if %errorlevel% equ 0 (
    echo.
    echo [成功] 已安装完成！可在手机桌面找到「暂放」图标，也可长按桌面添加「暂放快捷卡」4x2 微件。
) else (
    echo.
    echo [提示] 安装未完成，请检查手机是否已允许 USB 调试安装，或直接将 release 目录下的 APK 传到手机点击安装。
)
pause
