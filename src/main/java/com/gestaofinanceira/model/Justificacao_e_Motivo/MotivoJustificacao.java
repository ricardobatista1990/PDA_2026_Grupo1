package com.gestaofinanceira.model.Justificacao_e_Motivo;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

/**
 * Motivo pre-definido para justificar um movimento.
 * Tabela SQL: motivo_justificacao (id, designacao, descricao)
 *
 * Valores iniciais no SQL: Imprevisto, Despesa sazonal, Orcamento mal estimado,
 * Gasto por impulso e Outro (este ultimo com o detalhe na nota da justificacao).
 */
public class MotivoJustificacao implements EntidadeIdentificavel {

    private static final int DESIGNACAO_MAX = 100; // VARCHAR(100) na base de dados
    private static final int DESCRICAO_MAX = 255;  // VARCHAR(255) na base de dados

    private Long id;               // null = ainda nao gravado na BD
    private String designacao;     // unica na base de dados
    private String descricao;

    /** Construtor para um motivo NOVO (ainda sem id). */
    public MotivoJustificacao(String designacao, String descricao) {
        this(null, designacao, descricao);
    }

    /** Construtor completo (usado, por exemplo, ao ler da base de dados). O id pode ser null. */
    public MotivoJustificacao(Long id, String designacao, String descricao) {
        ValidacaoId.validar(id);
        setId(id);
        setDesignacao(designacao);
        setDescricao(descricao);
    }

    // ---------- Getters e setters ----------

    public Long getId() { return id; }

    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    public String getDesignacao() { return designacao; }

    public void setDesignacao(String designacao) {
        if (designacao == null) {
            throw new IllegalArgumentException("A designacao do motivo e obrigatoria.");
        }
        String limpa = designacao.trim();
        if (limpa.isEmpty()) {
            throw new IllegalArgumentException("A designacao do motivo e obrigatoria.");
        }
        if (limpa.length() > DESIGNACAO_MAX) {
            throw new IllegalArgumentException("A designacao nao pode ter mais de " + DESIGNACAO_MAX + " carateres.");
        }
        this.designacao = limpa;
    }

    public String getDescricao() { return descricao; }

    public void setDescricao(String descricao) {
        if (descricao == null) {
            throw new IllegalArgumentException("A descricao do motivo e obrigatoria.");
        }
        String limpa = descricao.trim();
        if (limpa.isEmpty()) {
            throw new IllegalArgumentException("A descricao do motivo e obrigatoria.");
        }
        if (limpa.length() > DESCRICAO_MAX) {
            throw new IllegalArgumentException("A descricao nao pode ter mais de " + DESCRICAO_MAX + " carateres.");
        }
        this.descricao = limpa;
    }

    // ---------- Metodos herdados de Object ----------

    /**
     * Dois motivos sao iguais se tiverem o mesmo id atribuido.
     * Sem id, so sao iguais a si proprios.
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof MotivoJustificacao)) return false;
        MotivoJustificacao outro = (MotivoJustificacao) obj;
        return id != null && id.equals(outro.id);
    }

    /**
     * Valor constante por classe, para o hashCode nao mudar quando o id e atribuido
     * (um HashSet deixaria de encontrar o objeto). Ver a nota no DocumentoPdf.
     */
    @Override
    public int hashCode() {
        return MotivoJustificacao.class.hashCode();
    }

    @Override
    public String toString() {
        return "MotivoJustificacao{id=" + id + ", designacao='" + designacao + "'}";
    }
}