package com.gestaofinanceira.controller.alertas;

/**
 * Cores do semáforo de uma rubrica (RN-05, Tabela 13 do relatório).
 * Não é guardado na base de dados: calcula-se sempre que é preciso.
 *
 * @author Ricardo Batista
 */
public enum CorSemaforo {
    /** Gasto até ao limiar de aviso (por omissão, até 80%). */
    VERDE,
    /** Acima do limiar de aviso e até ao limiar de excesso (80% a 100%). */
    LARANJA,
    /** Acima do limiar de excesso (mais de 100%). */
    VERMELHO;

    /** {@code true} se esta cor é "pior" do que a outra (VERDE &lt; LARANJA &lt; VERMELHO). */
    public boolean piorQue(CorSemaforo outra) {
        return this.ordinal() > outra.ordinal();
    }
}
