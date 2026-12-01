package org.example.model.movimentos;

/**
 * «tipo» Periodicidade — diagrama PK3/PK4.
 * Diz de quanto em quanto tempo se repete uma DespesaRecorrente.
 * Valores possíveis, por exemplo: SEMANAL, QUINZENAL, MENSAL, ANUAL.
 * É só uma lista de opções: não tem regras.
 *
 * @author Ricardo Batista
 */
public class Periodicidade {

    // ---------- atributos (iguais ao diagrama de classes) ----------
    private int id;           
    private String designacao; // ex.: SEMANAL
    private String descricao;  // texto explicativo

    // ---------- construtores ----------

    /** Construtor vazio: cria o objeto sem dados (preenche-se depois com os set...). */
    public Periodicidade() {
    }

    /** Construtor com todos os dados, exceto o id (o id é dado pelo Gestor quando se grava). */
    public Periodicidade(String designacao, String descricao) {
        this.designacao = designacao;
        this.descricao = descricao;
    }

    // ---------- getters e setters ----------

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getDesignacao() {
        return designacao;
    }

    public void setDesignacao(String designacao) {
        this.designacao = designacao;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    /** Texto que aparece quando se mostra o objeto (por exemplo numa lista do ecrã). */
    @Override
    public String toString() {
        return designacao;
    }
}
