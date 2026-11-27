@echo off
cd /d "%~dp0"

set /p HOST_IP=IP of this client PC: 
set /p SERVER_IP=IP of server PC: 

echo.
echo Select scenario:
echo   Enter - input/config.json
echo   1 - input/scenario_1_simple.json
echo   2 - input/scenario_2_hub_bottleneck.json
echo   3 - input/scenario_3_overtaking_and_headon.json
echo   4 - input/scenario_4_complex_multihop_failures.json
set /p CFG=Scenario: 

if "%CFG%"=="" set CFG=input/config.json
if "%CFG%"=="1" set CFG=input/scenario_1_simple.json
if "%CFG%"=="2" set CFG=input/scenario_2_hub_bottleneck.json
if "%CFG%"=="3" set CFG=input/scenario_3_overtaking_and_headon.json
if "%CFG%"=="4" set CFG=input/scenario_4_complex_multihop_failures.json

echo Running with config: %CFG%
java -jar railway-mas.jar --mode client --server-host %SERVER_IP% --client-index 1 --client-count 2 --config %CFG%
pause
