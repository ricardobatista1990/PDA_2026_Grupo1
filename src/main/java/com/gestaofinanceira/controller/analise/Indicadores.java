package com.gestaofinanceira.controller.analise;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/**
 * Os indicadores do dashboard para um período (UC33, Tabela 11 do relatório).
 * Os totais são guardados; os indicadores calculam-se a partir deles.
 *
 * @param inicio              primeiro mês do período
 * @param fim                 último mês do período (igual ao início se for só um mês)
 * @param ganhos              rendimentos reais
 * @param gastos              gastos reais
 * @param ganhosOrcamentados  rendimentos orçamentados no período
 * @param gastosOrcamentados  gastos orçamentados no período
 * @param gastosSuperfluos    gastos reais marcados como não necessários
 * @param rubricas            orçamentado vs real de cada rubrica
 *
 * @author Ricardo Batista
 */
public record Indicadores(YearMonth inicio, YearMonth fim,
                          BigDecimal ganhos, BigDecimal gastos,
                          BigDecimal ganhosOrcamentados, BigDecimal gastosOrcamentados,
                          BigDecimal gastosSuperfluos, List<IndicadorRubrica> rubricas) {

    public Indicadores {
        rubricas = List.copyOf(rubricas);
    }

    /** Saldo do período (margem livre) = Ganhos − Gastos. */
    public BigDecimal saldo() {
        return ganhos.subtract(gastos);
    }

    /** Saldo previsto no orçamento = ganhos orçamentados − gastos orçamentados. */
    public BigDecimal saldoOrcamentado() {
        return ganhosOrcamentados.subtract(gastosOrcamentados);
    }

    /** Taxa de poupança = Saldo ÷ Ganhos × 100. {@code null} se não houve ganhos. Pode ser negativa. */
    public BigDecimal taxaPoupanca() {
        return Percentagem.de(saldo(), ganhos);
    }

    /** Desvio de despesa = Orçamento − Real (positivo = poupança, negativo = excesso). */
    public BigDecimal desvioGastos() {
        return gastosOrcamentados.subtract(gastos);
    }

    /** Desvio de ganho = Real − Orçamento (negativo = ganhou menos do que previa). */
    public BigDecimal desvioGanhos() {
        return ganhos.subtract(ganhosOrcamentados);
    }

    /** Desvio orçamental = saldo previsto − saldo real. Positivo indica um resultado abaixo do plano. */
    public BigDecimal desvioTotal() {
        return saldoOrcamentado().subtract(saldo());
    }

    /** Taxa de execução dos gastos = Real ÷ Orçamento × 100. {@code null} se não há orçamento. */
    public BigDecimal taxaExecucaoGastos() {
        return Percentagem.de(gastos, gastosOrcamentados);
    }

    /** Taxa de execução dos ganhos = Real ÷ Orçamento × 100. {@code null} se não há orçamento. */
    public BigDecimal taxaExecucaoGanhos() {
        return Percentagem.de(ganhos, ganhosOrcamentados);
    }

    /** Peso dos supérfluos = Gastos supérfluos ÷ Gastos totais × 100. {@code null} se não houve gastos. */
    public BigDecimal pesoSuperfluos() {
        return Percentagem.de(gastosSuperfluos, gastos);
    }
}
