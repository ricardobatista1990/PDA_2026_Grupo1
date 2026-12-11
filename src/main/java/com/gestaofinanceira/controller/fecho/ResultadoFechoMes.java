package com.gestaofinanceira.controller.fecho;

import com.gestaofinanceira.controller.analise.Indicadores;
import com.gestaofinanceira.model.fechomensal.FechoMensal;
import com.gestaofinanceira.model.movimentos.Movimento;

import java.util.List;

/**
 * O que o fecho do mês (UC34) devolve. O DAO grava o {@code fecho} e os movimentos
 * alterados todos juntos (tudo ou nada).
 *
 * @param fecho                  o fecho do mês (novo, ou o mesmo registo voltado a fechar)
 * @param novo                   {@code true} se o fecho é novo (INSERT); {@code false} se é um mês
 *                               reaberto que voltou a ser fechado (UPDATE)
 * @param movimentosAssociados   movimentos do mês que ficaram ligados a este fecho
 * @param recorrentesVisiveis    despesas recorrentes que passaram a visíveis (AUTO-04, RF-REC-03)
 * @param excessosPorJustificar  só para lembrar: não obriga a justificar (RF-DES-04, RN-06)
 * @param relatorio              relatório do mês: rendimentos, despesas, taxa e valor de poupança (RF-POU-04)
 *
 * @author Ricardo Batista
 */
public record ResultadoFechoMes(FechoMensal fecho, boolean novo,
                                List<Movimento> movimentosAssociados,
                                List<Movimento> recorrentesVisiveis,
                                List<Movimento> excessosPorJustificar,
                                Indicadores relatorio) {

    public ResultadoFechoMes {
        movimentosAssociados = List.copyOf(movimentosAssociados);
        recorrentesVisiveis = List.copyOf(recorrentesVisiveis);
        excessosPorJustificar = List.copyOf(excessosPorJustificar);
    }
}
