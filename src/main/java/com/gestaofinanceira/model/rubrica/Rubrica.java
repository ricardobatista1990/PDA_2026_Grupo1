package com.gestaofinanceira.model.rubrica;

import java.util.Objects;

public class Rubrica {
    private Long id;
    private String nome;
    private TipoRubrica tipoRubrica;
    private boolean ativo;

    public Rubrica(String nome, TipoRubrica tipoRubrica) {
        this(null, nome, tipoRubrica, true);
    }

    public Rubrica(long id, String nome, TipoRubrica tipoRubrica) {
        this(Long.valueOf(id), nome, tipoRubrica, true);
    }

    public Rubrica(Long id, String nome, TipoRubrica tipoRubrica, boolean ativo) {
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("O identificador da rubrica deve ser positivo.");
        }
        this.id = id;
        this.nome = validarNome(nome);
        this.tipoRubrica = Objects.requireNonNull(tipoRubrica, "Indica o tipo da rubrica.");
        this.ativo = ativo;
    }

    private static String validarNome(String nome) {
        if (nome != null) {
            nome = nome.strip();
        }
        if (nome == null || nome.isBlank() || nome.codePointCount(0, nome.length()) > 100) {
            throw new IllegalArgumentException("O nome deve ter entre 1 e 100 caracteres.");
        }
        return nome;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("O identificador da rubrica deve ser positivo.");
        }
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador da rubrica já foi atribuído.");
        }
        this.id = id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = validarNome(nome);
    }

    public String getCategoria() {
        return tipoRubrica.getCategoria();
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
