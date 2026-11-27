@echo off
cd /d "%~dp0"
java -jar railway-mas.jar --mode all --config input/config_failures.json --output output
pause
