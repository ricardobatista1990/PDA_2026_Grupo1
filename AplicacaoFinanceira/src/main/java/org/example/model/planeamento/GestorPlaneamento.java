package org.example.model.planeamento;

import java.util.ArrayList;

/**
 * GESTOR DO PLANEAMENTO — guarda e gere os objetos do diagrama PK2.
 *
 * Para que serve: os diagramas têm criar(), consultar(), editar() e eliminar() em todas as classes.
 * Em vez de pôr isso dentro de cada classe, juntamos tudo aqui, numa só classe por pacote.
 * As classes (OrcamentoAnual, LinhaOrcamento, ObjetivoPoupanca) ficam só com os dados e as contas.
 *
 * Por agora os objetos ficam em listas (ArrayList), na memória do programa.
 * Quando entrar o MySQL, troca-se o que está dentro destes métodos por SQL
 * e o resto do programa continua a chamar os mesmos métodos.
 *
 * Como se usa:
 *     GestorPlaneamento gestor = new GestorPlaneamento();
 *     OrcamentoAnual o = new OrcamentoAnual(2026, null, null, true, 1);
 *     gestor.criarOrcamentoAnual(o);            // o fica com id 1
 *     OrcamentoAnual mesmo = gestor.consultarOrcamentoAnual(1);
 *
 * @author Ricardo Batista
 */
public class GestorPlaneamento {

    // ---------- listas onde ficam guardados os objetos (enquanto não há base de dados) ----------
    private ArrayList<OrcamentoAnual> orcamentosAnuais = new ArrayList<>();
    private ArrayList<LinhaOrcamento> linhasOrcamento = new ArrayList<>();
    private ArrayList<ObjetivoPoupanca> objetivosPoupanca = new ArrayList<>();

    // ---------- próximo número de id a dar a cada classe (como o AUTO_INCREMENT do MySQL) ----------
    private int proximoIdOrcamentoAnual = 1;
    private int proximoIdLinhaOrcamento = 1;
    private int proximoIdObjetivoPoupanca = 1;

    // ======================= OrcamentoAnual =======================

    /** Criar: dá um id novo ao OrcamentoAnual e guarda-o na lista. */
    public void criarOrcamentoAnual(OrcamentoAnual orcamento) {
        orcamento.setId(proximoIdOrcamentoAnual);
        proximoIdOrcamentoAnual = proximoIdOrcamentoAnual + 1;
        orcamento.setAtivo(true);
        orcamentosAnuais.add(orcamento);
    }

    /** Consultar: procura pelo id. Devolve null se não existir. */
    public OrcamentoAnual consultarOrcamentoAnual(int id) {
        for (OrcamentoAnual orcamento : orcamentosAnuais) {
            if (orcamento.getId() == id) {
                return orcamento;
            }
        }
        return null;
    }

    /** Listar: devolve só os que não estão eliminados (ativo = true). */
    public ArrayList<OrcamentoAnual> listarOrcamentosAnuais() {
        ArrayList<OrcamentoAnual> resultado = new ArrayList<>();
        for (OrcamentoAnual orcamento : orcamentosAnuais) {
            if (orcamento.isAtivo()) {
                resultado.add(orcamento);
            }
        }
        return resultado;
    }

    /** Editar: troca o que estava guardado com o mesmo id. Devolve false se não existir. */
    public boolean editarOrcamentoAnual(OrcamentoAnual novo) {
        for (int i = 0; i < orcamentosAnuais.size(); i++) {
            if (orcamentosAnuais.get(i).getId() == novo.getId()) {
                orcamentosAnuais.set(i, novo);
                return true;
            }
        }
        return false;
    }

    /** Eliminar: NÃO apaga, só mete ativo = false (eliminação lógica). */
    public boolean eliminarOrcamentoAnual(int id) {
        OrcamentoAnual orcamento = consultarOrcamentoAnual(id);
        if (orcamento == null) {
            return false;
        }
        orcamento.setAtivo(false);
        return true;
    }

    // ======================= LinhaOrcamento =======================

    /** Criar: dá um id novo ao LinhaOrcamento e guarda-a na lista. */
    public void criarLinhaOrcamento(LinhaOrcamento linha) {
        linha.setId(proximoIdLinhaOrcamento);
        proximoIdLinhaOrcamento = proximoIdLinhaOrcamento + 1;
        linhasOrcamento.add(linha);
    }

    /** Consultar: procura pelo id. Devolve null se não existir. */
    public LinhaOrcamento consultarLinhaOrcamento(int id) {
        for (LinhaOrcamento linha : linhasOrcamento) {
            if (linha.getId() == id) {
                return linha;
            }
        }
        return null;
    }

    /** Listar: devolve todos. */
    public ArrayList<LinhaOrcamento> listarLinhasOrcamento() {
        return linhasOrcamento;
    }

