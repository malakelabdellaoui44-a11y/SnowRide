@echo off
rem Lance l'application graphique SnowRide (double-clic). Necessite Java 11 ou plus.
chcp 65001 >nul
cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
  echo Java est introuvable. Installez un JDK 11 ou plus, par exemple https://adoptium.net puis relancez.
  pause
  exit /b 1
)
if not exist snowride.jar (
  echo snowride.jar est introuvable dans ce dossier. Lancez d'abord compiler.bat.
  pause
  exit /b 1
)
start "" javaw -Dfile.encoding=UTF-8 -Xmx1g -jar snowride.jar
