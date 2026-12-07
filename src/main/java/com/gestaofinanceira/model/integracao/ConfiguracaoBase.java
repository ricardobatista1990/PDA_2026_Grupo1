package com.gestaofinanceira.model.integracao;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import com.gestaofinanceira.model.integracao.ValidacaoException;

/**
 * Parte comum às tabelas de configuração: chave primária (id) e eliminação
 * lógica (ativo, RN-12). Também concentra os métodos auxiliares de validação.
 */
public abstract class ConfiguracaoBase implements Validavel, Cloneable, EntidadeIdentificavel {

    private Long id;       // null enquanto não foi guardada na BD
    private boolean ativo;

    /** Configuração nova (ainda sem id), ativa por omissão como na BD. */
    protected ConfiguracaoBase() {
        this.id = null;
        this.ativo = true;
    }

    /** Configuração lida da BD. */
    protected ConfiguracaoBase(Long id, boolean ativo) {
        ValidacaoId.validar(id);
        setId(id);
        this.ativo = ativo;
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

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    /** true se ainda não existe na base de dados (INSERT em vez de UPDATE). */
    public boolean isNova() {
        return id == null;
    }

    // ---------- auxiliares para as subclasses ----------

    /** Remove espaços nas pontas; mantém null. */
    protected static String limpar(String texto) {
        return texto == null ? null : texto.trim();
    }

    /** Valida um texto contra o NOT NULL e o tamanho máximo (VARCHAR) da coluna. */
    protected static void validarTexto(String campo, String valor, int maximo, boolean obrigatorio)
            throws ValidacaoException {
        if (valor == null || valor.isEmpty()) {
            if (obrigatorio) {
                throw new ValidacaoException(campo, "O campo '" + campo + "' é obrigatório.");
            }
            return;
        }
        if (valor.length() > maximo) {
            throw new ValidacaoException(campo,
                    "O campo '" + campo + "' não pode ter mais de " + maximo + " carateres.");
        }
    }
}