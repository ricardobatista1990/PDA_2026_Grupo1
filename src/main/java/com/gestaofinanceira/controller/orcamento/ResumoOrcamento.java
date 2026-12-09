package com.gestaofinanceira.controller.orcamento;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Totais previstos de um orçamento anual (PK2, cartão D08).
 *
 * <p>É calculado a partir das linhas e não é guardado na base de dados.
 * Os valores são ANUAIS; para ver por mês divide-se por 12 só na apresentação.
 *
 * @param totalRendimentos soma das linhas de rubricas de Rendimento
 * @param totalGastos      soma das linhas de rubricas de Gasto
 * @author Ricardo Batista
 */
public record ResumoOrcamento(BigDecimal totalRendimentos, BigDecimal totalGastos) {

    public ResumoOrcamento {
        Objects.requireNonNull(totalRendimentos, "O total de rendimentos é obrigatório.");
        Objects.requireNonNull(totalGastos, "O total de gastos é obrigatório.");
    }

    /** Rendimentos − gastos. Negativo quer dizer que se prevê gastar mais do que se ganha. */
    public BigDecimal saldoPrevisto() {
        return totalRendimentos.subtract(totalGastos);
    }

    /** RF-ORC-07: os gastos previstos são maiores do que os rendimentos. */
    public boolean isDeficitario() {
        return saldoPrevisto().signum() < 0;
    }
}
