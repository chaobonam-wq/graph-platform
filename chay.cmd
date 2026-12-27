@echo off
rem Mo may chu do thi roi mo trinh duyet. Dong cua so nay la tat.
rem Can JDK 25 tro len: tro GRAPH_JAVA_HOME hoac JAVA_HOME toi thu muc cua no.
rem Muon cong khac thi dat GRAPH_PORT truoc khi chay.
setlocal
rem De cua so hien duoc tieng Viet co dau, nhat la dong mat khau cua lan chay dau.
chcp 65001 >nul
if not defined GRAPH_PORT set "GRAPH_PORT=8090"
if "%~1"=="mo-trinh-duyet" goto browser
if defined GRAPH_JAVA_HOME set "JAVA_HOME=%GRAPH_JAVA_HOME%"
if not defined GRAPH_JAVA_HOME if exist "%LOCALAPPDATA%\Data360Lab\Services\jdk25\bin\javac.exe" (
    if not exist "%JAVA_HOME%\release" set "JAVA_HOME=%LOCALAPPDATA%\Data360Lab\Services\jdk25"
)
if not exist "%JAVA_HOME%\bin\java.exe" (
    echo Chua thay Java. Cai JDK 25, roi go lenh nay, mo cua so moi va chay lai:
    echo     setx GRAPH_JAVA_HOME "duong dan toi thu muc JDK 25"
    pause
    exit /b 1
)
set "MAJOR=0"
for /f "tokens=2 delims==." %%v in ('findstr /b "JAVA_VERSION=" "%JAVA_HOME%\release"') do set "MAJOR=%%v"
set "MAJOR=%MAJOR:"=%"
if %MAJOR% LSS 25 if not defined GRAPH_JAVA_HOME if exist "%LOCALAPPDATA%\Data360Lab\Services\jdk25\bin\javac.exe" (
    set "JAVA_HOME=%LOCALAPPDATA%\Data360Lab\Services\jdk25"
    set "MAJOR=25"
)
if %MAJOR% LSS 25 (
    echo Dang dung Java %MAJOR% o "%JAVA_HOME%", chuong trinh can Java 25 tro len.
    echo Cai JDK 25, roi go lenh nay, mo cua so moi va chay lai. JAVA_HOME cu van giu nguyen cho du an khac:
    echo     setx GRAPH_JAVA_HOME "duong dan toi thu muc JDK 25"
    pause
    exit /b 1
)
cd /d "%~dp0graph-server" || exit /b 1
set "JAR=target\graph-server-0.1.0-SNAPSHOT.jar"
"%JAVA_HOME%\bin\java.exe" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 "..\scripts\BuildStamp.java"
if errorlevel 1 (
    echo Khong the xac nhan ban dong goi. Xem loi o tren.
    if /i not "%~1"=="--kiem-tra" pause
    exit /b 1
)
if /i "%~1"=="--kiem-tra" exit /b 0
start "" /b cmd /c ""%~f0" mo-trinh-duyet"
"%JAVA_HOME%\bin\java.exe" --enable-native-access=ALL-UNNAMED -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -jar "%JAR%"
pause
exit /b

:browser
rem Doi toi khi may chu tra loi, nhieu nhat hai phut.
for /l %%i in (1,1,120) do (
    curl -s -o nul "http://127.0.0.1:%GRAPH_PORT%/" && start "" "http://127.0.0.1:%GRAPH_PORT%" && exit /b
    ping -n 2 127.0.0.1 >nul
)
