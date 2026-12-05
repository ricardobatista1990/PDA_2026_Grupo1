package com.gestaofinanceira.model.movimentos;

import java.util.Objects;

// Guarda um estado possível para uma parte de uma despesa dividida.
public class EstadoDespesaDividida {

    // === Atributos ===
    // Guardam o ID, o nome e a descrição do estado.
    private Integer id;
    private String designacao;
    private String descricao;

    // === Construtores ===
    // Cria um estado vazio para preencher mais tarde.
    public EstadoDespesaDividida() {
    }

    // Cria um estado com todos os dados indicados.
    public EstadoDespesaDividida(Integer id, String designacao, String descricao) {
        setId(id);
        setDesignacao(designacao);
        setDescricao(descricao);
    }

    // Cria um estado sem ID, que pode ser atribuído mais tarde.
    public EstadoDespesaDividida(String designacao, String descricao) {
        this(null, designacao, descricao);
    }

    // === Getters e Setters ===
    // Devolve o ID deste estado.
    public Integer getId() {
        return id;
    }

    // Guarda o ID deste estado.
    public void setId(Integer id) {
        this.id = id;
    }

    // Devolve o nome do estado.
    public String getDesignacao() {
        return designacao;
    }

    // Guarda o nome e impede que fique vazio.
    public void setDesignacao(String designacao) {
        if (designacao == null || designacao.trim().isEmpty()) {
            throw new IllegalArgumentException("A designação do estado é obrigatória.");
        }
        this.designacao = designacao.trim();
    }

    // Devolve a descrição do estado.
    public String getDescricao() {
        return descricao;
    }

    // Guarda a descrição e impede que fique vazia.
    public void setDescricao(String descricao) {
        if (descricao == null || descricao.trim().isEmpty()) {
            throw new IllegalArgumentException("A descrição do estado é obrigatória.");
        }
        this.descricao = descricao.trim();
    }

    // === Métodos ===
    // Compara dois estados pelo ID ou, se não tiverem ID, pelo nome.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EstadoDespesaDividida that = (EstadoDespesaDividida) o;

        if (id != null && that.id != null) {
            return Objects.equals(id, that.id);
        }

        return designacao != null && designacao.equalsIgnoreCase(that.designacao);
    }

    // Cria um valor usado para organizar e encontrar este estado.
    @Override
    public int hashCode() {
        return Objects.hash(id, designacao != null ? designacao.toLowerCase() : null);
    }

    // Junta os dados do estado numa linha de texto.
    @Override
    public String toString() {
        return "EstadoDespesaDividida{" +
                "id=" + id +
                ", designacao='" + designacao + '\'' +
                ", descricao='" + descricao + '\'' +
                '}';
    }
}
