@echo off
setlocal
 echo ===================================================
 echo   Building Multithreaded ChatApp (Java 21 + Maven)
 echo ===================================================
where mvn >nul 2>nul
if errorlevel 1 (
  echo [ERROR] Maven was not found. Install Apache Maven and add it to PATH.
  exit /b 1
)
where java >nul 2>nul
if errorlevel 1 (
  echo [ERROR] Java was not found. Install JDK 21 and add it to PATH.
  exit /b 1
)
mvn -B clean package
if errorlevel 1 (
  echo [ERROR] Build failed.
  exit /b 1
)
echo [SUCCESS] target\chatapp.jar created.
endlocal
