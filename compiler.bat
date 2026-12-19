@echo off
rem Recompile le projet et reconstruit snowride.jar (JDK 11 ou plus requis : javac et jar).
chcp 65001 >nul
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
dir /s /b src\*.java > sources.txt
javac -encoding UTF-8 -d out @sources.txt
if errorlevel 1 (
  del sources.txt
  echo Erreur de compilation.
  pause
  exit /b 1
)
del sources.txt
jar --create --file snowride.jar --main-class snowride.MainGraphique -C out .
echo snowride.jar reconstruit.
pause
