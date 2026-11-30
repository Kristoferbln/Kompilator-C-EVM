@echo off
setlocal
cd /d "%~dp0"
if not exist "target\kompilator-c-evm-1.0.0.jar" (
    echo BRAK PLIKU JAR. Najpierw uruchom Maven -^> Lifecycle -^> package w IntelliJ IDEA.
    pause
    exit /b 1
)
echo === DEMO 1: Arytmetyka - oczekiwane 14 ===
java -jar "target\kompilator-c-evm-1.0.0.jar" "examples\01_arytmetyka.c" --run
if errorlevel 1 goto fail
echo.
echo === DEMO 2: Petla while - oczekiwane 15 ===
java -jar "target\kompilator-c-evm-1.0.0.jar" "examples\03_petla.c" --run
if errorlevel 1 goto fail
echo.
echo === DEMO 3: Funkcje - oczekiwane 31 ===
java -jar "target\kompilator-c-evm-1.0.0.jar" "examples\04_funkcje.c" --run
if errorlevel 1 goto fail
echo.
echo Demonstracja zakonczona. Wyniki .hex, .asm i .bin sa w folderze output.
pause
exit /b 0
:fail
echo Blad uruchomienia. Zobacz INSTRUKCJA_KROK_PO_KROKU.md
pause
exit /b 1
