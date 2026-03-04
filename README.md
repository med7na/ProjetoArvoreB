

Projeto de Estruturas de Dados — Árvore Genérica

---


```
projeto/
├── src/pckproduto/
│   ├── SistemaFormulaApp.java  
│   ├── ApiServer.java        
│   ├── TreeNode.java            
│   ├── ItemFormula.java
│   ├── Componente.java
│   ├── Produto.java
│   ├── ProdutoDAO.java
│   ├── ItemFormulaDAO.java
│   └── DatabaseConnection.java
├── frontend/
│   └── index.html               
├── lib/
│   └── mysql-connector.jar
├── banco.sql
├── compile-and-run.bat         
├── compile-and-run.sh          
└── run-terminal.bat             
```

---

## Pré-requisitos

- **Java JDK 17+** instalado e no PATH
- **MySQL** rodando localmente (porta 3306)

---

## Configurar Banco de Dados

1. Abra o MySQL e execute:
   ```sql
   source banco.sql
   ```
   Isso cria o banco `dbprojeto` com as tabelas e dados de exemplo.

2. Se necessário, edite o usuário/senha em `DatabaseConnection.java`:
   ```java
   private static final String USER     = "root";
   private static final String PASSWORD = "";
   ```

---

## Executar — Servidor Web (Front-End)

### Windows
```
compile-and-run.bat
```

### Linux / Mac
```bash
chmod +x compile-and-run.sh
./compile-and-run.sh
```

Acesse no navegador: **http://localhost:8080**

---



---

## API REST (endpoints do ApiServer)

| Método | Endpoint | Descrição |
|--------|----------|-----------|
| GET | `/api/produtos` | Lista todos os produtos |
| GET | `/api/formula?id=X` | Explosão (árvore JSON) do produto |
| GET | `/api/producao?id=X&qtd=N` | Custo para produzir N unidades |
| POST | `/api/produto` | Cadastra novo produto |
| POST | `/api/componente` | Adiciona componente à fórmula |
| PUT | `/api/preco` | Atualiza preço + implosão automática |
| DELETE | `/api/produto?id=X` | Exclui produto |
