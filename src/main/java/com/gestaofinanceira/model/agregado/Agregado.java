package com.gestaofinanceira.model.agregado;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import java.time.LocalDateTime;

public final class Agregado implements EntidadeIdentificavel {
    private Long id;
    private String nome;
    private final LocalDateTime dataCriacao;
    private boolean ativo;

    public Agregado(String nome) {
        this(null, nome, LocalDateTime.now(), true);
    }

    public Agregado(Long id, String nome, LocalDateTime dataCriacao, boolean ativo) {
        ValidacaoId.validar(id);
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("O identificador do agregado deve ser positivo.");
        }
        this.id = id;
        setNome(nome);
        if (dataCriacao == null) {
            throw new IllegalArgumentException("A data de criação é obrigatória.");
        }
        this.dataCriacao = dataCriacao;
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

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        nome = nome == null ? null : nome.strip();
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

    // Rever na integração se os serviços usam estas operações.
    public void ativar() {
        setAtivo(true);
    }

    public void desativar() {
        setAtivo(false);
    }

    @Override
    public boolean equals(Object objeto) {
        if (this == objeto) {
            return true;
        }
        return objeto instanceof Agregado outro && id != null && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        // Mantém o valor quando o MySQL atribui o ID.
        return Agregado.class.hashCode();
    }

    @Override
    public String toString() {
        return "Agregado{id=" + id + ", nome='" + nome + "', ativo=" + ativo + "}";
    }
}
