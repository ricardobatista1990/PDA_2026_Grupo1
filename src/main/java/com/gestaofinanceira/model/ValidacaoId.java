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
}
