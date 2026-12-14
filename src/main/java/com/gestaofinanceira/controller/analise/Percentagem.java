package com.gestaofinanceira.controller.analise;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Conta das percentagens dos indicadores, num só sítio.
 *
 * <p><b>Denominador zero (cartão D20):</b> não se pode dividir por zero. Nesse caso o
 * indicador devolve {@code null}, que quer dizer "não se aplica" e o ecrã mostra "—".
 * Exemplo: sem ganhos no mês não há taxa de poupança. Não se usa 0%, porque 0% diria
 * que não poupou nada, o que não é verdade.</p>
 *
 * @author Ricardo Batista
 */
final class Percentagem {

    private static final BigDecimal CEM = new BigDecimal("100");

    private Percentagem() {
    }

    /** parte ÷ todo × 100, com 2 casas (HALF_UP). {@code null} se o todo é zero ou negativo. */
    static BigDecimal de(BigDecimal parte, BigDecimal todo) {
        if (parte == null || todo == null || todo.signum() <= 0) {
            return null;
        }
        return parte.multiply(CEM).divide(todo, 2, RoundingMode.HALF_UP);
    }
}
