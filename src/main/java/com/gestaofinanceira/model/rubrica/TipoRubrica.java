package com.gestaofinanceira.model.rubrica;

public final class TipoRubrica {
    public static final String GASTO = "Gasto";
    public static final String RENDIMENTO = "Rendimento";

    private final long id;
    private final String designacao;
    private final String descricao;

    public TipoRubrica(long id, String designacao, String descricao) {
        if (id <= 0) {
            throw new IllegalArgumentException("O identificador do tipo deve ser positivo.");
        }
        // O catálogo atual do MySQL usa "Despesa". No modelo, ambos os nomes representam Gasto.
        String nome;
        if ("Despesa".equalsIgnoreCase(designacao) || GASTO.equalsIgnoreCase(designacao)) {
            nome = GASTO;
        } else if (RENDIMENTO.equalsIgnoreCase(designacao)) {
            nome = RENDIMENTO;
        } else {
            throw new IllegalArgumentException("Indica Gasto ou Rendimento.");
        }
        if (descricao == null || descricao.isBlank() || descricao.codePointCount(0, descricao.length()) > 255) {
            throw new IllegalArgumentException("A descrição deve ter entre 1 e 255 caracteres.");
        }
        this.id = id;
        this.designacao = nome;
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
        return designacao;
    }
}
