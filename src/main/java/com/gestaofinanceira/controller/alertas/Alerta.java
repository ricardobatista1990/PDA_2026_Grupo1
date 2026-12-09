package com.gestaofinanceira.controller.alertas;

import com.gestaofinanceira.model.rubrica.Rubrica;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Alerta mostrado ao gravar um movimento (UC20). O relatório diz que o alerta
 * <b>não fica guardado</b>, por isso é um record simples e não uma tabela.
 *
 * @param tipo          AVISO (laranja), EXCESSO (vermelho) ou SEM_ORCAMENTO
 * @param rubrica       rubrica do movimento
 * @param mes           mês do movimento (ótica económica, RN-03)
 * @param orcamentado   valor orçamentado da rubrica nesse mês (0 se não houver orçamento)
 * @param gasto         total gasto na rubrica nesse mês, já com o movimento novo
 * @param taxaExecucao  gasto ÷ orçamentado × 100 (null se não houver orçamento)
 * @param cor           cor do semáforo depois do movimento (null se não houver orçamento)
 *
 * @author Ricardo Batista
 */
public record Alerta(Tipo tipo, Rubrica rubrica, YearMonth mes, BigDecimal orcamentado,
                     BigDecimal gasto, BigDecimal taxaExecucao, CorSemaforo cor) {

    /** Tipos de alerta do UC20. */
    public enum Tipo {
        /** Passou o limiar de aviso (laranja). */
        AVISO,
        /** Passou o limiar de excesso (vermelho): convida a justificar (UC22). */
        EXCESSO,
        /** Despesa numa rubrica sem orçamento nesse mês (RF-VAL-06). */
        SEM_ORCAMENTO
    }

    /** Quanto ainda pode gastar (negativo = quanto já ultrapassou). */
    public BigDecimal valorDisponivel() {
        return orcamentado.subtract(gasto);
    }

    /** Só o excesso convida a justificar (UC22). A justificação nunca é obrigatória (RN-06). */
    public boolean isConviteAJustificar() {
        return tipo == Tipo.EXCESSO;
    }

    /** Texto para mostrar ao utilizador. */
    public String mensagem() {
        String quando = String.format("%02d/%d", mes.getMonthValue(), mes.getYear());
        String nome = rubrica.getNome();
        return switch (tipo) {
            case AVISO -> String.format("%s: já gastou %s%% do orçamento de %s. Ainda tem %s € disponíveis.",
                    nome, taxaExecucao.toPlainString(), quando, valorDisponivel().toPlainString());
            case EXCESSO -> String.format("%s: ultrapassou o orçamento de %s em %s € (%s%%). Quer justificar?",
                    nome, quando, valorDisponivel().negate().toPlainString(), taxaExecucao.toPlainString());
            case SEM_ORCAMENTO -> String.format("%s não tem orçamento em %s.", nome, quando);
        };
    }
}
