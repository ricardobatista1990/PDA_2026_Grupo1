package com.gestaofinanceira.controller.orcamento;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RascunhoOrcamentoTest {
    private final OrcamentoAnual plano = new OrcamentoAnual(new Agregado("Casa"), 2026);
    private final TipoRubrica tipo = new TipoRubrica(1L, TipoRubrica.GASTO, "Gastos");
    private final Rubrica agua = new Rubrica(1L, "Água", tipo, true);
    private final Rubrica luz = new Rubrica(2L, "Luz", tipo, true);
    private final LinhaOrcamento inicial = new LinhaOrcamento(8L, plano, agua, new BigDecimal("125.00"), BigDecimal.TEN);
    private final RascunhoOrcamento edicao = new RascunhoOrcamento(plano, List.of(inicial));

    @Test
    void podeAnularAlteracoesSemEscreverNemPerderAIdentidadeDaLinha() {
        edicao.definir(agua, BigDecimal.ZERO);
        assertTrue(edicao.alterado());
        assertEquals(new BigDecimal("125.00"), inicial.getValorPrevisto());
        edicao.retirar(agua);
        edicao.definir(agua, new BigDecimal("125"));
        assertEquals(8L, edicao.linha(agua).getId());
        assertEquals(new BigDecimal("10.00"), edicao.linha(agua).getPercentagemRendimento());
        assertFalse(edicao.alterado());
        edicao.definir(luz, BigDecimal.TEN);
        assertTrue(edicao.alterado());
        edicao.retirar(luz);
        assertFalse(edicao.alterado());
    }

    @Test
    void importacaoSoCompletaAsCategoriasEmFalta() {
        edicao.definir(agua, new BigDecimal("136.70"));
        edicao.importar(List.of(new LinhaOrcamento(plano, agua, BigDecimal.ONE),
                new LinhaOrcamento(plano, luz, new BigDecimal("250"), new BigDecimal("9.25"))));
        assertEquals(new BigDecimal("136.70"), edicao.linha(agua).getValorPrevisto());
        assertEquals(new BigDecimal("9.25"), edicao.linha(luz).getPercentagemRendimento());
        assertEquals(1, edicao.originais().size());
        assertEquals(2, edicao.linhas().size());
    }

    @Test
    void valorInvalidoEConfirmacaoPreservamOConteudo() {
        assertThrows(IllegalArgumentException.class, () -> edicao.definir(agua, BigDecimal.ONE.negate()));
        assertFalse(edicao.alterado());
        plano.confirmar();
        assertThrows(IllegalStateException.class, () -> edicao.retirar(agua));
        assertThrows(IllegalStateException.class, () -> edicao.definir(luz, BigDecimal.TEN));
        assertFalse(edicao.alterado());
    }
}
