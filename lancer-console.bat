@echo off
rem Lance le mode console d'origine (menu texte).
chcp 65001 >nul
cd /d "%~dp0"
java -Dfile.encoding=UTF-8 -cp snowride.jar snowride.Main
pause
