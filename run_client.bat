@echo off
if not exist target\chatapp.jar call build.bat
if errorlevel 1 exit /b 1
java -cp target\chatapp.jar com.chatapp.client.ClientGUI
