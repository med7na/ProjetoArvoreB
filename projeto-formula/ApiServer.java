package pckproduto;

import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Servidor HTTP embutido — sem dependências externas além do JDK.
 * Porta: 8080
 *
 * Endpoints REST:
 *   GET    /api/produtos               lista todos os produtos
 *   GET    /api/formula?id={id}        explosão (árvore JSON) de um produto
 *   GET    /api/producao?id={id}&qtd=N custo para produzir N unidades
 *   POST   /api/produto                cadastra produto  { nome, quantidade }
 *   POST   /api/componente             adiciona componente à fórmula
 *   PUT    /api/preco                  atualiza preço   { componenteId, custo }
 *   DELETE /api/produto?id={id}        exclui produto
 *   GET    /                           serve index.html
 */
public class ApiServer {

    private static final ProdutoDAO    produtoDAO = new ProdutoDAO();
    private static final ItemFormulaDAO itemDAO   = new ItemFormulaDAO();

    public static void startServer() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        server.createContext("/api/produtos",    ApiServer::handleProdutos);
        server.createContext("/api/formula",     ApiServer::handleFormula);
        server.createContext("/api/producao",    ApiServer::handleProducao);
        server.createContext("/api/produto",     ApiServer::handleProduto);
        server.createContext("/api/componente",  ApiServer::handleComponente);
        server.createContext("/api/preco",       ApiServer::handlePreco);
        server.createContext("/",                ApiServer::handleStatic);

