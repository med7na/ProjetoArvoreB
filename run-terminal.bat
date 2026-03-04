@echo off
echo ========================================
echo  Sistema de Formulas - MODO TERMINAL
echo ========================================
if not exist out mkdir out
javac -cp "lib\mysql-connector.jar" -d out src\pckproduto\*.java
if errorlevel 1 ( echo ERRO na compilacao. & pause & exit /b 1 )
java -cp "out;lib\mysql-connector.jar" pckproduto.SistemaFormulaApp
pause
