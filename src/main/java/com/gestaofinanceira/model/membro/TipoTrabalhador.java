package com.gestaofinanceira.model.membro;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import java.util.Locale;
import java.util.Objects;

/**
 * Representa o tipo de trabalhador de um membro no agregado.
 */
public class TipoTrabalhador implements EntidadeIdentificavel {

    // Designações pré-definidas na base de dados
    public static final String DESIGNACAO_CONTA_OUTREM = "Trabalhador por conta de outrem";
    public static final String DESIGNACAO_INDEPENDENTE = "Trabalhador independente";

    public static final int MAX_DESIGNACAO = 100;
    public static final int MAX_DESCRICAO = 255;

    private Long id;
    private String designacao;
    private String descricao;

    /**
     * Construtor por omissão.
     */
    public TipoTrabalhador() {
    }

    /**
     * Construtor para criar um novo tipo de trabalhador (ainda sem id na BD).
     *
     * @param designacao designação única do tipo de trabalhador
     * @param descricao  descrição do tipo de trabalhador
     * @throws IllegalArgumentException se algum argumento for inválido
     */
    public TipoTrabalhador(String designacao, String descricao) {
        this(null, designacao, descricao);
    }

    /**
     * Construtor completo (ex.: ao carregar da base de dados).
     *
     * @param id         identificador do tipo de trabalhador (opcional antes da persistência)
     * @param designacao designação única do tipo de trabalhador
     * @param descricao  descrição do tipo de trabalhador
     * @throws IllegalArgumentException se algum argumento for inválido
     */
    public TipoTrabalhador(Long id, String designacao, String descricao) {
        ValidacaoId.validar(id);
        setId(id);
        setDesignacao(designacao);
        setDescricao(descricao);
    }

    /**
     * Devolve o identificador do tipo de trabalhador.
     *
     * @return identificador ou {@code null} se ainda não estiver persistido
     */
    public Long getId() {
        return id;
    }

    /**
     * Define o identificador do tipo de trabalhador.
     *
     * @param id identificador positivo ou {@code null}
     * @throws IllegalArgumentException se {@code id} for menor ou igual a zero
     */
    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    /**
     * Devolve a designação do tipo de trabalhador.
     *
     * @return designação do tipo de trabalhador
     */
    public String getDesignacao() {
        return designacao;
    }

    /**
     * Define a designação do tipo de trabalhador.
     *
     * @param designacao designação obrigatória até 100 caracteres
     * @throws IllegalArgumentException se for nula, vazia ou exceder o limite
     */
    public void setDesignacao(String designacao) {
        if (designacao == null || designacao.trim().isEmpty()) {
            throw new IllegalArgumentException("A designação do tipo de trabalhador é obrigatória.");
        }
        String valorLimpo = designacao.trim();
        if (valorLimpo.length() > MAX_DESIGNACAO) {
            throw new IllegalArgumentException("A designação não pode exceder " + MAX_DESIGNACAO + " caracteres.");
        }
        this.designacao = valorLimpo;
    }

    /**
     * Devolve a descrição do tipo de trabalhador.
     *
     * @return descrição do tipo de trabalhador
     */
    public String getDescricao() {
        return descricao;
    }

    /**
     * Define a descrição do tipo de trabalhador.
     *
     * @param descricao descrição obrigatória até 255 caracteres
     * @throws IllegalArgumentException se for nula, vazia ou exceder o limite
     */
    public void setDescricao(String descricao) {
        if (descricao == null || descricao.trim().isEmpty()) {
            throw new IllegalArgumentException("A descrição do tipo de trabalhador é obrigatória.");
        }
        String valorLimpo = descricao.trim();
        if (valorLimpo.length() > MAX_DESCRICAO) {
            throw new IllegalArgumentException("A descrição não pode exceder " + MAX_DESCRICAO + " caracteres.");
        }
        this.descricao = valorLimpo;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof TipoTrabalhador)) {
            return false;
        }
        TipoTrabalhador outro = (TipoTrabalhador) obj;
        return this.designacao != null && this.designacao.equalsIgnoreCase(outro.designacao);
    }

    @Override
    public int hashCode() {
        return Objects.hash(designacao == null ? null : designacao.toLowerCase(Locale.ROOT));
    }

    @Override
    public String toString() {
        return "TipoTrabalhador{"
                + "id=" + id
                + ", designacao='" + designacao + '\''
                + ", descricao='" + descricao + '\''
                + '}';
    }
}