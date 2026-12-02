package com.gestaofinanceira.model.agregado;

import java.time.LocalDateTime;
import java.util.Objects;

public final class Agregado {
    private final long id;
    private String nome;
    private final LocalDateTime dataCriacao;
    private boolean ativo;

    public Agregado(long id, String nome) {
        this(id, nome, LocalDateTime.now(), true);
    }

    public Agregado(long id, String nome, LocalDateTime dataCriacao, boolean ativo) {
        if (id <= 0) {
            throw new IllegalArgumentException("O identificador do agregado deve ser positivo.");
        }
        this.id = id;
        setNome(nome);
        this.dataCriacao = Objects.requireNonNull(dataCriacao, "Indica a data de criação.");
        this.ativo = ativo;
    }

    public long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        if (nome == null || nome.isBlank() || nome.codePointCount(0, nome.length()) > 100) {
            throw new IllegalArgumentException("O nome deve ter entre 1 e 100 caracteres.");
        }
        this.nome = nome;
    }

    public LocalDateTime getDataCriacao() {
        return dataCriacao;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }
}
