package com.gestaofinanceira.integracao;

import com.gestaofinanceira.service.lerpdf.CategoriasCae;
import com.gestaofinanceira.service.gerirconvites.GerirConvitesService;
import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService;
import com.gestaofinanceira.controller.alertas.Alerta;
import com.gestaofinanceira.controller.alertas.AlertaService;
import com.gestaofinanceira.controller.alertas.JustificacaoService;
import com.gestaofinanceira.dao.justificacaoemotivo.JustificacaoDaoImpl;
import com.gestaofinanceira.dao.justificacaoemotivo.MotivoJustificacaoDaoImpl;
import com.gestaofinanceira.model.justificacaoemotivo.MotivoJustificacao;
import com.gestaofinanceira.controller.fecho.FechoService;
import com.gestaofinanceira.controller.gerirobjetivospoupanca.ObjetivosPoupancaService;
import com.gestaofinanceira.controller.gerirrubricas.CatalogoRubricasService;
import com.gestaofinanceira.controller.movimentos.DespesaRecorrenteService;
import com.gestaofinanceira.controller.orcamento.OrcamentoService;
import com.gestaofinanceira.controller.orcamento.PropostaOrcamentoService;
import com.gestaofinanceira.dao.ajudaesuporte.CategoriaAjudaDaoImpl;
import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.objetivopoupanca.ObjetivoPoupancaDaoImpl;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.fechomensal.FechoMensalDaoImpl;
import com.gestaofinanceira.dao.agregado.PapelAgregadoDaoImpl;
import com.gestaofinanceira.dao.alertas.ConfiguracaoAlertasDaoImpl;
import com.gestaofinanceira.dao.convite.ConviteDaoImpl;
import com.gestaofinanceira.dao.convite.EstadoConviteDaoImpl;
import com.gestaofinanceira.dao.membro.EstadoParticipacaoDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.membro.TipoTrabalhadorDaoImpl;
import com.gestaofinanceira.model.membro.TipoTrabalhador;
import com.gestaofinanceira.dao.movimentos.DespesaDivididaDaoImpl;
import com.gestaofinanceira.dao.movimentos.MovimentoDaoImpl;
import com.gestaofinanceira.dao.movimentos.PeriodicidadeDaoImpl;
import com.gestaofinanceira.dao.orcamento.LinhaOrcamentoDaoImpl;
import com.gestaofinanceira.dao.orcamento.OrcamentoAnualDaoImpl;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.dao.rubrica.TipoRubricaDaoImpl;
import com.gestaofinanceira.dao.utilizador.CodigoRecuperacaoDaoImpl;
import com.gestaofinanceira.dao.utilizador.TipoUtilizadorDaoImpl;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.ajudaesuporte.CategoriaAjuda;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.integracao.ConfiguracaoServicoEmail;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;
import com.gestaofinanceira.model.notificacao.TipoNotificacao;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AgregadoService;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.DespesaDivididaService;
import com.gestaofinanceira.service.GestaoContasService;
import com.gestaofinanceira.service.MovimentoService;
import com.gestaofinanceira.service.ConsultaMovimentoService;
import com.gestaofinanceira.service.exportarexecucao.ExportarExecucaoService;
import com.gestaofinanceira.service.exportarmovimentos.ExportarMovimentosService;
import com.gestaofinanceira.service.exportarmovimentos.FiltroMovimentos;
import com.gestaofinanceira.dao.fornecedor.FornecedorDaoImpl;
import com.gestaofinanceira.dao.documentopdf.DocumentoPdfDaoImpl;
import com.gestaofinanceira.service.lerpdf.RegistoFaturaService;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.service.NotificacaoService;
import com.gestaofinanceira.service.recuperarpassword.ArmazenamentoCodigosEmMemoria;
import com.gestaofinanceira.service.recuperarpassword.RecuperacaoPasswordService;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import com.gestaofinanceira.service.AvisosFinanceiros;
import com.gestaofinanceira.dao.movimentos.NotaMovimentoDao;
import com.gestaofinanceira.service.RegistoMovimento;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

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

    @Test
    void consideraAlternativasApenasQuandoConcordamESemCorrespondenciaDireta() {
        var alternativas = java.util.List.of("47191", "47121");
        var direta = CategoriasCae.classificar("47730", alternativas).orElseThrow();
        assertEquals("Saúde", direta.sugestao().categoria());
        assertFalse(direta.alternativa());
        var inferida = CategoriasCae.classificar("74100", alternativas).orElseThrow();
        assertEquals("Compras", inferida.sugestao().categoria());
        assertTrue(inferida.alternativa());
        assertTrue(CategoriasCae.classificar("74100", java.util.List.of("47730", "47121")).isEmpty());
        assertTrue(CategoriasCae.classificar("74100", java.util.List.of()).isEmpty());
    }

    @Test
    void categoriaCaeRefleteAlteracoesSemCacheLocal() throws Exception {
        for (String codigo : java.util.List.of("47191", "47121", "47401", "46510")) {
            assertEquals("Compras", CategoriasCae.sugerir(codigo).orElseThrow().categoria());
        }
        for (String codigo : java.util.List.of("1111", "01111", "47111", "56111")) {
            assertEquals("Alimentação", CategoriasCae.sugerir(codigo).orElseThrow().categoria());
        }
        assertEquals("Saúde", CategoriasCae.sugerir("47730").orElseThrow().categoria());
        assertTrue(CategoriasCae.sugerir("99999").isEmpty());
        try (var sql = base.createStatement()) {
            sql.executeUpdate("UPDATE cae_categoria SET categoria='Lazer' WHERE cae='47191'");
            assertEquals("Lazer", CategoriasCae.sugerir("47191").orElseThrow().categoria());
            sql.executeUpdate("DELETE FROM cae_categoria WHERE cae='47191'");
            assertTrue(CategoriasCae.sugerir("47191").isEmpty());
            sql.execute("DROP TABLE cae_categoria");
            assertThrows(com.gestaofinanceira.dao.DaoException.class, () -> CategoriasCae.sugerir("47121"));
        }
    }

    @AfterEach
    void fecharBaseIsolada() throws Exception {
        if (base != null) {
            base.close();
        }
    }

    // A falha tem de ocorrer depois das escritas. Uma exceção anterior não prova a reversão.
    private void reverterDepoisDe(Runnable operacao) {
        var falha = new IllegalStateException("Interromper antes do commit");
        var erro = assertThrows(IllegalStateException.class, () -> DatabaseConnection.inTransaction(() -> {
            operacao.run();
            throw falha;
        }));
        assertSame(falha, erro);
    }

    @Test
    void historicoPaginadoNaoRepeteAvisosQuandoChegaUmNovo() {
        var auth = autenticacao();
        auth.registarContaPersistida("Teste", EMAIL, SENHA);
        var id = auth.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador().getId();
        var dao = new com.gestaofinanceira.dao.AvisoDao();
        for (int i = 1; i <= 100; i++) dao.guardar(id, "Aviso " + i);
        var primeira = AvisosFinanceiros.historico(auth, null);
        assertEquals(25, primeira.avisos().size());
        assertTrue(primeira.temMais());
        assertEquals("Aviso 100", primeira.avisos().get(0).mensagem());
        dao.guardar(id, "Novo");
        var pagina = primeira;
        for (int i = 0; i < 4; i++) {
            assertEquals(25, pagina.avisos().size());
            assertEquals(i < 3, pagina.temMais());
            for (int j = 0; j < 25; j++) {
                assertEquals("Aviso " + (100 - i * 25 - j), pagina.avisos().get(j).mensagem());
            }
            if (pagina.temMais()) pagina = AvisosFinanceiros.historico(auth, pagina.avisos().get(24).id());
        }
    }

    @Test
    void ligacaoPartilhadaSobreviveAoFechoPelosDaosEReverteFalhaInterna() throws Exception {
        var independente = DatabaseConnection.getConnection();
        independente.close();
        assertTrue(independente.isClosed());
        var auth = autenticacao();
        var erro = assertThrows(DaoException.class, () -> DatabaseConnection.inTransaction(() -> {
            try (var partilhada = DatabaseConnection.getConnection()) {
                assertFalse(partilhada.getAutoCommit());
            }
            var conta = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA);
            assertNotNull(conta.getAgregado().getId());
            assertNotNull(new MembroDaoImpl().listarTodos().get(0).getId());
            try (var outra = DatabaseConnection.getConnection()) {
                assertFalse(outra.isClosed());
                assertFalse(outra.getAutoCommit());
            }
            // Mesmo tratada pelo chamador, uma falha aninhada impede o commit exterior.
            assertThrows(IllegalArgumentException.class, () -> DatabaseConnection.inTransaction(() -> {
                throw new IllegalArgumentException("Falha interna");
            }));
            return null;
        }));
        assertTrue(erro.getMessage().contains("marcada para rollback"));
        assertTrue(new MembroDaoImpl().listarTodos().isEmpty());
        assertTrue(new UtilizadorDaoImpl().listarTodos().isEmpty());
        assertTrue(new AgregadoDaoImpl().listarTodos().isEmpty());
        assertNotNull(auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getUtilizador().getId());
    }

    @Test
    void reverterCriacaoDoAgregadoPartilhadoPreservaApenasOPessoal() {
        var auth = autenticacao();
        var pessoal = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var servico = AgregadoService.paraMySql(auth);
        reverterDepoisDe(() -> {
            var casa = servico.criarAgregadoPersistido("Casa");
            assertEquals(1, new MembroDaoImpl().listarPorAgregado(casa.getAgregado().getId()).size());
        });
        assertEquals(1, new AgregadoDaoImpl().listarTodos().size());
        assertEquals(1, new MembroDaoImpl().listarTodos().size());
        assertEquals(pessoal.getId(), auth.consultarParticipacaoPessoalPersistida().getAgregado().getId());
    }

    @Test
    void reverterFechoEReaberturaPreservaAsAssociacoesDosMovimentos() throws SQLException {
        var auth = autenticacao();
        var casa = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var data = LocalDate.now().minusMonths(1);
        var mes = YearMonth.from(data);
        var agora = LocalDateTime.now().withNano(0);
        var movimento = new MovimentoService(auth).registarMovimento(casa, inserirRubricaDespesa(),
                BigDecimal.TEN, data, "Compra", null, true, null);
        var notas = new NotaMovimentoDao();
        RegistoMovimento.comNota(" compra semanal ", () -> movimento);
        assertEquals("compra semanal", notas.ler(movimento.getId()));
        reverterDepoisDe(() -> {
            RegistoMovimento.comNota("alterada", () -> movimento);
            assertEquals("alterada", notas.ler(movimento.getId()));
        });
        assertEquals("compra semanal", notas.ler(movimento.getId()));
        RegistoMovimento.comNota("", () -> movimento);
        assertEquals("", notas.ler(movimento.getId()));
        var motivo = new MotivoJustificacaoDaoImpl().inserir(new MotivoJustificacao("Imprevisto", "Despesa inesperada"));
        var nota = new JustificacaoService(new AlertaService(), auth)
                .justificar(casa.getId(), movimento.getId(), motivo.getId(), "Reparação urgente");
        var servico = new FechoService(new DespesaRecorrenteService(true), auth);
        var fechos = new FechoMensalDaoImpl();
        var movimentos = new MovimentoDaoImpl();
        reverterDepoisDe(() -> {
            var resultado = servico.fecharMes(casa.getId(), mes, agora);
            assertEquals(resultado.fecho().getId(),
                    movimentos.procurarPorId(movimento.getId()).orElseThrow().getFechoMensal().getId());
        });
        assertTrue(fechos.listarPorAgregado(casa.getId()).isEmpty());
        assertNull(movimentos.procurarPorId(movimento.getId()).orElseThrow().getFechoMensal());

        var id = servico.fecharMes(casa.getId(), mes, agora).fecho().getId();
        try (var duplicado = base.prepareStatement(
                "INSERT INTO fecho_mensal (agregado_id, ano, mes, data_fecho) " +
                "SELECT agregado_id, ano, mes, data_fecho FROM fecho_mensal WHERE id = ?")) {
            duplicado.setLong(1, id);
            var erro = assertThrows(SQLException.class, duplicado::executeUpdate);
            assertEquals("23505", erro.getSQLState()); // Chave duplicada no H2
        }
        reverterDepoisDe(() -> {
            servico.reabrirMes(casa.getId(), mes, agora.plusMinutes(1));
            assertFalse(fechos.procurarPorId(id).orElseThrow().isBloqueado());
        });
        assertTrue(fechos.procurarPorId(id).orElseThrow().isBloqueado());
        assertEquals(id, movimentos.procurarPorId(movimento.getId()).orElseThrow().getFechoMensal().getId());
        var justificacoes = new JustificacaoDaoImpl().listarPorMovimento(movimento.getId());
        assertEquals(1, justificacoes.size());
        assertEquals(nota.getId(), justificacoes.get(0).getId());
        assertEquals(motivo.getId(), justificacoes.get(0).getMotivoJustificacao().getId());
        assertEquals("Reparação urgente", justificacoes.get(0).getNota());
    }

    @Test
    void registoAtomicoELoginNoutraInstancia() {
        var primeira = autenticacao();
        var criada = primeira.registarContaPersistida("Conta de teste", EMAIL, SENHA);
        var duplicada = assertThrows(IllegalArgumentException.class,
                () -> autenticacao().registarContaPersistida("Duplicada", "  ADULTO@example.net  ", SENHA));
        assertEquals("Já existe uma conta registada com o e-mail indicado.", duplicada.getMessage());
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
    void desativacaoDaContaPreservaHistoricoERecusaOUnicoGestorPartilhado() {
        var auth = autenticacao();
        var pessoal = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        var pessoa = auth.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        var movimento = new MovimentoService(auth).registarMovimento(pessoal, inserirRubricaDespesa(),
                BigDecimal.TEN, LocalDate.now(), "Compra", null, true);
        var grupos = AgregadoService.paraMySql(auth);
        var casa = grupos.criarAgregadoPersistido("Casa").getAgregado();
        var membros = new MembroDaoImpl();
        var contas = new UtilizadorDaoImpl();
        assertThrows(IllegalStateException.class, () -> auth.eliminarContaPersistida(false));
        var recusa = assertThrows(IllegalStateException.class, () -> auth.eliminarContaPersistida(true));
        assertTrue(recusa.getMessage().contains("único gestor"));
        assertTrue(auth.temSessaoAtiva());
        assertTrue(contas.procurarPorId(pessoa.getId()).orElseThrow().isAtivo());
        assertTrue(membros.listarPorUtilizador(pessoa.getId()).stream().allMatch(Membro::isAtivo));

        grupos.eliminarAgregadoPersistido(casa.getId());
        var gestor = membros.listarPorAgregado(casa.getId()).get(0);
        auth.eliminarContaPersistida(true);
        assertFalse(auth.temSessaoAtiva());
        assertFalse(contas.procurarPorId(pessoa.getId()).orElseThrow().isAtivo());
        assertEquals("Removido", membros.listarPorAgregado(pessoal.getId()).get(0)
                .getEstadoParticipacao().getDesignacao());
        assertEquals("Removido", membros.procurarPorId(gestor.getId()).orElseThrow()
                .getEstadoParticipacao().getDesignacao());
        assertTrue(new AgregadoDaoImpl().procurarPorId(pessoal.getId()).orElseThrow().isAtivo());
        assertTrue(new MovimentoDaoImpl().procurarPorId(movimento.getId()).orElseThrow().isAtivo());
        assertThrows(IllegalStateException.class, () -> autenticacao().iniciarSessaoPersistida(EMAIL, SENHA));
    }

    @Test
    void desativacaoEncerraPendentesSemReescreverUmaSaidaAnterior() {
        var gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", "gestor@example.net", SENHA);
        gestor.iniciarSessaoPersistida("gestor@example.net", SENHA);
        var grupos = AgregadoService.paraMySql(gestor);
        var anterior = grupos.criarAgregadoPersistido("Anterior").getAgregado();
        var nova = grupos.criarAgregadoPersistido("Nova").getAgregado();
        var auth = autenticacao();
        auth.registarContaPersistida("Membro", EMAIL, SENHA);
        var pessoa = auth.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        var papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Membro").orElseThrow();
        var estados = new EstadoParticipacaoDaoImpl();
        var membros = new MembroDaoImpl();
        var ativa = membros.inserir(new Membro(pessoa, anterior, papel,
                estados.procurarPorDesignacao("Ativa").orElseThrow()));
        AgregadoService.paraMySql(auth).sairDoAgregadoPersistido(anterior.getId());
        var saida = membros.procurarPorId(ativa.getId()).orElseThrow().getDataSaida();
        assertNotNull(saida);
        var pendente = membros.inserir(new Membro(pessoa, nova, papel,
                estados.procurarPorDesignacao("Pendente").orElseThrow()));
        auth.eliminarContaPersistida(true);
        var historico = membros.procurarPorId(ativa.getId()).orElseThrow();
        assertEquals("Saiu", historico.getEstadoParticipacao().getDesignacao());
        assertEquals(saida, historico.getDataSaida());
        assertEquals("Removido", membros.procurarPorId(pendente.getId()).orElseThrow()
                .getEstadoParticipacao().getDesignacao());
    }

    @Test
    void administradorNaoPodeDesativarAPropriaContaPelasDefinicoes() {
        var auth = autenticacao();
        GestaoContasService.paraMySql(auth).criarPrimeiroAdministradorPersistido("Admin", EMAIL, null, SENHA);
        var pessoa = auth.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        assertThrows(IllegalStateException.class, () -> auth.eliminarContaPersistida(true));
        assertTrue(auth.temSessaoAtiva());
        assertTrue(new UtilizadorDaoImpl().procurarPorId(pessoa.getId()).orElseThrow().isAtivo());
    }

    @Test
    void previaNaoGravaEValoresReabertosCoincidemComAReparticao() {
        var auth = autenticacao();
        auth.registarContaPersistida("Gestor", EMAIL, SENHA);
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var casa = AgregadoService.paraMySql(auth).criarAgregadoPersistido("Casa").getAgregado();
        var planos = new OrcamentoService(auth);
        var plano = planos.criarOrcamento(casa.getId(), 2026);
        var propostas = new PropostaOrcamentoService(auth);
        var tipos = new TipoRubricaDaoImpl().listarTodos();
        var entrada = tipos.stream().filter(t -> TipoRubrica.RENDIMENTO.equals(t.getDesignacao())).findFirst().orElseThrow();
        var dao = new RubricaDaoImpl();
        var salario = dao.inserir(new Rubrica("Salário", entrada));
        planos.adicionarLinha(plano.getId(), salario.getId(), new BigDecimal("18000.00"));
        var comida = inserirRubricaDespesa();
        var agua = dao.inserir(new Rubrica("Água", comida.getTipoRubrica()));
        var luz = dao.inserir(new Rubrica("Luz", comida.getTipoRubrica()));
        var rubricas = List.of(comida, agua, luz);
        var atuais = planos.consultarDetalhe(plano.getId());
        var limite = new BigDecimal("80.00");
        var previa = propostas.gerarEmPartesIguais(plano, atuais, limite, rubricas);
        assertEquals(new BigDecimal("4800.60"), previa.get(0).getValorPrevisto());
        assertEquals(new BigDecimal("4798.80"), previa.get(2).getValorPrevisto());
        var partes = new java.util.LinkedHashMap<Rubrica, BigDecimal>();
        partes.put(agua, new BigDecimal("15.50"));
        assertEquals(new BigDecimal("2790.00"),
                propostas.gerarPorRubrica(plano, atuais, limite, partes).get(0).getValorPrevisto());
        assertEquals(1, planos.consultarDetalhe(plano.getId()).size());

        propostas.guardarPropostaEmPartesIguais(plano.getId(), limite, rubricas.stream().map(Rubrica::getId).toList());
        var novaSessao = autenticacao();
        novaSessao.iniciarSessaoPersistida(EMAIL, SENHA);
        var gravadas = new OrcamentoService(novaSessao).consultarDetalhe(plano.getId());
        assertEquals(4, gravadas.size());
        for (var prevista : previa) {
            var linha = gravadas.stream().filter(l -> l.getRubrica().equals(prevista.getRubrica())).findFirst().orElseThrow();
            assertEquals(prevista.getValorPrevisto(), linha.getValorPrevisto());
            assertEquals(prevista.getPercentagemRendimento(), linha.getPercentagemRendimento());
            assertEquals(prevista.getValoresMensais(), linha.getValoresMensais());
        }
    }

    @Test
    void entradaDoMembroNaoArredondaParaOSegundoSeguinte() {
        var gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", EMAIL, SENHA);
        gestor.iniciarSessaoPersistida(EMAIL, SENHA);
        var casa = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado();
        var pessoa = autenticacao().registarContaPersistida("Membro", "membro@example.net", SENHA).getUtilizador();
        var papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Membro").orElseThrow();
        var estado = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        var membro = new Membro(pessoa, casa, papel, estado);
        var instante = LocalDateTime.now().withNano(900_000_000);
        membro.setDataEntrada(instante);
        var dao = new MembroDaoImpl();
        var id = dao.inserir(membro).getId();
        assertEquals(instante.withNano(0), dao.procurarPorId(id).orElseThrow().getDataEntrada());
    }

    @Test
    void soOConvidadoPodeConsultarEResponderAUmaPropostaPendenteConfirmada() {
        var gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", "gestor@example.net", SENHA);
        gestor.iniciarSessaoPersistida("gestor@example.net", SENHA);
        var casa = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado();
        var convidado = autenticacao();
        convidado.registarContaPersistida("Convidado", EMAIL, SENHA);
        var pessoa = convidado.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        var papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Membro").orElseThrow();
        var estado = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Pendente").orElseThrow();
        var membro = new MembroDaoImpl().inserir(new Membro(pessoa, casa, papel, estado));
        var planos = new OrcamentoService(gestor);
        var plano = planos.criarOrcamento(casa.getId(), 2026);
        planos.adicionarLinha(plano.getId(), inserirRubricaDespesa().getId(), new BigDecimal("360.00"));
        var propostas = new PropostaOrcamentoService(convidado);
        assertTrue(propostas.listarPropostasPendentes().isEmpty());
        planos.confirmarOrcamento(plano.getId());
        var lista = propostas.listarPropostasPendentes();
        assertEquals(1, lista.size());
        var proposta = lista.get(0);
        assertEquals(membro.getId(), proposta.membroId());
        assertEquals(plano.getId(), proposta.orcamentoId());
        var outro = new PropostaOrcamentoService(gestor);
        assertTrue(outro.listarPropostasPendentes().isEmpty());
        assertThrows(SecurityException.class, () -> outro.responderProposta(proposta, true));
        var linha = propostas.consultarPropostaPendente(membro.getId(), plano.getId()).get(0);
        assertThrows(SecurityException.class, () -> outro.sugerirValor(proposta, linha.getId(), 1, BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> propostas.sugerirValor(proposta, -1L, 1, BigDecimal.TEN));
        propostas.sugerirValor(proposta, linha.getId(), 1, BigDecimal.TEN);
        assertEquals(1, propostas.listarPropostasPendentes().size());
        assertTrue(AvisosFinanceiros.historico(gestor, null).avisos().get(0).mensagem().contains("10,00 €"));
        assertTrue(AvisosFinanceiros.historico(convidado, null).avisos().isEmpty());
        reverterDepoisDe(() -> {
            propostas.responderProposta(proposta, false);
            assertTrue(AvisosFinanceiros.historico(gestor, null).avisos().get(0).mensagem().contains("recusou"));
            assertThrows(IllegalStateException.class, () -> propostas.sugerirValor(proposta, linha.getId(), 1, BigDecimal.TEN));
            var recusado = new MembroDaoImpl().procurarPorId(membro.getId()).orElseThrow();
            assertEquals("Rejeitada", recusado.getEstadoParticipacao().getDesignacao());
            assertNull(recusado.getDataSaida());
            assertTrue(propostas.listarPropostasPendentes().isEmpty());
        });
        propostas.responderProposta(proposta, true);
        assertTrue(propostas.listarPropostasPendentes().isEmpty());
        assertTrue(new MembroDaoImpl().procurarPorId(membro.getId()).orElseThrow().isAtivo());
        assertThrows(IllegalStateException.class, () -> propostas.responderProposta(proposta, false));
    }

    @Test
    void consultaGravaExpiracaoApenasNosConvitesAutorizados() {
        var gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", "gestor@example.net", SENHA);
        gestor.iniciarSessaoPersistida("gestor@example.net", SENHA);
        var casa = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado();
        var convidado = autenticacao();
        convidado.registarContaPersistida("Convidado", EMAIL, SENHA);
        convidado.iniciarSessaoPersistida(EMAIL, SENHA);
        var tipo = new TipoUtilizadorDaoImpl().procurarPorDesignacao(TipoUtilizador.DESIGNACAO_ADULTO).orElseThrow();
        var pendente = new EstadoConviteDaoImpl().procurarPorDesignacao("Pendente").orElseThrow();
        var dao = new ConviteDaoImpl();
        var antigo = LocalDateTime.now().minusDays(22);
        var recebido = dao.inserir(new Convite(casa.getId(), tipo, pendente, EMAIL, antigo));
        var outro = dao.inserir(new Convite(casa.getId(), tipo, pendente, "outro@example.net", antigo));
        var recente = dao.inserir(new Convite(casa.getId(), tipo, pendente, "novo@example.net",
                LocalDateTime.now().minusDays(1)));

        var destinatario = GerirConvitesService.paraMySql(convidado);
        assertTrue(destinatario.consultarConvitesRecebidos().isEmpty());
        var expirado = dao.procurarPorId(recebido.getId()).orElseThrow();
        assertEquals("Expirado", expirado.getEstado().getDesignacao());
        assertNull(expirado.getDataResposta());
        assertThrows(IllegalStateException.class, () -> destinatario.responderConvitePersistido(recebido.getId(), true));
        assertEquals(1, new MembroDaoImpl().listarPorAgregado(casa.getId()).size());
        assertThrows(SecurityException.class, () -> destinatario.listarConvitesEnviadosPendentesPersistidos(casa.getId()));
        assertEquals("Pendente", dao.procurarPorId(outro.getId()).orElseThrow().getEstado().getDesignacao());

        var enviados = GerirConvitesService.paraMySql(gestor);
        assertThrows(SecurityException.class, () -> destinatario.reenviarConvitePersistido(casa.getId(), recente.getId()));
        assertThrows(SecurityException.class, () -> destinatario.convidarAdultoPersistido(casa.getId(), "novo2@example.net"));
        var vencido = dao.inserir(new Convite(casa.getId(), tipo, pendente, "vencido@example.net", antigo));
        assertThrows(IllegalStateException.class, () -> enviados.reenviarConvitePersistido(casa.getId(), vencido.getId()));
        assertEquals("Expirado", dao.procurarPorId(vencido.getId()).orElseThrow().getEstado().getDesignacao());
        var lista = enviados.listarConvitesEnviadosPendentesPersistidos(casa.getId());
        assertEquals(1, lista.size());
        assertEquals(recente.getId(), lista.get(0).getId());
        assertEquals("Expirado", dao.procurarPorId(outro.getId()).orElseThrow().getEstado().getDesignacao());
        enviados.cancelarConvitePersistido(recente.getId());
        assertTrue(enviados.listarConvitesEnviadosPendentesPersistidos(casa.getId()).isEmpty());
        assertEquals("Cancelado", dao.procurarPorId(recente.getId()).orElseThrow().getEstado().getDesignacao());
    }

    @Test
    void falhaDeEnvioConservaConviteConfirmadoEReenvioPreservaPrazo() {
        var gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", EMAIL, SENHA);
        gestor.iniciarSessaoPersistida(EMAIL, SENHA);
        var grupo = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado().getId();
        var dao = new ConviteDaoImpl();
        var modelo = new TemplateNotificacao(new TipoNotificacao("Convite", "Teste"), "Convite", "{gestor}");
        var tentativas = new java.util.ArrayList<String>();
        var canal = new com.gestaofinanceira.service.gerirconvites.EmailConvite((destino, template, valores) -> {
            assertFalse(DatabaseConnection.emTransacao());
            assertEquals(1, dao.listarPorAgregado(grupo).size());
            tentativas.add(destino);
            if (tentativas.size() == 1) throw new IllegalStateException("SMTP indisponível");
        }, modelo);
        var servico = GerirConvitesService.paraMySql(gestor, canal);
        String destino = "convidado@example.net";
        var resultado = servico.convidarAdultoPersistido(grupo, destino);
        assertFalse(resultado.enviado());
        var id = resultado.conviteId();
        var data = dao.procurarPorId(id).orElseThrow().getDataEnvio();
        assertEquals(0, data.getNano(), "O DATETIME do convite guarda segundos inteiros");
        assertThrows(IllegalStateException.class, () -> servico.convidarAdultoPersistido(grupo, destino));
        assertThrows(IllegalStateException.class, () -> DatabaseConnection.inTransaction(
                () -> servico.reenviarConvitePersistido(grupo, id)));
        var reenvio = servico.reenviarConvitePersistido(grupo, id);
        assertTrue(reenvio.enviado());
        assertEquals(id, reenvio.conviteId());
        assertEquals(data, dao.procurarPorId(id).orElseThrow().getDataEnvio());
        servico.cancelarConvitePersistido(id);
        assertThrows(IllegalStateException.class, () -> servico.reenviarConvitePersistido(grupo, id));
        assertEquals(java.util.List.of(destino, destino), tentativas);
    }

    @Test
    void conviteDeCriancaGuardaContaEMembroJuntosMesmoSemEmail() {
        var gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", EMAIL, SENHA);
        gestor.iniciarSessaoPersistida(EMAIL, SENHA);
        var grupo = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado().getId();
        var canal = new com.gestaofinanceira.service.gerirconvites.EmailConvite((destino, template, valores) -> {
            throw new IllegalStateException("SMTP indisponível");
        }, new TemplateNotificacao(new TipoNotificacao("Convite", "Teste"), "Convite", "{gestor}"));
        var servico = GerirConvitesService.paraMySql(gestor, canal);
        String destino = "menor@example.net";
        assertThrows(IllegalArgumentException.class,
                () -> servico.convidarCriancaPersistida(grupo, "Filho", destino, ""));
        assertTrue(new ConviteDaoImpl().listarPorAgregado(grupo).isEmpty());
        var resultado = servico.convidarCriancaPersistida(grupo, "Filho", destino, SENHA);
        assertFalse(resultado.enviado());
        var contas = new UtilizadorDaoImpl();
        var conta = contas.procurarPorEmail(destino).orElseThrow();
        var participacoes = new MembroDaoImpl().listarPorUtilizador(conta.getId());
        assertEquals(1, participacoes.size());
        assertEquals(grupo, participacoes.get(0).getAgregado().getId());
        var envio = new ConviteDaoImpl().procurarPorId(resultado.conviteId()).orElseThrow().getDataEnvio();
        assertEquals(0, envio.getNano());
        assertEquals(envio, participacoes.get(0).getDataEntrada());
        assertEquals(envio, conta.getDataRegisto());
        servico.cancelarConvitePersistido(resultado.conviteId());
        assertFalse(contas.procurarPorId(conta.getId()).orElseThrow().isAtivo());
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
        var servico = GerirConvitesService.paraMySql(convidado);

        assertEquals("Casa", servico.consultarConvitesRecebidos().get(0).agregado());
        assertTrue(GerirConvitesService.paraMySql(gestor)
                .consultarConvitesRecebidos().isEmpty());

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
        assertTrue(servico.consultarConvitesRecebidos().isEmpty());
        assertEquals("Aceite", dao.procurarPorId(convite.getId()).orElseThrow().getEstado().getDesignacao());
        assertEquals(2, new MembroDaoImpl().listarPorAgregado(agregado.getId()).size());

        var enviados = GerirConvitesService.paraMySql(gestor);
        var outro = dao.inserir(new Convite(agregado.getId(), tipo, pendente, "outro@example.net",
                LocalDateTime.now().minusMinutes(1)));
        assertThrows(SecurityException.class, () -> servico.listarConvitesEnviadosPendentesPersistidos(agregado.getId()));
        assertThrows(SecurityException.class, () -> servico.cancelarConvitePersistido(outro.getId()));
        var lista = enviados.listarConvitesEnviadosPendentesPersistidos(agregado.getId());
        assertEquals(1, lista.size());
        assertEquals(outro.getId(), lista.get(0).getId());
        enviados.cancelarConvitePersistido(outro.getId());
        assertTrue(enviados.listarConvitesEnviadosPendentesPersistidos(agregado.getId()).isEmpty());
        assertEquals("Cancelado", dao.procurarPorId(outro.getId()).orElseThrow().getEstado().getDesignacao());
    }

    @Test
    void editarRubricaPreservaCategoriaOriginalERecusaFormularioDesatualizado() throws Exception {
        var auth = autenticacao();
        var gestao = GestaoContasService.paraMySql(auth);
        gestao.criarPrimeiroAdministradorPersistido("Administrador", "admin@example.net", null, SENHA);
        var admin = auth.iniciarSessaoPersistida("admin@example.net", SENHA);
        var catalogo = new CatalogoRubricasService(auth);
        var despesa = catalogo.getTiposCatalogo().stream()
                .filter(tipo -> TipoRubrica.GASTO.equals(tipo.getDesignacao())).findFirst().orElseThrow();
        var dao = new RubricaDaoImpl();

        var original = catalogo.criar(admin, "Água", despesa);
        try (var preparar = base.prepareStatement("UPDATE rubrica SET categoria = ? WHERE id = ?")) {
            preparar.setString(1, "Habitação");
            preparar.setLong(2, original.getId());
            assertEquals(1, preparar.executeUpdate());
        }
        var desativada = catalogo.editarNomeEEstado(admin, original, "Água da rede", false);
        assertFalse(desativada.isAtivo());
        assertTrue(catalogo.listar(false).isEmpty());
        assertThrows(IllegalStateException.class, () -> catalogo.editarNomeEEstado(admin, original, "Outra", true));
        assertEquals("Água da rede", dao.procurarPorId(original.getId()).orElseThrow().getNome());
        var reativada = catalogo.editarNomeEEstado(admin, desativada, "Água", true);
        assertTrue(reativada.isAtivo());
        assertEquals("Água", dao.listarAtivas().get(0).getNome());
        assertEquals("Habitação", catalogo.listar(false).get(0).getCategoriaCatalogo());
        catalogo.criar(admin, "Eletricidade", despesa);
        assertThrows(IllegalArgumentException.class,
                () -> catalogo.editarNomeEEstado(admin, reativada, "Eletricidade", false));
        assertTrue(dao.procurarPorId(original.getId()).orElseThrow().isAtivo());
        catalogo.alternarAtivo(admin, reativada);
        catalogo.editar(admin, reativada, "Água da rede", despesa);
        try (var consulta = base.prepareStatement("SELECT categoria, nome, ativo FROM rubrica WHERE id = ?")) {
            consulta.setLong(1, original.getId());
            try (var dados = consulta.executeQuery()) {
                assertTrue(dados.next());
                assertEquals("Habitação", dados.getString("categoria"));
                assertEquals("Água da rede", dados.getString("nome"));
                assertFalse(dados.getBoolean("ativo"));
            }
        }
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
    void fechoIncluiMensalidadeVencidaMesmoComSessaoAberta() {
        var auth = autenticacao();
        var id = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado().getId();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var casa = auth.consultarParticipacaoPessoalPersistida().getAgregado();
        var rubrica = inserirRubricaDespesa();
        var planos = new OrcamentoService(auth);
        var plano = planos.criarOrcamento(id, 2026);
        planos.adicionarLinha(plano.getId(), rubrica.getId(), new BigDecimal("96.00"));

        var inicio = LocalDate.of(2026, 1, 15);
        var mensal = new PeriodicidadeDaoImpl().listarTodos().get(0);
        var recorrencias = new DespesaRecorrenteService(true);
        var serie = new MovimentoService(auth).registarSerie(casa, rubrica, BigDecimal.TEN,
                "Mensalidade", null, false, mensal.getId(), inicio, inicio.plusMonths(2), inicio, recorrencias);
        var movimentos = new MovimentoDaoImpl();
        assertFalse(movimentos.procurarPorId(serie.get(1).getId()).orElseThrow().isVisivel());

        var fechos = new FechoService(recorrencias, auth);
        var resultado = fechos.fecharMes(id, YearMonth.of(2026, 2), LocalDateTime.of(2026, 2, 16, 10, 0));
        assertEquals(new BigDecimal("10.00"), resultado.relatorio().gastos());
        assertEquals(1, resultado.recorrentesVisiveis().size());
        for (var ocorrencia : serie) {
            assertEquals(Boolean.FALSE, movimentos.procurarPorId(ocorrencia.getId()).orElseThrow().isNecessario());
        }
        assertEquals(1, resultado.excessosPorJustificar().size());
        assertTrue(movimentos.procurarPorId(serie.get(1).getId()).orElseThrow().isVisivel());
        assertFalse(movimentos.procurarPorId(serie.get(2).getId()).orElseThrow().isVisivel());
    }

    @Test
    void arranqueTornaVisiveisApenasAsOcorrenciasAtivasAteAoDiaAtual() throws Exception {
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

        var hoje = inicio.plusMonths(3);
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

        assertEquals(1, servico.tornarVisiveisNoArranque(agregado.getId(), hoje.minusDays(1)));
        assertFalse(dao.procurarPorId(ocorrencias.get(3).getId()).orElseThrow().isVisivel());
        assertEquals(1, servico.tornarVisiveisNoArranque(agregado.getId(), hoje));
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
    void alterarETerminarSeriePreservaOcorrenciasAnteriores() {
        var auth = autenticacao();
        var casa = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var inicio = LocalDate.of(2026, 1, 31);
        var mensal = new PeriodicidadeDaoImpl().procurarPorDesignacao("Mensal").orElseThrow();
        var recorrencias = new DespesaRecorrenteService(true);
        var movimentos = new MovimentoService(auth);
        var serie = movimentos.registarSerie(casa, inserirRubricaDespesa(), new BigDecimal("12.34"),
                "Mensalidade", null, true, mensal.getId(), inicio, inicio.plusMonths(3), inicio, recorrencias);
        assertEquals(4, serie.size());
        assertEquals(LocalDate.of(2026, 2, 28), serie.get(1).getDataDocumento());
        assertEquals(LocalDate.of(2026, 3, 31), serie.get(2).getDataDocumento());
        var fechos = new FechoService(recorrencias, auth);
        fechos.tornarVisiveisNoArranque(casa.getId(), inicio.plusMonths(1));
        var dao = new MovimentoDaoImpl();
        var fevereiro = dao.procurarPorId(serie.get(1).getId()).orElseThrow();
        assertEquals(3, movimentos.alterarEsteESeguintes(fevereiro, new BigDecimal("23.45"), "Novo valor").size());
        assertEquals(new BigDecimal("12.34"), dao.procurarPorId(serie.get(0).getId()).orElseThrow().getValor());
        assertEquals(new BigDecimal("23.45"), dao.procurarPorId(serie.get(3).getId()).orElseThrow().getValor());
        assertEquals(3, movimentos.terminarSerie(fevereiro, fevereiro.getDataDocumento(), recorrencias).size());
        assertEquals(0, fechos.tornarVisiveisNoArranque(casa.getId(), inicio.plusMonths(4)));
        var restantes = dao.listarPorAgregado(casa.getId());
        assertEquals(1, restantes.size());
        assertEquals(serie.get(0).getId(), restantes.get(0).getId());
        assertFalse(restantes.get(0).getDespesaRecorrente().isAtiva());
    }

    @Test
    void alteracaoDoOrcamentoRespeitaOBloqueioEEncerramentoDoAgregado() throws Exception {
        var auth = autenticacao();
        var conta = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA);
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var agregadoId = conta.getAgregado().getId();
        var orcamentos = new OrcamentoService(auth);
        var orcamento = orcamentos.criarOrcamento(agregadoId, 2026);
        var rubrica = inserirRubricaDespesa();
        var linha = orcamentos.adicionarLinha(orcamento.getId(), rubrica.getId(), new BigDecimal("120.00"));

        try (var configurar = base.createStatement()) {
            configurar.execute("SET DEFAULT_LOCK_TIMEOUT 250");
        }
        base.setAutoCommit(false);
        try (var encerrar = base.prepareStatement("UPDATE agregado SET ativo = FALSE WHERE id = ?")) {
            encerrar.setLong(1, agregadoId);
            assertEquals(1, encerrar.executeUpdate());
            var falha = assertThrows(DaoException.class, () ->
                    orcamentos.alterarValor(orcamento.getId(), linha.getId(), new BigDecimal("240.00")));
            assertEquals(50200, assertInstanceOf(SQLException.class, falha.getCause()).getErrorCode());
            base.commit();
        } finally {
            base.rollback();
            base.setAutoCommit(true);
        }

        assertThrows(SecurityException.class, () -> orcamentos.confirmarOrcamento(orcamento.getId()));
        var guardada = new LinhaOrcamentoDaoImpl().procurarPorId(linha.getId()).orElseThrow();
        assertEquals(new BigDecimal("120.00"), guardada.getValorPrevisto());
        assertFalse(guardada.getOrcamentoAnual().isConfirmado());
    }

    @Test
    void rascunhoDesativadoConservaAnoELinhasEApenasOGestorPodeReativar() {
        var auth = autenticacao();
        auth.registarContaPersistida("Conta de teste", EMAIL, SENHA);
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var agregado = AgregadoService.paraMySql(auth).criarAgregadoPersistido("Casa").getAgregado();
        var servico = new OrcamentoService(auth);
        var plano = servico.criarOrcamento(agregado.getId(), 2026);
        var valor = new BigDecimal("120.00");
        var linha = servico.adicionarLinha(plano.getId(), inserirRubricaDespesa().getId(), valor);
        servico.eliminarOrcamentoGuardado(plano.getId());
        assertTrue(servico.consultarOrcamentos(agregado.getId()).isEmpty());
        var inativo = servico.consultarParaGestao(agregado.getId(), 2026).orElseThrow();
        assertFalse(inativo.isAtivo());
        assertEquals(plano.getId(), inativo.getId());
        assertThrows(IllegalStateException.class, () -> servico.criarOrcamento(agregado.getId(), 2026));

        var outra = autenticacao();
        outra.registarContaPersistida("Outra conta", "outra@example.net", SENHA);
        var pessoa = outra.iniciarSessaoPersistida("outra@example.net", SENHA).getUtilizador();
        var externo = new OrcamentoService(outra);
        assertThrows(SecurityException.class, () -> externo.consultarParaGestao(agregado.getId(), 2026));
        assertThrows(SecurityException.class, () -> externo.reativarOrcamentoGuardado(plano.getId()));
        var papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Membro").orElseThrow();
        var ativa = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        new MembroDaoImpl().inserir(new Membro(pessoa, agregado, papel, ativa));
        var membro = new OrcamentoService(outra);
        assertTrue(membro.consultarOrcamentos(agregado.getId()).isEmpty());
        assertThrows(SecurityException.class, () -> membro.consultarParaGestao(agregado.getId(), 2026));
        assertThrows(SecurityException.class, () -> membro.reativarOrcamentoGuardado(plano.getId()));

        servico.reativarOrcamentoGuardado(plano.getId());
        assertEquals(1, membro.consultarOrcamentos(agregado.getId()).size());
        assertThrows(SecurityException.class, () -> membro.eliminarOrcamentoGuardado(plano.getId()));
        var linhas = servico.consultarDetalhe(plano.getId());
        assertEquals(1, linhas.size());
        assertEquals(linha.getId(), linhas.get(0).getId());
        assertEquals(valor, linhas.get(0).getValorPrevisto());
        assertThrows(IllegalStateException.class, () -> servico.reativarOrcamentoGuardado(plano.getId()));
        servico.confirmarOrcamento(plano.getId());
        assertThrows(IllegalStateException.class, () -> servico.eliminarOrcamentoGuardado(plano.getId()));
        assertTrue(servico.consultarParaGestao(agregado.getId(), 2026).orElseThrow().isAtivo());
    }

    @Test
    void reaberturaImediataNaoFicaAntesDoFechoGuardadoEmSegundos() {
        var auth = autenticacao();
        var id = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado().getId();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var fechos = new FechoService(new DespesaRecorrenteService(true), auth);
        var instante = LocalDateTime.of(2026, 3, 31, 23, 59, 59, 876000000);
        var mes = YearMonth.from(instante);
        fechos.fecharMes(id, mes, instante);
        fechos.reabrirMes(id, mes, instante.plusNanos(10000000));
        var registo = new FechoMensalDaoImpl().listarPorAgregado(id).get(0);
        assertEquals(instante.withNano(0), registo.getDataFecho());
        assertEquals(registo.getDataFecho(), registo.getDataReabertura());
        assertFalse(registo.isBloqueado());
    }

    @Test
    void fechoAnualExigeOsDozeMesesERecarregaOEstadoGuardado() {
        var auth = autenticacao();
        var agregadoId = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado().getId();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var orcamentos = new OrcamentoService(auth);
        int ano = LocalDate.now().minusYears(1).getYear();
        var orcamento = orcamentos.criarOrcamento(agregadoId, ano);
        var valor = new BigDecimal("120.00");
        orcamentos.adicionarLinha(orcamento.getId(), inserirRubricaDespesa().getId(), valor);
        orcamentos.confirmarOrcamento(orcamento.getId());

        var agora = LocalDateTime.now().withNano(0).plusMinutes(1);
        var fechos = new FechoService(new DespesaRecorrenteService(true), auth);
        for (int mes = 1; mes < 12; mes++) {
            fechos.fecharMes(agregadoId, YearMonth.of(ano, mes), agora);
        }
        var dao = new OrcamentoAnualDaoImpl();
        assertThrows(IllegalStateException.class, () -> fechos.fecharAno(agregadoId, ano, agora));
        assertNull(dao.procurarPorId(orcamento.getId()).orElseThrow().getDataFecho());

        var dezembro = YearMonth.of(ano, 12);
        var registos = new FechoMensalDaoImpl();
        assertEquals(List.of(dezembro), fechos.mesesPorFecharNoAno(orcamento.getAgregado(), ano,
                registos.listarPorAgregado(agregadoId)));
        fechos.fecharMes(agregadoId, dezembro, agora);
        var junho = YearMonth.of(ano, 6);
        fechos.reabrirMes(agregadoId, junho, agora);
        assertEquals(List.of(junho), fechos.mesesPorFecharNoAno(orcamento.getAgregado(), ano,
                registos.listarPorAgregado(agregadoId)));
        assertThrows(IllegalStateException.class, () -> fechos.fecharAno(agregadoId, ano, agora));
        fechos.fecharMes(agregadoId, junho, agora);
        assertTrue(fechos.mesesPorFecharNoAno(orcamento.getAgregado(), ano,
                registos.listarPorAgregado(agregadoId)).isEmpty());
        var concluido = fechos.fecharAno(agregadoId, ano, agora);
        assertEquals(agora, dao.procurarPorId(orcamento.getId()).orElseThrow().getDataFecho());
        assertTrue(concluido.temProposta());
        assertEquals(FechoService.AcaoFecho.ANO_IRREVERSIVEL,
                fechos.consultarBloqueio(agregadoId, null, dezembro.atDay(1)).orElseThrow().acao());
        assertEquals(valor, concluido.linhasPropostas().get(0).getValorPrevisto());
        assertTrue(dao.procurarPorAgregadoEAno(agregadoId, ano + 1).isEmpty());
        assertThrows(IllegalStateException.class, () -> fechos.reabrirMes(agregadoId, dezembro, agora.plusMinutes(1)));

        var propostas = new PropostaOrcamentoService(auth);
        assertThrows(IllegalStateException.class,
                () -> propostas.criarRascunhoPeloAnoAnterior(agregadoId, ano + 1, List.of()));
        assertTrue(dao.procurarPorAgregadoEAno(agregadoId, ano + 1).isEmpty());
        var rascunho = propostas.criarRascunhoPeloAnoAnterior(agregadoId, ano + 1, concluido.linhasPropostas());
        assertFalse(dao.procurarPorId(rascunho.getId()).orElseThrow().isConfirmado());
        var copiadas = orcamentos.consultarDetalhe(rascunho.getId());
        assertEquals(1, copiadas.size());
        assertEquals(valor, copiadas.get(0).getValorPrevisto());
        assertThrows(IllegalStateException.class,
                () -> propostas.criarRascunhoPeloAnoAnterior(agregadoId, ano + 1, concluido.linhasPropostas()));
        assertEquals(1, orcamentos.consultarDetalhe(rascunho.getId()).size());
    }

    @Test
    void preferenciasReleemOsCamposOpcionaisSemMisturarParticipacoes() {
        var auth = autenticacao();
        auth.registarContaPersistida("Titular", EMAIL, SENHA);
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var servico = AgregadoService.paraMySql(auth);
        var pessoal = auth.consultarParticipacaoPessoalPersistida();
        var pessoalId = pessoal.getAgregado().getId();
        var grupo = servico.criarAgregadoPersistido("Casa").getMembroGestor();
        var grupoId = grupo.getAgregado().getId();
        var tipo = new TipoTrabalhadorDaoImpl().inserir(new TipoTrabalhador("Independente", "Teste de preferências"));
        var inicial = servico.consultarPreferenciasPersistidas(pessoalId, pessoal.getId());
        assertNull(inicial.alertas().getMembro().getTipoTrabalhador());
        assertEquals(tipo.getId(), inicial.tipos().get(0).getId());
        var valor = new BigDecimal("1400.00");
        servico.guardarPreferenciasPersistidas(grupoId, grupo.getId(), tipo, valor, 75, 110, false);
        var dados = servico.consultarPreferenciasPersistidas(grupoId, grupo.getId()).alertas();
        assertEquals(valor, dados.getMembro().getRendimentoMensal());
        assertEquals(tipo.getId(), dados.getMembro().getTipoTrabalhador().getId());
        assertFalse(dados.isAtivo());
        assertEquals(75, dados.getLimiarAviso());
        assertThrows(SecurityException.class, () -> servico.consultarPreferenciasPersistidas(grupoId, pessoal.getId()));
        assertNull(servico.consultarPreferenciasPersistidas(pessoalId, pessoal.getId()).alertas().getMembro().getRendimentoMensal());

        servico.guardarPreferenciasPersistidas(grupoId, grupo.getId(), null, null, 80, 100, true);
        var limpo = servico.consultarPreferenciasPersistidas(grupoId, grupo.getId()).alertas().getMembro();
        assertNull(limpo.getTipoTrabalhador());
        assertNull(limpo.getRendimentoMensal());
    }

    @Test
    void falhaNaGravacaoDosAlertasReverteORendimentoDoMembro() throws Exception {
        var auth = autenticacao();
        auth.registarContaPersistida("Titular", EMAIL, SENHA);
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var membro = auth.consultarParticipacaoPessoalPersistida();
        var grupo = membro.getAgregado().getId();
        var id = membro.getId();
        var servico = AgregadoService.paraMySql(auth);
        var anterior = new BigDecimal("1200.00");
        var novo = new BigDecimal("1400.00");
        servico.guardarPreferenciasPersistidas(grupo, id, null, anterior, 80, 100, true);
        var inicial = servico.consultarPreferenciasPersistidas(grupo, id).alertas();
        assertNotNull(inicial.getId());

        // Outra ligação bloqueia só a segunda escrita, depois de atualizar o membro.
        try (var configurar = base.createStatement()) {
            configurar.execute("SET DEFAULT_LOCK_TIMEOUT 250");
        }
        base.setAutoCommit(false);
        try (var bloquear = base.prepareStatement("SELECT id FROM configuracao_alertas WHERE membro_id = ? FOR UPDATE")) {
            bloquear.setLong(1, id);
            try (var resultado = bloquear.executeQuery()) {
                assertTrue(resultado.next());
                var falha = assertThrows(DaoException.class, () ->
                        servico.guardarPreferenciasPersistidas(grupo, id, null, novo, 70, 90, false));
                assertEquals(50200, assertInstanceOf(SQLException.class, falha.getCause()).getErrorCode());
            }
        } finally {
            base.rollback();
            base.setAutoCommit(true);
        }

        var mantida = servico.consultarPreferenciasPersistidas(grupo, id).alertas();
        assertEquals(anterior, mantida.getMembro().getRendimentoMensal());
        assertEquals(80, mantida.getLimiarAviso());
        assertEquals(100, mantida.getLimiarExcesso());
        assertTrue(mantida.isAtivo());

        servico.guardarPreferenciasPersistidas(grupo, id, null, novo, 70, 90, false);
        var alterada = servico.consultarPreferenciasPersistidas(grupo, id).alertas();
        assertEquals(inicial.getId(), alterada.getId());
        assertEquals(novo, alterada.getMembro().getRendimentoMensal());
        assertEquals(70, alterada.getLimiarAviso());
        assertEquals(90, alterada.getLimiarExcesso());
        assertFalse(alterada.isAtivo());
    }

    @Test
    void preferenciasGuardamOsDoisLimiaresApenasNaParticipacaoDaSessao() {
        var auth = autenticacao();
        var agregado = auth.registarContaPersistida("Titular", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var membro = auth.consultarParticipacaoPessoalPersistida();
        var servico = AgregadoService.paraMySql(auth);
        var valor = new BigDecimal("1200.00");
        servico.guardarPreferenciasPersistidas(agregado.getId(), membro.getId(), null, valor, 120, 150, true);
        var dao = new ConfiguracaoAlertasDaoImpl();
        assertEquals(120, dao.procurarPorMembro(membro.getId()).orElseThrow().getLimiarAviso());
        assertThrows(IllegalArgumentException.class, () -> servico.guardarPreferenciasPersistidas(
                agregado.getId(), membro.getId(), null, null, 150, 150, true));
        var outro = autenticacao();
        outro.registarContaPersistida("Outro", "outro@example.net", SENHA);
        outro.iniciarSessaoPersistida("outro@example.net", SENHA);
        var externo = AgregadoService.paraMySql(outro);
        assertThrows(SecurityException.class, () -> externo.consultarPreferenciasPersistidas(agregado.getId(), membro.getId()));
        assertThrows(SecurityException.class, () -> externo.guardarPreferenciasPersistidas(
                agregado.getId(), membro.getId(), null, null, 50, 90, false));
        assertEquals(valor, auth.consultarParticipacaoPessoalPersistida().getRendimentoMensal());
        assertEquals(150, dao.procurarPorMembro(membro.getId()).orElseThrow().getLimiarExcesso());
        servico.guardarPreferenciasPersistidas(agregado.getId(), membro.getId(), null, valor, 70, 95, false);
        assertFalse(dao.procurarPorMembro(membro.getId()).orElseThrow().isAtivo());
    }

    @Test
    void erroNaSegundaDeTresLinhasIdentificaACelulaEPreservaOPlano() {
        var auth = autenticacao();
        var grupo = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var planos = new OrcamentoService(auth);
        var id = planos.criarOrcamento(grupo.getId(), 2026).getId();
        var tipo = inserirRubricaDespesa().getTipoRubrica();
        var valores = new java.util.LinkedHashMap<Long, BigDecimal>();
        for (int n : List.of(1, 2, 3)) {
            var rubrica = new RubricaDaoImpl().inserir(new Rubrica("Linha " + n, tipo));
            var linha = planos.adicionarLinha(id, rubrica.getId(), BigDecimal.TEN);
            valores.put(linha.getId(), BigDecimal.valueOf(120L * n));
        }
        var meio = List.copyOf(valores.keySet()).get(1);
        for (var invalido : new BigDecimal[]{null, BigDecimal.valueOf(-1), new BigDecimal("1.234")}) {
            valores.put(meio, invalido);
            var erro = assertThrows(OrcamentoService.LinhaInvalida.class, () -> planos.alterarValores(id, valores));
            assertEquals(meio, erro.linhaId());
            assertTrue(planos.consultarDetalhe(id).stream().allMatch(l -> BigDecimal.TEN.compareTo(l.getValorPrevisto()) == 0));
        }
        valores.put(meio, BigDecimal.valueOf(240));
        assertEquals(new BigDecimal("720.00"), planos.alterarValores(id, valores).totalGastos());
    }

    @Test
    void guardarVariasRubricasValidaTodasAntesDeAlterar() throws SQLException {
        var auth = autenticacao();
        var grupo = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var planos = new OrcamentoService(auth);
        var id = planos.criarOrcamento(grupo.getId(), 2026).getId();
        var tipo = inserirRubricaDespesa().getTipoRubrica();
        var dao = new RubricaDaoImpl();
        var mercado = dao.inserir(new Rubrica("Supermercado", tipo));
        var rede = dao.inserir(new Rubrica("Internet e telefone", tipo));
        var a = planos.adicionarLinha(id, mercado.getId(), BigDecimal.valueOf(120));
        var b = planos.adicionarLinha(id, rede.getId(), BigDecimal.valueOf(60));
        var valores = new java.util.LinkedHashMap<Long, BigDecimal>();
        valores.put(a.getId(), BigDecimal.valueOf(240));
        valores.put(b.getId(), BigDecimal.valueOf(-1));
        var erro = assertThrows(OrcamentoService.LinhaInvalida.class, () -> planos.alterarValores(id, valores));
        assertEquals(b.getId(), erro.linhaId());
        assertTrue(erro.getMessage().contains("Internet e telefone"));
        var outro = planos.criarOrcamento(grupo.getId(), 2027);
        var externa = planos.adicionarLinha(outro.getId(), mercado.getId(), BigDecimal.ONE);
        valores.remove(b.getId());
        valores.put(externa.getId(), BigDecimal.ONE);
        assertEquals(externa.getId(), assertThrows(OrcamentoService.LinhaInvalida.class,
                () -> planos.alterarValores(id, valores)).linhaId());
        assertEquals(new BigDecimal("180.00"), planos.calcularResumo(planos.consultarDetalhe(id)).totalGastos());
        valores.remove(externa.getId());
        assertEquals(new BigDecimal("300.00"), planos.alterarValores(id, valores).totalGastos());
        for (var linha : planos.consultarDetalhe(id)) {
            assertEquals(linha.getId().equals(a.getId()) ? new BigDecimal("20.00") : new BigDecimal("5.00"),
                    linha.getValorMensal());
        }
        valores.put(a.getId(), BigDecimal.valueOf(360));
        valores.put(b.getId(), BigDecimal.valueOf(120));
        // Força a segunda escrita a falhar depois do UPDATE bem sucedido da primeira.
        try (var sql = base.createStatement()) {
            sql.execute("ALTER TABLE linha_orcamento ADD CONSTRAINT falha_segunda CHECK (id <> "
                    + b.getId() + " OR valor_previsto <> 120)");
            assertThrows(DaoException.class, () -> planos.alterarValores(id, valores));
            assertEquals(new BigDecimal("300.00"), planos.calcularResumo(planos.consultarDetalhe(id)).totalGastos());
            sql.execute("ALTER TABLE linha_orcamento DROP CONSTRAINT falha_segunda");
        }
        planos.alterarValores(id, valores);
        assertEquals(new BigDecimal("480.00"), planos.calcularResumo(planos.consultarDetalhe(id)).totalGastos());
    }

    @Test
    void serieEntreAnosEFaturaCorrigidaUsamDataDoDocumento() {
        var auth = autenticacao();
        var pessoal = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var familia = AgregadoService.paraMySql(auth).criarAgregadoPersistido("Família Silva").getAgregado();
        var rubrica = inserirRubricaDespesa();
        var planos = new OrcamentoService(auth);
        for (int ano : List.of(2026, 2027)) {
            var id = planos.criarOrcamento(familia.getId(), ano).getId();
            planos.adicionarLinha(id, rubrica.getId(), BigDecimal.valueOf(1200));
            planos.confirmarOrcamento(id);
        }
        var movimentos = new MovimentoService(auth);
        var dezembro = LocalDate.of(2026, 12, 31);
        var janeiro = dezembro.plusMonths(1);
        var mensal = new PeriodicidadeDaoImpl().listarTodos().stream()
                .filter(p -> "Mensal".equalsIgnoreCase(p.getDesignacao())).findFirst().orElseThrow();
        movimentos.registarSerie(familia, rubrica, BigDecimal.TEN, "Mensalidade", null, false,
                mensal.getId(), dezembro, janeiro, janeiro, new DespesaRecorrenteService(true));
        var faturas = new RegistoFaturaService(auth);
        var compra = faturas.guardarComDocumento(() -> faturas.registarComFornecedor(familia.getId(),
                "123456789", "Loja", "47111", fornecedor -> movimentos.registarMovimento(familia, rubrica,
                        BigDecimal.valueOf(30), dezembro, "Compra", "Loja Central", false, fornecedor)),
                "teste.pdf", "/teste/teste.pdf");
        verificarPeriodo(auth, familia.getId(), dezembro, 2, 40);
        var csv = new ExportarMovimentosService(new ConsultaMovimentoService(auth)).exportar(familia.getId(),
                new FiltroMovimentos().periodo(dezembro.withDayOfMonth(1), dezembro)).getConteudo();
        assertTrue(csv.contains(";Nome comercial;Fornecedor;NIF fornecedor;"));
        assertTrue(csv.contains(";Compra;Loja Central;Loja;123456789;"));
        assertTrue(csv.contains(";Mensalidade;;;;"));
        assertEquals(2, csv.lines().filter(l -> l.startsWith("31/12/2026;")).count());
        verificarPeriodo(auth, familia.getId(), janeiro, 1, 10);
        movimentos.alterarMovimento(compra, rubrica, compra.getValor(), janeiro, "Compra", "Loja Central", false);
        verificarPeriodo(auth, familia.getId(), dezembro, 1, 10);
        verificarPeriodo(auth, familia.getId(), janeiro, 2, 40);
        assertTrue(faturas.consultarReferenciaPdf(familia.getId(), compra.getId()).isPresent());
        var dao = new MovimentoDaoImpl();
        assertEquals("123456789", dao.procurarPorId(compra.getId()).orElseThrow().getFornecedor().getNif());
        assertTrue(dao.listarPorAgregado(pessoal.getId()).isEmpty());
    }

    @Test
    void passagemDeAnoMantemOrcamentosSeparadosAposNovoLogin() {
        var auth = autenticacao();
        var pessoal = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var familia = AgregadoService.paraMySql(auth).criarAgregadoPersistido("Família Silva").getAgregado();
        var rubrica = inserirRubricaDespesa();
        var planos = new OrcamentoService(auth);
        var dezembro = LocalDate.of(2026, 12, 31);
        var janeiro = dezembro.plusDays(1);
        for (var grupo : List.of(pessoal, familia)) {
            for (int ano : List.of(2026, 2027)) {
                var plano = planos.criarOrcamento(grupo.getId(), ano);
                planos.adicionarLinha(plano.getId(), rubrica.getId(), new BigDecimal("1200"));
                planos.confirmarOrcamento(plano.getId());
            }
        }
        assertThrows(IllegalStateException.class, () -> planos.criarOrcamento(familia.getId(), 2027));
        var registo = new MovimentoService(auth);
        var compra = registo.registarMovimento(familia, rubrica, BigDecimal.valueOf(100), dezembro, "Compra", null, false);
        registo.registarMovimento(familia, rubrica, BigDecimal.valueOf(20), janeiro, "Casa", null, true);
        registo.registarMovimento(pessoal, rubrica, BigDecimal.valueOf(7), janeiro, "Pessoal", null, true);

        var nova = autenticacao();
        nova.iniciarSessaoPersistida(EMAIL, SENHA);
        verificarPeriodo(nova, familia.getId(), dezembro, 1, 100);
        verificarPeriodo(nova, familia.getId(), janeiro, 1, 20);
        verificarPeriodo(nova, pessoal.getId(), dezembro, 0, 0);
        verificarPeriodo(nova, pessoal.getId(), janeiro, 1, 7);
        var consulta = new ConsultaMovimentoService(nova);
        var atual = consulta.consultarMovimento(familia.getId(), compra.getId());
        new MovimentoService(nova).alterarMovimento(atual, rubrica, atual.getValor(), janeiro, "Compra", null, false);
        verificarPeriodo(nova, familia.getId(), dezembro, 0, 0);
        verificarPeriodo(nova, familia.getId(), janeiro, 2, 120);
        verificarPeriodo(nova, pessoal.getId(), janeiro, 1, 7);
        assertEquals(janeiro, consulta.consultarMovimento(familia.getId(), compra.getId()).getDataDocumento());
    }

    private void verificarPeriodo(AuthService auth, Long grupo, LocalDate data, int quantidade, int total) {
        var mes = YearMonth.from(data);
        var plano = new OrcamentoService(auth).consultarParaGestao(grupo, mes.getYear()).orElseThrow();
        var csv = new ExportarMovimentosService(new ConsultaMovimentoService(auth)).exportar(grupo,
                new FiltroMovimentos().periodo(mes.atDay(1), mes.atEndOfMonth()));
        assertEquals(quantidade, csv.getQuantidade());
        var analise = new com.gestaofinanceira.controller.analise.AnaliseService().doMes(plano.getAgregado(), mes,
                new MovimentoDaoImpl().listarPorAgregado(grupo), List.of());
        var esperado = BigDecimal.valueOf(total);
        assertEquals(0, esperado.compareTo(analise.gastos()));
        assertEquals(0, esperado.compareTo(csv.getMovimentos().stream().map(Movimento::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add)));
        var execucao = ExportarExecucaoService.comMySql(auth).exportar(plano.getId(), true);
        assertEquals(0, esperado.compareTo(execucao.getMeses().get(mes.getMonthValue() - 1).gastos()));
        assertEquals(0, esperado.compareTo(execucao.getTotaisDoAno().gastos()));
    }

    @Test
    void execucaoExportaOsTotaisDoAnoEAsDozeParcelasMensais() {
        var auth = autenticacao();
        var agregado = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var rubrica = inserirRubricaDespesa();
        var planos = new OrcamentoService(auth);
        var plano = planos.criarOrcamento(agregado.getId(), 2026);
        planos.adicionarLinha(plano.getId(), rubrica.getId(), new BigDecimal("120.00"));
        new MovimentoService(auth).registarMovimento(agregado, rubrica, BigDecimal.TEN,
                LocalDate.of(2026, 3, 5), "Compra", null, true, null);

        var servico = ExportarExecucaoService.comMySql(auth);
        var anual = servico.exportar(plano.getId(), false);
        assertEquals(1, anual.getLinhas());
        assertEquals(0, BigDecimal.TEN.compareTo(anual.getTotaisDoAno().gastos()));
        assertEquals(0, new BigDecimal("120").compareTo(anual.getTotaisDoAno().gastosOrcamentados()));
        var mensal = servico.exportar(plano.getId(), true);
        assertEquals(12, mensal.getLinhas());
        assertEquals(13, mensal.getConteudo().lines().count());
        assertThrows(SecurityException.class,
                () -> ExportarExecucaoService.comMySql(autenticacao()).exportar(plano.getId(), false));
    }

    @Test
    void falhaNoAnexoReverteFornecedorEMovimentoEPermiteRepetir() {
        var auth = autenticacao();
        var casa = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var rubrica = inserirRubricaDespesa();
        var faturas = new RegistoFaturaService(auth);
        var movimentos = new MovimentoService(auth);
        var documentos = new DocumentoPdfDaoImpl();
        var fornecedores = new FornecedorDaoImpl();
        var dao = new MovimentoDaoImpl();
        String nif = "123456789";
        Supplier<Movimento> registar = () -> faturas.registarComFornecedor(
                casa.getId(), nif, "Loja de teste", "47111", fornecedor -> {
                    var compra = movimentos.registarMovimentoComAlerta(casa, rubrica, BigDecimal.TEN,
                            LocalDate.now(), "Compra", null, false, fornecedor).movimento();
                    assertTrue(dao.procurarPorId(compra.getId()).isPresent());
                    assertTrue(fornecedores.procurarPorNif(nif).isPresent());
                    return compra;
                });

        String longo = "a".repeat(501);
        var erro = assertThrows(IllegalArgumentException.class,
                () -> faturas.guardarComDocumento(registar, "compra.pdf", longo));
        assertTrue(erro.getMessage().contains("500"));
        assertTrue(documentos.listarTodos().isEmpty());
        assertTrue(dao.listarPorAgregado(casa.getId()).isEmpty());
        assertTrue(fornecedores.procurarPorNif(nif).isEmpty());

        var compra = faturas.guardarComDocumento(registar, "compra.pdf", "/teste/compra.pdf");
        var novaSessao = autenticacao();
        novaSessao.iniciarSessaoPersistida(EMAIL, SENHA);
        var referencia = new RegistoFaturaService(novaSessao)
                .consultarReferenciaPdf(casa.getId(), compra.getId()).orElseThrow();
        assertEquals("/teste/compra.pdf", referencia.caminho());
        assertEquals(rubrica.getId(), faturas.sugerirPorCae(casa.getId(), "47111").orElseThrow().getId());
        var sugestao = new RegistoFaturaService(novaSessao).classificarFatura(casa.getId(), nif,
                "74100", java.util.List.of(), new RubricaDaoImpl().listarAtivas(), null).orElseThrow();
        assertEquals(rubrica.getId(), sugestao.rubrica().getId());
        assertEquals("Histórico do fornecedor", sugestao.origem());
        assertTrue(faturas.sugerirPorCae(casa.getId(), "99999").isEmpty());
        assertEquals(Boolean.FALSE, dao.procurarPorId(compra.getId()).orElseThrow().isNecessario());
        assertEquals(nif, dao.procurarPorId(compra.getId()).orElseThrow().getFornecedor().getNif());
        assertEquals(1, fornecedores.listarTodos().size());
        assertEquals(1, documentos.listarTodos().size());
    }

    @Test
    void fechoNoutraSessaoBloqueiaEntradaSaidaESerieAteReabrir() {
        var auth = autenticacao();
        var casa = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var outra = autenticacao();
        outra.iniciarSessaoPersistida(EMAIL, SENHA);
        var servico = new MovimentoService(auth);
        var rubrica = inserirRubricaDespesa();
        var dia = LocalDate.of(2026, 2, 1);
        var mes = YearMonth.from(dia);
        var antes = dia.minusDays(1);
        var compra = servico.registarMovimento(casa, rubrica, BigDecimal.TEN, dia, "Compra", null, true);
        var livre = servico.registarMovimento(casa, rubrica, BigDecimal.ONE, antes, "Livre", null, false);
        var recorrencias = new DespesaRecorrenteService(true);
        var fechos = new FechoService(recorrencias, outra);
        var agora = mes.atEndOfMonth().atTime(20, 0);
        var dao = new MovimentoDaoImpl();
        var historico = new FechoMensalDaoImpl();
        assertTrue(historico.listarPorAgregado(casa.getId()).isEmpty());
        assertThrows(IllegalStateException.class, () -> fechos.fecharMes(casa.getId(), mes.plusMonths(1), agora));
        fechos.fecharMes(casa.getId(), mes, agora);
        var bloqueios = historico.listarPorAgregado(casa.getId());
        assertFalse(fechos.podeAlterar(casa, dia, bloqueios, List.of()));
        assertEquals(new FechoService.BloqueioPeriodo(dia, true, FechoService.AcaoFecho.REABRIR_MES),
                fechos.consultarBloqueio(casa.getId(), dia, antes).orElseThrow());
        assertEquals(new FechoService.BloqueioPeriodo(dia, false, FechoService.AcaoFecho.REABRIR_MES),
                fechos.consultarBloqueio(casa.getId(), antes, dia).orElseThrow());
        assertTrue(fechos.podeAlterar(casa, antes, bloqueios, List.of()));
        assertThrows(IllegalArgumentException.class, () -> servico.registarMovimento(casa, rubrica,
                BigDecimal.ONE, mes.atEndOfMonth(), "Outra", null, false));
        assertThrows(IllegalArgumentException.class, () -> servico.alterarMovimento(livre, rubrica,
                BigDecimal.ONE, dia, "Entrada", null, false));
        assertThrows(IllegalArgumentException.class, () -> servico.alterarMovimento(compra, rubrica,
                BigDecimal.TEN, antes, "Saída", null, false));
        assertThrows(IllegalArgumentException.class, () -> servico.eliminarMovimento(compra));
        var mensal = new PeriodicidadeDaoImpl().listarTodos().get(0);
        assertThrows(IllegalArgumentException.class, () -> servico.registarSerie(casa, rubrica, BigDecimal.ONE,
                "Série", null, false, mensal.getId(), dia.minusMonths(1), dia.plusMonths(1), dia, recorrencias));
        assertEquals(2, dao.listarPorAgregado(casa.getId()).size());
        assertTrue(dao.procurarPorId(compra.getId()).orElseThrow().isNecessario());
        fechos.reabrirMes(casa.getId(), mes, agora.plusMinutes(1));
        assertTrue(fechos.consultarBloqueio(casa.getId(), antes, dia).isEmpty());
        assertTrue(fechos.podeAlterar(casa, dia, historico.listarPorAgregado(casa.getId()), List.of()));
        var atual = dao.procurarPorId(compra.getId()).orElseThrow();
        servico.alterarMovimento(atual, rubrica, BigDecimal.TEN, dia, "Revista", null, false);
        assertEquals(Boolean.FALSE, dao.procurarPorId(compra.getId()).orElseThrow().isNecessario());
    }

    @Test
    void despesaNaoNecessariaPersistidaContaComoSuperflua() {
        var auth = autenticacao();
        var casa = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var rubrica = inserirRubricaDespesa();
        var dia = LocalDate.now();
        var servico = new MovimentoService(auth);
        var compra = servico.registarMovimento(casa, rubrica, BigDecimal.TEN, dia, "Lazer", null, false);
        var outra = servico.registarMovimento(casa, rubrica, BigDecimal.ONE, dia, "Essencial", null, true);
        var dao = new MovimentoDaoImpl();
        var gravada = dao.procurarPorId(compra.getId()).orElseThrow();
        assertFalse(gravada.isNecessario());
        var totais = new com.gestaofinanceira.controller.analise.AnaliseService().doMes(casa,
                java.time.YearMonth.from(dia), java.util.List.of(gravada, dao.procurarPorId(outra.getId()).orElseThrow()),
                java.util.List.of());
        assertEquals(0, BigDecimal.TEN.compareTo(totais.gastosSuperfluos()));
        assertEquals(0, new BigDecimal("11").compareTo(totais.gastos()));
    }

    @Test
    void edicaoAntigaNaoSubstituiUmaAlteracaoFeitaNoutraSessao() {
        var primeira = autenticacao();
        var casa = primeira.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        primeira.iniciarSessaoPersistida(EMAIL, SENHA);
        var segunda = autenticacao();
        segunda.iniciarSessaoPersistida(EMAIL, SENHA);
        var rubrica = inserirRubricaDespesa();
        var dia = LocalDate.now();
        var servico = new MovimentoService(primeira);
        var outro = new MovimentoService(segunda);
        var compra = servico.registarMovimento(casa, rubrica, BigDecimal.TEN, dia, "Inicial", null, true);
        var versaoAntiga = new ConsultaMovimentoService(segunda).consultarMovimento(casa.getId(), compra.getId());
        servico.alterarMovimento(compra, rubrica, BigDecimal.TEN, dia, "Atualizada", null, true);
        var erro = assertThrows(IllegalStateException.class, () ->
                outro.alterarMovimento(versaoAntiga, rubrica, BigDecimal.ONE, dia, "Antiga", null, false));
        assertTrue(erro.getMessage().contains("alterado"));
        assertThrows(IllegalStateException.class, () -> outro.eliminarMovimento(versaoAntiga));
        var atual = new ConsultaMovimentoService(segunda).consultarMovimento(casa.getId(), compra.getId());
        assertEquals("Atualizada", atual.getDescricao());
        assertEquals(0, BigDecimal.TEN.compareTo(atual.getValor()));
        outro.eliminarMovimento(atual);
        assertFalse(new MovimentoDaoImpl().procurarPorId(compra.getId()).orElseThrow().isAtivo());
    }

    @Test
    void notaAlteradaNoutraSessaoReverteEdicaoDoMovimento() {
        var auth = autenticacao();
        var casa = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var rubrica = inserirRubricaDespesa();
        var dia = LocalDate.now();
        var servico = new MovimentoService(auth);
        var compra = RegistoMovimento.comNota("Inicial", () ->
                servico.registarMovimento(casa, rubrica, BigDecimal.TEN, dia, "Original", null, true));
        RegistoMovimento.comNota("Revista", "Inicial", () ->
                servico.alterarMovimento(compra, rubrica, BigDecimal.TEN, dia, "Original", null, true));
        var erro = assertThrows(IllegalStateException.class, () -> RegistoMovimento.comNota("Antiga", "Inicial", () ->
                servico.alterarMovimento(compra, rubrica, BigDecimal.ONE, dia, "Outro", null, true)));
        assertTrue(erro.getMessage().contains("nota"));
        var detalhe = new ConsultaMovimentoService(auth).consultarInformacao(casa.getId(), compra.getId());
        assertEquals("Revista", detalhe.nota());
        assertEquals("Original", detalhe.movimento().getDescricao());
        assertEquals(0, BigDecimal.TEN.compareTo(detalhe.movimento().getValor()));
    }

    @Test
    void segundoPdfReverteEdicaoSemSubstituirOPrimeiro() {
        var auth = autenticacao();
        var casa = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var rubrica = inserirRubricaDespesa();
        var movimentos = new MovimentoService(auth);
        var faturas = new RegistoFaturaService(auth);
        var dia = LocalDate.now();
        var compra = movimentos.registarMovimento(casa, rubrica, BigDecimal.TEN, dia, "Original", null, true);
        faturas.anexarDocumento(compra, "original.pdf", "/teste/original.pdf");
        var dao = new MovimentoDaoImpl();
        var erro = assertThrows(IllegalStateException.class, () -> faturas.guardarComDocumento(() -> {
            var editado = movimentos.alterarMovimento(compra, rubrica, BigDecimal.ONE, dia, "Alterado", null, false);
            assertEquals("Alterado", dao.procurarPorId(compra.getId()).orElseThrow().getDescricao());
            return editado;
        }, "outro.pdf", "/teste/outro.pdf"));
        assertTrue(erro.getMessage().contains("já tem um documento"));
        var anterior = dao.procurarPorId(compra.getId()).orElseThrow();
        assertEquals("Original", anterior.getDescricao());
        assertEquals(0, BigDecimal.TEN.compareTo(anterior.getValor()));
        assertEquals("original.pdf", faturas.consultarReferenciaPdf(casa.getId(), compra.getId())
                .orElseThrow().nomeFicheiro());

        var terceiro = autenticacao();
        terceiro.registarContaPersistida("Outra conta", "outra@example.net", SENHA);
        terceiro.iniciarSessaoPersistida("outra@example.net", SENHA);
        assertThrows(SecurityException.class, () -> new RegistoFaturaService(terceiro)
                .consultarReferenciaPdf(casa.getId(), compra.getId()));
    }

    @Test
    void historicoAceitaUmSoLimiteDeDataEReleAsReferenciasNaConsultaSeguinte() {
        var auth = autenticacao();
        var agregado = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var rubrica = inserirRubricaDespesa();
        var loja = new FornecedorDaoImpl().inserir(new Fornecedor("123456789", "Loja de teste", "47111"));
        var data = LocalDate.of(2026, 3, 5);
        var registo = new MovimentoService(auth);
        var antiga = registo.registarMovimento(agregado, rubrica, BigDecimal.TEN,
                data.minusDays(1), "Anterior", null, true, loja);
        var recente = registo.registarMovimento(agregado, rubrica, BigDecimal.ONE,
                data, "Recente", null, false, loja);
        var consulta = new ConsultaMovimentoService(auth);
        var id = agregado.getId();
        var desde = consulta.consultar(id, data, null, null, null, null, null, false, null);
        assertEquals(1, desde.size());
        assertEquals(recente.getId(), desde.get(0).getId());
        var ate = consulta.consultar(id, null, data.minusDays(1), null, null, null, null, null, null);
        assertEquals(1, ate.size());
        assertEquals(antiga.getId(), ate.get(0).getId());
        assertEquals(recente.getId(), consulta.consultarUltimoMovimentoDoFornecedor(id, loja.getNif())
                .orElseThrow().getId());

        rubrica.setNome("Compras");
        assertTrue(new RubricaDaoImpl().atualizarNomeEEstado(rubrica));
        recente.setVisivel(false);
        var dao = new MovimentoDaoImpl();
        assertTrue(dao.atualizar(recente));
        assertEquals(2, dao.listarPorAgregado(id).size());
        var visiveis = consulta.consultar(id, null, null, null, null, null, null, null, null);
        assertEquals(1, visiveis.size());
        assertEquals("Compras", visiveis.get(0).getRubrica().getNome());
        assertEquals("Alimentação", ate.get(0).getRubrica().getNome());
        assertEquals(antiga.getId(), consulta.consultarUltimoMovimentoDoFornecedor(id, loja.getNif())
                .orElseThrow().getId());
    }

    @Test
    void historicoEExportacaoPartilhamOsMovimentosFiltrados(@TempDir Path pasta) throws Exception {
        var auth = autenticacao();
        var agregado = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var autor = auth.consultarParticipacaoPessoalPersistida().getUtilizador();
        var rubrica = inserirRubricaDespesa();
        var loja = new FornecedorDaoImpl().inserir(new Fornecedor("123456789", "Loja de teste", "47111"));
        var data = LocalDate.of(2026, 3, 5);
        var movimentos = new MovimentoService(auth);
        var compra = movimentos.registarMovimento(agregado, rubrica, new BigDecimal("7.00"),
                data, "Compra principal", null, true, loja);
        movimentos.registarMovimento(agregado, rubrica, new BigDecimal("3.00"),
                data, "Compra opcional", null, false, loja);
        movimentos.registarMovimento(agregado, rubrica, new BigDecimal("2.00"),
                data, "Compra sem fornecedor", null, true);
        movimentos.registarMovimento(agregado, rubrica, new BigDecimal("4.00"),
                data.minusDays(1), "Compra anterior", null, true, loja);

        var filtro = new FiltroMovimentos().periodo(data, data).autor(autor).tipo(TipoRubrica.GASTO)
                .fornecedor(loja).necessario(true).rubrica(rubrica).pesquisa("Compra");
        var servico = new ExportarMovimentosService(new ConsultaMovimentoService(auth));
        var resultado = servico.exportar(agregado.getId(), filtro);
        assertEquals(1, resultado.getQuantidade());
        assertEquals(compra.getId(), resultado.getMovimentos().get(0).getId());
        var ficheiro = servico.guardar(resultado, pasta.resolve("movimentos.csv"));
        var texto = Files.readString(ficheiro);
        assertEquals(resultado.getConteudo(), texto);
        assertTrue(texto.contains("Compra principal"));
        assertFalse(texto.contains("Compra opcional"));
        assertFalse(texto.contains("Compra sem fornecedor"));
        assertFalse(texto.contains("Compra anterior"));
        filtro.tipo(TipoRubrica.RENDIMENTO);
        assertTrue(servico.exportar(agregado.getId(), filtro).isVazio());
    }

    @Test
    void limitesPredefinidosAplicamSeAoRegistoEFechoSemApagarOsPersonalizados() {
        var auth = autenticacao();
        var casa = auth.registarContaPersistida("Titular", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var membro = auth.consultarParticipacaoPessoalPersistida();
        var preferencias = AgregadoService.paraMySql(auth);
        preferencias.guardarPreferenciasPersistidas(casa.getId(), membro.getId(), null, null, 120, 150, false);
        var mes = YearMonth.now().minusMonths(1);
        var rubrica = inserirRubricaDespesa();
        var planos = new OrcamentoService(auth);
        var plano = planos.criarOrcamento(casa.getId(), mes.getYear());
        planos.adicionarLinha(plano.getId(), rubrica.getId(), new BigDecimal("120.00"));
        planos.confirmarOrcamento(plano.getId());
        var movimentos = new MovimentoService(auth);
        var aviso = movimentos.registarMovimentoComAlerta(casa, rubrica, new BigDecimal("8.00"),
                mes.atDay(1), "Aviso", null, true, null);
        var excesso = movimentos.registarMovimentoComAlerta(casa, rubrica, new BigDecimal("2.00"),
                mes.atDay(2), "Excesso", null, true, null);
        assertEquals(2, AvisosFinanceiros.historico(auth, null).avisos().size());
        assertTrue(AvisosFinanceiros.historico(auth, null).avisos().get(0).mensagem().contains(excesso.mensagem()));
        assertEquals(Alerta.Tipo.AVISO, aviso.alerta().orElseThrow().tipo());
        assertEquals(Alerta.Tipo.EXCESSO, excesso.alerta().orElseThrow().tipo());
        var fechos = new FechoService(new DespesaRecorrenteService(true), auth);
        var agora = LocalDateTime.now().withNano(0);
        var fechado = fechos.fecharMes(casa.getId(), mes, agora);
        assertEquals(1, fechado.excessosPorJustificar().size());
        assertEquals(excesso.movimento().getId(), fechado.excessosPorJustificar().get(0).getId());
        var guardada = preferencias.consultarPreferenciasPersistidas(casa.getId(), membro.getId()).alertas();
        assertFalse(guardada.isAtivo());
        assertEquals(120, guardada.getLimiarAviso());
        assertEquals(150, guardada.getLimiarExcesso());
        fechos.reabrirMes(casa.getId(), mes, agora.plusMinutes(1));
        preferencias.guardarPreferenciasPersistidas(casa.getId(), membro.getId(), null, null, 120, 150, true);
        assertTrue(fechos.fecharMes(casa.getId(), mes, agora.plusMinutes(2)).excessosPorJustificar().isEmpty());
    }

    @Test
    void alertasDoRegistoUsamOsLimiaresEOMesDosMovimentosGuardados() {
        var auth = autenticacao();
        var agregado = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var membro = auth.consultarParticipacaoPessoalPersistida();
        new ConfiguracaoAlertasDaoImpl().inserir(new ConfiguracaoAlertas(membro, 60, 90));

        var rubrica = inserirRubricaDespesa();
        var data = LocalDate.of(2026, 3, 5);
        var orcamentos = new OrcamentoService(auth);
        var plano = orcamentos.criarOrcamento(agregado.getId(), data.getYear());
        orcamentos.adicionarLinha(plano.getId(), rubrica.getId(), new BigDecimal("120.00"));
        orcamentos.confirmarOrcamento(plano.getId());

        var movimentos = new MovimentoService(auth);
        movimentos.registarMovimento(agregado, rubrica, new BigDecimal("7.00"),
                data.minusMonths(1), "Despesa do mês anterior", null, true);
        movimentos.registarMovimento(agregado, rubrica, new BigDecimal("5.00"),
                data, "Despesa já registada", null, true);
        var aviso = movimentos.registarMovimentoComAlerta(agregado, rubrica, new BigDecimal("1.00"),
                data, "Despesa que atinge o aviso", null, true, null);
        var excesso = movimentos.registarMovimentoComAlerta(agregado, rubrica, new BigDecimal("3.00"),
                data, "Despesa que atinge o excesso", null, true, null);
        var depoisDoExcesso = movimentos.registarMovimentoComAlerta(agregado, rubrica, new BigDecimal("1.00"),
                data, "Despesa após o excesso", null, true, null);
        var semOrcamento = new RubricaDaoImpl().inserir(new Rubrica("Outros gastos", rubrica.getTipoRubrica()));
        var foraDoOrcamento = movimentos.registarMovimentoComAlerta(agregado, semOrcamento, new BigDecimal("12.00"),
                data, "Despesa sem previsão", null, true, null);

        assertEquals(Alerta.Tipo.AVISO, aviso.alerta().orElseThrow().tipo());
        assertEquals(Alerta.Tipo.EXCESSO, excesso.alerta().orElseThrow().tipo());
        assertTrue(depoisDoExcesso.alerta().isEmpty());
        assertEquals(Alerta.Tipo.SEM_ORCAMENTO, foraDoOrcamento.alerta().orElseThrow().tipo());
        assertTrue(new MovimentoDaoImpl().procurarPorId(excesso.movimento().getId()).isPresent());

        var alertas = new AlertaService();
        var lista = new MovimentoDaoImpl().listarPorAgregado(agregado.getId());
        var mes = YearMonth.from(data);
        var detalhe = alertas.movimentosDaRubrica(agregado, rubrica, mes, lista);
        assertEquals(4, detalhe.size());
        assertEquals(new BigDecimal("10.00"), alertas.gastoDoMes(agregado, rubrica, mes, detalhe));
        var outros = alertas.movimentosDaRubrica(agregado, semOrcamento, mes, lista);
        assertEquals(1, outros.size());
        assertEquals(foraDoOrcamento.movimento().getId(), outros.get(0).getId());
    }

    private Rubrica inserirRubricaDespesa() {
        var tipo = new TipoRubricaDaoImpl().listarTodos().stream()
                .filter(t -> TipoRubrica.GASTO.equals(t.getDesignacao())).findFirst().orElseThrow();
        return new RubricaDaoImpl().inserir(new Rubrica("Alimentação", tipo));
    }

    @Test
    void alteracaoAntigaDasPreferenciasNaoReabreParticipacaoEncerrada() {
        var auth = autenticacao();
        auth.registarContaPersistida("Conta de teste", EMAIL, SENHA);
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var dao = new MembroDaoImpl();
        var preferencias = auth.consultarParticipacaoPessoalPersistida();
        var encerramento = dao.procurarPorId(preferencias.getId()).orElseThrow();

        preferencias.setRendimentoMensal(new BigDecimal("1250.00"));
        assertTrue(dao.atualizar(preferencias));
        var estado = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Removido").orElseThrow();
        encerramento.registarSaida(estado, LocalDateTime.now().withNano(0).plusSeconds(1));
        assertTrue(dao.guardarEstadoParticipacao(encerramento));
        preferencias.setRendimentoMensal(new BigDecimal("1500.00"));
        assertFalse(dao.atualizar(preferencias));

        var guardada = dao.procurarPorId(preferencias.getId()).orElseThrow();
        assertEquals(new BigDecimal("1250.00"), guardada.getRendimentoMensal());
        assertEquals("Removido", guardada.getEstadoParticipacao().getDesignacao());
        assertEquals(encerramento.getDataSaida(), guardada.getDataSaida());
    }

    @Test
    void gestaoDeFaqsRespeitaOBloqueioDaContaEVisibilidadePublica() throws Exception {
        var auth = autenticacao();
        GestaoContasService.paraMySql(auth)
                .criarPrimeiroAdministradorPersistido("Administrador", "admin@example.net", null, SENHA);
        var admin = auth.iniciarSessaoPersistida("admin@example.net", SENHA);
        var categorias = new CategoriaAjudaDaoImpl();
        var pai = categorias.inserir(new CategoriaAjuda("Ajuda", null));
        var filha = categorias.inserir(new CategoriaAjuda("Orçamento", pai));
        var gestao = new AjudaESuporteService(auth, null);
        var publica = AjudaESuporteService.consultaPublica();

        var faq = gestao.criarFaq(admin, filha.getId(), "Como confirmar?", "Abre o detalhe do orçamento.");
        assertEquals(1, publica.consultarFaqs(null, filha.getId(), "confirmar", false).size());
        var consulta = publica.consultarAjuda(null, pai.getId(), "confirmar", false);
        assertEquals(2, consulta.categorias().size());
        assertTrue(consulta.perguntas().isEmpty());
        assertTrue(publica.responderChatbot("confirmar").contains("Abre o detalhe do orçamento."));
        assertThrows(SecurityException.class, () -> publica.consultarAjuda(null, null, "", true));
        gestao.editarFaq(admin, faq.getId(), filha.getId(), "Quando confirmar?", "Quando as rubricas estiverem prontas.");
        gestao.alternarAtivoFaq(admin, faq.getId());
        assertTrue(publica.procurarFaqPorId(null, faq.getId()).isEmpty());
        assertFalse(publica.responderChatbot("confirmar").contains("Quando confirmar?"));
        assertEquals("Quando confirmar?", gestao.procurarFaqPorId(admin, faq.getId()).orElseThrow().getPergunta());
        gestao.alternarAtivoFaq(admin, faq.getId());
        assertTrue(categorias.eliminar(pai.getId()));
        assertTrue(publica.consultarAjuda(null, null, "", false).categorias().isEmpty());
        assertTrue(publica.responderChatbot("confirmar").startsWith("Não encontrei"));
        assertTrue(publica.procurarFaqPorId(null, faq.getId()).isEmpty());

        try (var configurar = base.createStatement()) {
            configurar.execute("SET DEFAULT_LOCK_TIMEOUT 250");
        }
        base.setAutoCommit(false);
        try (var desativar = base.prepareStatement("UPDATE utilizador SET ativo = FALSE WHERE id = ?")) {
            desativar.setLong(1, admin.getUtilizador().getId());
            assertEquals(1, desativar.executeUpdate());
            var falha = assertThrows(DaoException.class, () -> gestao.alternarAtivoFaq(admin, faq.getId()));
            assertEquals(50200, assertInstanceOf(SQLException.class, falha.getCause()).getErrorCode());
            base.commit();
        } finally {
            base.rollback();
            base.setAutoCommit(true);
        }
        assertThrows(SecurityException.class, () -> gestao.alternarAtivoFaq(admin, faq.getId()));
    }

    @Test
    void consultaDeBloqueioRespeitaParticipacaoEPapel() {
        var autor = autenticacao();
        autor.registarContaPersistida("Autor", "autor@example.net", SENHA);
        autor.iniciarSessaoPersistida("autor@example.net", SENHA);
        var agregado = AgregadoService.paraMySql(autor).criarAgregadoPersistido("Casa").getAgregado();
        var membroAuth = autenticacao();
        var membroConta = membroAuth.registarContaPersistida("Membro", EMAIL, SENHA);
        var membro = membroAuth.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        var papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Membro").orElseThrow();
        var estado = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        new MembroDaoImpl().inserir(new Membro(membro, agregado, papel, estado));

        var dia = LocalDate.of(2026, 3, 5);
        var gestor = new FechoService(new DespesaRecorrenteService(true), autor);
        var consulta = new FechoService(new DespesaRecorrenteService(true), membroAuth);
        assertThrows(SecurityException.class, () -> gestor.consultarBloqueio(membroConta.getAgregado().getId(), null, dia));
        gestor.fecharMes(agregado.getId(), YearMonth.from(dia), dia.atTime(12, 0));
        assertEquals(FechoService.AcaoFecho.CONTACTAR_GESTOR,
                consulta.consultarBloqueio(agregado.getId(), null, dia).orElseThrow().acao());
        gestor.reabrirMes(agregado.getId(), YearMonth.from(dia), dia.atTime(13, 0));
        assertTrue(consulta.consultarBloqueio(agregado.getId(), null, dia).isEmpty());
    }

    @Test
    void listaDeParcelasSoMostraAsPendentesEVisiveisDaContaNoAgregado() {
        var autor = autenticacao();
        autor.registarContaPersistida("Autor", "autor@example.net", SENHA);
        autor.iniciarSessaoPersistida("autor@example.net", SENHA);
        var agregado = AgregadoService.paraMySql(autor).criarAgregadoPersistido("Casa").getAgregado();
        var membroAuth = autenticacao();
        var membroConta = membroAuth.registarContaPersistida("Membro", EMAIL, SENHA);
        var membro = membroAuth.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        var papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Membro").orElseThrow();
        var estado = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        new MembroDaoImpl().inserir(new Membro(membro, agregado, papel, estado));

        var data = LocalDate.of(2026, 3, 5);
        var rubrica = inserirRubricaDespesa();
        var movimentos = new MovimentoService(autor);
        var total = new BigDecimal("100.01");
        reverterDepoisDe(() -> {
            var compra = movimentos.registarDespesaDivididaPorIgual(agregado, rubrica, total, data,
                    "Compra partilhada", null, false, null, List.of(membro));
            assertEquals(1, new DespesaDivididaDaoImpl().listarPorMovimento(compra.movimento().getId()).size());
        });
        assertTrue(new DespesaDivididaDaoImpl().listarTodos().isEmpty());
        assertTrue(new MovimentoDaoImpl().listarPorAgregado(agregado.getId()).isEmpty());

        var resultado = movimentos.registarDespesaDivididaPorIgual(agregado, rubrica, total, data,
                "Compra partilhada", null, false, null, List.of(membro));
        var gravadas = new MovimentoDaoImpl().listarPorAgregado(agregado.getId());
        assertEquals(1, gravadas.size());
        assertEquals(Boolean.FALSE, gravadas.get(0).isNecessario());
        var pessoalAutor = autor.consultarParticipacaoPessoalPersistida().getAgregado();
        var daoMovimentos = new MovimentoDaoImpl();
        assertTrue(daoMovimentos.listarPorAgregado(pessoalAutor.getId()).isEmpty());
        assertTrue(daoMovimentos.listarPorAgregado(membroConta.getAgregado().getId()).isEmpty());
        var analise = new com.gestaofinanceira.controller.analise.AnaliseService();
        assertEquals(total, analise.doMes(agregado, YearMonth.from(data), gravadas, List.of()).gastos());
        var fechos = new FechoService(new DespesaRecorrenteService(true), membroAuth);
        var agora = data.atTime(12, 0);
        assertThrows(SecurityException.class, () -> fechos.fecharMes(agregado.getId(), YearMonth.from(data), agora));
        assertThrows(SecurityException.class, () -> fechos.reabrirMes(agregado.getId(), YearMonth.from(data), agora));
        assertThrows(SecurityException.class, () -> fechos.fecharAno(agregado.getId(), data.getYear(), agora));
        var servico = new DespesaDivididaService(membroAuth);
        assertTrue(servico.listarParcelasPendentes(membroConta.getAgregado().getId()).isEmpty());
        assertTrue(new DespesaDivididaService(autor).listarParcelasPendentes(agregado.getId()).isEmpty());

        var pendentes = servico.listarParcelasPendentes(agregado.getId());
        assertEquals(1, pendentes.size());
        var parcela = pendentes.get(0);
        assertEquals(resultado.movimento().getId(), parcela.movimentoId());
        assertEquals("Compra partilhada", parcela.descricao());
        assertTrue(parcela.podeRecusar());
        assertEquals(total, parcela.valor());

        var dao = new MovimentoDaoImpl();
        var movimento = dao.procurarPorId(parcela.movimentoId()).orElseThrow();
        movimento.setVisivel(false);
        assertTrue(dao.atualizar(movimento));
        assertTrue(servico.listarParcelasPendentes(agregado.getId()).isEmpty());
        assertThrows(SecurityException.class, () -> servico.responderParcela(agregado.getId(), parcela, true));
        movimento.setVisivel(true);
        assertTrue(dao.atualizar(movimento));
        assertEquals("Rejeitada", servico.responder(movimento, false).getEstadoDespesaDividida().getDesignacao());
        assertTrue(servico.listarParcelasPendentes(agregado.getId()).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> servico.responder(movimento, false));

        var parcelas = new DespesaDivididaDaoImpl().listarPorMovimento(movimento.getId());
        assertEquals("Aprovada", parcelas.stream().filter(p -> p.getUtilizador().getEmail().equals("autor@example.net"))
                .findFirst().orElseThrow().getEstadoDespesaDividida().getDesignacao());
        assertThrows(SecurityException.class,
                () -> new DespesaDivididaService(autor).listarParcelasPendentes(membroConta.getAgregado().getId()));
    }

    @Test
    void autorTemDeReverAParcelaAposRecusaDeOutroMembro() {
        var autor = autenticacao();
        autor.registarContaPersistida("Autor", "autor@example.net", SENHA);
        autor.iniciarSessaoPersistida("autor@example.net", SENHA);
        var agregado = AgregadoService.paraMySql(autor).criarAgregadoPersistido("Casa").getAgregado();
        var membroAuth = autenticacao();
        membroAuth.registarContaPersistida("Membro", EMAIL, SENHA);
        var membro = membroAuth.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        var papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Membro").orElseThrow();
        var estado = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        new MembroDaoImpl().inserir(new Membro(membro, agregado, papel, estado));

        var titular = autor.obterSessaoAtiva().orElseThrow().getUtilizador();
        var percentagens = new java.util.LinkedHashMap<com.gestaofinanceira.model.utilizador.Utilizador, BigDecimal>();
        percentagens.put(titular, new BigDecimal("25.00"));
        percentagens.put(membro, new BigDecimal("75.00"));
        new MovimentoService(autor).registarDespesaDividida(agregado, inserirRubricaDespesa(),
                new BigDecimal("20.00"), LocalDate.of(2026, 3, 5), "Compra", null, true, null, percentagens);
        var servico = new DespesaDivididaService(autor);
        var outro = new DespesaDivididaService(membroAuth);
        var id = agregado.getId();
        var inicial = servico.listarParcelasPendentes(id).get(0);
        assertEquals(new BigDecimal("5.00"), inicial.valor());
        assertFalse(inicial.podeRecusar());
        assertThrows(IllegalArgumentException.class, () -> servico.responderParcela(id, inicial, false));
        var recusada = outro.listarParcelasPendentes(id).get(0);
        assertEquals(new BigDecimal("15.00"), recusada.valor());
        outro.responderParcela(id, recusada, false);
        assertThrows(IllegalStateException.class, () -> servico.responderParcela(id, inicial, true));
        var atual = servico.listarParcelasPendentes(id).get(0);
        assertEquals(new BigDecimal("20.00"), atual.valor());
        assertEquals(new BigDecimal("100.00"), atual.percentagem());
        servico.responderParcela(id, atual, true);
        assertTrue(servico.listarParcelasPendentes(id).isEmpty());
    }

    @Test
    void duasRecusasConcorrentesPreservamOValorTotalDaDespesa() throws Exception {
        var autor = autenticacao();
        autor.registarContaPersistida("Autor", "autor@example.net", SENHA);
        autor.iniciarSessaoPersistida("autor@example.net", SENHA);
        var agregado = AgregadoService.paraMySql(autor).criarAgregadoPersistido("Casa").getAgregado();
        var primeiro = autenticacao();
        var segundo = autenticacao();
        var membros = new MembroDaoImpl();
        var papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Membro").orElseThrow();
        var estado = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        primeiro.registarContaPersistida("Primeiro", "primeiro@example.net", SENHA);
        segundo.registarContaPersistida("Segundo", "segundo@example.net", SENHA);
        var primeiroUtilizador = primeiro.iniciarSessaoPersistida("primeiro@example.net", SENHA).getUtilizador();
        var segundoUtilizador = segundo.iniciarSessaoPersistida("segundo@example.net", SENHA).getUtilizador();
        membros.inserir(new Membro(primeiroUtilizador, agregado, papel, estado));
        membros.inserir(new Membro(segundoUtilizador, agregado, papel, estado));
        var total = new BigDecimal("100.01");
        var dividido = new MovimentoService(autor).registarDespesaDivididaPorIgual(agregado, inserirRubricaDespesa(),
                total, LocalDate.of(2026, 3, 5), "Compra partilhada", null, true, null,
                List.of(primeiroUtilizador, segundoUtilizador));

        var inicio = new CountDownLatch(1);
        var tarefas = Executors.newFixedThreadPool(2);
        try {
            var respostaPrimeiro = tarefas.submit(() -> {
                inicio.await();
                return new DespesaDivididaService(primeiro).responder(dividido.movimento(), false);
            });
            var respostaSegundo = tarefas.submit(() -> {
                inicio.await();
                return new DespesaDivididaService(segundo).responder(dividido.movimento(), false);
            });
            inicio.countDown();
            assertEquals("Rejeitada", respostaPrimeiro.get(5, TimeUnit.SECONDS).getEstadoDespesaDividida().getDesignacao());
            assertEquals("Rejeitada", respostaSegundo.get(5, TimeUnit.SECONDS).getEstadoDespesaDividida().getDesignacao());
        } finally {
            tarefas.shutdownNow();
        }

        var parcelas = new DespesaDivididaDaoImpl().listarPorMovimento(dividido.movimento().getId());
        var parcelaAutor = parcelas.stream()
                .filter(p -> "Aprovada".equals(p.getEstadoDespesaDividida().getDesignacao())).findFirst().orElseThrow();
        assertEquals(3, parcelas.size());
        assertEquals("autor@example.net", parcelaAutor.getUtilizador().getEmail());
        assertEquals(total, parcelaAutor.getValor());
        assertEquals(new BigDecimal("100.00"), parcelaAutor.getPercentagem());
    }

    @Test
    void metaDeAnoFechadoNaoPodeSerDesativadaNemMovidaParaOutroAno() throws SQLException {
        var auth = autenticacao();
        var id = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado().getId();
        var sessao = auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var planos = new OrcamentoService(auth);
        var prazo = LocalDate.now().plusMonths(1);
        var origem = planos.criarOrcamento(id, prazo.getYear());
        var destino = planos.criarOrcamento(id, prazo.getYear() + 1);
        var metas = new ObjetivosPoupancaService(auth);
        var meta = metas.criar(sessao, origem, "Curso", BigDecimal.TEN, prazo);
        // O plano fechou depois de o utilizador abrir a página.
        try (var sql = base.prepareStatement("UPDATE orcamento_anual SET data_confirmacao = CURRENT_TIMESTAMP, "
                + "data_fecho = CURRENT_TIMESTAMP WHERE id = ?")) {
            sql.setLong(1, origem.getId());
            assertEquals(1, sql.executeUpdate());
        }
        assertThrows(IllegalStateException.class, () -> metas.alternarAtivo(sessao, meta));
        assertThrows(IllegalStateException.class, () -> metas.editar(sessao, meta, destino,
                "Curso", BigDecimal.TEN, prazo.plusYears(1)));
        var relida = new ObjetivoPoupancaDaoImpl().procurarPorId(meta.getId()).orElseThrow();
        assertTrue(relida.isAtivo());
        assertEquals(origem.getId(), relida.getOrcamentoAnual().getId());
    }

    @Test
    void objetivosAguardamOAgregadoEPassamParaOutroOrcamentoEmConjunto() throws Exception {
        var auth = autenticacao();
        var pessoal = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado();
        var sessao = auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var partilhado = AgregadoService.paraMySql(auth).criarAgregadoPersistido("Casa").getAgregado();
        var orcamentos = new OrcamentoService(auth);
        var prazo = LocalDate.now().plusMonths(3);
        var origem = orcamentos.criarOrcamento(pessoal.getId(), prazo.getYear());
        var destino = orcamentos.criarOrcamento(partilhado.getId(), prazo.getYear());
        var objetivos = new ObjetivosPoupancaService(auth);
        var dao = new ObjetivoPoupancaDaoImpl();
        var guardado = objetivos.criar(sessao, origem, "Fundo inicial", new BigDecimal("200.00"), prazo);
        try (var configurar = base.createStatement()) {
            configurar.execute("SET DEFAULT_LOCK_TIMEOUT 250");
        }
        base.setAutoCommit(false);
        try (var bloquear = base.prepareStatement("SELECT id FROM agregado WHERE id = ? FOR UPDATE")) {
            bloquear.setLong(1, partilhado.getId());
            try (var resultado = bloquear.executeQuery()) {
                assertTrue(resultado.next());
            }
            var falha = assertThrows(DaoException.class, () ->
                    objetivos.editar(sessao, guardado, destino, "Fundo partilhado", new BigDecimal("300.00"), prazo));
            assertEquals(50200, assertInstanceOf(SQLException.class, falha.getCause()).getErrorCode());
        } finally {
            base.rollback();
            base.setAutoCommit(true);
        }
        assertEquals(origem.getId(), dao.procurarPorId(guardado.getId()).orElseThrow().getOrcamentoAnual().getId());
        assertTrue(dao.listarPorOrcamento(destino.getId()).isEmpty());

        objetivos.editar(sessao, guardado, destino, "Fundo partilhado", new BigDecimal("300.00"), prazo);
        objetivos.alternarAtivo(sessao, guardado);
        var relido = dao.procurarPorId(guardado.getId()).orElseThrow();
        assertEquals(destino.getId(), relido.getOrcamentoAnual().getId());
        assertEquals("Fundo partilhado", relido.getDescricao());
        assertEquals(new BigDecimal("300.00"), relido.getValorAlvo());
        assertFalse(relido.isAtivo());
    }

    @Test
    void apenasGestorDoAgregadoPodeRedefinirPalavraPasseDaCrianca() {
        var gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", "gestor@example.net", SENHA);
        gestor.iniciarSessaoPersistida("gestor@example.net", SENHA);
        var casa = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado();
        var tipo = new TipoUtilizadorDaoImpl().procurarPorDesignacao(TipoUtilizador.DESIGNACAO_CRIANCA).orElseThrow();
        var crianca = new UtilizadorDaoImpl().inserir(new Utilizador(tipo, "Criança", EMAIL,
                AuthService.criarHashPalavraPasse(SENHA)));
        var papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Crianca").orElseThrow();
        var ativa = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        new MembroDaoImpl().inserir(new Membro(crianca, casa, papel, ativa));
        var outro = autenticacao();
        outro.registarContaPersistida("Outro", "outro@example.net", SENHA);
        outro.iniciarSessaoPersistida("outro@example.net", SENHA);
        assertThrows(SecurityException.class, () -> RecuperacaoPasswordService.redefinirPeloGestorPersistido(
                outro, casa.getId(), crianca.getId(), SENHA_NOVA));
        var entrada = autenticacao();
        assertEquals(crianca.getId(), entrada.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador().getId());
        entrada.terminarSessao();
        RecuperacaoPasswordService.redefinirPeloGestorPersistido(gestor, casa.getId(), crianca.getId(), SENHA_NOVA);
        assertEquals(crianca.getId(), autenticacao().iniciarSessaoPersistida(EMAIL, SENHA_NOVA).getUtilizador().getId());
    }

    @Test
    void instalacaoRecusaSegundoAdministrador() {
        var gestao = GestaoContasService.paraMySql(autenticacao());
        gestao.criarPrimeiroAdministradorPersistido("Administrador", EMAIL, null, SENHA);
        var outra = GestaoContasService.paraMySql(autenticacao());
        assertThrows(IllegalStateException.class, () ->
                outra.criarPrimeiroAdministradorPersistido("Segundo", "segundo@example.net", null, SENHA));
        assertTrue(new UtilizadorDaoImpl().procurarPorEmail("segundo@example.net").isEmpty());
    }

    @Test
    void codigoExpiraNoLimiteEPermiteNovoPedidoNoutraInstancia() {
        var conta = autenticacao().registarContaPersistida("Conta de teste", EMAIL, SENHA).getUtilizador();
        var configuracao = new ConfiguracaoServicoEmail();
        configuracao.setAtivo(true);
        var notificacao = new NotificacaoService(configuracao);
        var template = new TemplateNotificacao(new TipoNotificacao("Recuperação", "Teste isolado"), "Teste", "{codigo}");
        byte[] chave = new byte[32];
        new SecureRandom().nextBytes(chave);
        var segredo = Base64.getEncoder().encodeToString(chave);
        var inicio = Clock.tickSeconds(java.time.ZoneId.systemDefault());
        var emissor = new RecuperacaoPasswordService(notificacao, template, new ArmazenamentoCodigosEmMemoria(),
                15, inicio, segredo);
        var pedido = emissor.pedirRecuperacaoPersistida(EMAIL);
        String codigo = notificacao.getUltimoEmail().getConteudo();
        var limite = Clock.fixed(pedido.getDataExpiracao().atZone(inicio.getZone()).toInstant(), inicio.getZone());
        var recetor = new RecuperacaoPasswordService(notificacao, template, new ArmazenamentoCodigosEmMemoria(),
                15, limite, segredo);
        assertNull(recetor.validarCodigoPersistido(EMAIL, codigo));
        assertThrows(IllegalArgumentException.class,
                () -> recetor.redefinirPalavraPassePersistida(EMAIL, codigo, SENHA_NOVA, SENHA_NOVA));
        assertEquals(conta.getId(), autenticacao().iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador().getId());

        recetor.pedirRecuperacaoPersistida(EMAIL);
        String novo = notificacao.getUltimoEmail().getConteudo();
        var outraInstancia = new RecuperacaoPasswordService(notificacao, template, new ArmazenamentoCodigosEmMemoria(),
                15, limite, segredo);
        outraInstancia.redefinirPalavraPassePersistida(EMAIL, novo, SENHA_NOVA, SENHA_NOVA);
        assertNull(recetor.validarCodigoPersistido(EMAIL, novo));
        assertEquals(conta.getId(), autenticacao().iniciarSessaoPersistida(EMAIL, SENHA_NOVA).getUtilizador().getId());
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
        var contas = new UtilizadorDaoImpl();
        var codigos = new CodigoRecuperacaoDaoImpl();
        var ultimo = codigos.procurarUltimoValidoPorUtilizador(conta.getId()).orElseThrow();
        assertEquals(0, ultimo.getTentativasFalhadas());
        assertNull(servico.validarCodigoPersistido(EMAIL, "invalido"));
        assertEquals(1, codigos.procurarPorId(pedido.getId()).orElseThrow().getTentativasFalhadas());
        String anterior = contas.procurarPorId(conta.getId()).orElseThrow().getPalavraPasse();
        reverterDepoisDe(() -> {
            servico.redefinirPalavraPassePersistida(EMAIL, codigo, SENHA_NOVA, SENHA_NOVA);
            assertTrue(codigos.procurarPorId(pedido.getId()).orElseThrow().isUsado());
            assertFalse(anterior.equals(contas.procurarPorId(conta.getId()).orElseThrow().getPalavraPasse()));
        });
        assertFalse(codigos.procurarPorId(pedido.getId()).orElseThrow().isUsado());
        assertTrue(anterior.equals(contas.procurarPorId(conta.getId()).orElseThrow().getPalavraPasse()));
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

    @Test
    void sugereSemHistoricoERecuperaPdfSemCaminhoLocal() throws Exception {
        var auth = autenticacao();
        var casa = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        var rubrica = inserirRubricaDespesa();
        try (var ps = base.prepareStatement("INSERT INTO cae_rubrica (cae, rubrica_id) VALUES ('47111', ?)")) {
            ps.setLong(1, rubrica.getId());
            ps.executeUpdate();
        }
        var faturas = new RegistoFaturaService(auth);
        assertEquals(rubrica.getId(), faturas.sugerirPorCae(casa.getId(), "47111").orElseThrow().getId());
        var movimentos = new MovimentoService(auth);
        Supplier<Movimento> registar = () -> movimentos.registarMovimento(casa, rubrica, BigDecimal.TEN,
                LocalDate.now(), "Compra", "Loja", true);
        assertThrows(IllegalArgumentException.class, () -> faturas.guardarComPdf(registar, "x.pdf", new byte[0]));
        try (var pdf = new org.apache.pdfbox.pdmodel.PDDocument(); var saida = new java.io.ByteArrayOutputStream()) {
            pdf.addPage(new org.apache.pdfbox.pdmodel.PDPage());
            pdf.save(saida);
            var id = faturas.guardarComPdf(registar, "teste.pdf", saida.toByteArray()).getId();
            assertTrue(faturas.consultarReferenciaPdf(casa.getId(), id).orElseThrow().partilhado());
            org.junit.jupiter.api.Assertions.assertArrayEquals(saida.toByteArray(), faturas.consultarConteudoPdf(casa.getId(), id));
            assertThrows(SecurityException.class, () -> faturas.consultarConteudoPdf(casa.getId() + 1, id));
        }
    }
}
