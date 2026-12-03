package com.gestaofinanceira.model.agregado;

/** O papel pertence à participação. Cada agregado tem um gestor de cada vez. */
public final class PapelAgregado {
    public static final String GESTOR = "Gestor";
    public static final String MEMBRO = "Membro";
    public static final String CRIANCA = "Crianca";

    private final Integer id;
    private final String designacao;
    private final String descricao;

    public PapelAgregado(Integer id, String designacao, String descricao) {
        if (id == null || id <= 0) {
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

    public Integer getId() {
        return id;
    }

    public String getDesignacao() {
        return designacao;
    }

    public String getDescricao() {
        return descricao;
    }

    @Override
    public boolean equals(Object objeto) {
        return objeto instanceof PapelAgregado outro && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }

    @Override
    public String toString() {
        return "PapelAgregado{id=" + id + ", designacao='" + designacao + "'}";
    }
}
