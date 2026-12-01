package org.example.model.planeamento;

/**
 * LINHA DE ORÇAMENTO — diagrama PK2 Planeamento.
 *
 * O que é: um valor previsto para uma rubrica num mês.
 * Exemplo: "Alimentação, março, 300 euros".
 * O orçamento anual é a grelha de todas estas linhas (rubricas x 12 meses).
 *
 * Ligações a outras classes (pelo número de id):
 *   - orcamentoAnualId: o OrcamentoAnual a que pertence;
 *   - rubricaId: a Rubrica (Alimentação, Habitação, Salário, ...).
 *
 * Nota: no diagrama "mes" está como String; aqui é int (1 a 12) para dar para fazer contas.
 *
 * @author Ricardo Batista
 */
public class LinhaOrcamento {

    // ---------- atributos (iguais ao diagrama de classes) ----------
    private int id;              
    private int mes;              // 1 = janeiro ... 12 = dezembro
    private double valorPrevisto; // em euros, nunca negativo
    private int orcamentoAnualId; // id do OrcamentoAnual
    private int rubricaId;        // id da Rubrica

    // ---------- construtores ----------

    /** Construtor vazio: cria o objeto sem dados (preenche-se depois com os set...). */
    public LinhaOrcamento() {
    }

    /** Construtor com todos os dados, exceto o id (o id é dado pelo Gestor quando se grava). */
    public LinhaOrcamento(int mes, double valorPrevisto, int orcamentoAnualId, int rubricaId) {
        this.mes = mes;
        this.valorPrevisto = valorPrevisto;
        this.orcamentoAnualId = orcamentoAnualId;
        this.rubricaId = rubricaId;
    }

    // ---------- getters e setters ----------

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getMes() {
        return mes;
    }

    public void setMes(int mes) {
        this.mes = mes;
    }

    public double getValorPrevisto() {
        return valorPrevisto;
    }

    public void setValorPrevisto(double valorPrevisto) {
        this.valorPrevisto = valorPrevisto;
    }

    public int getOrcamentoAnualId() {
        return orcamentoAnualId;
    }

    public void setOrcamentoAnualId(int orcamentoAnualId) {
        this.orcamentoAnualId = orcamentoAnualId;
    }

    public int getRubricaId() {
        return rubricaId;
    }

    public void setRubricaId(int rubricaId) {
        this.rubricaId = rubricaId;
    }

    /** Texto que aparece quando se mostra o objeto (por exemplo numa lista do ecrã). */
    @Override
    public String toString() {
        return "Mês " + mes + ": " + valorPrevisto + " euros";
    }
}
