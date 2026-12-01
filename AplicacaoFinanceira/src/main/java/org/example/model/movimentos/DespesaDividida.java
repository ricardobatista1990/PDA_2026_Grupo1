package org.example.model.movimentos;

/**
 * DESPESA DIVIDIDA — diagrama PK3 (casos de uso UC23 a UC25). SÓ SE USA NA FASE 2 (agregado).
 *
 * O que é: a parte de uma despesa comum que cabe a cada membro.
 * Exemplo: jantar de 200 euros dividido por 4 pessoas -> 4 partes de 50 euros (25 % cada).
 * Cada parte começa PENDENTE; o membro aprova ou rejeita.
 *
 * Ligações a outras classes (pelo número de id):
 *   - movimentoId: a despesa comum que foi dividida;
 *   - utilizadorId: o membro a quem a parte foi imputada;
 *   - estadoDespesaDivididaId: PENDENTE, APROVADA ou REJEITADA.
 *
 * @author Ricardo Batista
 */
public class DespesaDividida {

    // ---------- atributos (iguais ao diagrama de classes) ----------
    private int id;                     
    private double percentagem;          // parte do membro em %
    private double valor;                // parte do membro em euros
    private int movimentoId;             // id do Movimento dividido
    private int utilizadorId;            // id do Utilizador
    private int estadoDespesaDivididaId; // id do EstadoDespesaDividida

    // ---------- construtores ----------

    /** Construtor vazio: cria o objeto sem dados (preenche-se depois com os set...). */
    public DespesaDividida() {
    }

    /** Construtor com todos os dados, exceto o id (o id é dado pelo Gestor quando se grava). */
    public DespesaDividida(double percentagem, double valor, int movimentoId, int utilizadorId, int estadoDespesaDivididaId) {
        this.percentagem = percentagem;
        this.valor = valor;
        this.movimentoId = movimentoId;
        this.utilizadorId = utilizadorId;
        this.estadoDespesaDivididaId = estadoDespesaDivididaId;
    }

    // ---------- métodos do diagrama ----------

    /** O membro aceita a sua parte. Recebe o id do estado APROVADA. */
    public void aprovar(int idEstadoAprovada) {
        estadoDespesaDivididaId = idEstadoAprovada;
    }

    /** O membro recusa a sua parte. Recebe o id do estado REJEITADA. */
    public void rejeitar(int idEstadoRejeitada) {
        estadoDespesaDivididaId = idEstadoRejeitada;
    }

    // ---------- getters e setters ----------

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public double getPercentagem() {
        return percentagem;
    }

    public void setPercentagem(double percentagem) {
        this.percentagem = percentagem;
    }

    public double getValor() {
        return valor;
    }

    public void setValor(double valor) {
        this.valor = valor;
    }

    public int getMovimentoId() {
        return movimentoId;
    }

    public void setMovimentoId(int movimentoId) {
        this.movimentoId = movimentoId;
    }

    public int getUtilizadorId() {
        return utilizadorId;
    }

    public void setUtilizadorId(int utilizadorId) {
        this.utilizadorId = utilizadorId;
    }

    public int getEstadoDespesaDivididaId() {
        return estadoDespesaDivididaId;
    }

    public void setEstadoDespesaDivididaId(int estadoDespesaDivididaId) {
        this.estadoDespesaDivididaId = estadoDespesaDivididaId;
    }

    /** Texto que aparece quando se mostra o objeto (por exemplo numa lista do ecrã). */
    @Override
    public String toString() {
        return valor + " euros (" + percentagem + " %)";
    }
}
