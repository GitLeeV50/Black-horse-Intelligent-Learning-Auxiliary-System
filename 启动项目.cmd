@echo off
chcp 65001 >nul
rem ===================================================================
rem  Black-horse Intelligent Learning Auxiliary System - launcher
rem  COMP603 / ENSE600  Project 2  (Swing GUI + Apache Derby)
rem  Requires JDK 21 or newer: pom.xml compiles with --release 21.
rem ===================================================================
setlocal enabledelayedexpansion
cd /d "%~dp0"

title Black-horse Learning System - COMP603 Project 2

set "MIN_MAJOR=21"
set "JAVA_EXE="
set "JAVA_VER="
set "JAVA_SEEN="

rem ---- 1. Look for a JDK 21+ in the usual places ---------------------
rem  JAVA21_HOME takes priority: set it to any JDK 21 folder you like.
for %%J in (
    "%JAVA21_HOME%\bin\java.exe"
    "%~dp0jdk\bin\java.exe"
    "%JAVA_HOME%\bin\java.exe"
    "%ProgramFiles%\Eclipse Adoptium\jdk-21*\bin\java.exe"
    "%ProgramFiles%\Java\jdk-21*\bin\java.exe"
    "%ProgramFiles%\Microsoft\jdk-21*\bin\java.exe"
    "%ProgramFiles%\Amazon Corretto\jdk21*\bin\java.exe"
    "%LOCALAPPDATA%\Programs\Eclipse Adoptium\jdk-21*\bin\java.exe"
    "%LOCALAPPDATA%\Programs\Microsoft\jdk-21*\bin\java.exe"
    "%USERPROFILE%\jdk-21*\bin\java.exe"
    "D:\dev\jdk21-current\bin\java.exe"
) do (
    if not defined JAVA_EXE if exist "%%~J" call :probe "%%~J"
)

rem ---- 2. Fall back to whatever java is on PATH ----------------------
if not defined JAVA_EXE (
    where java >nul 2>&1
    if not errorlevel 1 call :probe "java"
)

if not defined JAVA_EXE (
    echo.
    echo [X] 找不到 JDK 21 或更高版本 / JDK 21+ not found.
    if defined JAVA_SEEN echo [X] 已找到 Java !JAVA_SEEN!，版本过低 / too old.
    echo.
    echo     1^) 安装 JDK 21 后重试 / install JDK 21 from https://adoptium.net
    echo     2^) 或设置 JAVA21_HOME 指向 JDK 21 / or point JAVA21_HOME at a JDK 21:
    echo        set JAVA21_HOME=C:\Program Files\Eclipse Adoptium\jdk-21.0.x-y
    echo.
    pause
    exit /b 1
)

echo [*] Java !JAVA_VER!  ^(!JAVA_EXE!^)

rem ---- 3. Build on first run if the jar is missing -------------------
if not exist "target\learning-assistant.jar" (
    echo [*] target\learning-assistant.jar 不存在，尝试用 Maven 构建 ...
    set "MVN_CMD="
    where mvn >nul 2>&1
    if not errorlevel 1 set "MVN_CMD=mvn"
    if not defined MVN_CMD if exist "%~dp0mvnw.cmd" set "MVN_CMD=%~dp0mvnw.cmd"
    if not defined MVN_CMD (
        echo [X] 没有找到 Maven / Maven not found. Install Maven 3.9+ or run:
        echo     mvn clean package -DskipTests
        pause
        exit /b 1
    )
    call "!MVN_CMD!" -B -q clean package -DskipTests
    if errorlevel 1 (
        echo [X] 构建失败，请看上面的错误信息 / Build failed, see the messages above.
        pause
        exit /b 1
    )
    echo [*] 构建完成 / Build finished.
)

rem ---- 4. Run (Swing GUI by default; pass --cui for console mode) ----
echo %* | findstr /i /c:"--cui" >nul
if errorlevel 1 (
    echo [*] 正在启动图形界面 ... / Starting the GUI ...
    echo     控制台模式 / console mode: add --cui
) else (
    echo [*] 正在启动控制台模式 ... / Starting console mode ...
)
echo.
"!JAVA_EXE!" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -jar "target\learning-assistant.jar" %*

if errorlevel 1 (
    echo.
    echo [X] 程序异常退出 / The program exited with an error.
    pause
    exit /b 1
)

endlocal
goto :eof

rem ===================================================================
rem  :probe  <java path>  - 记录版本；仅主版本号 >= MIN_MAJOR 时采纳
rem ===================================================================
:probe
set "CAND=%~1"
"%CAND%" -version >"%TEMP%\pdc_jver.txt" 2>&1
set "RAW="
for /f "tokens=3" %%v in ('findstr /i /c:" version " "%TEMP%\pdc_jver.txt"') do if not defined RAW set "RAW=%%v"
if not defined RAW for /f "tokens=3" %%v in ('findstr /i /c:"version" "%TEMP%\pdc_jver.txt"') do if not defined RAW set "RAW=%%v"
set "NUM=!RAW:"=!"
if not defined NUM goto :eof
set "MAJ="
for /f "tokens=1,2 delims=." %%a in ("!NUM!") do (
    if "%%a"=="1" (set "MAJ=%%b") else (set "MAJ=%%a")
)
set "T=!MAJ!"
for /f "delims=0123456789" %%x in ("!MAJ!") do set "T="
if not defined T goto :eof
if !MAJ! LSS %MIN_MAJOR% (
    if not defined JAVA_SEEN set "JAVA_SEEN=!NUM!"
    goto :eof
)
set "JAVA_EXE=!CAND!"
set "JAVA_VER=!NUM!"
goto :eof
