@echo off
echo ========================================
echo  Sistema de Formulas de Producao
echo ========================================

REM Compila todos os .java
echo Compilando...
if not exist out mkdir out
javac -cp "lib\mysql-connector.jar" -d out src\pckproduto\*.java
if errorlevel 1 (
    echo ERRO na compilacao. Verifique o Java JDK instalado.
    pause
    exit /b 1
)
echo OK: Compilado com sucesso.

REM Copia o frontend para dentro de out/ para o servidor encontrar
if not exist out\frontend mkdir out\frontend
copy /Y frontend\index.html out\frontend\index.html >nul

REM Inicia o servidor web + API REST
echo.
echo Iniciando servidor na porta 8080...
echo Acesse: http://localhost:8080
echo Pressione Ctrl+C para encerrar.
echo.
java -cp "out;lib\mysql-connector.jar" pckproduto.SistemaFormulaApp --server
pause
