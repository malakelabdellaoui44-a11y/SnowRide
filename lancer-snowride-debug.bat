@echo off
rem Meme chose, mais avec une console visible pour lire les erreurs eventuelles.
chcp 65001 >nul
cd /d "%~dp0"
java -Dfile.encoding=UTF-8 -Xmx1g -jar snowride.jar
pause
