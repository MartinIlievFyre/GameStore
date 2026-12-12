@echo off
setlocal
cd /d "%~dp0"
set "VM="
for /d %%E in ("%USERPROFILE%\.vscode\extensions\redhat.java-*") do for /d %%D in ("%%E\jre\*") do if exist "%%D\bin\java.exe" set "VM=%%D\bin\java.exe"
if not defined VM for %%F in (javac.exe) do set "VM=%%~dp$PATH:Fjava.exe"
if not exist "%VM%" goto fail
if not exist bin mkdir bin
set "LIB=lib"
set "SOURCES=src\Game.java src\Catalog.java src\App.java tests\CatalogTest.java"
if exist App.java (
  set "LIB=."
  set "SOURCES=Game.java Catalog.java App.java CatalogTest.java"
)
"%VM%" -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d bin %SOURCES%
if errorlevel 1 goto fail
if /i "%~1"=="test" (
  "%VM%" -cp bin CatalogTest
  exit /b
)
for /f "tokens=3" %%P in ('reg query "HKLM\SOFTWARE\Microsoft\Microsoft SQL Server\MSSQL15.SQLEXPRESS\MSSQLServer\SuperSocketNetLib\Tcp\IPAll" /v TcpDynamicPorts 2^>nul ^| findstr REG_SZ') do if not "%%P"=="0" set "GAMESTORE_PORT=%%P"
"%VM%" --enable-native-access=ALL-UNNAMED "-Djava.library.path=%LIB%" -cp "bin;%LIB%/*" App
if not errorlevel 1 exit /b
:fail
echo Check your JDK 17+ installation.
pause
exit /b 1

