package com.gestaofinanceira.integracao;

import com.gestaofinanceira.controller.fecho.FechoService;
import com.gestaofinanceira.controller.gerirrubricas.CatalogoRubricasService;
import com.gestaofinanceira.controller.movimentos.DespesaRecorrenteService;
import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.agregado.PapelAgregadoDaoImpl;
import com.gestaofinanceira.dao.convite.ConviteDaoImpl;
import com.gestaofinanceira.dao.convite.EstadoConviteDaoImpl;
import com.gestaofinanceira.dao.membro.EstadoParticipacaoDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.movimentos.MovimentoDaoImpl;
import com.gestaofinanceira.dao.movimentos.PeriodicidadeDaoImpl;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.dao.utilizador.CodigoRecuperacaoDaoImpl;
import com.gestaofinanceira.dao.utilizador.TipoUtilizadorDaoImpl;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.integracao.ConfiguracaoServicoEmail;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;
import com.gestaofinanceira.model.notificacao.TipoNotificacao;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.service.AgregadoService;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.GestaoContasService;
import com.gestaofinanceira.service.MovimentoService;
import com.gestaofinanceira.service.NotificacaoService;
import com.gestaofinanceira.service.recuperarPassword.ArmazenamentoCodigosEmMemoria;
import com.gestaofinanceira.service.recuperarPassword.RecuperacaoPasswordService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Objects;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PersistenciaJdbcIT {
    private static final String EMAIL = "adulto@example.net";
    private static final String SENHA = "PalavraPasse123";
    private static final String SENHA_NOVA = "OutraPalavraPasse123";

    private Connection base;

    @BeforeEach
    void abrirBaseIsolada() throws Exception {
        String url = "jdbc:h2:mem:pda_" + UUID.randomUUID() + ";MODE=MySQL";
        base = DriverManager.getConnection(url, "sa", "");
        DatabaseConnection.configure(url, "sa", "");
        try (var ficheiro = Objects.requireNonNull(getClass().getResourceAsStream("/persistencia-isolada.sql"));
             var sql = base.createStatement()) {
            for (String instrucoes : new String(ficheiro.readAllBytes(), StandardCharsets.UTF_8).split(";")) {
                if (!instrucoes.isBlank()) {
                    sql.execute(instrucoes);
                }
            }
        }
    }

    @AfterEach
    void fecharBaseIsolada() throws Exception {
        if (base != null) {
            base.close();
        }
    }

    @Test
    void registoAtomicoELoginNoutraInstancia() {
        var primeira = autenticacao();
        var criada = primeira.registarContaPersistida("Conta de teste", EMAIL, SENHA);
        assertThrows(DaoException.class, () -> primeira.registarContaPersistida("Duplicada", EMAIL, SENHA));
        assertEquals(1, new AgregadoDaoImpl().listarTodos().size());
        assertEquals(1, new UtilizadorDaoImpl().listarTodos().size());
        assertEquals(1, new MembroDaoImpl().listarTodos().size());

        var segunda = autenticacao();
        assertEquals(criada.getUtilizador().getId(), segunda.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador().getId());
        var membro = segunda.consultarParticipacaoPessoalPersistida();
        assertEquals(criada.getAgregado().getId(), membro.getAgregado().getId());
        assertEquals("Gestor", membro.getPapelAgregado().getDesignacao());
    }

    @Test
    void errosDePalavraPasseNoPerfilFicamGuardados() {
        var auth = autenticacao();
        auth.registarContaPersistida("Conta de teste", EMAIL, SENHA);
        var conta = auth.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        for (int i = 0; i < auth.getMaxTentativasFalhadas(); i++) {
            assertThrows(SecurityException.class,
                    () -> auth.editarPerfilPersistido(conta, "errada", "Outro nome", EMAIL, null, null));
        }
        assertFalse(auth.temSessaoAtiva());
        var guardada = new UtilizadorDaoImpl().procurarPorId(conta.getId()).orElseThrow();
        assertEquals("Conta de teste", guardada.getNome());
        assertTrue(guardada.isBloqueado());
        assertEquals(auth.getMaxTentativasFalhadas(), guardada.getTentativasFalhadas());
        assertThrows(IllegalStateException.class, () -> autenticacao().iniciarSessaoPersistida(EMAIL, SENHA));
    }

    @Test
    void falhaAoAceitarConviteReverteAParticipacao() throws Exception {
        var gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", "gestor@example.net", SENHA);
        gestor.iniciarSessaoPersistida("gestor@example.net", SENHA);
        var agregado = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado();
        var convidado = autenticacao();
        convidado.registarContaPersistida("Convidado", EMAIL, SENHA);
        convidado.iniciarSessaoPersistida(EMAIL, SENHA);
        var tipo = new TipoUtilizadorDaoImpl().procurarPorDesignacao(TipoUtilizador.DESIGNACAO_ADULTO).orElseThrow();
        var estados = new EstadoConviteDaoImpl();
        var dao = new ConviteDaoImpl();
        var pendente = estados.procurarPorDesignacao("Pendente").orElseThrow();
        var convite = dao.inserir(new Convite(agregado.getId(), tipo, pendente, EMAIL, LocalDateTime.now().minusMinutes(1)));
        var servico = com.gestaofinanceira.service.gerirConvites.AgregadoService.paraMySql(convidado);

        // Obriga a escrita da resposta a falhar depois de a participação ser inserida.
        try (var sql = base.createStatement()) {
            var aceite = estados.procurarPorDesignacao("Aceite").orElseThrow();
            sql.execute("ALTER TABLE convite ADD CONSTRAINT impedir_aceite CHECK (estado_convite_id <> " + aceite.getId() + ")");
            assertThrows(DaoException.class, () -> servico.responderConvitePersistido(convite.getId(), true));
            sql.execute("ALTER TABLE convite DROP CONSTRAINT impedir_aceite");
        }
        assertEquals("Pendente", dao.procurarPorId(convite.getId()).orElseThrow().getEstado().getDesignacao());
        assertEquals(1, new MembroDaoImpl().listarPorAgregado(agregado.getId()).size());

        servico.responderConvitePersistido(convite.getId(), true);
        assertEquals("Aceite", dao.procurarPorId(convite.getId()).orElseThrow().getEstado().getDesignacao());
        assertEquals(2, new MembroDaoImpl().listarPorAgregado(agregado.getId()).size());
    }

    @Test
    void rubricasPersistemEObedecemAoEstadoAtualDoAdministrador() throws Exception {
        var auth = autenticacao();
        var gestao = GestaoContasService.paraMySql(auth);
        gestao.criarPrimeiroAdministradorPersistido("Administrador", "admin@example.net", null, SENHA);
        var admin = auth.iniciarSessaoPersistida("admin@example.net", SENHA);
        var catalogo = new CatalogoRubricasService(auth);
        var despesa = catalogo.getTiposCatalogo().stream()
                .filter(tipo -> TipoRubrica.GASTO.equals(tipo.getDesignacao())).findFirst().orElseThrow();
        var dao = new RubricaDaoImpl();

        assertThrows(IllegalStateException.class, () -> DatabaseConnection.inTransaction(() -> {
            catalogo.criar(admin, "Rubrica revertida", despesa);
            throw new IllegalStateException("Falha posterior na transação");
        }));
        assertTrue(dao.listarTodos().isEmpty());

        var criada = catalogo.criar(admin, "Refeições", despesa);
        assertThrows(IllegalArgumentException.class, () -> catalogo.criar(admin, "REFEICOES", despesa));
        catalogo.editar(admin, criada, "Alimentação", despesa);
        catalogo.alternarAtivo(admin, criada);
        var guardada = dao.procurarPorId(criada.getId()).orElseThrow();
        assertEquals("Alimentação", guardada.getNome());
        assertFalse(guardada.isAtivo());
        assertTrue(dao.listarAtivas().isEmpty());

        try (var conn = DatabaseConnection.getConnection();
             var sql = conn.prepareStatement("UPDATE utilizador SET ativo = FALSE WHERE id = ?")) {
            sql.setLong(1, admin.getUtilizador().getId());
            assertEquals(1, sql.executeUpdate());
        }
        assertThrows(SecurityException.class, () -> catalogo.alternarAtivo(admin, criada));
        assertFalse(dao.procurarPorId(criada.getId()).orElseThrow().isAtivo());
    }

    @Test
    void arranqueTornaVisiveisApenasAsOcorrenciasAtivasAteAoMesAtual() throws Exception {
        var auth = autenticacao();
        var conta = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA);
        var agregado = conta.getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var administradorAuth = autenticacao();
        GestaoContasService.paraMySql(administradorAuth)
                .criarPrimeiroAdministradorPersistido("Administrador", "admin@example.net", null, SENHA);
        var admin = administradorAuth.iniciarSessaoPersistida("admin@example.net", SENHA);
        var catalogo = new CatalogoRubricasService(administradorAuth);
        var tipo = catalogo.getTiposCatalogo().stream()
                .filter(t -> TipoRubrica.GASTO.equals(t.getDesignacao())).findFirst().orElseThrow();
        var rubrica = catalogo.criar(admin, "Mensalidade", tipo);

        var inicio = LocalDate.of(2026, 1, 15);
        var periodicidade = new PeriodicidadeDaoImpl().listarTodos().get(0);
        var recorrencias = new DespesaRecorrenteService(true);
        var movimentos = new MovimentoService(auth);
        var ocorrencias = movimentos.registarSerie(agregado, rubrica, new BigDecimal("10.00"),
                "Mensalidade", null, true, periodicidade.getId(), inicio, inicio.plusMonths(4), inicio, recorrencias);
        var dao = new MovimentoDaoImpl();
        assertTrue(dao.eliminar(ocorrencias.get(2).getId()));
        assertFalse(dao.procurarPorId(ocorrencias.get(1).getId()).orElseThrow().isVisivel());

        var hoje = inicio.plusMonths(3).withDayOfMonth(1);
        assertThrows(SecurityException.class,
                () -> new FechoService(recorrencias, administradorAuth).tornarVisiveisNoArranque(agregado.getId(), hoje));
        var servico = new FechoService(recorrencias, auth);
        try (var sql = base.createStatement()) {
            sql.execute("ALTER TABLE movimento ADD CONSTRAINT impedir_visibilidade "
                    + "CHECK (data_documento <> DATE '2026-04-15' OR NOT visivel)");
            assertThrows(DaoException.class, () -> servico.tornarVisiveisNoArranque(agregado.getId(), hoje));
            sql.execute("ALTER TABLE movimento DROP CONSTRAINT impedir_visibilidade");
        }
        assertFalse(dao.procurarPorId(ocorrencias.get(1).getId()).orElseThrow().isVisivel());

        assertEquals(2, servico.tornarVisiveisNoArranque(agregado.getId(), hoje));
        assertEquals(0, servico.tornarVisiveisNoArranque(agregado.getId(), hoje));
        for (int indice : new int[]{0, 1, 3}) {
            var guardada = dao.procurarPorId(ocorrencias.get(indice).getId()).orElseThrow();
            assertTrue(guardada.isVisivel());
            assertNull(guardada.getFechoMensal());
        }
        assertFalse(dao.procurarPorId(ocorrencias.get(2).getId()).orElseThrow().isVisivel());
        assertFalse(dao.procurarPorId(ocorrencias.get(4).getId()).orElseThrow().isVisivel());
    }

    @Test
    void recuperarContaPreservaBloqueioAdministrativoEConsomeCodigo() {
        var auth = autenticacao();
        var conta = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getUtilizador();
        var adminAuth = autenticacao();
        var gestao = GestaoContasService.paraMySql(adminAuth);
        gestao.criarPrimeiroAdministradorPersistido("Administrador", "admin@example.net", null, SENHA);
        var admin = adminAuth.iniciarSessaoPersistida("admin@example.net", SENHA);
        gestao.bloquearContaPersistida(admin, conta.getId());

        var configuracao = new ConfiguracaoServicoEmail();
        configuracao.setAtivo(true);
        var notificacao = new NotificacaoService(configuracao);
        var template = new TemplateNotificacao(new TipoNotificacao("Recuperação", "Teste isolado"), "Teste", "{codigo}");
        byte[] chave = new byte[32];
        new SecureRandom().nextBytes(chave);
        var servico = new RecuperacaoPasswordService(notificacao, template, new ArmazenamentoCodigosEmMemoria(), 15,
                Clock.systemDefaultZone(), Base64.getEncoder().encodeToString(chave));
        var pedido = servico.pedirRecuperacaoPersistida(EMAIL);
        String codigo = notificacao.getUltimoEmail().getConteudo();
        assertNotEquals(codigo, pedido.getCodigo());
        servico.redefinirPalavraPassePersistida(EMAIL, codigo, SENHA_NOVA, SENHA_NOVA);
        assertTrue(new CodigoRecuperacaoDaoImpl().procurarPorId(pedido.getId()).orElseThrow().isUsado());
        assertNull(servico.validarCodigoPersistido(EMAIL, codigo));
        assertThrows(IllegalStateException.class, () -> autenticacao().iniciarSessaoPersistida(EMAIL, SENHA_NOVA));
        gestao.desbloquearContaPersistida(admin, conta.getId());
        assertEquals(conta.getId(), autenticacao().iniciarSessaoPersistida(EMAIL, SENHA_NOVA).getUtilizador().getId());
    }

    private AuthService autenticacao() {
        var adulto = new TipoUtilizadorDaoImpl().procurarPorDesignacao(TipoUtilizador.DESIGNACAO_ADULTO).orElseThrow();
        var gestor = new PapelAgregadoDaoImpl().procurarPorDesignacao("Gestor").orElseThrow();
        var ativa = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        return new AuthService(adulto, gestor, ativa);
    }
}
