package com.gestaofinanceira.model.movimentos;

import java.util.Objects;

// Guarda uma frequência, como semanal ou mensal, e os dias entre repetições.
public class Periodicidade {

    // === Atributos ===
    // Guardam o ID, o nome, a descrição e o intervalo em dias.
    private Integer id;
    private String designacao;
    private String descricao;
    private Integer numeroDias;

    // === Construtores ===
    // Cria uma periodicidade vazia para preencher mais tarde.
    public Periodicidade() {
    }

    // Cria uma periodicidade com todos os dados e valida cada valor.
    public Periodicidade(Integer id, String designacao, String descricao, Integer numeroDias) {
        setId(id);
        setDesignacao(designacao);
        setDescricao(descricao);
        setNumeroDias(numeroDias);
    }

    // Cria uma periodicidade sem ID, que pode ser atribuído mais tarde.
    public Periodicidade(String designacao, String descricao, Integer numeroDias) {
        this(null, designacao, descricao, numeroDias);
    }

    // === Getters e Setters ===
    // Devolve ou guarda o ID da periodicidade.
    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    // Devolve ou guarda o nome, que não pode ficar vazio.
    public String getDesignacao() {
        return designacao;
    }

    public void setDesignacao(String designacao) {
        if (designacao == null || designacao.trim().isEmpty()) {
            throw new IllegalArgumentException("A designação da periodicidade é obrigatória.");
        }
        this.designacao = designacao.trim();
    }

    // Devolve ou guarda a descrição, que não pode ficar vazia.
    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        if (descricao == null || descricao.trim().isEmpty()) {
            throw new IllegalArgumentException("A descrição da periodicidade é obrigatória.");
        }
        this.descricao = descricao.trim();
    }

    // Devolve ou guarda quantos dias passam entre repetições.
    public Integer getNumeroDias() {
        return numeroDias;
    }

    public void setNumeroDias(Integer numeroDias) {
        if (numeroDias == null || numeroDias <= 0) {
            throw new IllegalArgumentException("O número de dias de intervalo deve ser estritamente superior a zero.");
        }
        this.numeroDias = numeroDias;
    }

    // === Métodos ===
    // Compara duas periodicidades pelo ID ou pelo nome.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Periodicidade that = (Periodicidade) o;

        if (id != null && that.id != null) {
            return Objects.equals(id, that.id);
        }

        return designacao != null && designacao.equalsIgnoreCase(that.designacao);
    }

    // Cria um valor usado para organizar e encontrar esta periodicidade.
    @Override
    public int hashCode() {
        return Objects.hash(id, designacao != null ? designacao.toLowerCase() : null);
    }

    // Junta os dados principais da periodicidade numa linha de texto.
    @Override
    public String toString() {
        return "Periodicidade{" +
                "id=" + id +
                ", designacao='" + designacao + '\'' +
                ", numeroDias=" + numeroDias +
                '}';
    }
}
