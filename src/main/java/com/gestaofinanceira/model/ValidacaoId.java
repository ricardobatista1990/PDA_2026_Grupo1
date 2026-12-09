package com.gestaofinanceira.model;

/** Validação comum para IDs provenientes de colunas SQL INT UNSIGNED. */
public final class ValidacaoId {
    public static final long MAX_INT_UNSIGNED = 4_294_967_295L;
    private ValidacaoId() { }

    /** Null representa uma entidade ainda não persistida. */
    public static void validar(Long id) {
        if (id != null && (id <= 0 || id > MAX_INT_UNSIGNED)) {
            throw new IllegalArgumentException("O identificador deve estar entre 1 e " + MAX_INT_UNSIGNED + ".");
        }
    }

    /** Exige um identificador obrigatório dentro do intervalo de INT UNSIGNED. */
    public static void validarObrigatorio(Long id, String mensagemNulo) {
        if (id == null) {
            throw new IllegalArgumentException(mensagemNulo);
        }
        validar(id);
    }

    /**
     * Aplica o contrato comum: null antes da persistência, primeira atribuição válida,
     * repetição do mesmo ID aceite e troca/remoção depois da atribuição rejeitada.
     */
    public static Long atribuir(Long atual, Long novo) {
        validar(novo);
        if (atual != null && !atual.equals(novo)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser trocado ou apagado.");
        }
        return novo == null ? atual : novo;
    }
}
