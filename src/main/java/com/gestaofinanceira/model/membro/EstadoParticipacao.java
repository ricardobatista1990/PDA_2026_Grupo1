package com.gestaofinanceira.model.membro;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import java.util.Locale;
import java.util.Objects;

/**
 * Representa o estado da participação de um membro num agregado.
 */
public class EstadoParticipacao implements EntidadeIdentificavel {

    // Designações pré-definidas na base de dados
    public static final String DESIGNACAO_PENDENTE = "Pendente";
    public static final String DESIGNACAO_ATIVA = "Ativa";
    public static final String DESIGNACAO_SAIU = "Saiu";
    public static final String DESIGNACAO_REMOVIDO = "Removido";

    public static final int MAX_DESIGNACAO = 100;
    public static final int MAX_DESCRICAO = 255;

    private Long id;
    private String designacao;
    private String descricao;

    /**
     * Construtor por omissão.
     */
    public EstadoParticipacao() {
    }

    /**
     * Construtor para criar um novo estado de participação (ainda sem id na BD).
     *
     * @param designacao designação única do estado
     * @param descricao  descrição do estado
     * @throws IllegalArgumentException se algum argumento for inválido
     */
    public EstadoParticipacao(String designacao, String descricao) {
        this(null, designacao, descricao);
    }

    /**
     * Construtor completo (ex.: ao carregar da base de dados).
     *
     * @param id         identificador do estado (opcional antes da persistência)
     * @param designacao designação única do estado
     * @param descricao  descrição do estado
     * @throws IllegalArgumentException se algum argumento for inválido
     */
    public EstadoParticipacao(Long id, String designacao, String descricao) {
        ValidacaoId.validar(id);
        setId(id);
        setDesignacao(designacao);
        setDescricao(descricao);
    }

    /**
     * Devolve o identificador do estado de participação.
     *
     * @return identificador ou {@code null} se ainda não estiver persistido
     */
    public Long getId() {
        return id;
    }

    /**
     * Define o identificador do estado de participação.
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
     * Devolve a designação do estado de participação.
     *
     * @return designação do estado
     */
    public String getDesignacao() {
        return designacao;
    }

    /**
     * Define a designação do estado de participação.
     *
     * @param designacao designação obrigatória até 100 caracteres
     * @throws IllegalArgumentException se for nula, vazia ou exceder o limite
     */
    public void setDesignacao(String designacao) {
        if (designacao == null || designacao.trim().isEmpty()) {
            throw new IllegalArgumentException("A designação do estado de participação é obrigatória.");
        }
        String valorLimpo = designacao.trim();
        if (valorLimpo.length() > MAX_DESIGNACAO) {
            throw new IllegalArgumentException("A designação não pode exceder " + MAX_DESIGNACAO + " caracteres.");
        }
        this.designacao = valorLimpo;
    }

    /**
     * Devolve a descrição do estado de participação.
     *
     * @return descrição do estado
     */
    public String getDescricao() {
        return descricao;
    }

    /**
     * Define a descrição do estado de participação.
     *
     * @param descricao descrição obrigatória até 255 caracteres
     * @throws IllegalArgumentException se for nula, vazia ou exceder o limite
     */
    public void setDescricao(String descricao) {
        if (descricao == null || descricao.trim().isEmpty()) {
            throw new IllegalArgumentException("A descrição do estado de participação é obrigatória.");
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
        if (!(obj instanceof EstadoParticipacao)) {
            return false;
        }
        EstadoParticipacao outro = (EstadoParticipacao) obj;
        return this.designacao != null && this.designacao.equalsIgnoreCase(outro.designacao);
    }

    @Override
    public int hashCode() {
        return Objects.hash(designacao == null ? null : designacao.toLowerCase(Locale.ROOT));
    }

    @Override
    public String toString() {
        return "EstadoParticipacao{"
                + "id=" + id
                + ", designacao='" + designacao + '\''
                + ", descricao='" + descricao + '\''
                + '}';
    }
}
