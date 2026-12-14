@echo off
setlocal
cd /d "%~dp0"
if not exist bin mkdir bin
javac -cp "lib\*" -d bin src\*.java
if errorlevel 1 exit /b %errorlevel%
java -cp "bin;lib\*" App
