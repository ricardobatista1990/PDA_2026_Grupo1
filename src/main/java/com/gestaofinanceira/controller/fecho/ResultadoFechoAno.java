package com.gestaofinanceira.controller.fecho;

import com.gestaofinanceira.controller.analise.Indicadores;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;

import java.util.List;

/**
 * O que o fecho do ano (UC35) devolve.
 *
 * @param orcamentoFechado    o orçamento do ano, agora com {@code dataFecho} (RN-10)
 * @param visaoAnual          ganhos, gastos, desvios, supérfluos e poupança do ano (AUTO-10)
 * @param anoAnterior         os mesmos indicadores do ano anterior, para comparar
 * @param propostaSeguinte    orçamento proposto para o ano seguinte (não gravado), ou
 *                            {@code null} se esse ano já tem orçamento (RF-ORC-04)
 * @param linhasPropostas     linhas da proposta (vazia se não há proposta)
 *
 * @author Ricardo Batista
 */
public record ResultadoFechoAno(OrcamentoAnual orcamentoFechado, Indicadores visaoAnual, Indicadores anoAnterior,
                                OrcamentoAnual propostaSeguinte, List<LinhaOrcamento> linhasPropostas) {

    public ResultadoFechoAno {
        linhasPropostas = List.copyOf(linhasPropostas);
    }

    /** {@code true} se foi criada uma proposta para o ano seguinte. */
    public boolean temProposta() {
        return propostaSeguinte != null;
    }
}
