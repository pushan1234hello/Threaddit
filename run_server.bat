@echo off
if not exist target\chatapp.jar call build.bat
if errorlevel 1 exit /b 1
set CHAT_DB_PATH=chat_app.db
java -cp target\chatapp.jar com.chatapp.server.ChatServer 5000
