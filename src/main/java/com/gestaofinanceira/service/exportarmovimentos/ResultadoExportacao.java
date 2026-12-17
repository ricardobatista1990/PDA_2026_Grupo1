package com.gestaofinanceira.service.exportarmovimentos;

import com.gestaofinanceira.model.movimentos.Movimento;

import java.math.BigDecimal;
import java.util.List;

/**
 * O que a exportação produziu: o texto do CSV e os números para o utilizador (e o Ricardo)
 * confirmarem o conteúdo financeiro antes de gravar.
 * <p>
 * Os totais usam {@link BigDecimal} e vêm dos mesmos movimentos que estão no ficheiro.
 */
public final class ResultadoExportacao {

    private final String conteudo;
    private final List<Movimento> movimentos;
    private final BigDecimal totalGastos;
    private final BigDecimal totalRendimentos;

    ResultadoExportacao(String conteudo, List<Movimento> movimentos, BigDecimal totalGastos, BigDecimal totalRendimentos) {
        this.conteudo = conteudo;
        this.movimentos = List.copyOf(movimentos);
        this.totalGastos = totalGastos;
        this.totalRendimentos = totalRendimentos;
    }

    /** Texto completo do CSV (começa pela marca UTF-8). */
    public String getConteudo() {
        return conteudo;
    }

    /** Permite apresentar as mesmas linhas sem repetir a consulta ao MySQL. */
    public List<Movimento> getMovimentos() {
        return movimentos;
    }

    /** Número de movimentos exportados (linhas sem contar o cabeçalho). */
    public int getQuantidade() {
        return movimentos.size();
    }

    public boolean isVazio() {
        return movimentos.isEmpty();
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
