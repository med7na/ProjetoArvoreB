package pckproduto;

import java.util.*;

public class SistemaFormulaApp {

    private static final Scanner sc = new Scanner(System.in);
    private static final ProdutoDAO produtoDAO = new ProdutoDAO();
    private static final ItemFormulaDAO itemDAO = new ItemFormulaDAO();

    // ══════════════════════════════════════════════════════
    //  1️⃣  buildTree — constrói árvore genérica a partir da lista
    // ══════════════════════════════════════════════════════
    public static TreeNode buildTree(List<ItemFormula> itens) {
        if (itens == null || itens.isEmpty()) return null;

        // Raiz: nó representando o produto (pai de todos os componentes)
        ItemFormula primeiro = itens.get(0);
        ItemFormula raizItem = new ItemFormula(0, 0,
                "Produto #" + primeiro.getProdutoId(), 1, 0.0);
        TreeNode raiz = new TreeNode(raizItem);

        for (ItemFormula it : itens) {
            raiz.addFilho(new TreeNode(it));
        }
        return raiz;
    }

    // ══════════════════════════════════════════════════════
    //  2️⃣  printTree — explosão da fórmula no console
    // ══════════════════════════════════════════════════════
    public static void printTree(TreeNode node, int nivel) {
        if (node == null) return;
        String indent = "  ".repeat(nivel);
        String icone  = nivel == 0 ? "📦" : "├─";
        ItemFormula it = node.getItem();
        if (nivel == 0) {
            System.out.printf("%s%s %s%n", indent, icone, it.getNome());
        } else {
            System.out.printf("%s%s %-22s | Qtd: %2d | Unit: R$%6.2f | Total: R$%7.2f%n",
                    indent, icone, it.getNome(),
                    it.getQuantidade(), it.getCusto(),
                    it.getQuantidade() * it.getCusto());
        }
        for (TreeNode filho : node.getFilhos()) {
            printTree(filho, nivel + 1);
        }
    }

    // ══════════════════════════════════════════════════════
    //  3️⃣  calcularTotal — soma recursiva dos custos na árvore
    // ══════════════════════════════════════════════════════
    public static double calcularTotal(TreeNode node) {
        if (node == null) return 0.0;
        if (node.getFilhos().isEmpty()) {
            return node.getItem().getQuantidade() * node.getItem().getCusto();
        }
        double total = 0.0;
        for (TreeNode filho : node.getFilhos()) {
            total += calcularTotal(filho);
        }
        return total;
    }

    // ══════════════════════════════════════════════════════
    //  4️⃣  calcularProdução — custo para produzir N unidades
    // ══════════════════════════════════════════════════════
    public static void calcularProducao(TreeNode raiz, int qtd) {
        System.out.printf("%nProdução de %d unidade(s) de '%s':%n",
                qtd, raiz.getItem().getNome());
        System.out.println("─".repeat(62));
        double totalGeral = calcularProducaoRec(raiz, qtd);
        System.out.println("─".repeat(62));
        System.out.printf("  %-34s TOTAL: R$ %.2f%n", "", totalGeral);
    }

    private static double calcularProducaoRec(TreeNode node, int qtdProduzir) {
        double total = 0;
        for (TreeNode filho : node.getFilhos()) {
            int qtdNec = filho.getItem().getQuantidade() * qtdProduzir;
            double custo = filho.getItem().getCusto();
            double subtotal = custo * qtdNec;
            System.out.printf("  %-28s %4d unid. × R$%6.2f = R$%8.2f%n",
                    filho.getItem().getNome(), qtdNec, custo, subtotal);
            total += subtotal;
            total += calcularProducaoRec(filho, qtdProduzir);
        }
        return total;
    }

    // ══════════════════════════════════════════════════════
    //  5️⃣  updatePreco — atualiza preço de componente na árvore
    // ══════════════════════════════════════════════════════
    public static boolean updatePreco(TreeNode node, String nomeComponente, double novoPreco) {
        if (node == null) return false;
        if (node.getItem().getNome().equalsIgnoreCase(nomeComponente)) {
            node.getItem().setCusto(novoPreco);
            System.out.printf("✅ '%s' atualizado → R$ %.2f%n", nomeComponente, novoPreco);
            return true;
        }
        for (TreeNode filho : node.getFilhos()) {
            if (updatePreco(filho, nomeComponente, novoPreco)) return true;
        }
        return false;
    }

