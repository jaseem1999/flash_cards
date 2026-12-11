@echo off
setlocal
set "SCRIPT_DIR=%~dp0"
set "JAVA_EXE=C:\Program Files\Java\jdk-26.0.2\bin\java.exe"
if not exist "%JAVA_EXE%" (
    if defined JAVA_HOME (
        set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
    ) else (
        set "JAVA_EXE=java"
    )
)
if not defined FLASHCARDS_PROJECT_ROOT set "FLASHCARDS_PROJECT_ROOT=%SCRIPT_DIR%.."
"%JAVA_EXE%" -jar "%SCRIPT_DIR%target\testing-automation-mcp-1.0.0.jar" %*
