package com.gestaofinanceira.model.notificacao;

import com.gestaofinanceira.model.EntidadeIdentificavel;
import com.gestaofinanceira.model.ValidacaoId;

import java.util.Objects;
import com.gestaofinanceira.model.integracao.Validavel;
import com.gestaofinanceira.model.integracao.ValidacaoException;

/**
 * Categoria de uma notificação (ex.: convite, recuperação de palavra-passe, alerta).
 * Tabela: tipo_notificacao.
 */
public class TipoNotificacao implements Validavel, Cloneable, EntidadeIdentificavel {

    // Tamanhos das colunas VARCHAR
    public static final int MAX_DESIGNACAO = 100;
    public static final int MAX_DESCRICAO = 255;

    private Long id;           // null enquanto não foi guardado na BD
    private String designacao;    // UNIQUE
    private String descricao;
    private boolean ativo;

    /** Formulário "Novo tipo" vazio (ativo por omissão, como na BD). */
    public TipoNotificacao() {
        this.id = null;
        this.ativo = true;
    }

    /** Novo tipo com dados já preenchidos (ainda sem id). */
    public TipoNotificacao(String designacao, String descricao) {
        this();
        setDesignacao(designacao);
        setDescricao(descricao);
    }

    /** Tipo lido da BD (SELECT). */
    public TipoNotificacao(Long id, String designacao, String descricao, boolean ativo) {
        setId(id);
        setDesignacao(designacao);
        setDescricao(descricao);
        this.ativo = ativo;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = ValidacaoId.atribuir(this.id, id);
    }

    public String getDesignacao() {
        return designacao;
    }

    public void setDesignacao(String designacao) {
        this.designacao = designacao == null ? null : designacao.trim();
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao == null ? null : descricao.trim();
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    /** true se ainda não existe na base de dados (INSERT em vez de UPDATE). */
    public boolean isNovo() {
        return id == null;
    }

    @Override
    public void validar() throws ValidacaoException {
        validarTexto("designacao", designacao, MAX_DESIGNACAO);
        validarTexto("descricao", descricao, MAX_DESCRICAO);
    }

    /** Ambas as colunas são NOT NULL: verifica se está preenchido e se cabe na coluna. */
    private static void validarTexto(String campo, String valor, int maximo) throws ValidacaoException {
        if (valor == null || valor.isEmpty()) {
            throw new ValidacaoException(campo, "O campo '" + campo + "' é obrigatório.");
        }
        if (valor.length() > maximo) {
            throw new ValidacaoException(campo,
                    "O campo '" + campo + "' não pode ter mais de " + maximo + " carateres.");
        }
    }

    /** Cópia independente (só tem Strings imutáveis e primitivos): shallow copy basta. */
    @Override
    public TipoNotificacao clone() {
        try {
            return (TipoNotificacao) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e); // não acontece: a classe é Cloneable
        }
    }

    /** Iguais se tiverem a mesma designação (UNIQUE na BD; a collation ignora maiúsculas). */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof TipoNotificacao)) {
            return false;
        }
        TipoNotificacao outro = (TipoNotificacao) obj;
        return designacao == null ? outro.designacao == null
                : designacao.equalsIgnoreCase(outro.designacao);
    }

    @Override
    public int hashCode() {
        return Objects.hash(designacao == null ? null : designacao.toLowerCase());
    }

    /** Usado pela ComboBox do JavaFX (escolher o tipo num template) para mostrar o texto. */
    @Override
    public String toString() {
        return designacao;
    }
}