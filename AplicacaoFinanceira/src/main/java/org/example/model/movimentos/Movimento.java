package org.example.model.movimentos;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * MOVIMENTO — diagrama PK3 Registo de Gastos e Rendimentos e PK4 Consulta de movimentos.
 *
 * O que é: um gasto ou um rendimento registado pelo utilizador.
 * Exemplo: "Supermercado, 45,30 euros, 12/11/2026, rubrica Alimentação".
 *
 * Regras importantes:
 *   - o valor é SEMPRE positivo; se é gasto ou rendimento, sabe-se pela rubrica;
 *   - eliminar não apaga: mete-se ativo = false;
 *   - visivel = false serve para os movimentos de uma despesa recorrente que ainda são do futuro
 *     (aparecem quando chegar o mês deles).
 *
 * Ligações a outras classes (pelo número de id; 0 = não tem):
 *   - utilizadorId: quem registou;   - agregadoId: o agregado onde conta;
 *   - rubricaId: a rubrica;          - fornecedorId: o fornecedor (0 = sem fornecedor);
 *   - despesaRecorrenteId: a série a que pertence (0 = não é recorrente).
 *
 * @author Ricardo Batista
 */
public class Movimento {

    // ---------- atributos (iguais ao diagrama de classes) ----------
    private int id;                   
    private double valor;              // em euros, sempre positivo
    private LocalDate dataDocumento;   // data da fatura ou recibo
    private LocalDateTime dataRegisto; // quando foi registado na aplicação
    private String descricao;          // texto livre (opcional)
    private boolean necessario;        // false = gasto supérfluo
    private boolean visivel;           // false = recorrente do futuro, ainda escondido
    private boolean ativo;             // false = eliminado
    private int utilizadorId;          // id do Utilizador que registou
    private int agregadoId;            // id do Agregado
    private int rubricaId;             // id da Rubrica
    private int fornecedorId;          // id do Fornecedor (0 = nenhum)
    private int despesaRecorrenteId;   // id da DespesaRecorrente (0 = nenhuma)

    // ---------- construtores ----------

    /** Construtor vazio: cria o objeto sem dados (preenche-se depois com os set...). */
    public Movimento() {
    }

    /** Construtor com todos os dados, exceto o id (o id é dado pelo Gestor quando se grava). */
    public Movimento(double valor, LocalDate dataDocumento, LocalDateTime dataRegisto, String descricao, boolean necessario, boolean visivel, boolean ativo, int utilizadorId, int agregadoId, int rubricaId, int fornecedorId, int despesaRecorrenteId) {
        this.valor = valor;
        this.dataDocumento = dataDocumento;
        this.dataRegisto = dataRegisto;
        this.descricao = descricao;
        this.necessario = necessario;
        this.visivel = visivel;
        this.ativo = ativo;
        this.utilizadorId = utilizadorId;
        this.agregadoId = agregadoId;
        this.rubricaId = rubricaId;
        this.fornecedorId = fornecedorId;
        this.despesaRecorrenteId = despesaRecorrenteId;
    }

    /**
     * Faz uma cópia deste movimento com os mesmos dados (o id fica a 0).
     * É usada pela DespesaRecorrente para criar os movimentos de cada mês.
     */
    public Movimento copiar() {
        Movimento copia = new Movimento(valor, dataDocumento, dataRegisto, descricao, necessario, visivel, ativo,
                utilizadorId, agregadoId, rubricaId, fornecedorId, despesaRecorrenteId);
        return copia;
    }

    // ---------- getters e setters ----------

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public double getValor() {
        return valor;
    }

    public void setValor(double valor) {
        this.valor = valor;
    }

    public LocalDate getDataDocumento() {
        return dataDocumento;
    }

    public void setDataDocumento(LocalDate dataDocumento) {
        this.dataDocumento = dataDocumento;
    }

    public LocalDateTime getDataRegisto() {
        return dataRegisto;
    }

    public void setDataRegisto(LocalDateTime dataRegisto) {
        this.dataRegisto = dataRegisto;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public boolean isNecessario() {
        return necessario;
    }

    public void setNecessario(boolean necessario) {
        this.necessario = necessario;
    }

    public boolean isVisivel() {
        return visivel;
    }

    public void setVisivel(boolean visivel) {
        this.visivel = visivel;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public int getUtilizadorId() {
        return utilizadorId;
    }

    public void setUtilizadorId(int utilizadorId) {
        this.utilizadorId = utilizadorId;
    }

    public int getAgregadoId() {
        return agregadoId;
    }

    public void setAgregadoId(int agregadoId) {
        this.agregadoId = agregadoId;
    }

    public int getRubricaId() {
        return rubricaId;
    }

    public void setRubricaId(int rubricaId) {
        this.rubricaId = rubricaId;
    }

    public int getFornecedorId() {
        return fornecedorId;
    }

    public void setFornecedorId(int fornecedorId) {
        this.fornecedorId = fornecedorId;
    }

    public int getDespesaRecorrenteId() {
        return despesaRecorrenteId;
    }

    public void setDespesaRecorrenteId(int despesaRecorrenteId) {
        this.despesaRecorrenteId = despesaRecorrenteId;
    }

    /** Texto que aparece quando se mostra o objeto (por exemplo numa lista do ecrã). */
    @Override
    public String toString() {
        return dataDocumento + " - " + descricao + " - " + valor + " euros";
    }
}
