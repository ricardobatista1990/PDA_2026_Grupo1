package com.gestaofinanceira.model.rubrica;

import com.gestaofinanceira.model.EntidadeIdentificavel;
import com.gestaofinanceira.model.ValidacaoId;

/**
 * Catálogo persistente correspondente à tabela tipo_rubrica.
 */
public final class TipoRubrica implements EntidadeIdentificavel {
    public static final String DESPESA = "Despesa";
    public static final String RENDIMENTO = "Rendimento";

    /**
     * Alias temporário para compatibilidade com código que ainda use GASTO.
     * O valor canónico definido no SQL é "Despesa".
     */
    @Deprecated
    public static final String GASTO = DESPESA;

    private Long id;
    private final String designacao;
    private final String descricao;

    public TipoRubrica(Long id, String designacao, String descricao) {
        ValidacaoId.validar(id);
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("O identificador do tipo deve ser positivo.");
        }

        String nome;
        if (DESPESA.equalsIgnoreCase(designacao) || "Gasto".equalsIgnoreCase(designacao)) {
            nome = DESPESA;
        } else if (RENDIMENTO.equalsIgnoreCase(designacao)) {
            nome = RENDIMENTO;
        } else {
            throw new IllegalArgumentException("Indica Despesa ou Rendimento.");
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
     * Mantido por compatibilidade; a propriedade persistida chama-se designacao.
     */
    @Deprecated
    public String getCategoria() {
        return designacao;
    }
}
