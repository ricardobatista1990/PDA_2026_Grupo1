package com.gestaofinanceira.model.rubrica;

import com.gestaofinanceira.model.EntidadeIdentificavel;
import com.gestaofinanceira.model.ValidacaoId;

/**
 * Catálogo persistente correspondente à tabela tipo_rubrica.
 */
public final class TipoRubrica implements EntidadeIdentificavel {
    public static final String GASTO = "Gasto";
    public static final String RENDIMENTO = "Rendimento";
    /** Alias legado para código que use a designação SQL "Despesa". */
    @Deprecated
    public static final String DESPESA = GASTO;

    private Long id;
    private final String designacao;
    private final String descricao;

    public TipoRubrica(Long id, String designacao, String descricao) {
        ValidacaoId.validar(id);
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("O identificador do tipo deve ser positivo.");
        }

        String nome;
        if (GASTO.equalsIgnoreCase(designacao) || "Despesa".equalsIgnoreCase(designacao)) {
            nome = GASTO;
        } else if (RENDIMENTO.equalsIgnoreCase(designacao)) {
            nome = RENDIMENTO;
        } else {
            throw new IllegalArgumentException("Indica Gasto ou Rendimento.");
        }

        if (descricao == null || descricao.isBlank()
                || descricao.codePointCount(0, descricao.length()) > 255) {
            throw new IllegalArgumentException("A descrição deve ter entre 1 e 255 caracteres.");
        }
        this.id = id;
        this.designacao = nome;
        this.descricao = descricao.strip();
    }

    @Override
    public Long getId() {
        return id;
    }

    @Override
    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    public String getDesignacao() {
        return designacao;
    }

    public String getDescricao() {
        return descricao;
    }

    /**
     * Categoria derivada da designação do tipo, conforme a regra M06.
     */
    public String getCategoria() {
        return designacao;
    }

    @Override
    public boolean equals(Object objeto) {
        if (this == objeto) {
            return true;
        }
        if (!(objeto instanceof TipoRubrica outro)) {
            return false;
        }
        return getId() != null && getId().equals(outro.getId());
    }

    @Override
    public int hashCode() {
        return TipoRubrica.class.hashCode();
    }
}
