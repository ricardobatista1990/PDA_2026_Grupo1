package com.gestaofinanceira.model.agregado;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

/** O papel pertence à participação. Cada agregado tem um gestor de cada vez. */
public final class PapelAgregado implements EntidadeIdentificavel {
    public static final String GESTOR = "Gestor";
    public static final String MEMBRO = "Membro";
    public static final String CRIANCA = "Crianca";

    private Long id;
    private final String designacao;
    private final String descricao;

    public PapelAgregado(Long id, String designacao, String descricao) {
        ValidacaoId.validar(id);
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("O identificador do papel deve ser positivo.");
        }
        this.id = id;
        this.designacao = validarTexto(designacao, 100, "designação");
        this.descricao = validarTexto(descricao, 255, "descrição");
    }

    private static String validarTexto(String texto, int limite, String campo) {
        String valor = texto == null ? "" : texto.strip();
        if (valor.isEmpty() || valor.codePointCount(0, valor.length()) > limite) {
            throw new IllegalArgumentException("O campo " + campo + " deve ter entre 1 e " + limite + " caracteres.");
        }
        return valor;
    }

    public Long getId() {
        return id;
    }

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

    @Override
    public boolean equals(Object objeto) {
        if (this == objeto) {
            return true;
        }
        if (!(objeto instanceof PapelAgregado outro)) {
            return false;
        }
        return getId() != null && getId().equals(outro.getId());
    }

    @Override
    public int hashCode() {
        return PapelAgregado.class.hashCode();
    }

    @Override
    public String toString() {
        return "PapelAgregado{id=" + id + ", designacao='" + designacao + "'}";
    }
}
