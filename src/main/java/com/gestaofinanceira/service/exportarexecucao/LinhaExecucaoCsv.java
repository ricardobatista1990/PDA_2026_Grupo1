package com.gestaofinanceira.service.exportarexecucao;

import com.gestaofinanceira.controller.analise.IndicadorRubrica;

import java.time.YearMonth;

/**
 * As colunas do ficheiro e como se preenche uma linha a partir de um indicador do D20.
 * <p>
 * Os números (orçamento, real, desvio e execução) vêm <b>tal e qual</b> do {@code IndicadorRubrica}
 * do D20: aqui só se escrevem, não se recalculam. É isso que garante que o Excel bate certo
 * com o dashboard.
 */
final class LinhaExecucaoCsv {

    static final String FAVORAVEL = "Favorável";
    static final String DESFAVORAVEL = "Desfavorável";
    static final String NO_ORCAMENTO = "No orçamento";

    private LinhaExecucaoCsv() {
    }

    static String cabecalho() {
        return CelulaExecucaoCsv.linha("Período", "Tipo", "Categoria", "Orçamentado", "Real", "Desvio",
                "Execução (%)", "Situação");
    }

    /**
     * @param periodo texto da 1.ª coluna: o ano ("2026") ou o mês ("03/2026")
     */
    static String de(String periodo, IndicadorRubrica indicador) {
        return CelulaExecucaoCsv.linha(
                periodo,
                indicador.rendimento() ? "Rendimento" : "Gasto",
                CelulaExecucaoCsv.texto(indicador.rubrica() == null ? null : indicador.rubrica().getNome()),
                CelulaExecucaoCsv.dinheiro(indicador.orcamentado()),
                CelulaExecucaoCsv.dinheiro(indicador.real()),
                CelulaExecucaoCsv.dinheiro(indicador.desvio()),
                CelulaExecucaoCsv.percentagem(indicador.taxaExecucao()),
                situacao(indicador));
    }

    static String ano(int ano) {
        return String.valueOf(ano);
    }

    static String mes(YearMonth mes) {
        return CelulaExecucaoCsv.mes(mes);
    }

    /**
     * Lê o sinal do desvio do D20 (que já está "virado" para ser bom quando é positivo):
     * gasto → orçamento − real; rendimento → real − orçamento.
     */
    static String situacao(IndicadorRubrica indicador) {
        int sinal = indicador.desvio().signum();
        if (sinal > 0) {
            return FAVORAVEL;
        }
        if (sinal < 0) {
            return DESFAVORAVEL;
        }
        return NO_ORCAMENTO;
    }
}
