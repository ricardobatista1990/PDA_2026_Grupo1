package com.gestaofinanceira.service.exportarExecucao;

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
        return CelulaCsv.linha("Período", "Tipo", "Rubrica", "Orçamento", "Real", "Desvio",
                "Execução (%)", "Situação");
    }

    /**
     * @param periodo texto da 1.ª coluna: o ano ("2026") ou o mês ("03/2026")
     */
    static String de(String periodo, IndicadorRubrica indicador) {
        return CelulaCsv.linha(
                periodo,
                indicador.rendimento() ? "Rendimento" : "Gasto",
                CelulaCsv.texto(indicador.rubrica() == null ? null : indicador.rubrica().getNome()),
                CelulaCsv.dinheiro(indicador.orcamentado()),
                CelulaCsv.dinheiro(indicador.real()),
                CelulaCsv.dinheiro(indicador.desvio()),
                CelulaCsv.percentagem(indicador.taxaExecucao()),
                situacao(indicador));
    }

    static String ano(int ano) {
        return String.valueOf(ano);
    }

    static String mes(YearMonth mes) {
        return CelulaCsv.mes(mes);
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
