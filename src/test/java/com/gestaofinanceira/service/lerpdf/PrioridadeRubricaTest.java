package com.gestaofinanceira.service.lerpdf;

import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrioridadeRubricaTest {
    private final TipoRubrica gasto = new TipoRubrica(1L, TipoRubrica.GASTO, "Gasto");
    private final Rubrica agua = new Rubrica(1L, "Água", gasto, true, "Casa");
    private final Rubrica gas = new Rubrica(2L, "Gás", gasto, true, "Casa");
    private final Rubrica luz = new Rubrica(3L, "Eletricidade", gasto, true, "Casa");

    @Test
    void historicoVenceAtividadeEAtividadeVenceTextoMesmoSeATabelaEstiverInvertida() {
        List<Rubrica> lista = List.of(luz, gas, agua);
        ClassificacaoFatura comHistorico = ClassificacaoFatura.escolher(lista, "Casa", agua, gas, "Eletricidade")
                .orElseThrow();
        ClassificacaoFatura semHistorico = ClassificacaoFatura.escolher(lista, "Casa", null, gas, "Eletricidade")
                .orElseThrow();

        assertSame(agua, comHistorico.rubrica());
        assertSame(gas, semHistorico.rubrica());
    }

    @Test
    void ignoraReceitasEGastosInativosMesmoQuandoHaHistorico() {
        TipoRubrica rendimento = new TipoRubrica(2L, TipoRubrica.RENDIMENTO, "Rendimento");
        Rubrica renda = new Rubrica(4L, "Renda recebida", rendimento, true, "Casa");
        Rubrica antiga = new Rubrica(5L, "Água", gasto, false, "Casa");
        assertTrue(ClassificacaoFatura.escolher(List.of(antiga, renda), "Casa", renda, antiga, "Água").isEmpty());
    }

    @Test
    void naoEscolheAoAcasoQuandoHaDuasAlternativas() {
        assertTrue(ClassificacaoFatura.escolher(List.of(gas, agua), "Casa", null, null, null).isEmpty());
    }

    @Test
    void correspondenciasDoCaeMantemOrdemESaoDeLeitura() {
        CategoriasCae.Sugestao sugestao = new CategoriasCae.Sugestao("casa");
        Rubrica livros = new Rubrica(6L, "Livros", gasto, true, "Educação");
        List<Rubrica> opcoes = sugestao.correspondencias(List.of(gas, livros, agua));
        assertEquals(List.of(gas, agua), opcoes);
        assertThrows(UnsupportedOperationException.class, () -> opcoes.add(luz));
    }
}
