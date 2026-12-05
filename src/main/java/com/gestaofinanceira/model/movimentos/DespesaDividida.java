package com.gestaofinanceira.model.movimentos;

import java.math.BigDecimal;
import java.util.Objects;

// Representa a parte de uma despesa que cabe a um utilizador.
public class DespesaDividida {

    // === Atributos ===
    // Guardam o movimento, o utilizador, o estado e os valores desta parte da despesa.
    private Integer id;
    private Movimento movimento;
    private Utilizador utilizador;
    private EstadoDespesaDividida estadoDespesaDividida;
    private BigDecimal percentagem;
    private BigDecimal valor;

    // === Construtores ===
    // Cria uma despesa dividida vazia, para preencher os dados mais tarde.
    public DespesaDividida() {
    }

    // Cria uma despesa dividida com todos os dados e valida-os através dos setters.
    public DespesaDividida(Integer id, Movimento movimento, Utilizador utilizador,
                           EstadoDespesaDividida estadoDespesaDividida, BigDecimal percentagem,
                           BigDecimal valor) {
        setId(id);
        setMovimento(movimento);
        setUtilizador(utilizador);
        setEstadoDespesaDividida(estadoDespesaDividida);
        setPercentagem(percentagem);
        setValor(valor);
    }

    // Cria uma nova despesa dividida sem ID, que pode ser atribuído mais tarde.
    public DespesaDividida(Movimento movimento, Utilizador utilizador,
                           EstadoDespesaDividida estadoDespesaDividida, BigDecimal percentagem,
                           BigDecimal valor) {
        this(null, movimento, utilizador, estadoDespesaDividida, percentagem, valor);
    }

    // === Getters e Setters ===
    // Devolve o ID desta despesa dividida.
    public Integer getId() {
        return id;
    }

    // Guarda o ID desta despesa dividida.
    public void setId(Integer id) {
        this.id = id;
    }

    // Devolve o movimento a que esta parte da despesa pertence.
    public Movimento getMovimento() {
        return movimento;
    }

    // Guarda o movimento e impede que fique por preencher.
    public void setMovimento(Movimento movimento) {
        if (movimento == null) {
            throw new IllegalArgumentException("O movimento de origem da despesa dividida é obrigatório.");
        }
        this.movimento = movimento;
    }

    // Devolve o utilizador a quem cabe esta parte da despesa.
    public Utilizador getUtilizador() {
        return utilizador;
    }

    // Guarda o utilizador e impede que fique por preencher.
    public void setUtilizador(Utilizador utilizador) {
        if (utilizador == null) {
            throw new IllegalArgumentException("O utilizador associado à parcela é obrigatório.");
        }
        this.utilizador = utilizador;
    }

    // Devolve o estado atual desta parte da despesa.
    public EstadoDespesaDividida getEstadoDespesaDividida() {
        return estadoDespesaDividida;
    }

    // Guarda o estado e impede que fique por preencher.
    public void setEstadoDespesaDividida(EstadoDespesaDividida estadoDespesaDividida) {
        if (estadoDespesaDividida == null) {
            throw new IllegalArgumentException("O estado da divisão é obrigatório.");
        }
        this.estadoDespesaDividida = estadoDespesaDividida;
    }

    // Devolve a percentagem da despesa atribuída ao utilizador.
    public BigDecimal getPercentagem() {
        return percentagem;
    }

    // Guarda a percentagem, que deve ser maior que 0 e não pode passar de 100.
    public void setPercentagem(BigDecimal percentagem) {
        if (percentagem == null) {
            throw new IllegalArgumentException("A percentagem da divisão não pode ser nula.");
        }
        if (percentagem.compareTo(BigDecimal.ZERO) <= 0 || percentagem.compareTo(new BigDecimal("100.00")) > 0) {
            throw new IllegalArgumentException("A percentagem da divisão deve ser superior a 0 e inferior ou igual a 100.");
        }
        this.percentagem = percentagem;
    }

    // Devolve o valor em dinheiro atribuído ao utilizador.
    public BigDecimal getValor() {
        return valor;
    }

    // Guarda o valor, que tem de ser maior que zero.
    public void setValor(BigDecimal valor) {
        if (valor == null) {
            throw new IllegalArgumentException("O valor da parcela dividida não pode ser nulo.");
        }
        if (valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("O valor monetário imputado deve ser estritamente superior a zero.");
        }
        this.valor = valor;
    }

    // === Métodos ===
    // Compara duas partes da despesa para verificar se representam a mesma divisão.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DespesaDividida that = (DespesaDividida) o;

        if (id != null && that.id != null) {
            return Objects.equals(id, that.id);
        }

        return Objects.equals(movimento, that.movimento) && Objects.equals(utilizador, that.utilizador);
    }

    // Gera um valor usado para organizar e encontrar esta parte da despesa.
    @Override
    public int hashCode() {
        if (id != null) {
            return Objects.hash(id);
        }
        return Objects.hash(movimento, utilizador);
    }

    // Cria um texto com alguns dos dados desta parte da despesa.
    @Override
    public String toString() {
        return "DespesaDividida{" +
                "id=" + id +
                ", percentagem=" + percentagem +
                ", valor=" + valor +
                ", estado=" + (estadoDespesaDividida != null ? estadoDespesaDividida.getDesignacao() : "null") +
                '}';
    }
}
