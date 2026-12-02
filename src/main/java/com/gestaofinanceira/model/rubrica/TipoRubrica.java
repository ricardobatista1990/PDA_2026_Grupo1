package com.gestaofinanceira.model.rubrica;

public final class TipoRubrica {
    public static final String DESPESA = "Despesa";
    public static final String RENDIMENTO = "Rendimento";

    private final long id;
    private final String designacao;
    private final String descricao;

    public TipoRubrica(long id, String designacao, String descricao) {
        if (id <= 0) {
            throw new IllegalArgumentException("O identificador do tipo deve ser positivo.");
        }
        if (!DESPESA.equals(designacao) && !RENDIMENTO.equals(designacao)) {
            throw new IllegalArgumentException("Indica Despesa ou Rendimento.");
        }
        if (descricao == null || descricao.isBlank() || descricao.codePointCount(0, descricao.length()) > 255) {
            throw new IllegalArgumentException("A descrição deve ter entre 1 e 255 caracteres.");
        }
        this.id = id;
        this.designacao = designacao;
        this.descricao = descricao;
    }

    public long getId() {
        return id;
    }

    public String getDesignacao() {
        return designacao;
    }

    public String getDescricao() {
        return descricao;
    }

    public String getCategoria() {
        return DESPESA.equals(designacao) ? "Gasto" : RENDIMENTO;
    }

    public String getDesignacaoSql() {
        return designacao;
    }
}
