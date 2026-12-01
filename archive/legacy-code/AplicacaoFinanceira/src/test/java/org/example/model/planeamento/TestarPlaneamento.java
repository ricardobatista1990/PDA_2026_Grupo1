package org.example.model.planeamento;

import java.util.ArrayList;

/**
 * Programa para testar as classes do PK2 Planeamento.
 * Como correr: botão direito neste ficheiro -> Run 'TestarPlaneamento.main()'.
 * Cada linha mostra OK ou ERRO.
 *
 * @author Ricardo Batista
 */
public class TestarPlaneamento {

    public static void main(String[] args) {
        System.out.println("=== Testes do PK2 Planeamento ===");

        // ---------- OrcamentoAnual: estados ----------
        OrcamentoAnual o = new OrcamentoAnual(2026, null, null, true, 1);
        verificar("Orçamento novo está EM_PREPARACAO", o.getEstado().equals("EM_PREPARACAO"));
        verificar("Não se fecha sem confirmar", !o.fecharAno());
        verificar("Confirmar funciona", o.confirmar());
        verificar("Fica CONFIRMADO", o.getEstado().equals("CONFIRMADO"));
        verificar("Não se confirma duas vezes", !o.confirmar());
        verificar("Fechar o ano funciona", o.fecharAno());
        verificar("Fica FECHADO", o.getEstado().equals("FECHADO"));

        // ---------- GestorPlaneamento: criar e consultar ----------
        GestorPlaneamento gestor = new GestorPlaneamento();
        OrcamentoAnual o2026 = new OrcamentoAnual(2026, null, null, true, 1);
        gestor.criarOrcamentoAnual(o2026);
        verificar("O gestor dá o id 1", o2026.getId() == 1);
        verificar("Consultar pelo id encontra o orçamento", gestor.consultarOrcamentoAnual(1) == o2026);

        // ---------- proposta automática ----------
        double[] rendimentos = new double[12];
        for (int i = 0; i < 12; i++) {
            rendimentos[i] = 2000; // 2000 euros por mês
        }
        int[] rubricas = {10, 11};          // ex.: 10 = Alimentação, 11 = Habitação
        double[] percentagens = {30, 50};   // 30 % e 50 %
        ArrayList<LinhaOrcamento> linhas = o2026.gerarOrcamentoAutomatico(80, rubricas, percentagens, rendimentos);
        verificar("Proposta cria 24 linhas (2 rubricas x 12 meses)", linhas.size() == 24);
        verificar("Alimentação em janeiro = 480 euros", linhas.get(0).getValorPrevisto() == 480);
        verificar("Habitação em janeiro = 800 euros", linhas.get(1).getValorPrevisto() == 800);
        double[] demasiado = {60, 50};      // soma 110 %: não pode
        verificar("Percentagens acima de 100 % não geram nada", o2026.gerarOrcamentoAutomatico(80, rubricas, demasiado, rendimentos).isEmpty());

        // ---------- saldo previsto ----------
        ArrayList<LinhaOrcamento> exemplo = new ArrayList<>();
        exemplo.add(new LinhaOrcamento(1, 2000, o2026.getId(), 20)); // 20 = Salário (rendimento)
        exemplo.add(new LinhaOrcamento(1, 700, o2026.getId(), 10));  // 10 = Habitação (gasto)
        int[] rubricasRendimento = {20};
        verificar("Saldo previsto = 2000 - 700 = 1300", o2026.calcularSaldoPrevisto(exemplo, rubricasRendimento) == 1300);

        // ---------- duplicar ----------
        for (LinhaOrcamento l : exemplo) {
            gestor.criarLinhaOrcamento(l);
        }
        OrcamentoAnual o2027 = new OrcamentoAnual(2027, null, null, true, 1);
        gestor.criarOrcamentoAnual(o2027);
        verificar("Duplicar 2026 para 2027 funciona", gestor.duplicarOrcamento(o2027, 2026));
        verificar("2027 ficou com as 2 linhas de 2026", gestor.linhasDoOrcamento(o2027.getId()).size() == 2);

        // ---------- ObjetivoPoupanca ----------
        ObjetivoPoupanca porPercentagem = new ObjetivoPoupanca("Poupar 40 % dos rendimentos", 0, 40, true, o2026.getId());
        ObjetivoPoupanca porValor = new ObjetivoPoupanca("Fundo de emergência", 5000, 0, true, o2026.getId());
        ObjetivoPoupanca osDois = new ObjetivoPoupanca("Errado", 5000, 40, true, o2026.getId());
        verificar("Objetivo por percentagem é válido", porPercentagem.eValido());
        verificar("Objetivo por valor é válido", porValor.eValido());
        verificar("Percentagem E valor ao mesmo tempo não é válido", !osDois.eValido());

        // ganhou 10000, gastou 8000 -> poupou 2000 (20 %)
        verificar("Progresso 40 %: poupou 20 % -> metade (50)", porPercentagem.calcularProgresso(10000, 8000) == 50);
        verificar("Progresso 5000 euros: poupou 2000 -> 40", porValor.calcularProgresso(10000, 8000) == 40);
        verificar("Faltam 2000 euros em 2 meses -> 1000 por mês", porPercentagem.calcularValorMensal(10000, 8000, 2) == 1000);
        verificar("Objetivo já cumprido -> 0 por mês", porValor.calcularValorMensal(20000, 10000, 3) == 0);
    }

    /** Mostra OK se a condição for verdadeira, ERRO se for falsa. */
    private static void verificar(String descricao, boolean resultado) {
        if (resultado) {
            System.out.println("OK    " + descricao);
        } else {
            System.out.println("ERRO  " + descricao);
        }
    }
}
