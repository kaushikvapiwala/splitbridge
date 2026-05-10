@echo off
set DIR=%~dp0
if "%JAVA_HOME%"=="" (
  set JAVA_BIN=java
) else (
  set JAVA_BIN=%JAVA_HOME%\bin\java
)
"%JAVA_BIN%" -jar "%DIR%gradle\wrapper\gradle-wrapper.jar" %*

