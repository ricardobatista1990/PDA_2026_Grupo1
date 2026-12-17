package com.gestaofinanceira.service.exportarexecucao;

import com.gestaofinanceira.controller.analise.Indicadores;
import java.util.List;

/**
 * O que a exportação produziu: o texto do CSV e os indicadores do ano inteiro (D20),
 * para o ecrã mostrar os totais antes de gravar e o Ricardo conferir.
 */
public final class ResultadoExecucao {

    private final String conteudo;
    private final int ano;
    private final int linhas;
    private final boolean detalheMensal;
    private final Indicadores totaisDoAno;
    private final List<Indicadores> meses;

    public List<Indicadores> getMeses() {
        return meses;
    }

    ResultadoExecucao(String conteudo, int ano, int linhas, boolean detalheMensal, Indicadores totaisDoAno, List<Indicadores> meses) {
        this.meses = List.copyOf(meses);
        this.conteudo = conteudo;
        this.ano = ano;
        this.linhas = linhas;
        this.detalheMensal = detalheMensal;
        this.totaisDoAno = totaisDoAno;
    }

    /** Texto completo do CSV (começa pela marca UTF-8). */
    public String getConteudo() {
        return conteudo;
    }

    public int getAno() {
        return ano;
    }

    /** Número de linhas de dados (sem contar o cabeçalho). */
    public int getLinhas() {
        return linhas;
    }

    public boolean isDetalheMensal() {
        return detalheMensal;
    }

    /**
     * Totais do ano (orçamentado, real, desvios, saldo, taxas), calculados pelo D20.
     * São os mesmos números do dashboard para esse ano.
     */
    public Indicadores getTotaisDoAno() {
        return totaisDoAno;
    }
}
