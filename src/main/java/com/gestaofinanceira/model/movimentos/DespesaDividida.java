package com.gestaofinanceira.model.movimentos;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import com.gestaofinanceira.model.utilizador.Utilizador;

import java.math.BigDecimal;

/**
 * Representa a imputação de uma parcela de uma despesa comum a um membro do agregado.
 * Mapeamento da tabela SQL: despesa_dividida
 */
public class DespesaDividida implements EntidadeIdentificavel {

    // -- Atributos --

    // Limite máximo permitido para a percentagem.
    private static final BigDecimal CEM = new BigDecimal("100.00");

    // Dados que identificam e descrevem a despesa dividida.
    private Long id;
    private Movimento movimento;
    private Utilizador utilizador;
    private EstadoDespesaDividida estadoDespesaDividida;
    private BigDecimal percentagem;
    private BigDecimal valor;

    // -- Construtores --

    // Cria uma despesa dividida sem valores definidos.
    public DespesaDividida() {
    }

    // Cria uma despesa dividida com todos os dados.
    public DespesaDividida(Long id, Movimento movimento, Utilizador utilizador,
            EstadoDespesaDividida estadoDespesaDividida, BigDecimal percentagem, BigDecimal valor) {
        ValidacaoId.validar(id);
        setId(id);
        setMovimento(movimento);
        setUtilizador(utilizador);
        setEstadoDespesaDividida(estadoDespesaDividida);
        setPercentagem(percentagem);
        setValor(valor);
    }

    // Cria uma despesa dividida sem identificador.
    public DespesaDividida(Movimento movimento, Utilizador utilizador,
            EstadoDespesaDividida estadoDespesaDividida, BigDecimal percentagem, BigDecimal valor) {
        this(null, movimento, utilizador, estadoDespesaDividida, percentagem, valor);
    }

    // -- Getters e Setters --

    // Devolve o identificador da despesa dividida.
    public Long getId() {
        return id;
    }

    // Guarda o identificador, impedindo valores inválidos ou alterações.
    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    // Devolve o movimento relacionado.
    public Movimento getMovimento() {
        return movimento;
    }

    // Guarda o movimento relacionado.
    public void setMovimento(Movimento movimento) {
        if (movimento == null) {
            throw new IllegalArgumentException("O movimento de origem do gasto dividido é obrigatório.");
        }
        this.movimento = movimento;
    }

    // Devolve o utilizador responsável pela parcela.
    public Utilizador getUtilizador() {
        return utilizador;
    }

    // Guarda o utilizador responsável pela parcela.
    public void setUtilizador(Utilizador utilizador) {
        if (utilizador == null) {
            throw new IllegalArgumentException("O utilizador ao qual a parcela é imputada é obrigatório.");
        }
        this.utilizador = utilizador;
    }

    // Devolve o estado da despesa dividida.
    public EstadoDespesaDividida getEstadoDespesaDividida() {
        return estadoDespesaDividida;
    }

    // Guarda o estado da despesa dividida.
    public void setEstadoDespesaDividida(EstadoDespesaDividida estadoDespesaDividida) {
        if (estadoDespesaDividida == null) {
            throw new IllegalArgumentException("O estado da divisão é obrigatório.");
        }
        this.estadoDespesaDividida = estadoDespesaDividida;
    }

    // Devolve a percentagem da despesa.
    public BigDecimal getPercentagem() {
        return percentagem;
    }

    // Guarda uma percentagem válida entre zero e cem.
    public void setPercentagem(BigDecimal percentagem) {
        if (percentagem == null) {
            throw new IllegalArgumentException("A percentagem da divisão é obrigatória.");
        }
        if (percentagem.compareTo(BigDecimal.ZERO) <= 0 || percentagem.compareTo(CEM) > 0) {
            throw new IllegalArgumentException("A percentagem da divisão tem de ser superior a 0 % e não pode ultrapassar 100 %.");
        }
        if (percentagem.stripTrailingZeros().scale() > 2 || percentagem.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("A percentagem da divisão pode ter, no máximo, duas casas decimais.");
        }
        this.percentagem = percentagem;
    }

    // Devolve o valor da parcela.
    public BigDecimal getValor() {
        return valor;
    }

    // Guarda um valor monetário positivo.
    public void setValor(BigDecimal valor) {
        if (valor == null) {
            throw new IllegalArgumentException("O valor da parcela é obrigatório.");
        }
        if (valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("O valor da parcela tem de ser maior que zero.");
        }
        if (valor.stripTrailingZeros().scale() > 2 || valor.compareTo(new BigDecimal("9999999999.99")) > 0) {
            throw new IllegalArgumentException("Verifica o valor da parcela. O máximo é 9 999 999 999,99 € e só podes usar duas casas decimais.");
        }
        this.valor = valor;
    }

    // -- Métodos Auxiliares --

    // Verifica se duas despesas divididas têm o mesmo identificador.
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof DespesaDividida outra
                && id != null
                && id.equals(outra.id);
    }

    // Devolve o código usado para organizar a despesa em listas.
    @Override
    public int hashCode() {
        return DespesaDividida.class.hashCode();
    }

    // Devolve um texto simples com os dados principais da despesa.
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
