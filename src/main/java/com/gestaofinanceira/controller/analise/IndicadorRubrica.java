package com.gestaofinanceira.controller.analise;

import com.gestaofinanceira.model.rubrica.Rubrica;

import java.math.BigDecimal;

/**
 * Orçamentado vs real de uma rubrica num período (RF-DES-01). Não é guardado na base
 * de dados: calcula-se sempre que o dashboard abre.
 *
 * @param rubrica      a rubrica
 * @param rendimento   {@code true} se é uma rubrica de rendimento (muda o sinal do desvio)
 * @param orcamentado  soma dos meses do período (0 se não tem orçamento)
 * @param real         soma dos movimentos ativos e visíveis do período
 *
 * @author Ricardo Batista
 */
public record IndicadorRubrica(Rubrica rubrica, boolean rendimento, BigDecimal orcamentado, BigDecimal real) {

    /**
     * Desvio (RN-04).
     * Gasto: orçamentado − real (positivo = poupou, negativo = gastou a mais).
     * Rendimento: real − orçamentado (negativo = ganhou menos do que previa).
     */
    public BigDecimal desvio() {
        return rendimento ? real.subtract(orcamentado) : orcamentado.subtract(real);
    }

    /** Taxa de execução = real ÷ orçamentado × 100. {@code null} se não há orçamento. */
    public BigDecimal taxaExecucao() {
        return Percentagem.de(real, orcamentado);
    }
}
