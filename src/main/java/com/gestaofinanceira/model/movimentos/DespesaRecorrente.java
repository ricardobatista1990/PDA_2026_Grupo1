package com.gestaofinanceira.model.movimentos;

import java.time.LocalDate;

// Representa uma despesa que se repete ao longo do tempo.
public class DespesaRecorrente {

    // Atributos
    // Estes dados guardam a identificação, a periodicidade e o período da despesa.
    private Integer id;
    private Periodicidade periodicidade;
    private LocalDate dataInicio;
    private LocalDate dataFim;
    private Boolean ativa = true;

    // Construtores
    // Permite criar uma despesa recorrente sem preencher os dados de imediato.
    public DespesaRecorrente() {
    }

    // Cria uma despesa recorrente já preenchida com todos os dados.
    public DespesaRecorrente(Integer id, Periodicidade periodicidade, LocalDate dataInicio, LocalDate dataFim, Boolean ativa) {
        this.setId(id);
        this.setPeriodicidade(periodicidade);
        this.setDatas(dataInicio, dataFim);

        if (ativa != null) {
            this.setAtiva(ativa);
        } else {
            this.setAtiva(true);
        }
    }

    // Getters e setters
    // Devolve o número que identifica esta despesa recorrente.
    public Integer getId() {
        return this.id;
    }

    // Guarda o número que identifica esta despesa recorrente.
    public void setId(Integer id) {
        this.id = id;
    }

    // Devolve a periodicidade usada pela despesa.
    public Periodicidade getPeriodicidade() {
        return this.periodicidade;
    }

    // Guarda a periodicidade, mas não permite deixá-la vazia.
    public void setPeriodicidade(Periodicidade periodicidade) {
        if (periodicidade == null) {
            throw new IllegalArgumentException("A periodicidade de despesas recorrentes é obrigatória.");
        }
        this.periodicidade = periodicidade;
    }

    // Devolve a data em que a despesa começa a repetir-se.
    public LocalDate getDataInicio() {
        return this.dataInicio;
    }

    // Devolve a data em que a despesa deixa de repetir-se.
    public LocalDate getDataFim() {
        return this.dataFim;
    }

    // Define as duas datas em conjunto e verifica se a data final não vem antes da inicial.
    public void setDatas(LocalDate dataInicio, LocalDate dataFim) {
        if (dataInicio == null) {
            throw new IllegalArgumentException("A data de início de despesas recorrentes é obrigatória.");
        }
        if (dataFim == null) {
            throw new IllegalArgumentException("A data de fim de despesas recorrentes é obrigatória.");
        }
        if (dataFim.isBefore(dataInicio)) {
            throw new IllegalArgumentException("A data de fim não pode ser anterior à data de início.");
        }

        this.dataInicio = dataInicio;
        this.dataFim = dataFim;
    }
    
    // Atualiza a data de início.
    public void setDataInicio(LocalDate DataInicio) {
        LocalDate dataFim = this.getDataFim();
        if (dataFim == null) {
            this.dataFim = DataInicio;
        }
        this.dataInicio = DataInicio;
    }
    
    // Atualiza a data de fim.
    public void setDataFim(LocalDate DataFim) {
        LocalDate dataInicio = this.getDataInicio();
        if (dataInicio == null) {
            this.dataInicio = DataFim;
        }
        this.dataFim = DataFim;
    }
    
    // Devolve se a despesa está ativa ou não.
    public Boolean getAtiva() {
        return this.ativa;
    }

    // Define o estado da despesa; quando não é indicado, considera-se ativa.
    public void setAtiva(Boolean ativa){
        if (ativa ==null){
            this.ativa = true;
        } else {
            this.ativa = ativa;
        }
    }

    // Métodos para comparar e apresentar a despesa
    // Verifica se dois objetos representam a mesma despesa.
    @Override 
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null) {
            return false;
        }
        if (this.getClass() != obj.getClass()) {
            return false;
        }
        DespesaRecorrente other = (DespesaRecorrente) obj;
        if (this.id == null && other.id == null) {
            return this.id.equals(other.id);
        }
        return false;
    }

    // Ajuda o programa a encontrar e organizar as despesas recorrentes.
    @Override 
    public int hashCode() {
        int resultado = 17;
        if (this.id != null) {
            resultado = 31 * resultado + this.id.hashCode();
        }
        return resultado;
    }

    // Mostra todos os dados da despesa numa única linha de texto.
    @Override 
    public String toString() {
        String nomePeriodicidade = "Sem periodicidade";
        if (this.periodicidade != null) {
            nomePeriodicidade = this.periodicidade.getDesignacao();
        }
        return "DespesaRecorrente [id=" + this.id + ", periodicidade=" + nomePeriodicidade + ", dataInicio=" + this.dataInicio + ", dataFim=" + this.dataFim + ", ativa=" + this.ativa + "]";
    }
}