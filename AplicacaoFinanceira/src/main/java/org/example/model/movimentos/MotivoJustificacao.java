package org.example.model.movimentos;

/**
 * «tipo» MotivoJustificacao — diagrama PK3/PK4.
 * Lista de motivos para justificar um gasto fora do normal (usada na Justificacao).
 * Valores possíveis, por exemplo: IMPREVISTO, SAZONAL, MAL_ESTIMADO, IMPULSO, OUTRO.
 * É só uma lista de opções: não tem regras.
 *
 * @author Ricardo Batista
 */
public class MotivoJustificacao {

    // ---------- atributos (iguais ao diagrama de classes) ----------
    private int id;           
    private String designacao; // ex.: IMPREVISTO
    private String descricao;  // texto explicativo

    // ---------- construtores ----------

    /** Construtor vazio: cria o objeto sem dados (preenche-se depois com os set...). */
    public MotivoJustificacao() {
    }

    /** Construtor com todos os dados, exceto o id (o id é dado pelo Gestor quando se grava). */
    public MotivoJustificacao(String designacao, String descricao) {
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
