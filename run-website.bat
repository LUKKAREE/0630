@echo off
setlocal

cd /d "%~dp0"

set "MAVEN_CMD=mvn"
where mvn >nul 2>nul
if errorlevel 1 (
    set "MAVEN_CMD=C:\tools\apache-maven-3.9.6\bin\mvn.cmd"
)

if not exist "%MAVEN_CMD%" (
    set "MAVEN_CMD=%USERPROFILE%\.vscode\extensions\oracle.oracle-java-25.1.0\nbcode\java\maven\bin\mvn.cmd"
)

if not exist "%MAVEN_CMD%" if /i not "%MAVEN_CMD%"=="mvn" (
    echo Maven was not found.
    echo Install Maven or update the Maven path in run-website.bat.
    pause
    exit /b 1
)

echo Starting CAMP PA website...
echo Open http://localhost:8080/Home.html
echo Press Ctrl+C in this window to stop the server.
"%MAVEN_CMD%" spring-boot:run

pause
