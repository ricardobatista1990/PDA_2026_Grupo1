package com.gestaofinanceira.service.exportarMovimentos;

import java.math.BigDecimal;

/**
 * O que a exportação produziu: o texto do CSV e os números para o utilizador (e o Ricardo)
 * confirmarem o conteúdo financeiro antes de gravar.
 * <p>
 * Os totais usam {@link BigDecimal} e vêm dos mesmos movimentos que estão no ficheiro.
 */
public final class ResultadoExportacao {

    private final String conteudo;
    private final int quantidade;
    private final BigDecimal totalGastos;
    private final BigDecimal totalRendimentos;

    ResultadoExportacao(String conteudo, int quantidade, BigDecimal totalGastos, BigDecimal totalRendimentos) {
        this.conteudo = conteudo;
        this.quantidade = quantidade;
        this.totalGastos = totalGastos;
        this.totalRendimentos = totalRendimentos;
    }

    /** Texto completo do CSV (começa pela marca UTF-8). */
    public String getConteudo() {
        return conteudo;
    }

    /** Número de movimentos exportados (linhas sem contar o cabeçalho). */
    public int getQuantidade() {
        return quantidade;
    }

    public boolean isVazio() {
        return quantidade == 0;
    }

    public BigDecimal getTotalGastos() {
        return totalGastos;
    }

    public BigDecimal getTotalRendimentos() {
        return totalRendimentos;
    }

    /** Rendimentos − gastos (pode ser negativo). */
    public BigDecimal getSaldo() {
        return totalRendimentos.subtract(totalGastos);
    }
}
