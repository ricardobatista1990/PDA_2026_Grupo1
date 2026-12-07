package com.gestaofinanceira.model.rubrica;

import com.gestaofinanceira.model.EntidadeIdentificavel;
import com.gestaofinanceira.model.ValidacaoId;

import java.util.Objects;

/**
 * Rubrica do sistema. A categoria é um atributo próprio da rubrica e não
 * deve ser confundida com a designação do tipo de rubrica.
 */
public class Rubrica implements EntidadeIdentificavel {
    private Long id;
    private String nome;
    private String categoria;
    private TipoRubrica tipoRubrica;
    private boolean ativo;

    public Rubrica(String nome, String categoria, TipoRubrica tipoRubrica) {
        this(null, nome, categoria, tipoRubrica, true);
    }

    public Rubrica(long id, String nome, String categoria, TipoRubrica tipoRubrica) {
        this(Long.valueOf(id), nome, categoria, tipoRubrica, true);
    }

    public Rubrica(Long id, String nome, String categoria,
                   TipoRubrica tipoRubrica, boolean ativo) {
        ValidacaoId.validar(id);
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("O identificador da rubrica deve ser positivo.");
        }
        this.id = id;
        this.nome = validarTexto(nome, "O nome", 100);
        this.categoria = validarTexto(categoria, "A categoria", 100);
        this.tipoRubrica = Objects.requireNonNull(tipoRubrica, "Indica o tipo da rubrica.");
        this.ativo = ativo;
    }

    private static String validarTexto(String valor, String campo, int maximo) {
        if (valor != null) {
            valor = valor.strip();
        }
        if (valor == null || valor.isBlank()
                || valor.codePointCount(0, valor.length()) > maximo) {
            throw new IllegalArgumentException(
                    campo + " deve ter entre 1 e " + maximo + " caracteres.");
        }
        return valor;
    }

    @Override
    public Long getId() {
        return id;
    }

    @Override
    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = validarTexto(nome, "O nome", 100);
    }

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(String categoria) {
        this.categoria = validarTexto(categoria, "A categoria", 100);
    }

    public TipoRubrica getTipoRubrica() {
        return tipoRubrica;
    }

    public void setTipoRubrica(TipoRubrica tipoRubrica) {
        this.tipoRubrica = Objects.requireNonNull(tipoRubrica, "Indica o tipo da rubrica.");
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }
}