        server.setExecutor(null);
        server.start();
        System.out.println("╔══════════════════════════════════════════╗");
        System.out.println("║  Servidor iniciado: http://localhost:8080 ║");
        System.out.println("║  Abra o navegador e acesse o endereço!   ║");
        System.out.println("╚══════════════════════════════════════════╝");
    }

    // ── CORS & helpers ────────────────────────────────────────────
    private static void cors(HttpExchange ex) {
        Headers h = ex.getResponseHeaders();
        h.set("Access-Control-Allow-Origin",  "*");
        h.set("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
        h.set("Access-Control-Allow-Headers", "Content-Type");
    }

    private static void sendJson(HttpExchange ex, int code, String body) throws IOException {
        cors(ex);
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    private static void options(HttpExchange ex) throws IOException {
        cors(ex);
        ex.sendResponseHeaders(204, -1);
    }

    private static String body(HttpExchange ex) throws IOException {
        return new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private static Map<String, String> query(HttpExchange ex) {
        Map<String, String> map = new LinkedHashMap<>();
        String q = ex.getRequestURI().getQuery();
        if (q == null) return map;
        for (String p : q.split("&")) {
            String[] kv = p.split("=", 2);
            if (kv.length == 2)
                map.put(kv[0], URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
        }
        return map;
    }

    /** Extrai valor de chave JSON simples (string ou número) */
    private static String jsonVal(String json, String key) {
        String pat = "\"" + key + "\"";
        int i = json.indexOf(pat);
        if (i < 0) return null;
        i += pat.length();
        while (i < json.length() && (json.charAt(i) == ':' || json.charAt(i) == ' ')) i++;
        if (i >= json.length()) return null;
        if (json.charAt(i) == '"') {
            int end = json.indexOf('"', i + 1);
            return end < 0 ? null : json.substring(i + 1, end);
        }
        int end = i;
        while (end < json.length() && ",}\n\r ".indexOf(json.charAt(end)) < 0) end++;
        return json.substring(i, end).trim();
    }

    // ── Arquivo estático (index.html) ─────────────────────────────
    private static void handleStatic(HttpExchange ex) throws IOException {
        cors(ex);
        if (ex.getRequestMethod().equalsIgnoreCase("OPTIONS")) { options(ex); return; }

        // Tenta carregar index.html de vários locais
        String[] paths = {
            "frontend/index.html",
            "index.html",
            System.getProperty("user.dir") + "/frontend/index.html"
        };
        byte[] content = null;
        for (String p : paths) {
            File f = new File(p);
            if (f.exists()) { content = Files.readAllBytes(f.toPath()); break; }
        }

        if (content == null) {
            String err = "<h1>index.html não encontrado</h1><p>Coloque o frontend/index.html na pasta do projeto.</p>";
            content = err.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            ex.sendResponseHeaders(404, content.length);
        } else {
            ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            ex.sendResponseHeaders(200, content.length);
        }
        try (OutputStream os = ex.getResponseBody()) { os.write(content); }
    }

    // ── GET /api/produtos ─────────────────────────────────────────
    private static void handleProdutos(HttpExchange ex) throws IOException {
        cors(ex);
        if (ex.getRequestMethod().equalsIgnoreCase("OPTIONS")) { options(ex); return; }

        List<Produto> lista = produtoDAO.listarTodos();
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < lista.size(); i++) {
            if (i > 0) sb.append(",");
            Produto p = lista.get(i);
            sb.append(String.format(
                "{\"id\":%d,\"nome\":\"%s\",\"custoTotal\":%.2f,\"quantidadeTotal\":%d}",
                p.getId(), esc(p.getNome()), p.getCustoTotal(), p.getQuantidadeTotal()
            ));
        }
        sb.append("]");
        sendJson(ex, 200, sb.toString());
    }

    // ── GET /api/formula?id=X ─────────────────────────────────────
    private static void handleFormula(HttpExchange ex) throws IOException {
        cors(ex);
        if (ex.getRequestMethod().equalsIgnoreCase("OPTIONS")) { options(ex); return; }

        Map<String, String> q = query(ex);
        String idStr = q.get("id");
        if (idStr == null) { sendJson(ex, 400, "{\"erro\":\"id obrigatório\"}"); return; }

        int id = Integer.parseInt(idStr);
        Produto p = produtoDAO.buscarPorId(id);
        if (p == null) { sendJson(ex, 404, "{\"erro\":\"produto não encontrado\"}"); return; }

        List<ItemFormula> itens = itemDAO.buscarPorProduto(id);
        TreeNode raiz = SistemaFormulaApp.buildTree(itens);
        if (raiz != null) raiz.getItem().setNome(p.getNome());

        String treeJson = SistemaFormulaApp.treeToJson(raiz);
        String resp = String.format(
            "{\"produto\":{\"id\":%d,\"nome\":\"%s\",\"custoTotal\":%.2f,\"quantidadeTotal\":%d},\"arvore\":%s}",
            p.getId(), esc(p.getNome()), p.getCustoTotal(), p.getQuantidadeTotal(), treeJson
        );
        sendJson(ex, 200, resp);
    }

    // ── GET /api/producao?id=X&qtd=N ──────────────────────────────
    private static void handleProducao(HttpExchange ex) throws IOException {
        cors(ex);
        if (ex.getRequestMethod().equalsIgnoreCase("OPTIONS")) { options(ex); return; }

        Map<String, String> q = query(ex);
        String idStr  = q.get("id");
        String qtdStr = q.get("qtd");
        if (idStr == null || qtdStr == null) {
            sendJson(ex, 400, "{\"erro\":\"id e qtd obrigatórios\"}"); return;
        }

        int id  = Integer.parseInt(idStr);
        int qtd = Integer.parseInt(qtdStr);

        Produto p = produtoDAO.buscarPorId(id);
        if (p == null) { sendJson(ex, 404, "{\"erro\":\"produto não encontrado\"}"); return; }

        List<ItemFormula> itens = itemDAO.buscarPorProduto(id);
        TreeNode raiz = SistemaFormulaApp.buildTree(itens);
        if (raiz == null) { sendJson(ex, 200, "{\"itens\":[],\"total\":0}"); return; }
        raiz.getItem().setNome(p.getNome());

        // Monta JSON com detalhes por componente
        StringBuilder sb = new StringBuilder("{\"produto\":\"" + esc(p.getNome()) + "\",\"quantidade\":" + qtd + ",\"itens\":[");
        boolean first = true;
        for (TreeNode filho : raiz.getFilhos()) {
            if (!first) sb.append(",");
            first = false;
            int qtdNec = filho.getItem().getQuantidade() * qtd;
            double custo = filho.getItem().getCusto();
            sb.append(String.format(
                "{\"nome\":\"%s\",\"quantidadeUnitaria\":%d,\"quantidadeTotal\":%d,\"custoUnit\":%.2f,\"custoTotal\":%.2f}",
                esc(filho.getItem().getNome()),
                filho.getItem().getQuantidade(),
                qtdNec,
                custo,
                custo * qtdNec
            ));
        }
        double totalGeral = SistemaFormulaApp.calcularTotal(raiz) * qtd;
        sb.append("],\"total\":").append(String.format("%.2f", totalGeral)).append("}");
        sendJson(ex, 200, sb.toString());
    }

    // ── POST/DELETE /api/produto ───────────────────────────────────
    private static void handleProduto(HttpExchange ex) throws IOException {
        cors(ex);
        String method = ex.getRequestMethod().toUpperCase();

        if (method.equals("OPTIONS")) { options(ex); return; }

        if (method.equals("POST")) {
            String json = body(ex);
            String nome   = jsonVal(json, "nome");
            String qtdStr = jsonVal(json, "quantidade");
            if (nome == null || nome.isEmpty()) {
                sendJson(ex, 400, "{\"erro\":\"nome obrigatório\"}"); return;
            }
            int qtd = (qtdStr == null) ? 0 : Integer.parseInt(qtdStr);
            Produto prod = new Produto(nome, qtd, 0.0);
            int newId = produtoDAO.inserirProduto(prod);
            if (newId <= 0) { sendJson(ex, 500, "{\"erro\":\"falha ao inserir\"}"); return; }
            sendJson(ex, 201, String.format("{\"id\":%d,\"nome\":\"%s\"}", newId, esc(nome)));
            return;
        }

        if (method.equals("DELETE")) {
            Map<String, String> q = query(ex);
            String idStr = q.get("id");
            if (idStr == null) { sendJson(ex, 400, "{\"erro\":\"id obrigatório\"}"); return; }
            int id = Integer.parseInt(idStr);
            itemDAO.excluirPorProduto(id);
            produtoDAO.excluirProduto(id);
            sendJson(ex, 200, "{\"ok\":true}");
            return;
        }

        sendJson(ex, 405, "{\"erro\":\"método não permitido\"}");
    }

    // ── POST /api/componente ───────────────────────────────────────
    private static void handleComponente(HttpExchange ex) throws IOException {
        cors(ex);
        if (ex.getRequestMethod().equalsIgnoreCase("OPTIONS")) { options(ex); return; }
        if (!ex.getRequestMethod().equalsIgnoreCase("POST")) {
            sendJson(ex, 405, "{\"erro\":\"método não permitido\"}"); return;
        }

        String json       = body(ex);
        String prodIdStr  = jsonVal(json, "produtoId");
        String nome       = jsonVal(json, "nome");
        String qtdStr     = jsonVal(json, "quantidade");
        String custoStr   = jsonVal(json, "custo");

        if (prodIdStr == null || nome == null || qtdStr == null || custoStr == null) {
            sendJson(ex, 400, "{\"erro\":\"produtoId, nome, quantidade e custo obrigatórios\"}"); return;
        }

        int prodId = Integer.parseInt(prodIdStr);
        int qtd    = Integer.parseInt(qtdStr);
        double custo = Double.parseDouble(custoStr);

        int compId = itemDAO.garantirComponente(nome, custo);
        if (compId <= 0) { sendJson(ex, 500, "{\"erro\":\"falha ao garantir componente\"}"); return; }
        itemDAO.inserirFormula(prodId, compId, qtd);

        double total = itemDAO.calcularCustoTotal(prodId);
        produtoDAO.atualizarCusto(prodId, total);

        sendJson(ex, 201, String.format(
            "{\"componenteId\":%d,\"nome\":\"%s\",\"quantidade\":%d,\"custo\":%.2f,\"totalProduto\":%.2f}",
            compId, esc(nome), qtd, custo, total
        ));
    }

    // ── PUT /api/preco ────────────────────────────────────────────
    private static void handlePreco(HttpExchange ex) throws IOException {
        cors(ex);
        if (ex.getRequestMethod().equalsIgnoreCase("OPTIONS")) { options(ex); return; }
        if (!ex.getRequestMethod().equalsIgnoreCase("PUT")) {
            sendJson(ex, 405, "{\"erro\":\"método não permitido\"}"); return;
        }

        String json     = body(ex);
        String compStr  = jsonVal(json, "componenteId");
        String prodStr  = jsonVal(json, "produtoId");
        String custoStr = jsonVal(json, "custo");

        if (compStr == null || custoStr == null || prodStr == null) {
            sendJson(ex, 400, "{\"erro\":\"componenteId, produtoId e custo obrigatórios\"}"); return;
        }

        int compId  = Integer.parseInt(compStr);
        int prodId  = Integer.parseInt(prodStr);
        double custo = Double.parseDouble(custoStr);

        itemDAO.atualizarCustoComponente(compId, custo);

        // Implosão: recalcula custo do produto e salva
        double total = itemDAO.calcularCustoTotal(prodId);
        produtoDAO.atualizarCusto(prodId, total);

        sendJson(ex, 200, String.format(
            "{\"ok\":true,\"novoTotalProduto\":%.2f}", total
        ));
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
