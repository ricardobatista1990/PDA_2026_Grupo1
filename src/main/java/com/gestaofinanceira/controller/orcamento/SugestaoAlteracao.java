package com.gestaofinanceira.controller.orcamento;

import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.rubrica.Rubrica;

import java.math.BigDecimal;

/**
 * Uma sugestão de um membro para o valor anual de uma rubrica (UC10).
 *
 * <p>Não é guardada na base de dados (o SQL não tem tabela para isso, e o relatório
 * diz que as sugestões "não ficam guardadas"): é enviada ao Gestor por notificação e
 * o Gestor decide se a integra, editando o orçamento (UC15).</p>
 *
 * @param membro         quem sugere
 * @param rubrica        a rubrica do orçamento
 * @param valorAtual     valor anual que está no orçamento
 * @param valorSugerido  valor anual que o membro propõe
 *
 * @author Ricardo Batista
 */
public record SugestaoAlteracao(Membro membro, Rubrica rubrica, BigDecimal valorAtual, BigDecimal valorSugerido) {

    /** Diferença: positiva se o membro quer mais, negativa se quer menos. */
    public BigDecimal diferenca() {
        return valorSugerido.subtract(valorAtual);
    }

    /** Texto para a notificação enviada ao Gestor. */
    public String mensagem() {
        return rubrica.getNome() + ": " + valorAtual.toPlainString() + " € → "
                + valorSugerido.toPlainString() + " € por ano";
    }
}
