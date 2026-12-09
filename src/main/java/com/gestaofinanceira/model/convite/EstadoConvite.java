package com.gestaofinanceira.model.convite;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import java.util.Set;

public final class EstadoConvite implements EntidadeIdentificavel {
    public static final String PENDENTE = "Pendente";
    public static final String ACEITE = "Aceite";
    public static final String RECUSADO = "Recusado";
    public static final String EXPIRADO = "Expirado";
    public static final String CANCELADO = "Cancelado";

    private Long id;
    private final String designacao;
    private final String descricao;
    private boolean ativo;

    public EstadoConvite(Long id, String designacao, String descricao, boolean ativo) {
        ValidacaoId.validar(id);
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("O identificador do estado deve ser positivo.");
        }
        if (designacao == null || !Set.of(PENDENTE, ACEITE, RECUSADO, EXPIRADO, CANCELADO).contains(designacao)) {
            throw new IllegalArgumentException("Designação de estado desconhecida.");
        }
        if (descricao == null || descricao.isBlank() || descricao.codePointCount(0, descricao.length()) > 255) {
            throw new IllegalArgumentException("A descrição deve ter entre 1 e 255 caracteres.");
        }
        this.id = id;
        this.designacao = designacao;
        this.descricao = descricao;
        this.ativo = ativo;
    }

    public Long getId() { return id; }
    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }
    public String getDesignacao() { return designacao; }
    public String getDescricao() { return descricao; }
    public boolean isAtivo() { return ativo; }
    public void setAtivo(boolean ativo) { this.ativo = ativo; }

    @Override
    public boolean equals(Object objeto) {
        if (this == objeto) {
            return true;
        }
        if (!(objeto instanceof EstadoConvite outro)) {
            return false;
        }
        return getId() != null && getId().equals(outro.getId());
    }

    @Override
    public int hashCode() {
        return EstadoConvite.class.hashCode();
    }
}
