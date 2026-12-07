package com.gestaofinanceira.model;

/** Contrato comum para entidades persistentes identificadas por INT UNSIGNED.
 * O ID é Long para cobrir todo o intervalo de 0 a 4 294 967 295 e pode ser null
 * enquanto a entidade ainda não foi persistida.
 */
public interface EntidadeIdentificavel {
    Long getId();
    void setId(Long id);
}
