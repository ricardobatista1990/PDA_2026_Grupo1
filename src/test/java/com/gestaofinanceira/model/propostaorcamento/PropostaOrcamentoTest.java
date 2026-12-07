package com.gestaofinanceira.model.propostaorcamento;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PropostaOrcamentoTest {
    private final OrcamentoAnual orcamento = new OrcamentoAnual(new Agregado("Casa"), 2027);
    private final TipoRubrica gasto = new TipoRubrica(1, "Gasto", "Gastos");
    private final PropostaOrcamento proposta = new PropostaOrcamento();

    private List<LinhaOrcamento> distribuir(String salario, Map<Rubrica, BigDecimal> percentagens) {
        Rubrica rendimento = new Rubrica("Salário", new TipoRubrica(2, "Rendimento", "Rendimentos"));
        LinhaOrcamento linha = new LinhaOrcamento(orcamento, rendimento, new BigDecimal(salario));
        return proposta.gerarPropostaPorRubrica(orcamento, List.of(linha), new BigDecimal("100"), percentagens);
    }

    private Map<Rubrica, BigDecimal> duasRubricas(String percentagem) {
        Map<Rubrica, BigDecimal> mapa = new LinkedHashMap<>();
        mapa.put(new Rubrica(1L, "Casa", gasto), new BigDecimal(percentagem));
        mapa.put(new Rubrica(2L, "Comida", gasto), new BigDecimal(percentagem));
        return mapa;
    }

    @Test
    void distribuiTodoORendimentoSemCriarCentimos() {
        List<LinhaOrcamento> linhas = distribuir("1000.01", duasRubricas("50"));
        assertEquals(new BigDecimal("500.01"), linhas.get(0).getValorPrevisto());
        assertEquals(new BigDecimal("500.00"), linhas.get(1).getValorPrevisto());
    }

    @Test
    void conservaOCentimoMesmoQuandoCadaParcelaArredondariaParaZero() {
        List<LinhaOrcamento> linhas = distribuir("0.02", duasRubricas("20"));
        assertEquals(new BigDecimal("0.00"), linhas.get(0).getValorPrevisto());
        assertEquals(new BigDecimal("0.01"), linhas.get(1).getValorPrevisto());
    }

    @Test
    void rejeitaDuasCopiasDaMesmaRubrica() {
        Map<Rubrica, BigDecimal> mapa = duasRubricas("20");
        mapa.put(new Rubrica(1L, "Casa", gasto), new BigDecimal("10"));
        assertThrows(IllegalArgumentException.class, () -> distribuir("100", mapa));
    }
}
