package com.gestaofinanceira.model.movimentos;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import java.time.LocalDate;

/**
 * Configuração de uma despesa periódica que origina séries de movimentos.
 * Mapeamento da tabela SQL: despesa_recorrente
 */
public class DespesaRecorrente implements EntidadeIdentificavel {

    // -- Atributos --

    // Dados que identificam e configuram a despesa recorrente.
    private Long id;
    private Periodicidade periodicidade;
    private LocalDate dataInicio;
    private LocalDate dataFim;
    private Boolean ativa = true;

    // -- Construtores --

    // Cria uma despesa recorrente sem valores definidos.
    public DespesaRecorrente() {
    }

    // Cria uma despesa recorrente com todos os dados.
    public DespesaRecorrente(Long id, Periodicidade periodicidade, LocalDate dataInicio, LocalDate dataFim,
            Boolean ativa) {
        ValidacaoId.validar(id);
        setId(id);
        setPeriodicidade(periodicidade);
        setDatas(dataInicio, dataFim);
        setAtiva(ativa);
    }

    // Cria uma despesa recorrente sem identificador e ativa por defeito.
    public DespesaRecorrente(Periodicidade periodicidade, LocalDate dataInicio, LocalDate dataFim) {
        this(null, periodicidade, dataInicio, dataFim, true);
    }

    // -- Getters e Setters --

    // Devolve o identificador da despesa recorrente.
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

    // Devolve a periodicidade da despesa.
    public Periodicidade getPeriodicidade() {
        return periodicidade;
    }

    // Guarda a periodicidade da despesa.
    public void setPeriodicidade(Periodicidade periodicidade) {
        if (periodicidade == null) {
            throw new IllegalArgumentException("A periodicidade da despesa recorrente é obrigatória.");
        }
        this.periodicidade = periodicidade;
    }

    // Devolve a data em que a recorrência começa.
    public LocalDate getDataInicio() {
        return dataInicio;
    }

    // Devolve a data em que a recorrência termina.
    public LocalDate getDataFim() {
        return dataFim;
    }

    // Guarda as duas datas depois de confirmar que são válidas.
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

    // Guarda uma nova data de início.
    public void setDataInicio(LocalDate dataInicio) {
        if (dataInicio == null) {
            throw new IllegalArgumentException("A data de início da recorrência é obrigatória.");
        }
        if (this.dataFim == null) {
            this.dataInicio = dataInicio;
        } else {
            setDatas(dataInicio, this.dataFim);
        }
    }

    // Guarda uma nova data de fim.
    public void setDataFim(LocalDate dataFim) {
        if (dataFim == null) {
            throw new IllegalArgumentException("A data de fim da recorrência é obrigatória.");
        }
        if (this.dataInicio == null) {
            this.dataFim = dataFim;
        } else {
            setDatas(this.dataInicio, dataFim);
        }
    }

    // Devolve o estado da despesa recorrente.
    public Boolean isAtiva() {
        return ativa;
    }

    // Devolve o estado da despesa recorrente.
    public Boolean getAtiva() {
        return ativa;
    }

    // Guarda o estado da despesa, usando ativa quando não é indicado.
    public void setAtiva(Boolean ativa) {
        this.ativa = ativa != null ? ativa : true;
    }

    // -- Métodos Auxiliares --

    // Verifica se duas despesas recorrentes têm o mesmo identificador.
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof DespesaRecorrente outra
                && id != null
                && id.equals(outra.id);
    }

    // Devolve o código usado para organizar a despesa em listas.
    @Override
    public int hashCode() {
        return DespesaRecorrente.class.hashCode();
    }

    // Devolve um texto simples com os dados principais da despesa.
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
