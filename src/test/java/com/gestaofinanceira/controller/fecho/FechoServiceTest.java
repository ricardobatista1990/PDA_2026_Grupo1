package com.gestaofinanceira.controller.fecho;

import com.gestaofinanceira.controller.movimentos.DespesaRecorrenteService;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.fechomensal.FechoMensal;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.DespesaRecorrente;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.movimentos.Periodicidade;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FechoServiceTest {
    private final Agregado casa = new Agregado("Casa");
    private final DespesaRecorrenteService recorrencias = new DespesaRecorrenteService(true);
    private final FechoService servico = new FechoService(recorrencias);

    @Test
    void reabrirEVoltarAFecharIncluiODiaBissextoSemAfetarOutroMes() {
        Utilizador autor = new Utilizador();
        autor.setTipoUtilizador(new TipoUtilizador(1L, TipoUtilizador.DESIGNACAO_ADULTO, "Adulto", true));
        Membro gestor = new Membro(autor, casa, new PapelAgregado(1L, PapelAgregado.GESTOR, "Gestor"),
                new EstadoParticipacao(1L, EstadoParticipacao.DESIGNACAO_ATIVA, "Ativa"));
        ConfiguracaoAlertas alertas = new ConfiguracaoAlertas(gestor);
        Rubrica rubrica = new Rubrica("Internet", new TipoRubrica(1L, TipoRubrica.GASTO, "Gasto"));
        LocalDate inicio = LocalDate.of(2024, 1, 31);
        Movimento modelo = new Movimento(autor, casa, rubrica, BigDecimal.TEN, inicio, "Mensalidade", true);
        DespesaRecorrente serie = new DespesaRecorrente(new Periodicidade("Mensal", "Mensal", 30L),
                inicio, inicio.plusMonths(2));
        List<Movimento> movimentos = recorrencias.gerarMovimentos(modelo, serie, inicio, List.of());
        YearMonth fevereiro = YearMonth.of(2024, 2);
        LocalDateTime dia29 = LocalDateTime.of(2024, 2, 29, 23, 59);
        assertThrows(IllegalStateException.class, () -> servico.fecharMes(casa, fevereiro, dia29,
                List.of(), List.of(), movimentos, List.of(), alertas, List.of()));
        assertNull(movimentos.get(1).getFechoMensal());
        assertFalse(movimentos.get(1).isVisivel());

        FechoMensal antigo = new FechoMensal(casa, 2024, 2, dia29.minusDays(1));
        movimentos.get(1).setFechoMensal(antigo);
        assertTrue(servico.tornarVisiveisNoArranque(casa, dia29.toLocalDate(), movimentos).isEmpty());
        LocalDateTime abril = LocalDateTime.of(2024, 4, 1, 0, 0);
        servico.reabrirMes(casa, fevereiro, abril, List.of(antigo), List.of());
        ResultadoFechoMes resultado = servico.fecharMes(casa, fevereiro, abril, List.of(antigo),
                List.of(), movimentos, List.of(), alertas, List.of());
        assertSame(antigo, resultado.fecho());
        assertEquals(List.of(movimentos.get(1)), resultado.recorrentesVisiveis());
        assertEquals(0, BigDecimal.TEN.compareTo(resultado.relatorio().gastos()));
        assertFalse(movimentos.get(2).isVisivel());
        assertNull(movimentos.get(2).getFechoMensal());
    }

    @Test
    void mesmoComDezembroFechadoAntecipadamenteOAnoSoFechaEmJaneiro() {
        OrcamentoAnual plano = new OrcamentoAnual(casa, 2026);
        plano.confirmar(LocalDateTime.of(2026, 1, 1, 0, 0));
        LocalDateTime janeiro = LocalDateTime.of(2027, 1, 1, 0, 0);
        List<FechoMensal> fechos = new ArrayList<>();
        for (int mes = 1; mes <= 12; mes++) {
            fechos.add(new FechoMensal(casa, 2026, mes, janeiro.minusDays(1)));
        }
        assertThrows(IllegalStateException.class, () -> servico.fecharAno(plano, janeiro.minusNanos(1),
                List.of(), List.of(), List.of(plano), fechos, List.of()));
        assertFalse(plano.isFechado());
        servico.fecharAno(plano, janeiro, List.of(), List.of(), List.of(plano), fechos, List.of());
        assertEquals(janeiro, plano.getDataFecho());
    }
}