    /** Editar: troca o que estava guardado com o mesmo id. Devolve false se não existir. */
    public boolean editarLinhaOrcamento(LinhaOrcamento novo) {
        for (int i = 0; i < linhasOrcamento.size(); i++) {
            if (linhasOrcamento.get(i).getId() == novo.getId()) {
                linhasOrcamento.set(i, novo);
                return true;
            }
        }
        return false;
    }

    /** Eliminar: retira da lista (esta classe não tem o atributo ativo). */
    public boolean eliminarLinhaOrcamento(int id) {
        LinhaOrcamento linha = consultarLinhaOrcamento(id);
        if (linha == null) {
            return false;
        }
        linhasOrcamento.remove(linha);
        return true;
    }

    // ======================= ObjetivoPoupanca =======================

    /** Criar: dá um id novo ao ObjetivoPoupanca e guarda-o na lista. */
    public void criarObjetivoPoupanca(ObjetivoPoupanca objetivo) {
        objetivo.setId(proximoIdObjetivoPoupanca);
        proximoIdObjetivoPoupanca = proximoIdObjetivoPoupanca + 1;
        objetivo.setAtivo(true);
        objetivosPoupanca.add(objetivo);
    }

    /** Consultar: procura pelo id. Devolve null se não existir. */
    public ObjetivoPoupanca consultarObjetivoPoupanca(int id) {
        for (ObjetivoPoupanca objetivo : objetivosPoupanca) {
            if (objetivo.getId() == id) {
                return objetivo;
            }
        }
        return null;
    }

    /** Listar: devolve só os que não estão eliminados (ativo = true). */
    public ArrayList<ObjetivoPoupanca> listarObjetivosPoupanca() {
        ArrayList<ObjetivoPoupanca> resultado = new ArrayList<>();
        for (ObjetivoPoupanca objetivo : objetivosPoupanca) {
            if (objetivo.isAtivo()) {
                resultado.add(objetivo);
            }
        }
        return resultado;
    }

    /** Editar: troca o que estava guardado com o mesmo id. Devolve false se não existir. */
    public boolean editarObjetivoPoupanca(ObjetivoPoupanca novo) {
        for (int i = 0; i < objetivosPoupanca.size(); i++) {
            if (objetivosPoupanca.get(i).getId() == novo.getId()) {
                objetivosPoupanca.set(i, novo);
                return true;
            }
        }
        return false;
    }

    /** Eliminar: NÃO apaga, só mete ativo = false (eliminação lógica). */
    public boolean eliminarObjetivoPoupanca(int id) {
        ObjetivoPoupanca objetivo = consultarObjetivoPoupanca(id);
        if (objetivo == null) {
            return false;
        }
        objetivo.setAtivo(false);
        return true;
    }

    // ======================= métodos extra =======================

    /** Devolve as linhas (valores por mês e rubrica) de um orçamento. */
    public ArrayList<LinhaOrcamento> linhasDoOrcamento(int orcamentoAnualId) {
        ArrayList<LinhaOrcamento> resultado = new ArrayList<>();
        for (LinhaOrcamento linha : linhasOrcamento) {
            if (linha.getOrcamentoAnualId() == orcamentoAnualId) {
                resultado.add(linha);
            }
        }
        return resultado;
    }

    /** Procura o orçamento de um agregado para um ano. Devolve null se não existir. */
    public OrcamentoAnual orcamentoDoAno(int agregadoId, int ano) {
        for (OrcamentoAnual o : orcamentosAnuais) {
            if (o.isAtivo() && o.getAgregadoId() == agregadoId && o.getAno() == ano) {
                return o;
            }
        }
        return null;
    }

    /**
     * duplicar(anoOrigem) do diagrama: copia todas as linhas do orçamento de outro ano
     * para o orçamento "destino" (por exemplo, começar 2027 com os valores de 2026).
     * Devolve false se não existir orçamento no ano de origem.
     */
    public boolean duplicarOrcamento(OrcamentoAnual destino, int anoOrigem) {
        OrcamentoAnual origem = orcamentoDoAno(destino.getAgregadoId(), anoOrigem);
        if (origem == null) {
            return false;
        }
        for (LinhaOrcamento linha : linhasDoOrcamento(origem.getId())) {
            LinhaOrcamento copia = new LinhaOrcamento(linha.getMes(), linha.getValorPrevisto(), destino.getId(), linha.getRubricaId());
            criarLinhaOrcamento(copia);
        }
        return true;
    }

    /** Devolve os objetivos de poupança (não eliminados) de um orçamento. */
    public ArrayList<ObjetivoPoupanca> objetivosDoOrcamento(int orcamentoAnualId) {
        ArrayList<ObjetivoPoupanca> resultado = new ArrayList<>();
        for (ObjetivoPoupanca objetivo : objetivosPoupanca) {
            if (objetivo.isAtivo() && objetivo.getOrcamentoAnualId() == orcamentoAnualId) {
                resultado.add(objetivo);
            }
        }
        return resultado;
    }
}
