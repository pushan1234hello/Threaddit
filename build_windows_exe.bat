@echo off
setlocal
 echo ===================================================
 echo   Building ChatApp Windows EXE Installer
 echo ===================================================
call build.bat
if errorlevel 1 exit /b 1
where jpackage >nul 2>nul
if errorlevel 1 (
  echo [ERROR] jpackage not found. Install a full JDK 21, not only a JRE.
  exit /b 1
)
where candle >nul 2>nul
if errorlevel 1 (
  echo [ERROR] WiX Toolset 3.x is required by jpackage to create an EXE installer.
  echo Install WiX Toolset 3.11 and add its bin folder to PATH, then retry.
  exit /b 1
)
if exist package-input rmdir /s /q package-input
mkdir package-input
copy /y target\chatapp.jar package-input\chatapp.jar >nul
if not exist dist mkdir dist
jpackage --type exe --name ChatApp --input package-input --main-jar chatapp.jar --main-class com.chatapp.client.ClientGUI --dest dist --win-menu --win-shortcut --win-dir-chooser --win-per-user-install
if errorlevel 1 (
  echo [ERROR] EXE packaging failed.
  exit /b 1
)
echo [SUCCESS] Installer created in dist\
endlocal
