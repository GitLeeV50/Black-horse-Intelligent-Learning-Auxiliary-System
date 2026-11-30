@echo off
rem ===================================================================
rem  Black-horse Intelligent Learning Auxiliary System - launcher
rem  Double-click the shortcut "启动项目" (or this file) to start.
rem ===================================================================
setlocal
cd /d "%~dp0"

rem ---- 窗口标题（必须在 chcp 之前设置，否则中文会被改码页打断） ----
title 黑马智能学习辅助系统 · COMP603 Project 1

rem ---- 1. Locate Java (prefer JAVA_HOME, then PATH) ----
set "JAVA_EXE="
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" (
    set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
)
if not defined JAVA_EXE (
    where java >nul 2>&1
    if not errorlevel 1 (
        set "JAVA_EXE=java"
    )
)
if not defined JAVA_EXE if exist "D:\dev\jdk21-current\bin\java.exe" (
    set "JAVA_HOME=D:\dev\jdk21-current"
    set "JAVA_EXE=D:\dev\jdk21-current\bin\java.exe"
    set "PATH=D:\dev\jdk21-current\bin;%PATH%"
)
if not defined JAVA_EXE (
    echo [!] Java 21+ not found. Please set JAVA_HOME or add java to PATH.
    pause
    exit /b 1
)

rem ---- 2. Console must be UTF-8 for Chinese output ----
chcp 65001 >nul

rem ---- 3. Build the jar on first run (or after source changes) ----
if not exist "target\learning-assistant.jar" (
    echo [*] target\learning-assistant.jar not found, building with Maven ...
    set "MVN_CMD="
    where mvn >nul 2>&1
    if not errorlevel 1 (
        set "MVN_CMD=mvn"
    ) else if exist "D:\dev\apache-maven-3.9.16\bin\mvn.cmd" (
        set "MVN_CMD=D:\dev\apache-maven-3.9.16\bin\mvn.cmd"
    )
    if not defined MVN_CMD (
        echo [!] Maven not found. Please install Maven 3.9+ and add mvn to PATH.
        pause
        exit /b 1
    )
    call "%MVN_CMD%" -B -q clean package -DskipTests
    if errorlevel 1 (
        echo [!] Build failed. See the messages above.
        pause
        exit /b 1
    )
    echo [*] Build finished.
)

rem ---- 4. Run (must start from project root: data/ is a relative path) ----
echo [*] Starting the system ... (type Q at any menu to quit)
echo.
"%JAVA_EXE%" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -jar "target\learning-assistant.jar"

if errorlevel 1 (
    echo.
    echo [!] The program exited with an error.
    pause
    exit /b 1
)

endlocal
