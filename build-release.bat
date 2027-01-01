@echo off
setlocal
cd /d "%~dp0"
set NAME=All Our Winters
set VER=1.0.0
set MAINJAR=AevumJME-1.0.jar
set MAINCLASS=pl.aevum.AevumApp
set LIBS=build\install\AevumJME\lib

rem --- ikona: uzywana tylko jesli plik istnieje (build nie wywala sie bez niej) ---
set ICON=
if exist packaging\AOW.ico set ICON=--icon packaging\AOW.ico
if not exist packaging\AOW.ico echo UWAGA: brak packaging\AOW.ico - buduje z domyslna ikona Javy

set OPTS=--java-options "-Xmx2G"
set OPTS=%OPTS% --java-options "--add-opens=java.base/java.lang=ALL-UNNAMED"
set OPTS=%OPTS% --java-options "--add-opens=java.base/java.lang.reflect=ALL-UNNAMED"
set OPTS=%OPTS% --java-options "--add-opens=java.base/java.lang.invoke=ALL-UNNAMED"
set OPTS=%OPTS% --java-options "--add-opens=java.base/java.util=ALL-UNNAMED"
set OPTS=%OPTS% --java-options "--add-opens=java.base/java.math=ALL-UNNAMED"
set OPTS=%OPTS% --java-options "--add-opens=java.base/java.io=ALL-UNNAMED"
set OPTS=%OPTS% --java-options "--add-opens=java.base/java.net=ALL-UNNAMED"
set OPTS=%OPTS% --java-options "--add-opens=java.desktop/java.awt=ALL-UNNAMED"

echo [1/3] Kompilacja i zbieranie bibliotek...
call gradlew installDist
if errorlevel 1 goto :koniec

if not exist "%LIBS%" (
    echo BLAD: nie ma katalogu %LIBS% - gradlew installDist nie zbudowal biblioteki
    goto :koniec
)

echo [2/3] Budowa aplikacji...
rmdir /s /q build\out 2>nul
jpackage --type app-image --name "%NAME%" --input %LIBS% --main-jar %MAINJAR% ^
  --main-class %MAINCLASS% --app-version %VER% --vendor "Jarek" %OPTS% ^
  %ICON% --dest build\out
if errorlevel 1 goto :koniec

echo Kopiuje licencje do katalogu gry...
if exist packaging\LICENSES.txt copy packaging\LICENSES.txt "build\out\%NAME%\" >nul
if not exist packaging\LICENSES.txt echo UWAGA: brak packaging\LICENSES.txt

echo [3/3] Budowa instalatora (WiX, potrwa 2-3 minuty)...
rmdir /s /q build\installer 2>nul
jpackage --type exe --name "%NAME%" --app-image "build\out\%NAME%" ^
  --win-shortcut --win-menu --win-dir-chooser %ICON% ^
  --app-version %VER% --vendor "Jarek" --dest build\installer
if errorlevel 1 goto :koniec

echo.
echo GOTOWE. Instalator lezy w: build\installer
explorer build\installer

:koniec
pause