    // ══════════════════════════════════════════════════════
    //  6️⃣  recalcularProduto — implosão após mudança de preço
    // ══════════════════════════════════════════════════════
    public static double recalcularProduto(TreeNode raiz) {
        double novoTotal = calcularTotal(raiz);
        System.out.printf("%n🔄 Implosão — recalculando '%s'...%n", raiz.getItem().getNome());
        System.out.printf("💰 Novo custo total: R$ %.2f%n", novoTotal);
        return novoTotal;
    }

    // ══════════════════════════════════════════════════════
    //  Utilitário: árvore → JSON (para a API REST)
    // ══════════════════════════════════════════════════════
    public static String treeToJson(TreeNode node) {
        if (node == null) return "null";
        ItemFormula it = node.getItem();
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"nome\":\"").append(esc(it.getNome())).append("\",");
        sb.append("\"componenteId\":").append(it.getComponenteId()).append(",");
        sb.append("\"quantidade\":").append(it.getQuantidade()).append(",");
        sb.append("\"custo\":").append(it.getCusto()).append(",");
        sb.append("\"subtotal\":").append(it.getQuantidade() * it.getCusto()).append(",");
        sb.append("\"total\":").append(calcularTotal(node)).append(",");
        sb.append("\"filhos\":[");
        List<TreeNode> filhos = node.getFilhos();
        for (int i = 0; i < filhos.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(treeToJson(filhos.get(i)));
        }
        sb.append("]}");
        return sb.toString();
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    // ══════════════════════════════════════════════════════
    //  main — menu terminal + opção servidor web
    // ══════════════════════════════════════════════════════
    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("--server")) {
            ApiServer.startServer();
            return;
        }

        while (true) {
            System.out.println("\n=== SISTEMA DE FÓRMULAS DE PRODUÇÃO ===");
            System.out.println("1. Cadastrar produto e fórmula");
            System.out.println("2. Exibir fórmula (explosão)");
            System.out.println("3. Calcular custo total (recalcula e salva)");
            System.out.println("4. Atualizar preço de componente");
            System.out.println("5. Excluir produto");
            System.out.println("6. Listar produtos");
            System.out.println("7. Calcular produção (qtd)");
            System.out.println("8. Iniciar servidor web (front-end)");
            System.out.println("0. Sair");
            System.out.print("Escolha: ");
            String op = sc.nextLine().trim();

            switch (op) {
                case "1" -> cadastrarProduto();
                case "2" -> exibirFormula();
                case "3" -> calcularCusto();
                case "4" -> atualizarComponente();
                case "5" -> excluirProduto();
                case "6" -> listarProdutos();
                case "7" -> calcularProducaoMenu();
                case "8" -> { ApiServer.startServer(); return; }
                case "0" -> { System.out.println("Saindo..."); return; }
                default  -> System.out.println("Opção inválida.");
            }
        }
    }

    private static void cadastrarProduto() {
        System.out.print("Nome do produto principal: ");
        String nome = sc.nextLine().trim();
        if (nome.isEmpty()) { System.out.println("Nome inválido."); return; }

        Produto existente = produtoDAO.buscarPorNome(nome);
        if (existente != null) {
            System.out.println("Produto já existe: " + existente);
            System.out.print("Deseja adicionar quantidade ao estoque? (s/n): ");
            String r = sc.nextLine().trim();
            if (r.equalsIgnoreCase("s")) {
                System.out.print("Quantidade a adicionar: ");
                int qtd = Integer.parseInt(sc.nextLine().trim());
                produtoDAO.atualizarQuantidade(existente.getId(), qtd);
                System.out.println("Quantidade atualizada.");
            }
            return;
        }

        System.out.print("Quantidade inicial (enter = 0): ");
        String qtdStr = sc.nextLine().trim();
        int qtd = qtdStr.isEmpty() ? 0 : Integer.parseInt(qtdStr);

        Produto prod = new Produto(nome, qtd, 0.0);
        int idProduto = produtoDAO.inserirProduto(prod);
        if (idProduto <= 0) { System.out.println("Erro ao inserir produto."); return; }

        System.out.println("Informe os componentes (digite 'fim' para terminar).");
        while (true) {
            System.out.print("Nome do componente (ou 'fim'): ");
            String comp = sc.nextLine().trim();
            if (comp.equalsIgnoreCase("fim")) break;
            if (comp.isEmpty()) { System.out.println("Nome inválido."); continue; }

            System.out.print("Quantidade necessária: ");
            int q = Integer.parseInt(sc.nextLine().trim());

            System.out.print("Custo unitário (ex: 1.50): ");
            double c = Double.parseDouble(sc.nextLine().trim());

            int idComponente = itemDAO.garantirComponente(comp, c);
            if (idComponente <= 0) { System.out.println("Erro ao garantir componente."); continue; }
            itemDAO.inserirFormula(idProduto, idComponente, q);
        }

        double custoTotal = itemDAO.calcularCustoTotal(idProduto);
        produtoDAO.atualizarCusto(idProduto, custoTotal);
        System.out.printf("Produto '%s' cadastrado. Custo total: R$ %.2f%n", nome, custoTotal);
    }

    private static void exibirFormula() {
        System.out.print("Nome do produto: ");
        String nome = sc.nextLine().trim();
        Produto p = produtoDAO.buscarPorNome(nome);
        if (p == null) { System.out.println("Produto não encontrado."); return; }

        List<ItemFormula> itens = itemDAO.buscarPorProduto(p.getId());
        if (itens.isEmpty()) { System.out.println("Sem componentes cadastrados."); return; }

        System.out.println("\n--- Explosão: " + p.getNome() + " ---");
        TreeNode raiz = buildTree(itens);
        raiz.getItem().setNome(p.getNome());
        printTree(raiz, 0);
        System.out.printf("Custo total (banco): R$ %.2f%n", p.getCustoTotal());
    }

    private static void calcularCusto() {
        System.out.print("Nome do produto: ");
        String nome = sc.nextLine().trim();
        Produto p = produtoDAO.buscarPorNome(nome);
        if (p == null) { System.out.println("Produto não encontrado."); return; }

        double total = itemDAO.calcularCustoTotal(p.getId());
        produtoDAO.atualizarCusto(p.getId(), total);
        System.out.printf("Custo total recalculado e salvo: R$ %.2f%n", total);
    }

    private static void atualizarComponente() {
        System.out.print("Nome do produto: ");
        String nome = sc.nextLine().trim();
        Produto p = produtoDAO.buscarPorNome(nome);
        if (p == null) { System.out.println("Produto não encontrado."); return; }

        List<ItemFormula> itens = itemDAO.buscarPorProduto(p.getId());
        if (itens.isEmpty()) { System.out.println("Sem componentes."); return; }

        System.out.println("Componentes:");
        for (int i = 0; i < itens.size(); i++) {
            ItemFormula it = itens.get(i);
            System.out.printf("%d. %-20s Qtd: %d  Unit: R$ %.2f%n",
                    i + 1, it.getNome(), it.getQuantidade(), it.getCusto());
        }

        System.out.print("Número do componente para atualizar: ");
        int idx = Integer.parseInt(sc.nextLine().trim()) - 1;
        if (idx < 0 || idx >= itens.size()) { System.out.println("Inválido."); return; }

        ItemFormula alvo = itens.get(idx);
        System.out.print("Novo custo unitário para '" + alvo.getNome() + "': ");
        double novo = Double.parseDouble(sc.nextLine().trim());

        itemDAO.atualizarCustoComponente(alvo.getComponenteId(), novo);

        double total = itemDAO.calcularCustoTotal(p.getId());
        produtoDAO.atualizarCusto(p.getId(), total);
        System.out.printf("✅ Componente atualizado. Novo custo total: R$ %.2f%n", total);
    }

    private static void excluirProduto() {
        System.out.print("Nome do produto a excluir: ");
        String nome = sc.nextLine().trim();
        Produto p = produtoDAO.buscarPorNome(nome);
        if (p == null) { System.out.println("Produto não encontrado."); return; }
        itemDAO.excluirPorProduto(p.getId());
        produtoDAO.excluirProduto(p.getId());
        System.out.println("Produto excluído.");
    }

    private static void listarProdutos() {
        List<Produto> lista = produtoDAO.listarTodos();
        if (lista.isEmpty()) { System.out.println("Nenhum produto cadastrado."); return; }
        System.out.println("\n--- Produtos ---");
        for (Produto p : lista) System.out.println(p);
    }

    private static void calcularProducaoMenu() {
        System.out.print("Nome do produto: ");
        String nome = sc.nextLine().trim();
        Produto p = produtoDAO.buscarPorNome(nome);
        if (p == null) { System.out.println("Produto não encontrado."); return; }

        System.out.print("Quantidade a produzir: ");
        int qtd = Integer.parseInt(sc.nextLine().trim());

        List<ItemFormula> itens = itemDAO.buscarPorProduto(p.getId());
        if (itens.isEmpty()) { System.out.println("Sem componentes."); return; }

        TreeNode raiz = buildTree(itens);
        raiz.getItem().setNome(p.getNome());
        calcularProducao(raiz, qtd);
    }
}
