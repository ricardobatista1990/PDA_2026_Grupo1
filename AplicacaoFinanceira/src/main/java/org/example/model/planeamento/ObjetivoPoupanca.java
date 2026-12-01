package org.example.model.planeamento;

/**
 * OBJETIVO DE POUPANÇA — diagrama PK2 Planeamento (casos de uso do PK5).
 *
 * O que é: uma meta de poupança para o ano. Decisão do grupo, há só DOIS tipos:
 *   - por PERCENTAGEM de todos os rendimentos -> ex.: "poupar 40 %"   (percentagemAlvo = 40, valorAlvo = 0)
 *   - por VALOR                               -> ex.: "poupar 5000 €" (valorAlvo = 5000, percentagemAlvo = 0)
 * Nunca os dois ao mesmo tempo.
 *
 * Ligações a outras classes (pelo número de id):
 *   - orcamentoAnualId: o OrcamentoAnual do ano a que o objetivo se refere.
 *
 * Nota: no diagrama ainda aparece "prazo : Data"; foi substituído por percentagemAlvo.
 *
 * @author Ricardo Batista
 */
public class ObjetivoPoupanca {

    // ---------- atributos (iguais ao diagrama de classes) ----------
    private int id;                
    private String descricao;       // ex.: "Poupar 40 % dos rendimentos"
    private double valorAlvo;       // ex.: 5000 (0 se o objetivo for por percentagem)
    private double percentagemAlvo; // ex.: 40 (0 se o objetivo for por valor)
    private boolean ativo;          // false = eliminado
    private int orcamentoAnualId;   // id do OrcamentoAnual

    // ---------- construtores ----------

    /** Construtor vazio: cria o objeto sem dados (preenche-se depois com os set...). */
    public ObjetivoPoupanca() {
    }

    /** Construtor com todos os dados, exceto o id (o id é dado pelo Gestor quando se grava). */
    public ObjetivoPoupanca(String descricao, double valorAlvo, double percentagemAlvo, boolean ativo, int orcamentoAnualId) {
        this.descricao = descricao;
        this.valorAlvo = valorAlvo;
        this.percentagemAlvo = percentagemAlvo;
        this.ativo = ativo;
        this.orcamentoAnualId = orcamentoAnualId;
    }

    // ---------- métodos do diagrama ----------

    /** true se o objetivo é por percentagem; false se é por valor. */
    public boolean isPercentagem() {
        return percentagemAlvo > 0;
    }

    /**
     * Verifica se o objetivo está bem preenchido:
     * tem de ter UM (e só um) dos dois: percentagem entre 1 e 100, ou valor maior que 0.
     */
    public boolean eValido() {
        boolean temPercentagem = percentagemAlvo > 0;
        boolean temValor = valorAlvo > 0;
        if (temPercentagem && temValor) {
            return false; // os dois preenchidos: não pode
        }
        if (!temPercentagem && !temValor) {
            return false; // nenhum preenchido: não pode
        }
        if (percentagemAlvo > 100) {
            return false;
        }
        return true;
    }

    /**
     * Calcula quanto do objetivo já foi atingido, de 0 a 100 %.
     *
     * Por percentagem: compara a taxa de poupança atual com a percentagem pedida.
     *   Ex.: ganhou 10000, gastou 8000 -> poupou 20 %. Objetivo 40 % -> progresso 50 %.
     * Por valor: compara o que já poupou com o valor pedido.
     *   Ex.: poupou 2000 de 5000 -> progresso 40 %.
     *
     * @param rendimentos tudo o que ganhou desde o início do ano
     * @param gastos      tudo o que gastou desde o início do ano
     */
    public double calcularProgresso(double rendimentos, double gastos) {
        double poupado = rendimentos - gastos;
        double progresso;
        if (isPercentagem()) {
            if (rendimentos == 0) {
                return 0;
            }
            double taxaPoupanca = poupado * 100 / rendimentos;
            progresso = taxaPoupanca * 100 / percentagemAlvo;
        } else {
            progresso = poupado * 100 / valorAlvo;
        }
        // o progresso fica sempre entre 0 e 100
        if (progresso < 0) {
            progresso = 0;
        }
        if (progresso > 100) {
            progresso = 100;
        }
        return Math.round(progresso * 10) / 10.0;
    }

    /**
     * Calcula quanto é preciso poupar por mês, até ao fim do ano, para cumprir o objetivo.
     * Ex.: faltam 2000 euros e faltam 2 meses -> 1000 euros por mês.
     *
     * @param rendimentos  tudo o que ganhou desde o início do ano
     * @param gastos       tudo o que gastou desde o início do ano
     * @param mesesEmFalta meses que faltam até ao fim do ano (contando com o atual)
     */
    public double calcularValorMensal(double rendimentos, double gastos, int mesesEmFalta) {
        double poupado = rendimentos - gastos;
        double meta;
        if (isPercentagem()) {
            meta = rendimentos * percentagemAlvo / 100;
        } else {
            meta = valorAlvo;
        }
        double falta = meta - poupado;
        if (falta <= 0) {
            return 0; // objetivo já cumprido
        }
        if (mesesEmFalta < 1) {
            mesesEmFalta = 1;
        }
        return Math.round(falta / mesesEmFalta * 100) / 100.0;
    }

    // ---------- getters e setters ----------

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public double getValorAlvo() {
        return valorAlvo;
    }

    public void setValorAlvo(double valorAlvo) {
        this.valorAlvo = valorAlvo;
    }

    public double getPercentagemAlvo() {
        return percentagemAlvo;
    }

    public void setPercentagemAlvo(double percentagemAlvo) {
        this.percentagemAlvo = percentagemAlvo;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public int getOrcamentoAnualId() {
        return orcamentoAnualId;
    }

    public void setOrcamentoAnualId(int orcamentoAnualId) {
        this.orcamentoAnualId = orcamentoAnualId;
    }

    /** Texto que aparece quando se mostra o objeto (por exemplo numa lista do ecrã). */
    @Override
    public String toString() {
        return descricao;
    }
}
