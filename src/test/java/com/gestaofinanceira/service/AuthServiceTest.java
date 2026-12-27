package com.gestaofinanceira.service;

import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceTest {

    private static final String PASSE = "Password123";

    private MutableClock relogio;
    private TipoUtilizador tipoAdulto;
    private PapelAgregado papelGestor;
    private EstadoParticipacao estadoAtivo;
    private AuthService servico;

    @BeforeEach
    void preparar() {
        relogio = new MutableClock(Instant.parse("2026-01-01T10:00:00Z"));
        tipoAdulto = new TipoUtilizador(1L, TipoUtilizador.DESIGNACAO_ADULTO, "Adulto", true);
        papelGestor = new PapelAgregado(1L, PapelAgregado.GESTOR, "Gestor");
        estadoAtivo = new EstadoParticipacao(1L, EstadoParticipacao.DESIGNACAO_ATIVA, "Ativa");
        servico = new AuthService(tipoAdulto, papelGestor, estadoAtivo, relogio);
    }

    private static void assertAdultoAtivo(Utilizador utilizador) {
        assertEquals(TipoUtilizador.DESIGNACAO_ADULTO, utilizador.getTipoUtilizador().getDesignacao());
        assertEquals("Adulto", utilizador.getTipoUtilizador().getDescricao());
        assertTrue(utilizador.getTipoUtilizador().isAtivo());
    }

    // ---------- 1. Mutação das referências originais ----------

    @Test
    void mutarTipoAdultoOriginalNaoAfetaContasNemLogin() {
        AuthService.ResultadoRegisto antes = servico.registarConta("Ana Silva", "ana@x.pt", PASSE);

        tipoAdulto.setDesignacao("Administrador");
        tipoAdulto.setDescricao("Alterada");
        tipoAdulto.desativar();

        AuthService.ResultadoRegisto depois = servico.registarConta("Rui Costa", "rui@x.pt", PASSE);

        for (Utilizador utilizador : new Utilizador[] {
                antes.getUtilizador(), depois.getUtilizador(),
                servico.procurarPorEmail("ana@x.pt").orElseThrow(),
                servico.procurarPorEmail("rui@x.pt").orElseThrow()}) {
            assertAdultoAtivo(utilizador);
            assertNotEquals(TipoUtilizador.DESIGNACAO_ADMINISTRADOR, utilizador.getTipoUtilizador().getDesignacao());
        }
        servico.listarUtilizadores().forEach(AuthServiceTest::assertAdultoAtivo);

        Sessao sessao = servico.iniciarSessao("ana@x.pt", PASSE);
        assertAdultoAtivo(sessao.getUtilizador());
        assertEquals(TipoUtilizador.DESIGNACAO_ADULTO,
                sessao.getUtilizador().getTipoUtilizador().getDesignacao());
        servico.terminarSessao();
        assertAdultoAtivo(servico.iniciarSessao("rui@x.pt", PASSE).getUtilizador());
    }

    @Test
    void mutarPapelEEstadoOriginaisNaoAfetaCatalogoInterno() {
        // PapelAgregado já é imutável após atribuição do id; só o estado é mutável.
        estadoAtivo.setDesignacao("Removido");
        estadoAtivo.setDescricao("Outro");

        // Se o catálogo interno partilhasse as referências, validarCatalogo falharia.
        AuthService.ResultadoRegisto resultadoRegisto = servico.registarConta("Ana Silva", "ana@x.pt", PASSE);
        assertAdultoAtivo(resultadoRegisto.getUtilizador());
        assertSame(resultadoRegisto.getUtilizador(), resultadoRegisto.getMembro().getUtilizador());
    }

    // ---------- 2. Fluxo autorizado do catálogo ----------

    @Test
    void desativarCatalogoPorFluxoAutorizadoInvalidaSessaoEBloqueiaAcessos() {
        AuthService.ResultadoRegisto resultadoRegisto = servico.registarConta("Ana Silva", "ana@x.pt", PASSE);
        servico.iniciarSessao("ana@x.pt", PASSE);
        assertTrue(servico.temSessaoAtiva());

        TipoUtilizador novo = new TipoUtilizador(1L, TipoUtilizador.DESIGNACAO_ADULTO, "Adulto", false);
        servico.atualizarCatalogoTipoAdulto(novo);

        assertFalse(resultadoRegisto.getUtilizador().getTipoUtilizador().isAtivo());
        assertFalse(servico.temSessaoAtiva());
        assertThrows(IllegalStateException.class, () -> servico.iniciarSessao("ana@x.pt", PASSE));
        assertThrows(IllegalStateException.class, () -> servico.registarConta("Rui Costa", "rui@x.pt", PASSE));
        assertThrows(SecurityException.class, () -> servico.editarPerfil(
                resultadoRegisto.getUtilizador(), PASSE, "Ana Nova", "ana@x.pt", null, null));
    }

    @Test
    void atualizarCatalogoRejeitaDesignacaoOuIdInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> servico.atualizarCatalogoTipoAdulto(null));
        assertThrows(IllegalArgumentException.class, () -> servico.atualizarCatalogoTipoAdulto(
                new TipoUtilizador(1L, "Administrador", "x", true)));
        assertThrows(IllegalArgumentException.class, () -> servico.atualizarCatalogoTipoAdulto(
                new TipoUtilizador(2L, TipoUtilizador.DESIGNACAO_ADULTO, "x", true)));
    }

    // ---------- 3. Regressão essencial ----------

    @Test
    void contaRegistadaProtegeTipoEstadoBloqueioEPerfil() {
        Utilizador utilizador = servico.registarConta("Ana Silva", "ana@x.pt", "123456789", PASSE).getUtilizador();

        assertThrows(UnsupportedOperationException.class,
                () -> utilizador.getTipoUtilizador().setDesignacao("Administrador"));
        assertThrows(IllegalStateException.class, utilizador::desativar);
        assertThrows(IllegalStateException.class, () -> utilizador.setAtivo(false));
        assertThrows(IllegalStateException.class, utilizador::desbloquear);
        assertThrows(IllegalStateException.class, () -> utilizador.setBloqueado(false));
        assertThrows(SecurityException.class, () -> utilizador.setNome("Outro"));
        assertThrows(SecurityException.class, () -> utilizador.setNif("987654321"));
        assertThrows(SecurityException.class, () -> utilizador.setEmail("outro@x.pt"));
    }

    @Test
    void loginELogoutUc03Uc04() {
        servico.registarConta("Ana Silva", "ana@x.pt", PASSE);

        assertThrows(IllegalStateException.class, () -> servico.terminarSessao());
        Sessao sessao = servico.iniciarSessao(" ANA@x.pt ", PASSE);
        assertTrue(sessao.isAtiva());
        assertTrue(servico.temSessaoAtiva());
        assertThrows(IllegalStateException.class, () -> servico.iniciarSessao("ana@x.pt", PASSE));

        Sessao encerrada = servico.terminarSessao();
        assertSame(sessao, encerrada);
        assertFalse(encerrada.isAtiva());
        assertFalse(servico.temSessaoAtiva());
        assertThrows(IllegalStateException.class, () -> servico.iniciarSessao("ana@x.pt", "errada123"));
        assertThrows(IllegalStateException.class, () -> servico.iniciarSessao("nao@x.pt", PASSE));
    }

    @Test
    void bloqueioTemporarioExpiraAos15Minutos() {
        servico.registarConta("Ana Silva", "ana@x.pt", PASSE);
        for (int i = 0; i < AuthService.MAX_TENTATIVAS_FALHADAS_PADRAO; i++) {
            assertThrows(IllegalStateException.class, () -> servico.iniciarSessao("ana@x.pt", "errada123"));
        }

        relogio.avancar(Duration.ofMinutes(14).plusSeconds(59));
        assertThrows(IllegalStateException.class, () -> servico.iniciarSessao("ana@x.pt", PASSE));

        relogio.avancar(Duration.ofSeconds(1));
        assertTrue(servico.iniciarSessao("ana@x.pt", PASSE).isAtiva());
    }

    @Test
    void bloqueioAdministrativoNaoExpira() {
        Utilizador utilizador = servico.registarConta("Ana Silva", "ana@x.pt", PASSE).getUtilizador();
        utilizador.bloquear();

        relogio.avancar(Duration.ofDays(2));
        assertThrows(IllegalStateException.class, () -> servico.iniciarSessao("ana@x.pt", PASSE));
    }

    @Test
    void editarPerfilExigePalavraPasseCorreta() {
        Utilizador utilizador = servico.registarConta("Ana Silva", "ana@x.pt", PASSE).getUtilizador();

        assertThrows(SecurityException.class, () -> servico.editarPerfil(
                utilizador, "errada123", "Ana Nova", "ana@x.pt", null, null));
        assertEquals("Ana Silva", utilizador.getNome());

        servico.editarPerfil(utilizador, PASSE, "Ana Nova", "nova@x.pt", null, null);
        assertEquals("Ana Nova", utilizador.getNome());
        assertTrue(servico.existeEmail("nova@x.pt"));
        assertFalse(servico.existeEmail("ana@x.pt"));
    }

    /** Relógio de teste com avanço manual. */
    private static final class MutableClock extends Clock {
        private Instant agora;

        MutableClock(Instant inicio) {
            this.agora = inicio;
        }

        void avancar(Duration d) {
            agora = agora.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }
}
