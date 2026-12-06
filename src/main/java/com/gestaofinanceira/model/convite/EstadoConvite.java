package com.gestaofinanceira.model.convite;

import java.util.Set;

public final class EstadoConvite {
    public static final String PENDENTE = "Pendente";
    public static final String ACEITE = "Aceite";
    public static final String RECUSADO = "Recusado";
    public static final String EXPIRADO = "Expirado";
    public static final String CANCELADO = "Cancelado";

    private final long id;
    private final String designacao;
    private final String descricao;
    private boolean ativo;

    public EstadoConvite(long id, String designacao, String descricao, boolean ativo) {
        if (id <= 0) {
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

    public long getId() { return id; }
    public String getDesignacao() { return designacao; }
    public String getDescricao() { return descricao; }
    public boolean isAtivo() { return ativo; }
    public void setAtivo(boolean ativo) { this.ativo = ativo; }
}
