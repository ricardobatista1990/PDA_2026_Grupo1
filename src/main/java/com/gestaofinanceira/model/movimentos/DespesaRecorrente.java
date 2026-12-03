package com.gestaofinanceira.model.movimentos;

import java.time.LocalDate;
import java.util.Objects;

// Representa uma despesa que se repete durante um período.
public class DespesaRecorrente {

    // === Atributos ===
    // Guardam o ID, a frequência, as datas e se a despesa está ativa.
    private Integer id;
    private Periodicidade periodicidade;
    private LocalDate dataInicio;
    private LocalDate dataFim;
    private Boolean ativa = true;

    // === Construtores ===
    // Cria uma despesa recorrente vazia para preencher mais tarde.
    public DespesaRecorrente() {
    }

    // Cria uma despesa recorrente com os dados indicados.
    public DespesaRecorrente(Integer id, Periodicidade periodicidade, LocalDate dataInicio,
                             LocalDate dataFim, Boolean ativa) {
        setId(id);
        setPeriodicidade(periodicidade);
        setDatas(dataInicio, dataFim);
        setAtiva(ativa != null ? ativa : true);
    }

    // Cria uma nova despesa sem ID, que pode ser definido mais tarde.
    public DespesaRecorrente(Periodicidade periodicidade, LocalDate dataInicio, LocalDate dataFim) {
        this(null, periodicidade, dataInicio, dataFim, true);
    }

    // === Getters e Setters ===
    // Devolve o ID desta despesa.
    public Integer getId() {
        return id;
    }

    // Guarda o ID desta despesa.
    public void setId(Integer id) {
        this.id = id;
    }

    // Devolve a frequência com que a despesa se repete.
    public Periodicidade getPeriodicidade() {
        return periodicidade;
    }

    // Guarda a frequência e impede que fique por preencher.
    public void setPeriodicidade(Periodicidade periodicidade) {
        if (periodicidade == null) {
            throw new IllegalArgumentException("A periodicidade da despesa recorrente é obrigatória.");
        }
        this.periodicidade = periodicidade;
    }

    // Devolve a data em que a despesa começa.
    public LocalDate getDataInicio() {
        return dataInicio;
    }

    // Devolve a data em que a despesa termina.
    public LocalDate getDataFim() {
        return dataFim;
    }

    // Define as duas datas e verifica se são válidas.
    public void setDatas(LocalDate dataInicio, LocalDate dataFim) {
        if (dataInicio == null) {
            throw new IllegalArgumentException("A data de início da recorrência é obrigatória.");
        }
        if (dataFim == null) {
            throw new IllegalArgumentException("A data de fim da recorrência é obrigatória.");
        }
        if (dataFim.isBefore(dataInicio)) {
            throw new IllegalArgumentException("A data de fim não pode ser anterior à data de início.");
        }
        this.dataInicio = dataInicio;
        this.dataFim = dataFim;
    }

    // Atualiza a data de início sem deixar as datas fora de ordem.
    public void setDataInicio(LocalDate dataInicio) {
        setDatas(dataInicio, this.dataFim != null ? this.dataFim : dataInicio);
    }

    // Atualiza a data de fim sem deixar as datas fora de ordem.
    public void setDataFim(LocalDate dataFim) {
        setDatas(this.dataInicio != null ? this.dataInicio : dataFim, dataFim);
    }

    // Diz se esta despesa está ativa.
    public Boolean isAtiva() {
        return ativa;
    }

    // Devolve o estado atual desta despesa.
    public Boolean getAtiva() {
        return ativa;
    }

    // Define se a despesa está ativa; se não for indicado, fica ativa.
    public void setAtiva(Boolean ativa) {
        this.ativa = (ativa != null) ? ativa : true;
    }

    // === Métodos ===
    // Verifica se duas despesas recorrentes são a mesma, comparando os IDs.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DespesaRecorrente that = (DespesaRecorrente) o;
        return Objects.equals(id, that.id);
    }

    // Cria um valor usado para organizar e encontrar esta despesa.
    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    // Junta os dados principais da despesa numa linha de texto.
    @Override
    public String toString() {
        return "DespesaRecorrente{" +
                "id=" + id +
                ", periodicidade=" + (periodicidade != null ? periodicidade.getDesignacao() : "null") +
                ", dataInicio=" + dataInicio +
                ", dataFim=" + dataFim +
                ", ativa=" + ativa +
                '}';
    }
}
