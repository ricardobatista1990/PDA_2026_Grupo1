package org.example.model.planeamento;

import java.time.LocalDateTime;
import java.util.ArrayList;

/**
 * ORÇAMENTO ANUAL — diagrama PK2 Planeamento.
 *
 * O que é: o plano de um agregado para um ano inteiro (quanto pensa ganhar e gastar,
 * por mês e por rubrica). Os valores de cada mês ficam nas LinhaOrcamento.
 *
 * Estados do orçamento (diagrama de estados DE02):
 *   EM_PREPARACAO -> CONFIRMADO -> FECHADO
 *   - enquanto dataConfirmacao está vazia (null), está em preparação;
 *   - quando se confirma, guarda-se a data em dataConfirmacao;
 *   - quando se fecha o ano, guarda-se a data em dataFecho (depois disso não se pode mudar nada).
 *
 * Ligações a outras classes (pelo número de id):
 *   - agregadoId: o Agregado a que pertence (um agregado tem 0..* orçamentos);
 *   - as LinhaOrcamento e os ObjetivoPoupanca guardam o id deste orçamento.
 *
 * @author Ricardo Batista
 */
public class OrcamentoAnual {

    // ---------- atributos (iguais ao diagrama de classes) ----------
    private int id;                        // número único (dado pelo GestorPlaneamento)
    private int ano;                       // ex.: 2026
    private LocalDateTime dataConfirmacao; // null = ainda não confirmado
    private LocalDateTime dataFecho;       // null = ano ainda aberto
    private boolean ativo;                 // false = eliminado (eliminação lógica)
    private int agregadoId;                // id do Agregado dono do orçamento

    // ---------- construtores ----------

    /** Construtor vazio: cria o objeto sem dados (preenche-se depois com os set...). */
    public OrcamentoAnual() {
    }

    /** Construtor com todos os dados, exceto o id (o id é dado pelo Gestor quando se grava). */
    public OrcamentoAnual(int ano, LocalDateTime dataConfirmacao, LocalDateTime dataFecho, boolean ativo, int agregadoId) {
        this.ano = ano;
        this.dataConfirmacao = dataConfirmacao;
        this.dataFecho = dataFecho;
        this.ativo = ativo;
        this.agregadoId = agregadoId;
    }

    // ---------- métodos do diagrama ----------

    /** Diz em que estado está o orçamento: "EM_PREPARACAO", "CONFIRMADO" ou "FECHADO". */
    public String getEstado() {
        if (dataFecho != null) {
            return "FECHADO";
        }
        if (dataConfirmacao != null) {
            return "CONFIRMADO";
        }
        return "EM_PREPARACAO";
    }

    /**
     * Confirma o orçamento (passa de EM_PREPARACAO para CONFIRMADO).
     * Devolve true se correu bem, ou false se já estava confirmado ou fechado.
     */
    public boolean confirmar() {
        if (!getEstado().equals("EM_PREPARACAO")) {
            return false;
        }
        dataConfirmacao = LocalDateTime.now();
        return true;
    }

    /**
     * Fecha o ano (passa de CONFIRMADO para FECHADO).
     * Só um orçamento confirmado pode ser fechado. Devolve true se correu bem.
     */
    public boolean fecharAno() {
        if (!getEstado().equals("CONFIRMADO")) {
            return false;
        }
        dataFecho = LocalDateTime.now();
        return true;
    }

    /**
     * Gera a proposta automática do orçamento (UC12).
     *
     * Exemplo: em janeiro o rendimento previsto é 2000 euros e queremos distribuir 80 %
     * (ou seja 1600 euros). Se a Alimentação tiver 30 %, fica com 480 euros em janeiro.
     *
     * @param percentagemRendimento percentagem do rendimento a distribuir (ex.: 80)
     * @param rubricas              ids das rubricas de gasto (ex.: {1, 2, 3})
     * @param percentagens          percentagem de cada rubrica, pela mesma ordem (ex.: {30, 50, 20})
     * @param rendimentosPorMes     12 valores: o rendimento previsto de janeiro (posição 0) a dezembro (posição 11)
     * @return a lista de linhas criadas (uma por rubrica e por mês); vazia se os dados estiverem errados
     */
    public ArrayList<LinhaOrcamento> gerarOrcamentoAutomatico(double percentagemRendimento, int[] rubricas,
                                                              double[] percentagens, double[] rendimentosPorMes) {
        ArrayList<LinhaOrcamento> linhas = new ArrayList<>();

        // 1. verificar os dados
        if (percentagemRendimento <= 0 || percentagemRendimento > 100) {
            return linhas;
        }
        if (rubricas.length == 0 || rubricas.length != percentagens.length || rendimentosPorMes.length != 12) {
            return linhas;
        }
        double soma = 0;
        for (int i = 0; i < percentagens.length; i++) {
            soma = soma + percentagens[i];
        }
        if (soma > 100) {
            return linhas;
        }

        // 2. para cada mês e para cada rubrica, calcular o valor
        for (int mes = 1; mes <= 12; mes++) {
            double aDistribuir = rendimentosPorMes[mes - 1] * percentagemRendimento / 100;
            for (int i = 0; i < rubricas.length; i++) {
                double valor = arredondar(aDistribuir * percentagens[i] / 100);
                LinhaOrcamento linha = new LinhaOrcamento(mes, valor, id, rubricas[i]);
                linhas.add(linha);
            }
        }
        return linhas;
    }

    /**
     * Calcula o saldo previsto do ano: soma dos rendimentos previstos menos soma dos gastos previstos.
     *
     * @param linhas             as linhas deste orçamento
     * @param rubricasRendimento ids das rubricas que são RENDIMENTO (todas as outras são GASTO)
     */
    public double calcularSaldoPrevisto(ArrayList<LinhaOrcamento> linhas, int[] rubricasRendimento) {
        double saldo = 0;
        for (LinhaOrcamento linha : linhas) {
            if (linha.getOrcamentoAnualId() != id) {
                continue; // linha de outro orçamento: ignorar
            }
            boolean eRendimento = false;
            for (int r : rubricasRendimento) {
                if (r == linha.getRubricaId()) {
                    eRendimento = true;
                }
            }
            if (eRendimento) {
                saldo = saldo + linha.getValorPrevisto();
            } else {
                saldo = saldo - linha.getValorPrevisto();
            }
        }
        return arredondar(saldo);
    }

    // Nota: duplicar(anoOrigem) precisa de ir buscar as linhas de outro orçamento,
    // por isso está no GestorPlaneamento (método duplicarOrcamento).

    /** Arredonda um valor em euros a 2 casas decimais (ex.: 10.456 -> 10.46). */
    private double arredondar(double valor) {
        return Math.round(valor * 100) / 100.0;
    }

    // ---------- getters e setters ----------

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getAno() {
        return ano;
    }

    public void setAno(int ano) {
        this.ano = ano;
    }

    public LocalDateTime getDataConfirmacao() {
        return dataConfirmacao;
    }

    public void setDataConfirmacao(LocalDateTime dataConfirmacao) {
        this.dataConfirmacao = dataConfirmacao;
    }

    public LocalDateTime getDataFecho() {
        return dataFecho;
    }

    public void setDataFecho(LocalDateTime dataFecho) {
        this.dataFecho = dataFecho;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public int getAgregadoId() {
        return agregadoId;
    }

    public void setAgregadoId(int agregadoId) {
        this.agregadoId = agregadoId;
    }

    /** Texto que aparece quando se mostra o objeto (por exemplo numa lista do ecrã). */
    @Override
    public String toString() {
        return "Orçamento " + ano + " (" + getEstado() + ")";
    }
}
