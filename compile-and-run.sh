#!/bin/bash
echo "========================================"
echo "  Sistema de Fórmulas de Produção"
echo "========================================"

mkdir -p out

echo "Compilando..."
javac -cp "lib/mysql-connector.jar" -d out src/pckproduto/*.java
if [ $? -ne 0 ]; then
    echo "ERRO na compilação."
    exit 1
fi
echo "OK: Compilado."

# Copia frontend
mkdir -p out/frontend
cp frontend/index.html out/frontend/index.html

echo ""
echo "Iniciando servidor na porta 8080..."
echo "Acesse: http://localhost:8080"
echo "Pressione Ctrl+C para encerrar."
echo ""
java -cp "out:lib/mysql-connector.jar" pckproduto.SistemaFormulaApp --server
