package com.gestaofinanceira.model.Justificacao_e_Motivo;

/**
 * Motivo pre-definido para justificar um movimento.
 * Tabela SQL: motivo_justificacao (id, designacao, descricao)
 *
 * Valores iniciais no SQL: Imprevisto, Despesa sazonal, Orcamento mal estimado,
 * Gasto por impulso e Outro (este ultimo com o detalhe na nota da justificacao).
 */
public class MotivoJustificacao {

    private static final int DESIGNACAO_MAX = 100; // VARCHAR(100) na base de dados
    private static final int DESCRICAO_MAX = 255;  // VARCHAR(255) na base de dados

    private int id;                // 0 = ainda nao gravado na BD
    private String designacao;     // unica na base de dados
    private String descricao;

    /** Construtor para um motivo NOVO (ainda sem id). */
    public MotivoJustificacao(String designacao, String descricao) {
        this(0, designacao, descricao);
    }

    /** Construtor completo (usado, por exemplo, ao ler da base de dados). */
    public MotivoJustificacao(int id, String designacao, String descricao) {
        this.id = id;
        setDesignacao(designacao);
        setDescricao(descricao);
    }

    // ---------- Getters e setters ----------

    public int getId() { return id; }

    public void setId(int id) { this.id = id; }

    public String getDesignacao() { return designacao; }

    public void setDesignacao(String designacao) {
        if (designacao == null || designacao.isBlank()) {
            throw new IllegalArgumentException("A designacao do motivo e obrigatoria.");
        }
        if (designacao.length() > DESIGNACAO_MAX) {
            throw new IllegalArgumentException("A designacao nao pode ter mais de " + DESIGNACAO_MAX + " carateres.");
        }
        this.designacao = designacao.trim();
    }

    public String getDescricao() { return descricao; }

    public void setDescricao(String descricao) {
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("A descricao do motivo e obrigatoria.");
        }
        if (descricao.length() > DESCRICAO_MAX) {
            throw new IllegalArgumentException("A descricao nao pode ter mais de " + DESCRICAO_MAX + " carateres.");
        }
        this.descricao = descricao.trim();
    }

    // ---------- Metodos herdados de Object ----------

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof MotivoJustificacao)) return false;
        MotivoJustificacao outro = (MotivoJustificacao) obj;
        return id != 0 && id == outro.id;   // so compara ids de objetos ja gravados
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }

    @Override
    public String toString() {
        return "MotivoJustificacao{id=" + id + ", designacao='" + designacao + "'}";
    }
}
