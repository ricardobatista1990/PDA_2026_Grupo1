package com.gestaofinanceira.controller.orcamento;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.convite.EstadoConvite;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.notificarorcamento.NotificacaoOrcamentoService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PropostaOrcamentoServiceTest {
    private final PropostaOrcamentoService propostas = new PropostaOrcamentoService();
    private final Agregado casa = new Agregado(1L, "Casa", LocalDateTime.now(), true);
    private final OrcamentoAnual plano = new OrcamentoAnual(casa, 2026);
    private final EstadoParticipacao ativa = new EstadoParticipacao("Ativa", "Participação ativa");

    @Test
    void copiaDoAnoAnteriorExigeUmaCategoriaAtivaQueFalteNoDestino() {
        OrcamentoAnual anterior = new OrcamentoAnual(casa, 2025);
        TipoRubrica tipo = new TipoRubrica(1L, TipoRubrica.GASTO, "Gastos");
        Rubrica agua = new Rubrica(1L, "Água", tipo, true);
        Rubrica luz = new Rubrica(2L, "Luz", tipo, false);
        var desativada = new LinhaOrcamento(1L, anterior, luz, BigDecimal.TEN, null);
        var ativa = new LinhaOrcamento(anterior, agua, BigDecimal.ZERO);
        var existente = new LinhaOrcamento(plano, new Rubrica(1L, "Água", tipo, true), BigDecimal.ONE);

        assertThrows(IllegalArgumentException.class, () -> propostas.gerarPeloAnoAnterior(plano, List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () ->
                propostas.gerarPeloAnoAnterior(plano, List.of(), List.of(desativada)));
        assertThrows(IllegalArgumentException.class, () ->
                propostas.gerarPeloAnoAnterior(plano, List.of(existente), List.of(desativada, ativa)));
        var novas = propostas.gerarPeloAnoAnterior(plano, List.of(), List.of(desativada, ativa));
        assertEquals(List.of(agua), novas.stream().map(LinhaOrcamento::getRubrica).toList());
        assertEquals(new BigDecimal("0.00"), novas.get(0).getValorPrevisto());
    }

    private Membro criarPendente(String tipo, String papel) {
        Utilizador pessoa = new Utilizador();
        pessoa.setTipoUtilizador(new TipoUtilizador(1L, tipo, tipo, true));
        pessoa.setEmail("pessoa@example.invalid");
        return new Membro(pessoa, casa, new PapelAgregado(1L, papel, papel),
                new EstadoParticipacao("Pendente", "A aguardar"));
    }

    @Test
    void adultoPrecisaDoConviteAceiteAntesDeReceberEResponder() {
        plano.confirmar();
        Membro adulto = criarPendente(TipoUtilizador.DESIGNACAO_ADULTO, PapelAgregado.MEMBRO);
        assertThrows(IllegalStateException.class, () -> propostas.aceitarProposta(adulto, plano, ativa));
        Convite convite = new Convite(casa.getId(), adulto.getUtilizador().getTipoUtilizador(),
                new EstadoConvite(1L, EstadoConvite.PENDENTE, "Pendente", true), adulto.getUtilizador().getEmail());
        adulto.setConvite(convite);
        assertTrue(NotificacaoOrcamentoService.destinatarios(plano, List.of(adulto)).isEmpty());
        assertThrows(IllegalStateException.class, () -> propostas.aceitarProposta(adulto, plano, ativa));
        convite.mudarEstado(new EstadoConvite(2L, EstadoConvite.ACEITE, "Aceite", true), convite.getDataEnvio().plusMinutes(1));
        assertEquals(List.of(adulto), NotificacaoOrcamentoService.destinatarios(plano, List.of(adulto)));
        propostas.aceitarProposta(adulto, plano, ativa);
        assertTrue(adulto.isAtivo());
        assertEquals(List.of(adulto), NotificacaoOrcamentoService.destinatarios(plano, List.of(adulto)));
    }

    @Test
    void perfilOuPapelDeCriancaImpedemARespostaMesmoEmMemoria() {
        plano.confirmar();
        for (Membro membro : List.of(
                criarPendente(TipoUtilizador.DESIGNACAO_CRIANCA, PapelAgregado.MEMBRO),
                criarPendente(TipoUtilizador.DESIGNACAO_ADULTO, PapelAgregado.CRIANCA))) {
            assertThrows(SecurityException.class, () -> propostas.aceitarProposta(membro, plano, ativa));
            assertThrows(SecurityException.class, () -> propostas.recusarProposta(membro, plano,
                    new EstadoParticipacao("Rejeitada", "Rejeitada")));
            assertEquals("Pendente", membro.getEstadoParticipacao().getDesignacao());
        }
    }
}
