package com.gestaofinanceira.integracao;

import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService;
import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService.ConsultaAjuda;
import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService.FaqItem;
import com.gestaofinanceira.controller.alertas.Alerta;
import com.gestaofinanceira.controller.alertas.AlertaService;
import com.gestaofinanceira.controller.alertas.JustificacaoService;
import com.gestaofinanceira.controller.analise.AnaliseService;
import com.gestaofinanceira.controller.analise.Indicadores;
import com.gestaofinanceira.controller.fecho.FechoService;
import com.gestaofinanceira.controller.fecho.ResultadoFechoAno;
import com.gestaofinanceira.controller.fecho.ResultadoFechoMes;
import com.gestaofinanceira.controller.gerirobjetivospoupanca.ObjetivosPoupancaService;
import com.gestaofinanceira.controller.gerirrubricas.CatalogoRubricasService;
import com.gestaofinanceira.controller.movimentos.DespesaRecorrenteService;
import com.gestaofinanceira.controller.orcamento.OrcamentoService;
import com.gestaofinanceira.controller.orcamento.OrcamentoService.ConsultaAno;
import com.gestaofinanceira.controller.orcamento.OrcamentoService.OrcamentoDoAno;
import com.gestaofinanceira.controller.orcamento.OrcamentoService.OrcamentosComLinhas;
import com.gestaofinanceira.controller.orcamento.OrcamentoService.ValorLinha;
import com.gestaofinanceira.controller.orcamento.PropostaOrcamentoService;
import com.gestaofinanceira.controller.orcamento.PropostaOrcamentoService.PropostaPendente;
import com.gestaofinanceira.dao.AvisoDao;
import com.gestaofinanceira.dao.AvisoDao.Pagina;
import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.agregado.PapelAgregadoDaoImpl;
import com.gestaofinanceira.dao.ajudaesuporte.CategoriaAjudaDaoImpl;
import com.gestaofinanceira.dao.alertas.ConfiguracaoAlertasDaoImpl;
import com.gestaofinanceira.dao.convite.ConviteDaoImpl;
import com.gestaofinanceira.dao.convite.EstadoConviteDaoImpl;
import com.gestaofinanceira.dao.documentopdf.DocumentoPdfDaoImpl;
import com.gestaofinanceira.dao.fechomensal.FechoMensalDaoImpl;
import com.gestaofinanceira.dao.fornecedor.FornecedorDaoImpl;
import com.gestaofinanceira.dao.justificacaoemotivo.JustificacaoDaoImpl;
import com.gestaofinanceira.dao.justificacaoemotivo.MotivoJustificacaoDaoImpl;
import com.gestaofinanceira.dao.membro.EstadoParticipacaoDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.membro.TipoTrabalhadorDaoImpl;
import com.gestaofinanceira.dao.movimentos.DespesaDivididaDaoImpl;
import com.gestaofinanceira.dao.movimentos.MovimentoDaoImpl;
import com.gestaofinanceira.dao.movimentos.NotaMovimentoDao;
import com.gestaofinanceira.dao.movimentos.PeriodicidadeDaoImpl;
import com.gestaofinanceira.dao.objetivopoupanca.ObjetivoPoupancaDaoImpl;
import com.gestaofinanceira.dao.orcamento.LinhaOrcamentoDaoImpl;
import com.gestaofinanceira.dao.orcamento.OrcamentoAnualDaoImpl;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.dao.rubrica.TipoRubricaDaoImpl;
import com.gestaofinanceira.dao.utilizador.CodigoRecuperacaoDaoImpl;
import com.gestaofinanceira.dao.utilizador.TipoUtilizadorDaoImpl;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.ajudaesuporte.CategoriaAjuda;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.convite.EstadoConvite;
import com.gestaofinanceira.model.fechomensal.FechoMensal;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.integracao.ConfiguracaoServicoEmail;
import com.gestaofinanceira.model.justificacaoemotivo.Justificacao;
import com.gestaofinanceira.model.justificacaoemotivo.MotivoJustificacao;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.membro.TipoTrabalhador;
import com.gestaofinanceira.model.movimentos.DespesaDividida;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.movimentos.Periodicidade;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;
import com.gestaofinanceira.model.notificacao.TipoNotificacao;
import com.gestaofinanceira.model.objetivopoupanca.ObjetivoPoupanca;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.model.utilizador.CodigoRecuperacao;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AgregadoService;
import com.gestaofinanceira.service.AgregadoService.DetalheAgregado;
import com.gestaofinanceira.service.AgregadoService.Preferencias;
import com.gestaofinanceira.service.AgregadoService.ResultadoCriacaoAgregado;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.AuthService.ResultadoRegisto;
import com.gestaofinanceira.service.AvisosFinanceiros;
import com.gestaofinanceira.service.ConsultaMovimentoService;
import com.gestaofinanceira.service.ConsultaMovimentoService.InformacaoMovimento;
import com.gestaofinanceira.service.DespesaDivididaService;
import com.gestaofinanceira.service.DespesaDivididaService.ParcelaPendente;
import com.gestaofinanceira.service.GestaoContasService;
import com.gestaofinanceira.service.MovimentoService;
import com.gestaofinanceira.service.MovimentoService.MovimentoComAlerta;
import com.gestaofinanceira.service.MovimentoService.MovimentoDividido;
import com.gestaofinanceira.service.NotificacaoService;
import com.gestaofinanceira.service.RegistoMovimento;
import com.gestaofinanceira.service.Sessao;
import com.gestaofinanceira.service.exportarexecucao.ExportarExecucaoService;
import com.gestaofinanceira.service.exportarexecucao.ResultadoExecucao;
import com.gestaofinanceira.service.exportarmovimentos.ExportarMovimentosService;
import com.gestaofinanceira.service.exportarmovimentos.FiltroMovimentos;
import com.gestaofinanceira.service.exportarmovimentos.ResultadoExportacao;
import com.gestaofinanceira.service.gerirconvites.EmailConvite;
import com.gestaofinanceira.service.gerirconvites.GerirConvitesService;
import com.gestaofinanceira.service.gerirconvites.GerirConvitesService.ResultadoEnvio;
import com.gestaofinanceira.service.notificarorcamento.NotificacaoOrcamentoService;
import com.gestaofinanceira.service.lerpdf.CategoriasCae;
import com.gestaofinanceira.service.lerpdf.CategoriasCae.Resultado;
import com.gestaofinanceira.service.lerpdf.ClassificacaoFatura;
import com.gestaofinanceira.service.lerpdf.RegistoFaturaService;
import com.gestaofinanceira.service.lerpdf.RegistoFaturaService.ReferenciaPdf;
import com.gestaofinanceira.service.recuperarpassword.ArmazenamentoCodigosEmMemoria;
import com.gestaofinanceira.service.recuperarpassword.RecuperacaoPasswordService;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
        try (InputStream ficheiro = Objects.requireNonNull(getClass().getResourceAsStream("/persistencia-isolada.sql"));
             Statement sql = base.createStatement()) {
            for (String instrucoes : new String(ficheiro.readAllBytes(), StandardCharsets.UTF_8).split(";")) {
                if (!instrucoes.isBlank()) {
                    sql.execute(instrucoes);
                }
            }
        }
    }

    @Test
    void consideraAlternativasApenasQuandoConcordamESemCorrespondenciaDireta() {
        List<String> alternativas = java.util.List.of("47191", "47121");
        Resultado direta = CategoriasCae.classificar("47730", alternativas).orElseThrow();
        assertEquals("Saúde", direta.sugestao().categoria());
        assertFalse(direta.alternativa());
        Resultado inferida = CategoriasCae.classificar("74100", alternativas).orElseThrow();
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
        try (Statement sql = base.createStatement()) {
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
        IllegalStateException falha = new IllegalStateException("Interromper antes do commit");
        IllegalStateException erro = assertThrows(IllegalStateException.class, () -> DatabaseConnection.inTransaction(() -> {
            operacao.run();
            throw falha;
        }));
        assertSame(falha, erro);
    }

    @Test
    void historicoPaginadoNaoRepeteAvisosQuandoChegaUmNovo() {
        AuthService auth = autenticacao();
        auth.registarContaPersistida("Teste", EMAIL, SENHA);
        Long id = auth.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador().getId();
        AvisoDao dao = new com.gestaofinanceira.dao.AvisoDao();
        for (int i = 1; i <= 100; i++) dao.guardar(id, "Aviso " + i);
        Pagina primeira = AvisosFinanceiros.historico(auth, null);
        assertEquals(25, primeira.avisos().size());
        assertTrue(primeira.temMais());
        assertEquals("Aviso 100", primeira.avisos().get(0).mensagem());
        dao.guardar(id, "Novo");
        Pagina pagina = primeira;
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
        Connection independente = DatabaseConnection.getConnection();
        independente.close();
        assertTrue(independente.isClosed());
        AuthService auth = autenticacao();
        DaoException erro = assertThrows(DaoException.class, () -> DatabaseConnection.inTransaction(() -> {
            try (Connection partilhada = DatabaseConnection.getConnection()) {
                assertFalse(partilhada.getAutoCommit());
            }
            ResultadoRegisto conta = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA);
            assertNotNull(conta.getAgregado().getId());
            assertNotNull(new MembroDaoImpl().listarTodos().get(0).getId());
            try (Connection outra = DatabaseConnection.getConnection()) {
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
        AuthService auth = autenticacao();
        Agregado pessoal = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        AgregadoService servico = AgregadoService.paraMySql(auth);
        reverterDepoisDe(() -> {
            ResultadoCriacaoAgregado casa = servico.criarAgregadoPersistido("Casa");
            assertEquals(1, new MembroDaoImpl().listarPorAgregado(casa.getAgregado().getId()).size());
        });
        assertEquals(1, new AgregadoDaoImpl().listarTodos().size());
        assertEquals(1, new MembroDaoImpl().listarTodos().size());
        assertEquals(pessoal.getId(), auth.consultarParticipacaoPessoalPersistida().getAgregado().getId());
    }

    @Test
    void reverterFechoEReaberturaPreservaAsAssociacoesDosMovimentos() throws SQLException {
        AuthService auth = autenticacao();
        Agregado casa = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        LocalDate data = LocalDate.now().minusMonths(1);
        YearMonth mes = YearMonth.from(data);
        LocalDateTime agora = LocalDateTime.now().withNano(0);
        Movimento movimento = new MovimentoService(auth).registarMovimento(casa, inserirRubricaDespesa(),
                BigDecimal.TEN, data, "Compra", null, true, null);
        NotaMovimentoDao notas = new NotaMovimentoDao();
        RegistoMovimento.comNota(" compra semanal ", () -> movimento);
        assertEquals("compra semanal", notas.ler(movimento.getId()));
        reverterDepoisDe(() -> {
            RegistoMovimento.comNota("alterada", () -> movimento);
            assertEquals("alterada", notas.ler(movimento.getId()));
        });
        assertEquals("compra semanal", notas.ler(movimento.getId()));
        RegistoMovimento.comNota("", () -> movimento);
        assertEquals("", notas.ler(movimento.getId()));
        MotivoJustificacao motivo = new MotivoJustificacaoDaoImpl().inserir(new MotivoJustificacao("Imprevisto", "Despesa inesperada"));
        Justificacao nota = new JustificacaoService(new AlertaService(), auth)
                .justificar(casa.getId(), movimento.getId(), motivo.getId(), "Reparação urgente");
        FechoService servico = new FechoService(new DespesaRecorrenteService(true), auth);
        FechoMensalDaoImpl fechos = new FechoMensalDaoImpl();
        MovimentoDaoImpl movimentos = new MovimentoDaoImpl();
        reverterDepoisDe(() -> {
            ResultadoFechoMes resultado = servico.fecharMes(casa.getId(), mes, agora);
            assertEquals(resultado.fecho().getId(),
                    movimentos.procurarPorId(movimento.getId()).orElseThrow().getFechoMensal().getId());
        });
        assertTrue(fechos.listarPorAgregado(casa.getId()).isEmpty());
        assertNull(movimentos.procurarPorId(movimento.getId()).orElseThrow().getFechoMensal());

        Long id = servico.fecharMes(casa.getId(), mes, agora).fecho().getId();
        try (PreparedStatement duplicado = base.prepareStatement(
                "INSERT INTO fecho_mensal (agregado_id, ano, mes, data_fecho) " +
                "SELECT agregado_id, ano, mes, data_fecho FROM fecho_mensal WHERE id = ?")) {
            duplicado.setLong(1, id);
            SQLException erro = assertThrows(SQLException.class, duplicado::executeUpdate);
            assertEquals("23505", erro.getSQLState()); // Chave duplicada no H2
        }
        reverterDepoisDe(() -> {
            servico.reabrirMes(casa.getId(), mes, agora.plusMinutes(1));
            assertFalse(fechos.procurarPorId(id).orElseThrow().isBloqueado());
        });
        assertTrue(fechos.procurarPorId(id).orElseThrow().isBloqueado());
        assertEquals(id, movimentos.procurarPorId(movimento.getId()).orElseThrow().getFechoMensal().getId());
        List<Justificacao> justificacoes = new JustificacaoDaoImpl().listarPorMovimento(movimento.getId());
        assertEquals(1, justificacoes.size());
        assertEquals(nota.getId(), justificacoes.get(0).getId());
        assertEquals(motivo.getId(), justificacoes.get(0).getMotivoJustificacao().getId());
        assertEquals("Reparação urgente", justificacoes.get(0).getNota());
    }

    @Test
    void registoAtomicoELoginNoutraInstancia() {
        AuthService primeira = autenticacao();
        ResultadoRegisto criada = primeira.registarContaPersistida("Conta de teste", EMAIL, SENHA);
        IllegalArgumentException duplicada = assertThrows(IllegalArgumentException.class,
                () -> autenticacao().registarContaPersistida("Duplicada", "  ADULTO@example.net  ", SENHA));
        assertEquals("Já existe uma conta registada com o e-mail indicado.", duplicada.getMessage());
        assertEquals(1, new AgregadoDaoImpl().listarTodos().size());
        assertEquals(1, new UtilizadorDaoImpl().listarTodos().size());
        assertEquals(1, new MembroDaoImpl().listarTodos().size());

        AuthService segunda = autenticacao();
        assertEquals(criada.getUtilizador().getId(), segunda.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador().getId());
        Membro membro = segunda.consultarParticipacaoPessoalPersistida();
        assertEquals(criada.getAgregado().getId(), membro.getAgregado().getId());
        assertEquals("Gestor", membro.getPapelAgregado().getDesignacao());
    }

    @Test
    void errosDePalavraPasseNoPerfilFicamGuardados() {
        AuthService auth = autenticacao();
        auth.registarContaPersistida("Conta de teste", EMAIL, SENHA);
        Utilizador conta = auth.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        for (int i = 0; i < auth.getMaxTentativasFalhadas(); i++) {
            assertThrows(SecurityException.class,
                    () -> auth.editarPerfilPersistido(conta, "errada", "Outro nome", EMAIL, null, null));
        }
        assertFalse(auth.temSessaoAtiva());
        Utilizador guardada = new UtilizadorDaoImpl().procurarPorId(conta.getId()).orElseThrow();
        assertEquals("Conta de teste", guardada.getNome());
        assertTrue(guardada.isBloqueado());
        assertEquals(auth.getMaxTentativasFalhadas(), guardada.getTentativasFalhadas());
        assertThrows(IllegalStateException.class, () -> autenticacao().iniciarSessaoPersistida(EMAIL, SENHA));
    }

    @Test
    void desativacaoDaContaPreservaHistoricoERecusaOUnicoGestorPartilhado() {
        AuthService auth = autenticacao();
        Agregado pessoal = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        Utilizador pessoa = auth.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        Movimento movimento = new MovimentoService(auth).registarMovimento(pessoal, inserirRubricaDespesa(),
                BigDecimal.TEN, LocalDate.now(), "Compra", null, true);
        AgregadoService grupos = AgregadoService.paraMySql(auth);
        Agregado casa = grupos.criarAgregadoPersistido("Casa").getAgregado();
        MembroDaoImpl membros = new MembroDaoImpl();
        UtilizadorDaoImpl contas = new UtilizadorDaoImpl();
        assertThrows(IllegalStateException.class, () -> auth.eliminarContaPersistida(false));
        IllegalStateException recusa = assertThrows(IllegalStateException.class, () -> auth.eliminarContaPersistida(true));
        assertTrue(recusa.getMessage().contains("único gestor"));
        assertTrue(auth.temSessaoAtiva());
        assertTrue(contas.procurarPorId(pessoa.getId()).orElseThrow().isAtivo());
        assertTrue(membros.listarPorUtilizador(pessoa.getId()).stream().allMatch(Membro::isAtivo));

        grupos.eliminarAgregadoPersistido(casa.getId());
        Membro gestor = membros.listarPorAgregado(casa.getId()).get(0);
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
    void remocaoRevogaAcessoAoAgregadoEAosOrcamentosNaLeituraSeguinte() {
        AuthService gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", "gestor@example.net", SENHA);
        gestor.iniciarSessaoPersistida("gestor@example.net", SENHA);
        AgregadoService grupos = AgregadoService.paraMySql(gestor);
        Agregado casa = grupos.criarAgregadoPersistido("Casa").getAgregado();
        Long id = casa.getId();
        new OrcamentoService(gestor).criarOrcamento(id, 2026);

        AuthService auth = autenticacao();
        Long pessoal = auth.registarContaPersistida("Membro", EMAIL, SENHA).getAgregado().getId();
        Utilizador pessoa = auth.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        PapelAgregado papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Membro").orElseThrow();
        EstadoParticipacao ativa = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        Membro membro = new MembroDaoImpl().inserir(new Membro(pessoa, casa, papel, ativa));
        AgregadoService meusGrupos = AgregadoService.paraMySql(auth);
        List<DetalheAgregado> partilhados = meusGrupos.listarAgregadosPartilhadosPersistidos(pessoal);
        assertEquals(1, partilhados.size());
        assertEquals(id, partilhados.get(0).getAgregado().getId());
        assertEquals(2, partilhados.get(0).getMembrosAtivos().size());
        OrcamentoService planos = new OrcamentoService(auth);
        assertEquals(1, planos.consultarComLinhas(id).ativos().size());
        assertNotNull(planos.consultarAno(id, 2026, ConsultaAno.DETALHE).orcamento());
        assertThrows(SecurityException.class, () -> planos.consultarAno(id, 2026, ConsultaAno.GESTAO));

        grupos.removerMembroPersistido(id, membro.getId());
        assertTrue(meusGrupos.listarAgregadosPartilhadosPersistidos(pessoal).isEmpty());
        assertTrue(meusGrupos.listarAgregadosPartilhadosPersistidos(null).isEmpty());
        assertThrows(SecurityException.class, () -> planos.consultarComLinhas(id));
        assertThrows(SecurityException.class, () -> planos.consultarAno(id, 2026, ConsultaAno.DETALHE));
    }

    @Test
    void desativacaoEncerraPendentesSemReescreverUmaSaidaAnterior() {
        AuthService gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", "gestor@example.net", SENHA);
        gestor.iniciarSessaoPersistida("gestor@example.net", SENHA);
        AgregadoService grupos = AgregadoService.paraMySql(gestor);
        Agregado anterior = grupos.criarAgregadoPersistido("Anterior").getAgregado();
        Agregado nova = grupos.criarAgregadoPersistido("Nova").getAgregado();
        AuthService auth = autenticacao();
        auth.registarContaPersistida("Membro", EMAIL, SENHA);
        Utilizador pessoa = auth.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        PapelAgregado papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Membro").orElseThrow();
        EstadoParticipacaoDaoImpl estados = new EstadoParticipacaoDaoImpl();
        MembroDaoImpl membros = new MembroDaoImpl();
        Membro ativa = membros.inserir(new Membro(pessoa, anterior, papel,
                estados.procurarPorDesignacao("Ativa").orElseThrow()));
        AgregadoService.paraMySql(auth).sairDoAgregadoPersistido(anterior.getId());
        LocalDateTime saida = membros.procurarPorId(ativa.getId()).orElseThrow().getDataSaida();
        assertNotNull(saida);
        Membro pendente = membros.inserir(new Membro(pessoa, nova, papel,
                estados.procurarPorDesignacao("Pendente").orElseThrow()));
        auth.eliminarContaPersistida(true);
        Membro historico = membros.procurarPorId(ativa.getId()).orElseThrow();
        assertEquals("Saiu", historico.getEstadoParticipacao().getDesignacao());
        assertEquals(saida, historico.getDataSaida());
        assertEquals("Removido", membros.procurarPorId(pendente.getId()).orElseThrow()
                .getEstadoParticipacao().getDesignacao());
    }

    @Test
    void administradorNaoPodeDesativarAPropriaContaPelasDefinicoes() {
        AuthService auth = autenticacao();
        GestaoContasService.paraMySql(auth).criarPrimeiroAdministradorPersistido("Admin", EMAIL, null, SENHA);
        Utilizador pessoa = auth.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        assertThrows(IllegalStateException.class, () -> auth.eliminarContaPersistida(true));
        assertTrue(auth.temSessaoAtiva());
        assertTrue(new UtilizadorDaoImpl().procurarPorId(pessoa.getId()).orElseThrow().isAtivo());
    }

    @Test
    void administradorNaoPodeDesativarGestorDeAgregadoPartilhadoAtivo() {
        AuthService gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", EMAIL, SENHA);
        Long id = gestor.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador().getId();
        Agregado casa = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado();
        AuthService adminAuth = autenticacao();
        GestaoContasService gestao = GestaoContasService.paraMySql(adminAuth);
        gestao.criarPrimeiroAdministradorPersistido("Administrador", "admin@example.net", null, SENHA);
        Sessao admin = adminAuth.iniciarSessaoPersistida("admin@example.net", SENHA);

        assertThrows(IllegalStateException.class, () -> gestao.desativarContaPersistida(admin, id));

        AuthService novaSessao = autenticacao();
        assertEquals(id, novaSessao.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador().getId());
        Membro gestorAtivo = AgregadoService.paraMySql(novaSessao)
                .consultarAgregadoPersistido(casa.getId()).getGestorAtivo();
        assertEquals(id, gestorAtivo.getUtilizador().getId());
    }

    @Test
    void desativacaoAdministrativaMantemContaInativaEEmailReservadoAposEdicaoAntiga() {
        UtilizadorDaoImpl contas = new UtilizadorDaoImpl();
        Long id = autenticacao().registarContaPersistida("Adulto", EMAIL, SENHA).getUtilizador().getId();
        Utilizador copiaAntiga = contas.procurarPorId(id).orElseThrow();
        assertTrue(copiaAntiga.isAtivo());
        AuthService adminAuth = autenticacao();
        GestaoContasService gestao = GestaoContasService.paraMySql(adminAuth);
        gestao.criarPrimeiroAdministradorPersistido("Administrador", "admin@example.net", null, SENHA);
        Sessao admin = adminAuth.iniciarSessaoPersistida("admin@example.net", SENHA);

        assertFalse(gestao.desativarContaPersistida(admin, id).isAtivo());
        copiaAntiga.setNome("Alteração tardia");
        assertFalse(contas.atualizar(copiaAntiga));
        IllegalStateException recusa = assertThrows(IllegalStateException.class,
                () -> gestao.desbloquearContaPersistida(admin, id));
        assertTrue(recusa.getMessage().contains("inativa"));
        assertThrows(IllegalArgumentException.class,
                () -> autenticacao().registarContaPersistida("Outra pessoa", EMAIL, SENHA));
        Utilizador guardada = contas.procurarPorEmail(EMAIL).orElseThrow();
        assertEquals(id, guardada.getId());
        assertEquals("Adulto", guardada.getNome());
        assertFalse(guardada.isAtivo());
        AuthService entrada = autenticacao();
        assertThrows(IllegalStateException.class, () -> entrada.iniciarSessaoPersistida(EMAIL, SENHA));
        assertFalse(entrada.temSessaoAtiva());
    }

    @Test
    void previaNaoGravaEValoresReabertosCoincidemComAReparticao() {
        AuthService auth = autenticacao();
        auth.registarContaPersistida("Gestor", EMAIL, SENHA);
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Agregado casa = AgregadoService.paraMySql(auth).criarAgregadoPersistido("Casa").getAgregado();
        OrcamentoService planos = new OrcamentoService(auth);
        OrcamentoAnual plano = planos.criarOrcamento(casa.getId(), 2026);
        PropostaOrcamentoService propostas = new PropostaOrcamentoService(auth);
        List<TipoRubrica> tipos = new TipoRubricaDaoImpl().listarTodos();
        TipoRubrica entrada = tipos.stream().filter(tipoRubrica -> TipoRubrica.RENDIMENTO.equals(tipoRubrica.getDesignacao())).findFirst().orElseThrow();
        RubricaDaoImpl dao = new RubricaDaoImpl();
        Rubrica salario = dao.inserir(new Rubrica("Salário", entrada));
        planos.adicionarLinha(plano.getId(), salario.getId(), new BigDecimal("18000.00"));
        Rubrica comida = inserirRubricaDespesa();
        Rubrica agua = dao.inserir(new Rubrica("Água", comida.getTipoRubrica()));
        Rubrica luz = dao.inserir(new Rubrica("Luz", comida.getTipoRubrica()));
        List<Rubrica> rubricas = List.of(comida, agua, luz);
        List<LinhaOrcamento> atuais = planos.consultarDetalhe(plano.getId());
        BigDecimal limite = new BigDecimal("80.00");
        List<LinhaOrcamento> previa = propostas.gerarEmPartesIguais(plano, atuais, limite, rubricas);
        for (LinhaOrcamento linha : previa) assertEquals(new BigDecimal("4800.00"), linha.getValorPrevisto());
        assertEquals(limite, previa.stream().map(LinhaOrcamento::getPercentagemRendimento)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        var rendimento = new LinhaOrcamento(plano, salario, new BigDecimal("319719.25"));
        var metade = new BigDecimal("50");
        var tres = propostas.gerarEmPartesIguais(plano, List.of(rendimento), metade, rubricas);
        assertEquals(List.of(new BigDecimal("53286.55"), new BigDecimal("53286.54"), new BigDecimal("53286.54")),
                tres.stream().map(LinhaOrcamento::getValorPrevisto).toList());
        assertEquals(new BigDecimal("159859.63"), tres.stream().map(LinhaOrcamento::getValorPrevisto)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        assertThrows(IllegalArgumentException.class,
                () -> propostas.gerarEmPartesIguais(plano, atuais, metade, List.of()));
        LinkedHashMap<Rubrica, BigDecimal> partes = new java.util.LinkedHashMap<Rubrica, BigDecimal>();
        partes.put(agua, new BigDecimal("15.50"));
        assertEquals(new BigDecimal("2790.00"),
                propostas.gerarPorRubrica(plano, atuais, limite, partes).get(0).getValorPrevisto());
        assertEquals(1, planos.consultarDetalhe(plano.getId()).size());

        propostas.guardarPropostaEmPartesIguais(plano.getId(), limite, rubricas.stream().map(Rubrica::getId).toList());
        AuthService novaSessao = autenticacao();
        novaSessao.iniciarSessaoPersistida(EMAIL, SENHA);
        List<LinhaOrcamento> gravadas = new OrcamentoService(novaSessao).consultarDetalhe(plano.getId());
        assertEquals(4, gravadas.size());
        for (LinhaOrcamento prevista : previa) {
            LinhaOrcamento linha = gravadas.stream().filter(linhaOrcamento -> linhaOrcamento.getRubrica().equals(prevista.getRubrica())).findFirst().orElseThrow();
            assertEquals(prevista.getValorPrevisto(), linha.getValorPrevisto());
            assertEquals(prevista.getPercentagemRendimento(), linha.getPercentagemRendimento());
            assertEquals(prevista.getValoresMensais(), linha.getValoresMensais());
        }
    }

    @Test
    void entradaDoMembroNaoArredondaParaOSegundoSeguinte() {
        AuthService gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", EMAIL, SENHA);
        gestor.iniciarSessaoPersistida(EMAIL, SENHA);
        Agregado casa = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado();
        Utilizador pessoa = autenticacao().registarContaPersistida("Membro", "membro@example.net", SENHA).getUtilizador();
        PapelAgregado papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Membro").orElseThrow();
        EstadoParticipacao estado = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        Membro membro = new Membro(pessoa, casa, papel, estado);
        LocalDateTime instante = LocalDateTime.now().withNano(900_000_000);
        membro.setDataEntrada(instante);
        MembroDaoImpl dao = new MembroDaoImpl();
        Long id = dao.inserir(membro).getId();
        assertEquals(instante.withNano(0), dao.procurarPorId(id).orElseThrow().getDataEntrada());
    }

    private GerirConvitesService convitesSemEnvioExterno(AuthService conta) {
        TemplateNotificacao modelo = new TemplateNotificacao(new TipoNotificacao("Convite", "Teste"),
                "Convite", "{gestor}");
        return GerirConvitesService.paraMySql(conta, new EmailConvite((destino, template, valores) -> {}, modelo));
    }

    @Test
    void criancaEntraPeloConviteSemConsultarOuResponderAoOrcamento() {
        AuthService gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", "gestor@example.net", SENHA);
        gestor.iniciarSessaoPersistida("gestor@example.net", SENHA);
        Agregado casa = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado();
        OrcamentoService planos = new OrcamentoService(gestor);
        OrcamentoAnual plano = planos.criarOrcamento(casa.getId(), 2026);
        planos.adicionarLinha(plano.getId(), inserirRubricaDespesa().getId(), BigDecimal.TEN);
        planos.confirmarOrcamento(plano.getId());

        Long conviteId = convitesSemEnvioExterno(gestor)
                .convidarCriancaPersistida(casa.getId(), "Filho", EMAIL, SENHA).conviteId();
        AuthService crianca = autenticacao();
        Utilizador conta = crianca.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        MembroDaoImpl membros = new MembroDaoImpl();
        Membro membro = membros.listarPorUtilizador(conta.getId()).get(0);
        PropostaOrcamentoService propostas = new PropostaOrcamentoService(crianca);
        PropostaPendente direta = new PropostaPendente(membro.getId(), plano.getId(), casa.getNome(), plano.getAno());
        assertTrue(propostas.listarPropostasPendentes().isEmpty());
        assertTrue(NotificacaoOrcamentoService.destinatarios(plano, List.of(membro)).isEmpty());
        assertThrows(SecurityException.class, () -> propostas.consultarPropostaPendente(membro.getId(), plano.getId()));
        assertThrows(SecurityException.class, () -> propostas.responderProposta(direta, true));
        assertThrows(SecurityException.class, () -> propostas.responderProposta(direta, false));

        ConviteDaoImpl convites = new ConviteDaoImpl();
        Convite pendente = convites.procurarPorId(conviteId).orElseThrow();
        assertEquals("Pendente", pendente.getEstado().getDesignacao());
        assertNull(pendente.getDataResposta());
        assertEquals("Pendente", membros.procurarPorId(membro.getId()).orElseThrow().getEstadoParticipacao().getDesignacao());
        convitesSemEnvioExterno(crianca).responderConvitePersistido(conviteId, true);
        assertEquals("Aceite", convites.procurarPorId(conviteId).orElseThrow().getEstado().getDesignacao());
        Membro ativa = membros.procurarPorId(membro.getId()).orElseThrow();
        assertTrue(ativa.isAtivo());
        assertTrue(NotificacaoOrcamentoService.destinatarios(plano, List.of(ativa)).isEmpty());
        assertThrows(SecurityException.class, () -> propostas.responderProposta(direta, false));
        assertTrue(propostas.listarPropostasPendentes().isEmpty());
    }

    @Test
    void soOConvidadoPodeConsultarEResponderAUmaPropostaPendenteConfirmada() {
        AuthService gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", "gestor@example.net", SENHA);
        gestor.iniciarSessaoPersistida("gestor@example.net", SENHA);
        Agregado casa = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado();
        AuthService convidado = autenticacao();
        convidado.registarContaPersistida("Convidado", EMAIL, SENHA);
        Utilizador pessoa = convidado.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        Long conviteId = convitesSemEnvioExterno(gestor).convidarAdultoPersistido(casa.getId(), EMAIL).conviteId();
        convitesSemEnvioExterno(convidado).responderConvitePersistido(conviteId, true);
        Membro membro = new MembroDaoImpl().listarPorUtilizador(pessoa.getId()).stream()
                .filter(m -> casa.getId().equals(m.getAgregado().getId())).findFirst().orElseThrow();
        assertEquals("Aceite", membro.getConvite().getEstado().getDesignacao());
        assertEquals("Pendente", membro.getEstadoParticipacao().getDesignacao());
        int avisosAposConvite = AvisosFinanceiros.historico(convidado, null).avisos().size();
        OrcamentoService planos = new OrcamentoService(gestor);
        OrcamentoAnual plano = planos.criarOrcamento(casa.getId(), 2026);
        planos.adicionarLinha(plano.getId(), inserirRubricaDespesa().getId(), new BigDecimal("360.00"));
        PropostaOrcamentoService propostas = new PropostaOrcamentoService(convidado);
        assertTrue(propostas.listarPropostasPendentes().isEmpty());
        planos.confirmarOrcamento(plano.getId());
        assertEquals(List.of(membro), NotificacaoOrcamentoService.destinatarios(plano, List.of(membro)));
        List<PropostaPendente> lista = propostas.listarPropostasPendentes();
        assertEquals(1, lista.size());
        PropostaPendente proposta = lista.get(0);
        assertEquals(membro.getId(), proposta.membroId());
        assertEquals(plano.getId(), proposta.orcamentoId());
        PropostaOrcamentoService outro = new PropostaOrcamentoService(gestor);
        assertTrue(outro.listarPropostasPendentes().isEmpty());
        assertThrows(SecurityException.class, () -> outro.responderProposta(proposta, true));
        assertThrows(SecurityException.class, () -> outro.consultarPropostaPendente(membro.getId(), plano.getId()));
        int avisosGestor = AvisosFinanceiros.historico(gestor, null).avisos().size();
        LinhaOrcamento linha = propostas.consultarPropostaPendente(membro.getId(), plano.getId()).get(0);
        assertEquals(new BigDecimal("360.00"), linha.getValorPrevisto());
        assertEquals(new BigDecimal("30.00"), linha.getValorDoMes(1));
        assertEquals(1, propostas.listarPropostasPendentes().size());
        assertEquals(avisosGestor, AvisosFinanceiros.historico(gestor, null).avisos().size());
        assertEquals(avisosAposConvite, AvisosFinanceiros.historico(convidado, null).avisos().size());
        reverterDepoisDe(() -> {
            propostas.responderProposta(proposta, false);
            assertEquals(avisosGestor + 1, AvisosFinanceiros.historico(gestor, null).avisos().size());
            assertTrue(AvisosFinanceiros.historico(gestor, null).avisos().get(0).mensagem().contains("recusou"));
            assertThrows(IllegalStateException.class, () -> propostas.consultarPropostaPendente(membro.getId(), plano.getId()));
            assertEquals(linha.getValorPrevisto(), planos.consultarDetalhe(plano.getId()).get(0).getValorPrevisto());
            Membro recusado = new MembroDaoImpl().procurarPorId(membro.getId()).orElseThrow();
            assertEquals("Rejeitada", recusado.getEstadoParticipacao().getDesignacao());
            assertNull(recusado.getDataSaida());
            assertTrue(propostas.listarPropostasPendentes().isEmpty());
        });
        propostas.responderProposta(proposta, true);
        assertEquals(avisosGestor + 1, AvisosFinanceiros.historico(gestor, null).avisos().size());
        assertTrue(AvisosFinanceiros.historico(gestor, null).avisos().get(0).mensagem().contains("aceitou"));
        assertEquals(linha.getValorPrevisto(), planos.consultarDetalhe(plano.getId()).get(0).getValorPrevisto());
        assertTrue(propostas.listarPropostasPendentes().isEmpty());
        assertTrue(new MembroDaoImpl().procurarPorId(membro.getId()).orElseThrow().isAtivo());
        assertThrows(IllegalStateException.class, () -> propostas.responderProposta(proposta, false));
    }

    @Test
    void novoConviteAposRecusaDaPropostaPreservaAParticipacaoRejeitada() {
        AuthService gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", "gestor@example.net", SENHA);
        gestor.iniciarSessaoPersistida("gestor@example.net", SENHA);
        Long casa = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado().getId();
        OrcamentoService planos = new OrcamentoService(gestor);
        OrcamentoAnual plano = planos.criarOrcamento(casa, 2026);
        planos.adicionarLinha(plano.getId(), inserirRubricaDespesa().getId(), BigDecimal.TEN);
        planos.confirmarOrcamento(plano.getId());

        AuthService convidado = autenticacao();
        convidado.registarContaPersistida("Convidado", EMAIL, SENHA);
        convidado.iniciarSessaoPersistida(EMAIL, SENHA);
        GerirConvitesService enviados = convitesSemEnvioExterno(gestor);
        GerirConvitesService recebidos = convitesSemEnvioExterno(convidado);
        PropostaOrcamentoService propostas = new PropostaOrcamentoService(convidado);
        AgregadoService agregados = AgregadoService.paraMySql(convidado);
        MembroDaoImpl membros = new MembroDaoImpl();

        Long primeiro = enviados.convidarAdultoPersistido(casa, EMAIL).conviteId();
        recebidos.responderConvitePersistido(primeiro, true);
        PropostaPendente original = propostas.listarPropostasPendentes().get(0);
        propostas.responderProposta(original, false);
        Membro recusado = membros.procurarPorId(original.membroId()).orElseThrow();
        assertEquals("Rejeitada", recusado.getEstadoParticipacao().getDesignacao());
        assertNull(recusado.getDataSaida());
        assertTrue(propostas.listarPropostasPendentes().isEmpty());
        assertThrows(SecurityException.class, () -> agregados.consultarAgregadoPersistido(casa));

        Long segundo = enviados.convidarAdultoPersistido(casa, EMAIL).conviteId();
        assertNotEquals(primeiro, segundo);
        assertThrows(IllegalStateException.class, () -> enviados.convidarAdultoPersistido(casa, EMAIL));
        recebidos.responderConvitePersistido(segundo, true);
        List<PropostaPendente> pendentes = propostas.listarPropostasPendentes();
        assertEquals(1, pendentes.size());
        PropostaPendente nova = pendentes.get(0);
        assertNotEquals(original.membroId(), nova.membroId());
        assertEquals(plano.getId(), nova.orcamentoId());
        Membro pendente = membros.procurarPorId(nova.membroId()).orElseThrow();
        assertEquals(segundo, pendente.getConvite().getId());
        assertEquals("Pendente", pendente.getEstadoParticipacao().getDesignacao());
        assertThrows(IllegalStateException.class, () -> propostas.responderProposta(original, true));
        assertThrows(SecurityException.class, () -> agregados.consultarAgregadoPersistido(casa));
        assertThrows(IllegalStateException.class, () -> enviados.convidarAdultoPersistido(casa, EMAIL));

        propostas.responderProposta(nova, true);
        assertTrue(propostas.listarPropostasPendentes().isEmpty());
        assertThrows(IllegalStateException.class, () -> propostas.responderProposta(nova, false));
        assertTrue(membros.procurarPorId(nova.membroId()).orElseThrow().isAtivo());
        assertEquals(casa, agregados.consultarAgregadoPersistido(casa).getAgregado().getId());
        assertThrows(IllegalStateException.class, () -> enviados.convidarAdultoPersistido(casa, EMAIL));
        Membro historico = membros.procurarPorId(original.membroId()).orElseThrow();
        assertEquals("Rejeitada", historico.getEstadoParticipacao().getDesignacao());
        assertEquals(primeiro, historico.getConvite().getId());
        assertEquals("Aceite", historico.getConvite().getEstado().getDesignacao());
        assertEquals(recusado.getDataEntrada(), historico.getDataEntrada());
        assertNull(historico.getDataSaida());
    }

    @Test
    void consultaGravaExpiracaoApenasNosConvitesAutorizados() {
        AuthService gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", "gestor@example.net", SENHA);
        gestor.iniciarSessaoPersistida("gestor@example.net", SENHA);
        Agregado casa = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado();
        AuthService convidado = autenticacao();
        convidado.registarContaPersistida("Convidado", EMAIL, SENHA);
        convidado.iniciarSessaoPersistida(EMAIL, SENHA);
        TipoUtilizador tipo = new TipoUtilizadorDaoImpl().procurarPorDesignacao(TipoUtilizador.DESIGNACAO_ADULTO).orElseThrow();
        EstadoConvite pendente = new EstadoConviteDaoImpl().procurarPorDesignacao("Pendente").orElseThrow();
        ConviteDaoImpl dao = new ConviteDaoImpl();
        LocalDateTime antigo = LocalDateTime.now().minusDays(22);
        Convite recebido = dao.inserir(new Convite(casa.getId(), tipo, pendente, EMAIL, antigo));
        Convite outro = dao.inserir(new Convite(casa.getId(), tipo, pendente, "outro@example.net", antigo));
        Convite recente = dao.inserir(new Convite(casa.getId(), tipo, pendente, "novo@example.net",
                LocalDateTime.now().minusDays(1)));

        GerirConvitesService destinatario = GerirConvitesService.paraMySql(convidado);
        assertTrue(destinatario.consultarConvitesRecebidos().isEmpty());
        Convite expirado = dao.procurarPorId(recebido.getId()).orElseThrow();
        assertEquals("Expirado", expirado.getEstado().getDesignacao());
        assertNull(expirado.getDataResposta());
        assertThrows(IllegalStateException.class, () -> destinatario.responderConvitePersistido(recebido.getId(), true));
        assertEquals(1, new MembroDaoImpl().listarPorAgregado(casa.getId()).size());
        assertThrows(SecurityException.class, () -> destinatario.listarConvitesEnviadosPendentesPersistidos(casa.getId()));
        assertEquals("Pendente", dao.procurarPorId(outro.getId()).orElseThrow().getEstado().getDesignacao());

        GerirConvitesService enviados = GerirConvitesService.paraMySql(gestor);
        assertThrows(SecurityException.class, () -> destinatario.reenviarConvitePersistido(casa.getId(), recente.getId()));
        assertThrows(SecurityException.class, () -> destinatario.convidarAdultoPersistido(casa.getId(), "novo2@example.net"));
        Convite vencido = dao.inserir(new Convite(casa.getId(), tipo, pendente, "vencido@example.net", antigo));
        assertThrows(IllegalStateException.class, () -> enviados.reenviarConvitePersistido(casa.getId(), vencido.getId()));
        assertEquals("Expirado", dao.procurarPorId(vencido.getId()).orElseThrow().getEstado().getDesignacao());
        List<Convite> lista = enviados.listarConvitesEnviadosPendentesPersistidos(casa.getId());
        assertEquals(1, lista.size());
        assertEquals(recente.getId(), lista.get(0).getId());
        assertEquals("Expirado", dao.procurarPorId(outro.getId()).orElseThrow().getEstado().getDesignacao());
        enviados.cancelarConvitePersistido(recente.getId());
        assertTrue(enviados.listarConvitesEnviadosPendentesPersistidos(casa.getId()).isEmpty());
        assertEquals("Cancelado", dao.procurarPorId(recente.getId()).orElseThrow().getEstado().getDesignacao());
    }

    @Test
    void conviteAdultoExigeContaAntesDeGuardarOuEnviar() {
        AuthService gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", "gestor@example.net", SENHA);
        gestor.iniciarSessaoPersistida("gestor@example.net", SENHA);
        Long grupo = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado().getId();
        List<String> enviados = new ArrayList<>();
        TemplateNotificacao modelo = new TemplateNotificacao(new TipoNotificacao("Convite", "Teste"), "Convite", "{gestor}");
        GerirConvitesService servico = GerirConvitesService.paraMySql(gestor,
                new EmailConvite((destino, template, valores) -> enviados.add(destino), modelo));

        var ausente = assertThrows(IllegalArgumentException.class, () -> servico.convidarAdultoPersistido(grupo, EMAIL));
        assertEquals("Esta conta não existe.", ausente.getMessage());
        var invalido = assertThrows(IllegalArgumentException.class, () -> servico.convidarAdultoPersistido(grupo, "invalido"));
        assertTrue(invalido.getMessage().contains("e-mail válido"));
        assertTrue(new ConviteDaoImpl().listarPorAgregado(grupo).isEmpty());
        assertTrue(enviados.isEmpty());

        AuthService convidado = autenticacao();
        convidado.registarContaPersistida("Adulto", EMAIL, SENHA);
        Utilizador conta = convidado.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        ResultadoEnvio feito = servico.convidarAdultoPersistido(grupo, "  " + EMAIL.toUpperCase(java.util.Locale.ROOT) + "  ");
        assertTrue(feito.enviado());
        assertEquals(List.of(EMAIL), enviados);
        assertEquals(1, new AvisoDao().recentes(conta.getId()).size());
        assertEquals(feito.conviteId(), convitesSemEnvioExterno(convidado).consultarCaixa(null).recebidos().get(0).id());
    }

    @Test
    void contaDesativadaOuDeOutroTipoNaoRecebeConviteDeAdulto() {
        AuthService gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", "gestor@example.net", SENHA);
        gestor.iniciarSessaoPersistida("gestor@example.net", SENHA);
        Long grupo = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado().getId();
        TemplateNotificacao modelo = new TemplateNotificacao(new TipoNotificacao("Convite", "Teste"), "Convite", "{gestor}");
        GerirConvitesService servico = GerirConvitesService.paraMySql(gestor,
                new EmailConvite((destino, template, valores) -> fail("Não devia tentar o envio"), modelo));
        UtilizadorDaoImpl contas = new UtilizadorDaoImpl();
        for (String tipo : List.of("Crianca", "Administrador", "Adulto")) {
            TipoUtilizador perfil = new TipoUtilizadorDaoImpl().procurarPorDesignacao(tipo).orElseThrow();
            String email = tipo.toLowerCase(java.util.Locale.ROOT) + "@example.net";
            Utilizador pessoa = new Utilizador(perfil, "Destinatário", email, AuthService.criarHashPalavraPasse(SENHA));
            if (tipo.equals("Adulto")) pessoa.setAtivo(false);
            contas.inserir(pessoa);
            assertThrows(IllegalStateException.class, () -> servico.convidarAdultoPersistido(grupo, email));
            assertTrue(new AvisoDao().recentes(pessoa.getId()).isEmpty());
        }
        assertTrue(new ConviteDaoImpl().listarPorAgregado(grupo).isEmpty());
    }

    @Test
    void reenvioDeAdultoVoltaAValidarOEmailEMantemOConviteAntigo() {
        AuthService gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", "gestor@example.net", SENHA);
        gestor.iniciarSessaoPersistida("gestor@example.net", SENHA);
        Long grupo = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado().getId();
        TemplateNotificacao modelo = new TemplateNotificacao(new TipoNotificacao("Convite", "Teste"), "Convite", "{gestor}");
        List<String> enviados = new ArrayList<>();
        GerirConvitesService servico = GerirConvitesService.paraMySql(gestor,
                new EmailConvite((destino, template, valores) -> enviados.add(destino), modelo));
        var tipo = new TipoUtilizadorDaoImpl().procurarPorDesignacao(TipoUtilizador.DESIGNACAO_ADULTO).orElseThrow();
        var pendente = new EstadoConviteDaoImpl().procurarPorDesignacao("Pendente").orElseThrow();
        ConviteDaoImpl dao = new ConviteDaoImpl();
        Long id = dao.inserir(new Convite(grupo, tipo, pendente, EMAIL, LocalDateTime.now().withNano(0))).getId();
        var novo = assertThrows(IllegalArgumentException.class, () -> servico.convidarAdultoPersistido(grupo, EMAIL));
        assertEquals("Esta conta não existe.", novo.getMessage());
        var ausente = assertThrows(IllegalArgumentException.class, () -> servico.reenviarConvitePersistido(grupo, id));
        assertEquals("Esta conta não existe.", ausente.getMessage());
        assertTrue(enviados.isEmpty());
        autenticacao().registarContaPersistida("Convidado", EMAIL, SENHA);
        assertTrue(servico.reenviarConvitePersistido(grupo, id).enviado());
        UtilizadorDaoImpl contas = new UtilizadorDaoImpl();
        Utilizador pessoa = contas.procurarPorEmail(EMAIL).orElseThrow();
        pessoa.setAtivo(false);
        assertTrue(contas.atualizar(pessoa));
        assertThrows(IllegalStateException.class, () -> servico.reenviarConvitePersistido(grupo, id));
        assertEquals(List.of(EMAIL), enviados);
        assertEquals(1, dao.listarPorAgregado(grupo).size());
        assertEquals("Pendente", dao.procurarPorId(id).orElseThrow().getEstado().getDesignacao());
    }

    @Test
    void falhaDeEnvioConservaConviteConfirmadoEReenvioPreservaPrazo() {
        AuthService gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", EMAIL, SENHA);
        gestor.iniciarSessaoPersistida(EMAIL, SENHA);
        Long grupo = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado().getId();
        ConviteDaoImpl dao = new ConviteDaoImpl();
        TemplateNotificacao modelo = new TemplateNotificacao(new TipoNotificacao("Convite", "Teste"), "Convite", "{gestor}");
        ArrayList<String> tentativas = new java.util.ArrayList<String>();
        EmailConvite canal = new com.gestaofinanceira.service.gerirconvites.EmailConvite((destino, template, valores) -> {
            assertFalse(DatabaseConnection.emTransacao());
            assertEquals(1, dao.listarPorAgregado(grupo).size());
            tentativas.add(destino);
            if (tentativas.size() == 1) throw new IllegalStateException("SMTP indisponível");
        }, modelo);
        GerirConvitesService servico = GerirConvitesService.paraMySql(gestor, canal);
        String destino = "convidado@example.net";
        autenticacao().registarContaPersistida("Convidado", destino, SENHA);
        ResultadoEnvio resultado = servico.convidarAdultoPersistido(grupo, destino);
        assertFalse(resultado.enviado());
        Long id = resultado.conviteId();
        LocalDateTime data = dao.procurarPorId(id).orElseThrow().getDataEnvio();
        assertEquals(0, data.getNano(), "O DATETIME do convite guarda segundos inteiros");
        assertThrows(IllegalStateException.class, () -> servico.convidarAdultoPersistido(grupo, destino));
        assertThrows(IllegalStateException.class, () -> DatabaseConnection.inTransaction(
                () -> servico.reenviarConvitePersistido(grupo, id)));
        ResultadoEnvio reenvio = servico.reenviarConvitePersistido(grupo, id);
        assertTrue(reenvio.enviado());
        assertEquals(id, reenvio.conviteId());
        assertEquals(data, dao.procurarPorId(id).orElseThrow().getDataEnvio());
        servico.cancelarConvitePersistido(id);
        assertThrows(IllegalStateException.class, () -> servico.reenviarConvitePersistido(grupo, id));
        assertEquals(java.util.List.of(destino, destino), tentativas);
    }

    @Test
    void conviteDeCriancaDistingueContasSemGravarNemEnviarOutroConvite() {
        AuthService gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", EMAIL, SENHA);
        gestor.iniciarSessaoPersistida(EMAIL, SENHA);
        Long grupo = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado().getId();
        List<String> enviados = new ArrayList<>();
        TemplateNotificacao modelo = new TemplateNotificacao(new TipoNotificacao("Convite", "Teste"), "Convite", "{gestor}");
        GerirConvitesService servico = GerirConvitesService.paraMySql(gestor,
                new EmailConvite((destino, template, valores) -> enviados.add(destino), modelo));

        String adulto = "outro@example.net";
        autenticacao().registarContaPersistida("Outro adulto", adulto, SENHA);
        var erroAdulto = assertThrows(IllegalStateException.class,
                () -> servico.convidarCriancaPersistida(grupo, "Filho", "  OUTRO@example.net  ", SENHA));
        assertEquals("Este e-mail já pertence a uma conta de adulto. Usa outro e-mail.", erroAdulto.getMessage());
        assertTrue(new ConviteDaoImpl().listarPorAgregado(grupo).isEmpty());
        assertTrue(enviados.isEmpty());

        String crianca = "filho@example.net";
        ResultadoEnvio original = servico.convidarCriancaPersistida(grupo, "Filho", crianca, SENHA);
        var erroCrianca = assertThrows(IllegalStateException.class,
                () -> servico.convidarCriancaPersistida(grupo, "Outra criança", crianca, SENHA));
        assertEquals("Este e-mail já pertence a uma conta de criança. Usa outro e-mail.", erroCrianca.getMessage());
        assertEquals(List.of(crianca), enviados);
        assertEquals(1, new ConviteDaoImpl().listarPorAgregado(grupo).size());
        assertTrue(servico.reenviarConvitePersistido(grupo, original.conviteId()).enviado());
        assertEquals(List.of(crianca, crianca), enviados);
    }

    @Test
    void conviteDeCriancaGuardaContaEMembroJuntosMesmoSemEmail() {
        AuthService gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", EMAIL, SENHA);
        gestor.iniciarSessaoPersistida(EMAIL, SENHA);
        Long grupo = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado().getId();
        EmailConvite canal = new com.gestaofinanceira.service.gerirconvites.EmailConvite((destino, template, valores) -> {
            throw new IllegalStateException("SMTP indisponível");
        }, new TemplateNotificacao(new TipoNotificacao("Convite", "Teste"), "Convite", "{gestor}"));
        GerirConvitesService servico = GerirConvitesService.paraMySql(gestor, canal);
        String destino = "menor@example.net";
        assertThrows(IllegalArgumentException.class,
                () -> servico.convidarCriancaPersistida(grupo, "Filho", destino, ""));
        assertTrue(new ConviteDaoImpl().listarPorAgregado(grupo).isEmpty());
        ResultadoEnvio resultado = servico.convidarCriancaPersistida(grupo, "Filho", destino, SENHA);
        assertFalse(resultado.enviado());
        UtilizadorDaoImpl contas = new UtilizadorDaoImpl();
        Utilizador conta = contas.procurarPorEmail(destino).orElseThrow();
        List<Membro> participacoes = new MembroDaoImpl().listarPorUtilizador(conta.getId());
        assertEquals(1, participacoes.size());
        assertEquals(grupo, participacoes.get(0).getAgregado().getId());
        LocalDateTime envio = new ConviteDaoImpl().procurarPorId(resultado.conviteId()).orElseThrow().getDataEnvio();
        assertEquals(0, envio.getNano());
        assertEquals(envio, participacoes.get(0).getDataEntrada());
        assertEquals(envio, conta.getDataRegisto());
        servico.cancelarConvitePersistido(resultado.conviteId());
        assertFalse(contas.procurarPorId(conta.getId()).orElseThrow().isAtivo());
        var erro = assertThrows(IllegalStateException.class,
                () -> servico.convidarCriancaPersistida(grupo, "Filho", destino, SENHA));
        assertTrue(erro.getMessage().contains("conta de criança"));
        assertEquals(1, new ConviteDaoImpl().listarPorAgregado(grupo).size());
        assertFalse(contas.procurarPorEmail(destino).orElseThrow().isAtivo());
    }

    @Test
    void falhaAoAceitarConviteReverteAParticipacao() throws Exception {
        AuthService gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", "gestor@example.net", SENHA);
        gestor.iniciarSessaoPersistida("gestor@example.net", SENHA);
        Agregado agregado = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado();
        AuthService convidado = autenticacao();
        convidado.registarContaPersistida("Convidado", EMAIL, SENHA);
        convidado.iniciarSessaoPersistida(EMAIL, SENHA);
        TipoUtilizador tipo = new TipoUtilizadorDaoImpl().procurarPorDesignacao(TipoUtilizador.DESIGNACAO_ADULTO).orElseThrow();
        EstadoConviteDaoImpl estados = new EstadoConviteDaoImpl();
        ConviteDaoImpl dao = new ConviteDaoImpl();
        EstadoConvite pendente = estados.procurarPorDesignacao("Pendente").orElseThrow();
        Convite convite = dao.inserir(new Convite(agregado.getId(), tipo, pendente, EMAIL, LocalDateTime.now().minusMinutes(1)));
        GerirConvitesService servico = GerirConvitesService.paraMySql(convidado);

        assertEquals("Casa", servico.consultarConvitesRecebidos().get(0).agregado());
        assertTrue(GerirConvitesService.paraMySql(gestor)
                .consultarConvitesRecebidos().isEmpty());

        // Obriga a escrita da resposta a falhar depois de a participação ser inserida.
        try (Statement sql = base.createStatement()) {
            EstadoConvite aceite = estados.procurarPorDesignacao("Aceite").orElseThrow();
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

        GerirConvitesService enviados = GerirConvitesService.paraMySql(gestor);
        Convite outro = dao.inserir(new Convite(agregado.getId(), tipo, pendente, "outro@example.net",
                LocalDateTime.now().minusMinutes(1)));
        assertThrows(SecurityException.class, () -> servico.listarConvitesEnviadosPendentesPersistidos(agregado.getId()));
        assertThrows(SecurityException.class, () -> servico.cancelarConvitePersistido(outro.getId()));
        List<Convite> lista = enviados.listarConvitesEnviadosPendentesPersistidos(agregado.getId());
        assertEquals(1, lista.size());
        assertEquals(outro.getId(), lista.get(0).getId());
        enviados.cancelarConvitePersistido(outro.getId());
        assertTrue(enviados.listarConvitesEnviadosPendentesPersistidos(agregado.getId()).isEmpty());
        assertEquals("Cancelado", dao.procurarPorId(outro.getId()).orElseThrow().getEstado().getDesignacao());
    }

    @Test
    void editarRubricaPreservaCategoriaOriginalERecusaFormularioDesatualizado() throws Exception {
        AuthService auth = autenticacao();
        GestaoContasService gestao = GestaoContasService.paraMySql(auth);
        gestao.criarPrimeiroAdministradorPersistido("Administrador", "admin@example.net", null, SENHA);
        Sessao admin = auth.iniciarSessaoPersistida("admin@example.net", SENHA);
        CatalogoRubricasService catalogo = new CatalogoRubricasService(auth);
        TipoRubrica despesa = catalogo.getTiposCatalogo().stream()
                .filter(tipo -> TipoRubrica.GASTO.equals(tipo.getDesignacao())).findFirst().orElseThrow();
        RubricaDaoImpl dao = new RubricaDaoImpl();

        Rubrica original = catalogo.criar(admin, "Água", despesa);
        try (PreparedStatement preparar = base.prepareStatement("UPDATE rubrica SET categoria = ? WHERE id = ?")) {
            preparar.setString(1, "Habitação");
            preparar.setLong(2, original.getId());
            assertEquals(1, preparar.executeUpdate());
        }
        Rubrica desativada = catalogo.editarNomeEEstado(admin, original, "Água da rede", false);
        assertFalse(desativada.isAtivo());
        assertTrue(catalogo.listar(false).isEmpty());
        assertThrows(IllegalStateException.class, () -> catalogo.editarNomeEEstado(admin, original, "Outra", true));
        assertEquals("Água da rede", dao.procurarPorId(original.getId()).orElseThrow().getNome());
        Rubrica reativada = catalogo.editarNomeEEstado(admin, desativada, "Água", true);
        assertTrue(reativada.isAtivo());
        assertEquals("Água", dao.listarAtivas().get(0).getNome());
        assertEquals("Habitação", catalogo.listar(false).get(0).getCategoriaCatalogo());
        catalogo.criar(admin, "Eletricidade", despesa);
        assertThrows(IllegalArgumentException.class,
                () -> catalogo.editarNomeEEstado(admin, reativada, "Eletricidade", false));
        assertTrue(dao.procurarPorId(original.getId()).orElseThrow().isAtivo());
        catalogo.alternarAtivo(admin, reativada);
        catalogo.editar(admin, reativada, "Água da rede", despesa);
        try (PreparedStatement consulta = base.prepareStatement("SELECT categoria, nome, ativo FROM rubrica WHERE id = ?")) {
            consulta.setLong(1, original.getId());
            try (ResultSet dados = consulta.executeQuery()) {
                assertTrue(dados.next());
                assertEquals("Habitação", dados.getString("categoria"));
                assertEquals("Água da rede", dados.getString("nome"));
                assertFalse(dados.getBoolean("ativo"));
            }
        }
    }

    @Test
    void rubricasPersistemEObedecemAoEstadoAtualDoAdministrador() throws Exception {
        AuthService auth = autenticacao();
        GestaoContasService gestao = GestaoContasService.paraMySql(auth);
        gestao.criarPrimeiroAdministradorPersistido("Administrador", "admin@example.net", null, SENHA);
        Sessao admin = auth.iniciarSessaoPersistida("admin@example.net", SENHA);
        CatalogoRubricasService catalogo = new CatalogoRubricasService(auth);
        TipoRubrica despesa = catalogo.getTiposCatalogo().stream()
                .filter(tipo -> TipoRubrica.GASTO.equals(tipo.getDesignacao())).findFirst().orElseThrow();
        RubricaDaoImpl dao = new RubricaDaoImpl();

        assertThrows(IllegalStateException.class, () -> DatabaseConnection.inTransaction(() -> {
            catalogo.criar(admin, "Rubrica revertida", despesa);
            throw new IllegalStateException("Falha posterior na transação");
        }));
        assertTrue(dao.listarTodos().isEmpty());

        Rubrica criada = catalogo.criar(admin, "Refeições", despesa);
        assertThrows(IllegalArgumentException.class, () -> catalogo.criar(admin, "REFEICOES", despesa));
        catalogo.editar(admin, criada, "Alimentação", despesa);
        catalogo.alternarAtivo(admin, criada);
        Rubrica guardada = dao.procurarPorId(criada.getId()).orElseThrow();
        assertEquals("Alimentação", guardada.getNome());
        assertFalse(guardada.isAtivo());
        assertTrue(dao.listarAtivas().isEmpty());

        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement sql = ligacao.prepareStatement("UPDATE utilizador SET ativo = FALSE WHERE id = ?")) {
            sql.setLong(1, admin.getUtilizador().getId());
            assertEquals(1, sql.executeUpdate());
        }
        assertThrows(SecurityException.class, () -> catalogo.alternarAtivo(admin, criada));
        assertFalse(dao.procurarPorId(criada.getId()).orElseThrow().isAtivo());
    }

    @Test
    void fechoIncluiMensalidadeVencidaMesmoComSessaoAberta() {
        AuthService auth = autenticacao();
        Long id = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado().getId();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Agregado casa = auth.consultarParticipacaoPessoalPersistida().getAgregado();
        Rubrica rubrica = inserirRubricaDespesa();
        OrcamentoService planos = new OrcamentoService(auth);
        OrcamentoAnual plano = planos.criarOrcamento(id, 2026);
        planos.adicionarLinha(plano.getId(), rubrica.getId(), new BigDecimal("96.00"));

        LocalDate inicio = LocalDate.of(2026, 1, 15);
        Periodicidade mensal = new PeriodicidadeDaoImpl().listarTodos().get(0);
        DespesaRecorrenteService recorrencias = new DespesaRecorrenteService(true);
        List<Movimento> serie = new MovimentoService(auth).registarSerie(casa, rubrica, BigDecimal.TEN,
                "Mensalidade", null, false, mensal.getId(), inicio, inicio.plusMonths(2), inicio, recorrencias);
        MovimentoDaoImpl movimentos = new MovimentoDaoImpl();
        assertFalse(movimentos.procurarPorId(serie.get(1).getId()).orElseThrow().isVisivel());

        FechoService fechos = new FechoService(recorrencias, auth);
        YearMonth fevereiro = YearMonth.from(inicio).plusMonths(1);
        LocalDateTime primeiroDeMarco = fevereiro.plusMonths(1).atDay(1).atStartOfDay();
        assertThrows(IllegalStateException.class, () -> fechos.fecharMes(id, fevereiro, primeiroDeMarco.minusNanos(1)));
        assertTrue(new FechoMensalDaoImpl().listarPorAgregado(id).isEmpty());
        assertFalse(movimentos.procurarPorId(serie.get(1).getId()).orElseThrow().isVisivel());

        ResultadoFechoMes resultado = fechos.fecharMes(id, fevereiro, primeiroDeMarco);
        assertEquals(new BigDecimal("10.00"), resultado.relatorio().gastos());
        assertEquals(1, resultado.recorrentesVisiveis().size());
        for (Movimento ocorrencia : serie) {
            assertEquals(Boolean.FALSE, movimentos.procurarPorId(ocorrencia.getId()).orElseThrow().isNecessario());
        }
        assertEquals(1, resultado.excessosPorJustificar().size());
        assertTrue(movimentos.procurarPorId(serie.get(1).getId()).orElseThrow().isVisivel());
        assertFalse(movimentos.procurarPorId(serie.get(2).getId()).orElseThrow().isVisivel());
        assertEquals(1, fechos.tornarVisiveisNoArranque(id, inicio.plusMonths(2)));
        Indicadores recalculado = new AnaliseService().doMes(casa, fevereiro, movimentos.listarPorAgregado(id), List.of());
        assertEquals(resultado.relatorio().gastos(), recalculado.gastos());
    }

    @Test
    void arranqueRespeitaFechoAntecipadoAntigoAteOAgregadoReabrirOMes() {
        AuthService auth = autenticacao();
        Agregado casa = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Long id = casa.getId();
        LocalDate inicio = LocalDate.of(2026, 1, 15);
        Periodicidade mensal = new PeriodicidadeDaoImpl().procurarPorDesignacao("Mensal").orElseThrow();
        DespesaRecorrenteService recorrencias = new DespesaRecorrenteService(true);
        List<Movimento> serie = new MovimentoService(auth).registarSerie(casa, inserirRubricaDespesa(), BigDecimal.TEN,
                "Mensalidade", null, true, mensal.getId(), inicio, inicio.plusMonths(2), inicio, recorrencias);

        // A versão anterior deixava fechar a 10 de fevereiro com a mensalidade de dia 15 ainda oculta.
        YearMonth fevereiro = YearMonth.from(inicio).plusMonths(1);
        FechoMensal antigo = new FechoMensalDaoImpl().inserir(new FechoMensal(casa, fevereiro.getYear(),
                fevereiro.getMonthValue(), fevereiro.atDay(10).atStartOfDay()));
        Movimento mensalidade = serie.get(1);
        mensalidade.setFechoMensal(antigo);
        MovimentoDaoImpl movimentos = new MovimentoDaoImpl();
        assertTrue(movimentos.atualizar(mensalidade));

        FechoService fechos = new FechoService(recorrencias, auth);
        LocalDate hoje = inicio.plusMonths(2);
        assertEquals(1, fechos.tornarVisiveisNoArranque(id, hoje));
        assertFalse(movimentos.procurarPorId(mensalidade.getId()).orElseThrow().isVisivel());
        assertTrue(movimentos.procurarPorId(serie.get(2).getId()).orElseThrow().isVisivel());
        assertEquals(0, fechos.tornarVisiveisNoArranque(id, hoje));

        fechos.reabrirMes(id, fevereiro, hoje.atStartOfDay());
        assertEquals(1, fechos.tornarVisiveisNoArranque(id, hoje));
        assertTrue(movimentos.procurarPorId(mensalidade.getId()).orElseThrow().isVisivel());
        ResultadoFechoMes refeito = fechos.fecharMes(id, fevereiro, hoje.atTime(12, 0));
        assertEquals(antigo.getId(), refeito.fecho().getId());
        assertEquals(new BigDecimal("10.00"), refeito.relatorio().gastos());
    }

    @Test
    void arranqueTornaVisiveisApenasAsOcorrenciasAtivasAteAoDiaAtual() throws Exception {
        AuthService auth = autenticacao();
        ResultadoRegisto conta = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA);
        Agregado agregado = conta.getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        AuthService administradorAuth = autenticacao();
        GestaoContasService.paraMySql(administradorAuth)
                .criarPrimeiroAdministradorPersistido("Administrador", "admin@example.net", null, SENHA);
        Sessao admin = administradorAuth.iniciarSessaoPersistida("admin@example.net", SENHA);
        CatalogoRubricasService catalogo = new CatalogoRubricasService(administradorAuth);
        TipoRubrica tipo = catalogo.getTiposCatalogo().stream()
                .filter(tipoRubrica -> TipoRubrica.GASTO.equals(tipoRubrica.getDesignacao())).findFirst().orElseThrow();
        Rubrica rubrica = catalogo.criar(admin, "Mensalidade", tipo);

        LocalDate inicio = LocalDate.of(2026, 1, 15);
        Periodicidade periodicidade = new PeriodicidadeDaoImpl().listarTodos().get(0);
        DespesaRecorrenteService recorrencias = new DespesaRecorrenteService(true);
        MovimentoService movimentos = new MovimentoService(auth);
        List<Movimento> ocorrencias = movimentos.registarSerie(agregado, rubrica, new BigDecimal("10.00"),
                "Mensalidade", null, true, periodicidade.getId(), inicio, inicio.plusMonths(4), inicio, recorrencias);
        MovimentoDaoImpl dao = new MovimentoDaoImpl();
        assertTrue(dao.eliminar(ocorrencias.get(2).getId()));
        assertFalse(dao.procurarPorId(ocorrencias.get(1).getId()).orElseThrow().isVisivel());

        LocalDate hoje = inicio.plusMonths(3);
        assertThrows(SecurityException.class,
                () -> new FechoService(recorrencias, administradorAuth).tornarVisiveisNoArranque(agregado.getId(), hoje));
        FechoService servico = new FechoService(recorrencias, auth);
        try (Statement sql = base.createStatement()) {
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
            Movimento guardada = dao.procurarPorId(ocorrencias.get(indice).getId()).orElseThrow();
            assertTrue(guardada.isVisivel());
            assertNull(guardada.getFechoMensal());
        }
        assertFalse(dao.procurarPorId(ocorrencias.get(2).getId()).orElseThrow().isVisivel());
        assertFalse(dao.procurarPorId(ocorrencias.get(4).getId()).orElseThrow().isVisivel());
    }

    @Test
    void alterarETerminarSeriePreservaOcorrenciasAnteriores() {
        AuthService auth = autenticacao();
        Agregado casa = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        LocalDate inicio = LocalDate.of(2026, 1, 31);
        Periodicidade mensal = new PeriodicidadeDaoImpl().procurarPorDesignacao("Mensal").orElseThrow();
        DespesaRecorrenteService recorrencias = new DespesaRecorrenteService(true);
        MovimentoService movimentos = new MovimentoService(auth);
        List<Movimento> serie = movimentos.registarSerie(casa, inserirRubricaDespesa(), new BigDecimal("12.34"),
                "Mensalidade", null, true, mensal.getId(), inicio, inicio.plusMonths(3), inicio, recorrencias);
        assertEquals(4, serie.size());
        assertEquals(LocalDate.of(2026, 2, 28), serie.get(1).getDataDocumento());
        assertEquals(LocalDate.of(2026, 3, 31), serie.get(2).getDataDocumento());
        FechoService fechos = new FechoService(recorrencias, auth);
        fechos.tornarVisiveisNoArranque(casa.getId(), inicio.plusMonths(1));
        MovimentoDaoImpl dao = new MovimentoDaoImpl();
        Movimento fevereiro = dao.procurarPorId(serie.get(1).getId()).orElseThrow();
        assertEquals(3, movimentos.alterarEsteESeguintes(fevereiro, new BigDecimal("23.45"), "Novo valor").size());
        assertEquals(new BigDecimal("12.34"), dao.procurarPorId(serie.get(0).getId()).orElseThrow().getValor());
        assertEquals(new BigDecimal("23.45"), dao.procurarPorId(serie.get(3).getId()).orElseThrow().getValor());
        assertEquals(3, movimentos.terminarSerie(fevereiro, fevereiro.getDataDocumento(), recorrencias).size());
        assertEquals(0, fechos.tornarVisiveisNoArranque(casa.getId(), inicio.plusMonths(4)));
        List<Movimento> restantes = dao.listarPorAgregado(casa.getId());
        assertEquals(1, restantes.size());
        assertEquals(serie.get(0).getId(), restantes.get(0).getId());
        assertFalse(restantes.get(0).getDespesaRecorrente().isAtiva());
    }

    @Test
    void alteracaoDoOrcamentoRespeitaOBloqueioEEncerramentoDoAgregado() throws Exception {
        AuthService auth = autenticacao();
        ResultadoRegisto conta = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA);
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Long agregadoId = conta.getAgregado().getId();
        OrcamentoService orcamentos = new OrcamentoService(auth);
        OrcamentoAnual orcamento = orcamentos.criarOrcamento(agregadoId, 2026);
        Rubrica rubrica = inserirRubricaDespesa();
        LinhaOrcamento linha = orcamentos.adicionarLinha(orcamento.getId(), rubrica.getId(), new BigDecimal("120.00"));

        try (Statement configurar = base.createStatement()) {
            configurar.execute("SET DEFAULT_LOCK_TIMEOUT 250");
        }
        base.setAutoCommit(false);
        try (PreparedStatement encerrar = base.prepareStatement("UPDATE agregado SET ativo = FALSE WHERE id = ?")) {
            encerrar.setLong(1, agregadoId);
            assertEquals(1, encerrar.executeUpdate());
            DaoException falha = assertThrows(DaoException.class, () ->
                    orcamentos.alterarValor(orcamento.getId(), linha.getId(), new BigDecimal("240.00")));
            assertEquals(50200, assertInstanceOf(SQLException.class, falha.getCause()).getErrorCode());
            base.commit();
        } finally {
            base.rollback();
            base.setAutoCommit(true);
        }

        assertThrows(SecurityException.class, () -> orcamentos.confirmarOrcamento(orcamento.getId()));
        LinhaOrcamento guardada = new LinhaOrcamentoDaoImpl().procurarPorId(linha.getId()).orElseThrow();
        assertEquals(new BigDecimal("120.00"), guardada.getValorPrevisto());
        assertFalse(guardada.getOrcamentoAnual().isConfirmado());
    }

    @Test
    void guardarEdicaoAplicaApenasAsDiferencasEReverteTudoSeAConfirmacaoFalhar() throws SQLException {
        AuthService auth = autenticacao();
        Long casa = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado().getId();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        OrcamentoService planos = new OrcamentoService(auth);
        Long plano = planos.criarOrcamento(casa, 2026).getId();
        Rubrica comida = inserirRubricaDespesa();
        RubricaDaoImpl catalogo = new RubricaDaoImpl();
        Long agua = catalogo.inserir(new Rubrica("Água", comida.getTipoRubrica())).getId();
        Long luz = catalogo.inserir(new Rubrica("Luz", comida.getTipoRubrica())).getId();
        LinhaOrcamento a = planos.adicionarLinha(plano, comida.getId(), BigDecimal.TEN);
        LinhaOrcamento b = planos.adicionarLinha(plano, agua, BigDecimal.ONE);

        List<ValorLinha> inicio = OrcamentoService.valores(List.of(b, a));
        a.setValorPrevisto(new BigDecimal("25.10"));
        assertEquals(new BigDecimal("10.00"), inicio.get(1).valor());
        List<ValorLinha> fim = List.of(new ValorLinha(null, comida.getId(), a.getValorPrevisto(), null),
                new ValorLinha(null, luz, new BigDecimal("40.00"), new BigDecimal("5.50")));
        try (Statement sql = base.createStatement()) {
            sql.execute("ALTER TABLE orcamento_anual ADD CONSTRAINT impedir_confirmacao CHECK (data_confirmacao IS NULL)");
            assertThrows(DaoException.class, () -> planos.guardarEdicao(casa, plano, inicio, fim, true));
            sql.execute("ALTER TABLE orcamento_anual DROP CONSTRAINT impedir_confirmacao");
        }
        List<ValorLinha> depoisDaFalha = OrcamentoService.valores(planos.consultarDetalhe(plano));
        assertEquals(2, depoisDaFalha.size());
        assertTrue(depoisDaFalha.containsAll(inicio));
        OrcamentoAnual confirmado = planos.guardarEdicao(casa, plano, inicio, fim, true);
        assertTrue(confirmado.isConfirmado());
        assertTrue(new OrcamentoAnualDaoImpl().procurarPorId(plano).orElseThrow().isConfirmado());
        List<ValorLinha> gravadas = OrcamentoService.valores(planos.consultarDetalhe(plano));
        assertEquals(2, gravadas.size());
        assertTrue(gravadas.contains(new ValorLinha(a.getId(), comida.getId(), a.getValorPrevisto(), null)));
        assertEquals(new BigDecimal("5.50"), gravadas.stream().filter(l -> luz.equals(l.rubricaId()))
                .findFirst().orElseThrow().percentagem());
        assertThrows(IllegalStateException.class, () -> planos.guardarEdicao(casa, plano, gravadas, List.of(), false));
    }

    @Test
    void apagarRascunhoConfereAVersaoRemoveAsLinhasELibertaOAno() {
        AuthService auth = autenticacao();
        Long casa = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado().getId();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        OrcamentoService planos = new OrcamentoService(auth);
        Long plano = planos.criarOrcamento(casa, 2026).getId();
        Rubrica comida = inserirRubricaDespesa();
        Long agua = new RubricaDaoImpl().inserir(new Rubrica("Água", comida.getTipoRubrica())).getId();
        LinhaOrcamento a = planos.adicionarLinha(plano, comida.getId(), BigDecimal.TEN);
        LinhaOrcamento b = planos.adicionarLinha(plano, agua, BigDecimal.ONE);
        List<ValorLinha> inicio = OrcamentoService.valores(List.of(a, b));
        Long outro = AgregadoService.paraMySql(auth).criarAgregadoPersistido("Casa").getAgregado().getId();
        assertThrows(SecurityException.class, () -> planos.apagarRascunho(outro, plano, inicio));

        planos.alterarValor(plano, a.getId(), new BigDecimal("45.00"));
        assertThrows(IllegalStateException.class, () -> planos.apagarRascunho(casa, plano, inicio));
        List<ValorLinha> atual = OrcamentoService.valores(planos.consultarDetalhe(plano));
        assertEquals(2, atual.size());
        assertTrue(atual.contains(new ValorLinha(a.getId(), comida.getId(), new BigDecimal("45.00"), null)));
        planos.apagarRascunho(casa, plano, atual);

        assertTrue(planos.consultarParaGestao(casa, 2026).isEmpty());
        assertTrue(planos.consultarRascunhos(casa).isEmpty());
        LinhaOrcamentoDaoImpl linhas = new LinhaOrcamentoDaoImpl();
        assertTrue(linhas.procurarPorId(a.getId()).isEmpty());
        assertTrue(linhas.procurarPorId(b.getId()).isEmpty());
        Long novo = planos.criarOrcamento(casa, 2026).getId();
        assertNotEquals(plano, novo);
        assertTrue(planos.consultarDetalhe(novo).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> planos.apagarRascunho(casa, plano, atual));
        assertEquals(novo, planos.consultarParaGestao(casa, 2026).orElseThrow().getId());
    }

    @Test
    void apagarRascunhoPreservaObjetivosMesmoInativos() {
        AuthService auth = autenticacao();
        Long casa = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado().getId();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        OrcamentoService planos = new OrcamentoService(auth);
        OrcamentoAnual plano = planos.criarOrcamento(casa, 2026);
        planos.adicionarLinha(plano.getId(), inserirRubricaDespesa().getId(), BigDecimal.TEN);
        List<ValorLinha> originais = OrcamentoService.valores(planos.consultarDetalhe(plano.getId()));
        ObjetivoPoupancaDaoImpl metas = new ObjetivoPoupancaDaoImpl();
        Long meta = metas.inserir(new ObjetivoPoupanca(plano, "Curso", BigDecimal.TEN,
                LocalDate.of(2026, 12, 31))).getId();
        var erro = assertThrows(IllegalStateException.class, () ->
                planos.apagarRascunho(casa, plano.getId(), originais));
        assertTrue(erro.getMessage().contains("objetivos associados"));
        assertTrue(metas.procurarPorId(meta).orElseThrow().isAtivo());
        assertTrue(metas.eliminar(meta));
        assertThrows(IllegalStateException.class, () -> planos.apagarRascunho(casa, plano.getId(), originais));
        assertFalse(metas.procurarPorId(meta).orElseThrow().isAtivo());
        assertEquals(originais, OrcamentoService.valores(planos.consultarDetalhe(plano.getId())));
    }

    @Test
    void duasEdicoesDoMesmoRascunhoNaoSeSobrepoem() throws Exception {
        AuthService auth = autenticacao();
        Long casa = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado().getId();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        OrcamentoService planos = new OrcamentoService(auth);
        Long plano = planos.criarOrcamento(casa, 2026).getId();
        Long rubrica = inserirRubricaDespesa().getId();
        LinhaOrcamento linha = planos.adicionarLinha(plano, rubrica, BigDecimal.TEN);
        List<ValorLinha> inicio = OrcamentoService.valores(List.of(linha));
        CountDownLatch inicioSimultaneo = new CountDownLatch(1);
        ExecutorService tarefas = Executors.newFixedThreadPool(2);
        try {
            List<Future<ValorLinha>> resultados = new ArrayList<>();
            for (String montante : List.of("15.00", "30.00")) {
                ValorLinha novo = new ValorLinha(linha.getId(), rubrica, new BigDecimal(montante), null);
                resultados.add(tarefas.submit(() -> {
                    inicioSimultaneo.await();
                    try {
                        assertFalse(planos.guardarEdicao(casa, plano, inicio, List.of(novo), false).isConfirmado());
                        return novo;
                    } catch (IllegalStateException conflito) {
                        assertTrue(conflito.getMessage().contains("noutra sessão"));
                        return null;
                    }
                }));
            }
            inicioSimultaneo.countDown();
            List<ValorLinha> aceites = new ArrayList<>();
            for (Future<ValorLinha> resultado : resultados) {
                ValorLinha aceite = resultado.get(5, TimeUnit.SECONDS);
                if (aceite != null) aceites.add(aceite);
            }
            assertEquals(1, aceites.size());
            assertEquals(aceites, OrcamentoService.valores(planos.consultarDetalhe(plano)));
        } finally {
            tarefas.shutdownNow();
        }
    }

    @Test
    void guardarEdicaoConfereAgregadoCategoriasEEstadoDoPlano() {
        AuthService auth = autenticacao();
        Long casa = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado().getId();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Long outro = AgregadoService.paraMySql(auth).criarAgregadoPersistido("Casa").getAgregado().getId();
        OrcamentoService planos = new OrcamentoService(auth);
        Long plano = planos.criarOrcamento(casa, 2026).getId();
        Long categoria = inserirRubricaDespesa().getId();
        ValorLinha nova = new ValorLinha(null, categoria, BigDecimal.ONE, null);
        assertThrows(SecurityException.class, () -> planos.guardarEdicao(outro, plano, List.of(), List.of(nova), false));
        assertThrows(IllegalArgumentException.class, () ->
                planos.guardarEdicao(casa, plano, List.of(), List.of(nova, nova), false));
        assertThrows(IllegalStateException.class, () -> planos.guardarEdicao(casa, plano, List.of(), List.of(), true));
        assertTrue(new RubricaDaoImpl().eliminar(categoria));
        assertThrows(IllegalArgumentException.class, () -> planos.guardarEdicao(casa, plano, List.of(), List.of(nova), false));
        assertTrue(planos.consultarDetalhe(plano).isEmpty());
        planos.apagarRascunho(casa, plano, List.of());
        assertThrows(IllegalArgumentException.class, () -> planos.guardarEdicao(casa, plano, List.of(), List.of(), false));
    }

    @Test
    void consultaDeOrcamentosSeparaOsAnosEConservaOAnoSemLinhas() {
        AuthService auth = autenticacao();
        Long id = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado().getId();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        OrcamentoService planos = new OrcamentoService(auth);
        Long rubrica = inserirRubricaDespesa().getId();
        Long antigo = planos.criarOrcamento(id, 2025).getId();
        planos.criarOrcamento(id, 2026);
        Long recente = planos.criarOrcamento(id, 2027).getId();
        planos.adicionarLinha(antigo, rubrica, BigDecimal.TEN);
        planos.adicionarLinha(recente, rubrica, new BigDecimal("25.00"));

        OrcamentosComLinhas todos = planos.consultarComLinhas(id);
        assertEquals(List.of(2027, 2026, 2025), todos.ativos().stream().map(OrcamentoAnual::getAno).toList());
        assertEquals(List.of(recente, antigo), todos.linhas().stream()
                .map(linha -> linha.getOrcamentoAnual().getId()).toList());
        OrcamentoDoAno vazio = planos.consultarAno(id, 2026, ConsultaAno.DETALHE);
        assertEquals(2026, vazio.orcamento().getAno());
        assertTrue(vazio.linhas().isEmpty());
        assertNull(planos.consultarAno(id, 2028, ConsultaAno.DETALHE).orcamento());
        OrcamentoDoAno resumo = planos.consultarAno(id, 2028, ConsultaAno.RESUMO);
        assertEquals(recente, resumo.orcamento().getId());
        assertEquals(1, resumo.linhas().size());
        assertEquals(new BigDecimal("25.00"), resumo.linhas().get(0).getValorPrevisto());

        planos.eliminarOrcamentoGuardado(recente);
        OrcamentoDoAno apagado = planos.consultarAno(id, 2027, ConsultaAno.GESTAO);
        assertNull(apagado.orcamento());
        assertTrue(apagado.linhas().isEmpty());
        assertEquals(List.of(antigo), planos.consultarComLinhas(id).linhas().stream()
                .map(linha -> linha.getOrcamentoAnual().getId()).toList());
    }

    @Test
    void rascunhoDesativadoConservaAnoELinhasEApenasOGestorPodeReativar() {
        AuthService auth = autenticacao();
        auth.registarContaPersistida("Conta de teste", EMAIL, SENHA);
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Agregado agregado = AgregadoService.paraMySql(auth).criarAgregadoPersistido("Casa").getAgregado();
        OrcamentoService servico = new OrcamentoService(auth);
        OrcamentoAnual plano = servico.criarOrcamento(agregado.getId(), 2026);
        BigDecimal valor = new BigDecimal("120.00");
        LinhaOrcamento linha = servico.adicionarLinha(plano.getId(), inserirRubricaDespesa().getId(), valor);
        // Simular um rascunho guardado por uma versão antiga da aplicação.
        plano.desativar();
        OrcamentoAnualDaoImpl dao = new OrcamentoAnualDaoImpl();
        assertTrue(dao.atualizar(plano));
        assertFalse(dao.eliminar(plano.getId()));
        assertTrue(servico.consultarOrcamentos(agregado.getId()).isEmpty());
        OrcamentoAnual inativo = servico.consultarParaGestao(agregado.getId(), 2026).orElseThrow();
        assertFalse(inativo.isAtivo());
        assertEquals(plano.getId(), inativo.getId());
        var resumo = servico.consultarAno(agregado.getId(), 2026, OrcamentoService.ConsultaAno.RESUMO);
        assertEquals(List.of(2026), resumo.anosDesativados());
        assertTrue(resumo.ativos().isEmpty());
        assertTrue(resumo.linhas().isEmpty());
        assertEquals(plano.getId(), servico.consultarRascunhos(agregado.getId()).get(0).getId());
        var repetido = assertThrows(IllegalStateException.class, () -> servico.criarOrcamento(agregado.getId(), 2026));
        assertTrue(repetido.getMessage().contains("Propostas"));

        AuthService outra = autenticacao();
        outra.registarContaPersistida("Outra conta", "outra@example.net", SENHA);
        Utilizador pessoa = outra.iniciarSessaoPersistida("outra@example.net", SENHA).getUtilizador();
        OrcamentoService externo = new OrcamentoService(outra);
        assertThrows(SecurityException.class, () -> externo.consultarParaGestao(agregado.getId(), 2026));
        assertThrows(SecurityException.class, () -> externo.reativarOrcamentoGuardado(plano.getId()));
        PapelAgregado papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Membro").orElseThrow();
        EstadoParticipacao ativa = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        new MembroDaoImpl().inserir(new Membro(pessoa, agregado, papel, ativa));
        OrcamentoService membro = new OrcamentoService(outra);
        assertTrue(membro.consultarOrcamentos(agregado.getId()).isEmpty());
        assertTrue(membro.consultarAno(agregado.getId(), 2026, OrcamentoService.ConsultaAno.RESUMO)
                .anosDesativados().isEmpty());
        assertThrows(SecurityException.class, () -> membro.consultarRascunhos(agregado.getId()));
        assertThrows(SecurityException.class, () -> membro.consultarParaGestao(agregado.getId(), 2026));
        assertThrows(SecurityException.class, () -> membro.reativarOrcamentoGuardado(plano.getId()));

        servico.reativarOrcamentoGuardado(plano.getId());
        List<ValorLinha> originais = OrcamentoService.valores(servico.consultarDetalhe(plano.getId()));
        assertThrows(SecurityException.class, () -> membro.apagarRascunho(agregado.getId(), plano.getId(), originais));
        assertEquals(1, membro.consultarOrcamentos(agregado.getId()).size());
        assertThrows(SecurityException.class, () -> membro.guardarEdicao(agregado.getId(), plano.getId(),
                OrcamentoService.valores(List.of(linha)), List.of(), false));
        assertThrows(SecurityException.class, () -> membro.eliminarOrcamentoGuardado(plano.getId()));
        List<LinhaOrcamento> linhas = servico.consultarDetalhe(plano.getId());
        assertEquals(1, linhas.size());
        assertEquals(linha.getId(), linhas.get(0).getId());
        assertEquals(valor, linhas.get(0).getValorPrevisto());
        assertThrows(IllegalStateException.class, () -> servico.reativarOrcamentoGuardado(plano.getId()));
        servico.confirmarOrcamento(plano.getId());
        assertTrue(servico.consultarRascunhos(agregado.getId()).isEmpty());
        assertThrows(IllegalStateException.class, () -> servico.eliminarOrcamentoGuardado(plano.getId()));
        assertThrows(IllegalStateException.class, () -> servico.apagarRascunho(agregado.getId(), plano.getId(), originais));
        assertFalse(dao.eliminar(plano.getId()));
        OrcamentoAnual confirmado = servico.consultarParaGestao(agregado.getId(), 2026).orElseThrow();
        confirmado.fecharAno();
        assertTrue(dao.atualizar(confirmado));
        assertThrows(IllegalStateException.class, () -> servico.apagarRascunho(agregado.getId(), plano.getId(), originais));
        assertFalse(dao.eliminar(plano.getId()));
        assertTrue(dao.procurarPorId(plano.getId()).orElseThrow().isFechado());
    }

    @Test
    void reaberturaImediataNaoFicaAntesDoFechoGuardadoEmSegundos() {
        AuthService auth = autenticacao();
        Long id = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado().getId();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        FechoService fechos = new FechoService(new DespesaRecorrenteService(true), auth);
        LocalDateTime instante = LocalDateTime.of(2026, 3, 31, 23, 59, 59, 876000000);
        YearMonth mes = YearMonth.from(instante).minusMonths(1);
        fechos.fecharMes(id, mes, instante);
        fechos.reabrirMes(id, mes, instante.plusNanos(10000000));
        FechoMensal registo = new FechoMensalDaoImpl().listarPorAgregado(id).get(0);
        assertEquals(instante.withNano(0), registo.getDataFecho());
        assertEquals(registo.getDataFecho(), registo.getDataReabertura());
        assertFalse(registo.isBloqueado());
    }

    @Test
    void fechoAnualExigeOsDozeMesesERecarregaOEstadoGuardado() {
        AuthService auth = autenticacao();
        Long agregadoId = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado().getId();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        OrcamentoService orcamentos = new OrcamentoService(auth);
        int ano = LocalDate.now().minusYears(1).getYear();
        OrcamentoAnual orcamento = orcamentos.criarOrcamento(agregadoId, ano);
        BigDecimal valor = new BigDecimal("120.00");
        orcamentos.adicionarLinha(orcamento.getId(), inserirRubricaDespesa().getId(), valor);
        orcamentos.confirmarOrcamento(orcamento.getId());

        LocalDateTime agora = LocalDateTime.now().withNano(0).plusMinutes(1);
        FechoService fechos = new FechoService(new DespesaRecorrenteService(true), auth);
        for (int mes = 1; mes < 12; mes++) {
            fechos.fecharMes(agregadoId, YearMonth.of(ano, mes), agora);
        }
        OrcamentoAnualDaoImpl dao = new OrcamentoAnualDaoImpl();
        assertThrows(IllegalStateException.class, () -> fechos.fecharAno(agregadoId, ano, agora));
        assertNull(dao.procurarPorId(orcamento.getId()).orElseThrow().getDataFecho());

        YearMonth dezembro = YearMonth.of(ano, 12);
        FechoMensalDaoImpl registos = new FechoMensalDaoImpl();
        assertEquals(List.of(dezembro), fechos.mesesPorFecharNoAno(orcamento.getAgregado(), ano,
                registos.listarPorAgregado(agregadoId)));
        fechos.fecharMes(agregadoId, dezembro, agora);
        YearMonth junho = YearMonth.of(ano, 6);
        fechos.reabrirMes(agregadoId, junho, agora);
        assertEquals(List.of(junho), fechos.mesesPorFecharNoAno(orcamento.getAgregado(), ano,
                registos.listarPorAgregado(agregadoId)));
        assertThrows(IllegalStateException.class, () -> fechos.fecharAno(agregadoId, ano, agora));
        fechos.fecharMes(agregadoId, junho, agora);
        assertTrue(fechos.mesesPorFecharNoAno(orcamento.getAgregado(), ano,
                registos.listarPorAgregado(agregadoId)).isEmpty());
        ResultadoFechoAno concluido = fechos.fecharAno(agregadoId, ano, agora);
        assertEquals(agora, dao.procurarPorId(orcamento.getId()).orElseThrow().getDataFecho());
        assertTrue(concluido.temProposta());
        assertEquals(valor, concluido.linhasPropostas().get(0).getValorPrevisto());
        assertTrue(dao.procurarPorAgregadoEAno(agregadoId, ano + 1).isEmpty());
        assertThrows(IllegalStateException.class, () -> fechos.reabrirMes(agregadoId, dezembro, agora.plusMinutes(1)));

        PropostaOrcamentoService propostas = new PropostaOrcamentoService(auth);
        assertThrows(IllegalStateException.class,
                () -> propostas.criarRascunhoPeloAnoAnterior(agregadoId, ano + 1, List.of()));
        assertTrue(dao.procurarPorAgregadoEAno(agregadoId, ano + 1).isEmpty());
        OrcamentoAnual rascunho = propostas.criarRascunhoPeloAnoAnterior(agregadoId, ano + 1, concluido.linhasPropostas());
        assertFalse(dao.procurarPorId(rascunho.getId()).orElseThrow().isConfirmado());
        List<LinhaOrcamento> copiadas = orcamentos.consultarDetalhe(rascunho.getId());
        assertEquals(1, copiadas.size());
        assertEquals(valor, copiadas.get(0).getValorPrevisto());
        assertThrows(IllegalStateException.class,
                () -> propostas.criarRascunhoPeloAnoAnterior(agregadoId, ano + 1, concluido.linhasPropostas()));
        assertEquals(1, orcamentos.consultarDetalhe(rascunho.getId()).size());
    }

    @Test
    void preferenciasReleemOsCamposOpcionaisSemMisturarParticipacoes() {
        AuthService auth = autenticacao();
        auth.registarContaPersistida("Titular", EMAIL, SENHA);
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        AgregadoService servico = AgregadoService.paraMySql(auth);
        Membro pessoal = auth.consultarParticipacaoPessoalPersistida();
        Long pessoalId = pessoal.getAgregado().getId();
        Membro grupo = servico.criarAgregadoPersistido("Casa").getMembroGestor();
        Long grupoId = grupo.getAgregado().getId();
        TipoTrabalhador tipo = new TipoTrabalhadorDaoImpl().inserir(new TipoTrabalhador("Independente", "Teste de preferências"));
        Preferencias inicial = servico.consultarPreferenciasPersistidas(pessoalId, pessoal.getId());
        assertNull(inicial.alertas().getMembro().getTipoTrabalhador());
        assertEquals(tipo.getId(), inicial.tipos().get(0).getId());
        BigDecimal valor = new BigDecimal("1400.00");
        servico.guardarPreferenciasPersistidas(grupoId, grupo.getId(), tipo, valor, 75, 110, false);
        ConfiguracaoAlertas dados = servico.consultarPreferenciasPersistidas(grupoId, grupo.getId()).alertas();
        assertEquals(valor, dados.getMembro().getRendimentoMensal());
        assertEquals(tipo.getId(), dados.getMembro().getTipoTrabalhador().getId());
        assertFalse(dados.isAtivo());
        assertEquals(75, dados.getLimiarAviso());
        assertThrows(SecurityException.class, () -> servico.consultarPreferenciasPersistidas(grupoId, pessoal.getId()));
        assertNull(servico.consultarPreferenciasPersistidas(pessoalId, pessoal.getId()).alertas().getMembro().getRendimentoMensal());

        servico.guardarPreferenciasPersistidas(grupoId, grupo.getId(), null, null, 80, 100, true);
        Membro limpo = servico.consultarPreferenciasPersistidas(grupoId, grupo.getId()).alertas().getMembro();
        assertNull(limpo.getTipoTrabalhador());
        assertNull(limpo.getRendimentoMensal());
    }

    @Test
    void falhaNaGravacaoDosAlertasReverteORendimentoDoMembro() throws Exception {
        AuthService auth = autenticacao();
        auth.registarContaPersistida("Titular", EMAIL, SENHA);
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Membro membro = auth.consultarParticipacaoPessoalPersistida();
        Long grupo = membro.getAgregado().getId();
        Long id = membro.getId();
        AgregadoService servico = AgregadoService.paraMySql(auth);
        BigDecimal anterior = new BigDecimal("1200.00");
        BigDecimal novo = new BigDecimal("1400.00");
        servico.guardarPreferenciasPersistidas(grupo, id, null, anterior, 80, 100, true);
        ConfiguracaoAlertas inicial = servico.consultarPreferenciasPersistidas(grupo, id).alertas();
        assertNotNull(inicial.getId());

        // Outra ligação bloqueia só a segunda escrita, depois de atualizar o membro.
        try (Statement configurar = base.createStatement()) {
            configurar.execute("SET DEFAULT_LOCK_TIMEOUT 250");
        }
        base.setAutoCommit(false);
        try (PreparedStatement bloquear = base.prepareStatement("SELECT id FROM configuracao_alertas WHERE membro_id = ? FOR UPDATE")) {
            bloquear.setLong(1, id);
            try (ResultSet resultado = bloquear.executeQuery()) {
                assertTrue(resultado.next());
                DaoException falha = assertThrows(DaoException.class, () ->
                        servico.guardarPreferenciasPersistidas(grupo, id, null, novo, 70, 90, false));
                assertEquals(50200, assertInstanceOf(SQLException.class, falha.getCause()).getErrorCode());
            }
        } finally {
            base.rollback();
            base.setAutoCommit(true);
        }

        ConfiguracaoAlertas mantida = servico.consultarPreferenciasPersistidas(grupo, id).alertas();
        assertEquals(anterior, mantida.getMembro().getRendimentoMensal());
        assertEquals(80, mantida.getLimiarAviso());
        assertEquals(100, mantida.getLimiarExcesso());
        assertTrue(mantida.isAtivo());

        servico.guardarPreferenciasPersistidas(grupo, id, null, novo, 70, 90, false);
        ConfiguracaoAlertas alterada = servico.consultarPreferenciasPersistidas(grupo, id).alertas();
        assertEquals(inicial.getId(), alterada.getId());
        assertEquals(novo, alterada.getMembro().getRendimentoMensal());
        assertEquals(70, alterada.getLimiarAviso());
        assertEquals(90, alterada.getLimiarExcesso());
        assertFalse(alterada.isAtivo());
    }

    @Test
    void preferenciasGuardamOsDoisLimiaresApenasNaParticipacaoDaSessao() {
        AuthService auth = autenticacao();
        Agregado agregado = auth.registarContaPersistida("Titular", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Membro membro = auth.consultarParticipacaoPessoalPersistida();
        AgregadoService servico = AgregadoService.paraMySql(auth);
        BigDecimal valor = new BigDecimal("1200.00");
        servico.guardarPreferenciasPersistidas(agregado.getId(), membro.getId(), null, valor, 120, 150, true);
        ConfiguracaoAlertasDaoImpl dao = new ConfiguracaoAlertasDaoImpl();
        assertEquals(120, dao.procurarPorMembro(membro.getId()).orElseThrow().getLimiarAviso());
        assertThrows(IllegalArgumentException.class, () -> servico.guardarPreferenciasPersistidas(
                agregado.getId(), membro.getId(), null, null, 150, 150, true));
        AuthService outro = autenticacao();
        outro.registarContaPersistida("Outro", "outro@example.net", SENHA);
        outro.iniciarSessaoPersistida("outro@example.net", SENHA);
        AgregadoService externo = AgregadoService.paraMySql(outro);
        assertThrows(SecurityException.class, () -> externo.consultarPreferenciasPersistidas(agregado.getId(), membro.getId()));
        assertThrows(SecurityException.class, () -> externo.guardarPreferenciasPersistidas(
                agregado.getId(), membro.getId(), null, null, 50, 90, false));
        assertEquals(valor, auth.consultarParticipacaoPessoalPersistida().getRendimentoMensal());
        assertEquals(150, dao.procurarPorMembro(membro.getId()).orElseThrow().getLimiarExcesso());
        servico.guardarPreferenciasPersistidas(agregado.getId(), membro.getId(), null, valor, 70, 95, false);
        assertFalse(dao.procurarPorMembro(membro.getId()).orElseThrow().isAtivo());
    }

    @Test
    void execucaoExportaOsTotaisDoAnoEAsDozeParcelasMensais() {
        AuthService auth = autenticacao();
        Agregado agregado = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Rubrica rubrica = inserirRubricaDespesa();
        OrcamentoService planos = new OrcamentoService(auth);
        OrcamentoAnual plano = planos.criarOrcamento(agregado.getId(), 2026);
        planos.adicionarLinha(plano.getId(), rubrica.getId(), new BigDecimal("120.00"));
        new MovimentoService(auth).registarMovimento(agregado, rubrica, BigDecimal.TEN,
                LocalDate.of(2026, 3, 5), "Compra", null, true, null);

        ExportarExecucaoService servico = ExportarExecucaoService.comMySql(auth);
        ResultadoExecucao anual = servico.exportar(plano.getId(), false);
        assertEquals(1, anual.getLinhas());
        assertEquals(0, BigDecimal.TEN.compareTo(anual.getTotaisDoAno().gastos()));
        assertEquals(0, new BigDecimal("120").compareTo(anual.getTotaisDoAno().gastosOrcamentados()));
        ResultadoExecucao mensal = servico.exportar(plano.getId(), true);
        assertEquals(12, mensal.getLinhas());
        assertEquals(13, mensal.getConteudo().lines().count());
        assertThrows(SecurityException.class,
                () -> ExportarExecucaoService.comMySql(autenticacao()).exportar(plano.getId(), false));
    }

    @Test
    void falhaNoAnexoReverteFornecedorEMovimentoEPermiteRepetir() {
        AuthService auth = autenticacao();
        Agregado casa = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Rubrica rubrica = inserirRubricaDespesa();
        RegistoFaturaService faturas = new RegistoFaturaService(auth);
        MovimentoService movimentos = new MovimentoService(auth);
        DocumentoPdfDaoImpl documentos = new DocumentoPdfDaoImpl();
        FornecedorDaoImpl fornecedores = new FornecedorDaoImpl();
        MovimentoDaoImpl dao = new MovimentoDaoImpl();
        String nif = "123456789";
        Supplier<Movimento> registar = () -> faturas.registarComFornecedor(
                casa.getId(), nif, "Loja de teste", "47111", fornecedor -> {
                    Movimento compra = movimentos.registarMovimentoComAlerta(casa, rubrica, BigDecimal.TEN,
                            LocalDate.now(), "Compra", null, false, fornecedor).movimento();
                    assertTrue(dao.procurarPorId(compra.getId()).isPresent());
                    assertTrue(fornecedores.procurarPorNif(nif).isPresent());
                    return compra;
                });

        String longo = "a".repeat(501);
        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class,
                () -> faturas.guardarComDocumento(registar, "compra.pdf", longo));
        assertTrue(erro.getMessage().contains("500"));
        assertTrue(documentos.listarTodos().isEmpty());
        assertTrue(dao.listarPorAgregado(casa.getId()).isEmpty());
        assertTrue(fornecedores.procurarPorNif(nif).isEmpty());

        Movimento compra = faturas.guardarComDocumento(registar, "compra.pdf", "/teste/compra.pdf");
        AuthService novaSessao = autenticacao();
        novaSessao.iniciarSessaoPersistida(EMAIL, SENHA);
        ReferenciaPdf referencia = new RegistoFaturaService(novaSessao)
                .consultarReferenciaPdf(casa.getId(), compra.getId()).orElseThrow();
        assertEquals("/teste/compra.pdf", referencia.caminho());
        assertEquals(rubrica.getId(), faturas.sugerirPorCae(casa.getId(), "47111").orElseThrow().getId());
        ClassificacaoFatura sugestao = new RegistoFaturaService(novaSessao).classificarFatura(casa.getId(), nif,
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
        AuthService auth = autenticacao();
        Agregado casa = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        AuthService outra = autenticacao();
        outra.iniciarSessaoPersistida(EMAIL, SENHA);
        MovimentoService servico = new MovimentoService(auth);
        Rubrica rubrica = inserirRubricaDespesa();
        LocalDate dia = LocalDate.of(2026, 2, 1);
        YearMonth mes = YearMonth.from(dia);
        LocalDate antes = dia.minusDays(1);
        Movimento compra = servico.registarMovimento(casa, rubrica, BigDecimal.TEN, dia, "Compra", null, true);
        Movimento livre = servico.registarMovimento(casa, rubrica, BigDecimal.ONE, antes, "Livre", null, false);
        DespesaRecorrenteService recorrencias = new DespesaRecorrenteService(true);
        FechoService fechos = new FechoService(recorrencias, outra);
        LocalDateTime agora = mes.plusMonths(1).atDay(1).atStartOfDay();
        MovimentoDaoImpl dao = new MovimentoDaoImpl();
        FechoMensalDaoImpl historico = new FechoMensalDaoImpl();
        assertTrue(historico.listarPorAgregado(casa.getId()).isEmpty());
        assertThrows(IllegalStateException.class, () -> fechos.fecharMes(casa.getId(), mes.plusMonths(2), agora));
        fechos.fecharMes(casa.getId(), mes, agora);
        List<FechoMensal> bloqueios = historico.listarPorAgregado(casa.getId());
        assertFalse(fechos.podeAlterar(casa, dia, bloqueios, List.of()));
        assertTrue(fechos.podeAlterar(casa, antes, bloqueios, List.of()));
        assertThrows(IllegalArgumentException.class, () -> servico.registarMovimento(casa, rubrica,
                BigDecimal.ONE, mes.atEndOfMonth(), "Outra", null, false));
        assertThrows(IllegalArgumentException.class, () -> servico.alterarMovimento(livre, rubrica,
                BigDecimal.ONE, dia, "Entrada", null, false));
        assertThrows(IllegalArgumentException.class, () -> servico.alterarMovimento(compra, rubrica,
                BigDecimal.TEN, antes, "Saída", null, false));
        assertThrows(IllegalArgumentException.class, () -> servico.eliminarMovimento(compra));
        Periodicidade mensal = new PeriodicidadeDaoImpl().listarTodos().get(0);
        assertThrows(IllegalArgumentException.class, () -> servico.registarSerie(casa, rubrica, BigDecimal.ONE,
                "Série", null, false, mensal.getId(), dia.minusMonths(1), dia.plusMonths(1), dia, recorrencias));
        assertEquals(2, dao.listarPorAgregado(casa.getId()).size());
        assertTrue(dao.procurarPorId(compra.getId()).orElseThrow().isNecessario());
        fechos.reabrirMes(casa.getId(), mes, agora.plusMinutes(1));
        assertTrue(fechos.podeAlterar(casa, dia, historico.listarPorAgregado(casa.getId()), List.of()));
        Movimento atual = dao.procurarPorId(compra.getId()).orElseThrow();
        servico.alterarMovimento(atual, rubrica, BigDecimal.TEN, dia, "Revista", null, false);
        assertEquals(Boolean.FALSE, dao.procurarPorId(compra.getId()).orElseThrow().isNecessario());
    }

    @Test
    void despesaNaoNecessariaPersistidaContaComoSuperflua() {
        AuthService auth = autenticacao();
        Agregado casa = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Rubrica rubrica = inserirRubricaDespesa();
        LocalDate dia = LocalDate.now();
        MovimentoService servico = new MovimentoService(auth);
        Movimento compra = servico.registarMovimento(casa, rubrica, BigDecimal.TEN, dia, "Lazer", null, false);
        Movimento outra = servico.registarMovimento(casa, rubrica, BigDecimal.ONE, dia, "Essencial", null, true);
        MovimentoDaoImpl dao = new MovimentoDaoImpl();
        Movimento gravada = dao.procurarPorId(compra.getId()).orElseThrow();
        assertFalse(gravada.isNecessario());
        Indicadores totais = new com.gestaofinanceira.controller.analise.AnaliseService().doMes(casa,
                java.time.YearMonth.from(dia), java.util.List.of(gravada, dao.procurarPorId(outra.getId()).orElseThrow()),
                java.util.List.of());
        assertEquals(0, BigDecimal.TEN.compareTo(totais.gastosSuperfluos()));
        assertEquals(0, new BigDecimal("11").compareTo(totais.gastos()));
    }

    @Test
    void edicaoAntigaNaoSubstituiUmaAlteracaoFeitaNoutraSessao() {
        AuthService primeira = autenticacao();
        Agregado casa = primeira.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        primeira.iniciarSessaoPersistida(EMAIL, SENHA);
        AuthService segunda = autenticacao();
        segunda.iniciarSessaoPersistida(EMAIL, SENHA);
        Rubrica rubrica = inserirRubricaDespesa();
        LocalDate dia = LocalDate.now();
        MovimentoService servico = new MovimentoService(primeira);
        MovimentoService outro = new MovimentoService(segunda);
        Movimento compra = servico.registarMovimento(casa, rubrica, BigDecimal.TEN, dia, "Inicial", null, true);
        Movimento versaoAntiga = new ConsultaMovimentoService(segunda).consultarMovimento(casa.getId(), compra.getId());
        servico.alterarMovimento(compra, rubrica, BigDecimal.TEN, dia, "Atualizada", null, true);
        IllegalStateException erro = assertThrows(IllegalStateException.class, () ->
                outro.alterarMovimento(versaoAntiga, rubrica, BigDecimal.ONE, dia, "Antiga", null, false));
        assertTrue(erro.getMessage().contains("alterado"));
        assertThrows(IllegalStateException.class, () -> outro.eliminarMovimento(versaoAntiga));
        Movimento atual = new ConsultaMovimentoService(segunda).consultarMovimento(casa.getId(), compra.getId());
        assertEquals("Atualizada", atual.getDescricao());
        assertEquals(0, BigDecimal.TEN.compareTo(atual.getValor()));
        outro.eliminarMovimento(atual);
        assertFalse(new MovimentoDaoImpl().procurarPorId(compra.getId()).orElseThrow().isAtivo());
    }

    @Test
    void notaAlteradaNoutraSessaoReverteEdicaoDoMovimento() {
        AuthService auth = autenticacao();
        Agregado casa = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Rubrica rubrica = inserirRubricaDespesa();
        LocalDate dia = LocalDate.now();
        MovimentoService servico = new MovimentoService(auth);
        Movimento compra = RegistoMovimento.comNota("Inicial", () ->
                servico.registarMovimento(casa, rubrica, BigDecimal.TEN, dia, "Original", null, true));
        RegistoMovimento.comNota("Revista", "Inicial", () ->
                servico.alterarMovimento(compra, rubrica, BigDecimal.TEN, dia, "Original", null, true));
        IllegalStateException erro = assertThrows(IllegalStateException.class, () -> RegistoMovimento.comNota("Antiga", "Inicial", () ->
                servico.alterarMovimento(compra, rubrica, BigDecimal.ONE, dia, "Outro", null, true)));
        assertTrue(erro.getMessage().contains("nota"));
        InformacaoMovimento detalhe = new ConsultaMovimentoService(auth).consultarInformacao(casa.getId(), compra.getId());
        assertEquals("Revista", detalhe.nota());
        assertEquals("Original", detalhe.movimento().getDescricao());
        assertEquals(0, BigDecimal.TEN.compareTo(detalhe.movimento().getValor()));
    }

    @Test
    void segundoPdfReverteEdicaoSemSubstituirOPrimeiro() {
        AuthService auth = autenticacao();
        Agregado casa = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Rubrica rubrica = inserirRubricaDespesa();
        MovimentoService movimentos = new MovimentoService(auth);
        RegistoFaturaService faturas = new RegistoFaturaService(auth);
        LocalDate dia = LocalDate.now();
        Movimento compra = movimentos.registarMovimento(casa, rubrica, BigDecimal.TEN, dia, "Original", null, true);
        faturas.anexarDocumento(compra, "original.pdf", "/teste/original.pdf");
        MovimentoDaoImpl dao = new MovimentoDaoImpl();
        IllegalStateException erro = assertThrows(IllegalStateException.class, () -> faturas.guardarComDocumento(() -> {
            Movimento editado = movimentos.alterarMovimento(compra, rubrica, BigDecimal.ONE, dia, "Alterado", null, false);
            assertEquals("Alterado", dao.procurarPorId(compra.getId()).orElseThrow().getDescricao());
            return editado;
        }, "outro.pdf", "/teste/outro.pdf"));
        assertTrue(erro.getMessage().contains("já tem um documento"));
        Movimento anterior = dao.procurarPorId(compra.getId()).orElseThrow();
        assertEquals("Original", anterior.getDescricao());
        assertEquals(0, BigDecimal.TEN.compareTo(anterior.getValor()));
        assertEquals("original.pdf", faturas.consultarReferenciaPdf(casa.getId(), compra.getId())
                .orElseThrow().nomeFicheiro());

        AuthService terceiro = autenticacao();
        terceiro.registarContaPersistida("Outra conta", "outra@example.net", SENHA);
        terceiro.iniciarSessaoPersistida("outra@example.net", SENHA);
        assertThrows(SecurityException.class, () -> new RegistoFaturaService(terceiro)
                .consultarReferenciaPdf(casa.getId(), compra.getId()));
    }

    @Test
    void edicaoMantemFornecedorESubstituicaoSemFornecedorRemoveApenasAAssociacao() throws Exception {
        AuthService auth = autenticacao();
        Agregado casa = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Rubrica rubrica = inserirRubricaDespesa();
        MovimentoService movimentos = new MovimentoService(auth);
        RegistoFaturaService faturas = new RegistoFaturaService(auth);
        MovimentoDaoImpl dao = new MovimentoDaoImpl();
        FornecedorDaoImpl fornecedores = new FornecedorDaoImpl();
        Fornecedor loja = fornecedores.inserir(new Fornecedor("123456789", "Loja de teste", "47111"));
        LocalDate dia = LocalDate.now();
        Movimento compra = faturas.guardarComDocumento(() -> movimentos.registarMovimento(
                casa, rubrica, BigDecimal.TEN, dia, "Compra", "Loja", true, loja),
                "original.pdf", "/teste/original.pdf");
        Long id = compra.getId();
        Long anterior = faturas.consultarReferenciaPdf(casa.getId(), id).orElseThrow().id();

        Movimento editado = movimentos.alterarMovimento(compra, rubrica, BigDecimal.TEN, dia, "Revista", "Loja", true);
        assertEquals(loja.getId(), dao.procurarPorId(id).orElseThrow().getFornecedor().getId());

        byte[] conteudo;
        try (PDDocument pdf = new PDDocument(); ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            pdf.addPage(new PDPage());
            pdf.save(saida);
            conteudo = saida.toByteArray();
        }
        Supplier<Movimento> substituir = () -> movimentos.alterarMovimentoComFatura(
                editado, rubrica, BigDecimal.TEN, dia, "Revista", null, true, null);
        assertThrows(IllegalStateException.class,
                () -> faturas.guardarComPdf(substituir, "nova.pdf", conteudo, anterior + 1));
        assertEquals(loja.getId(), dao.procurarPorId(id).orElseThrow().getFornecedor().getId());

        Movimento gravado = faturas.guardarComPdf(substituir, "nova.pdf", conteudo, anterior);
        assertNull(gravado.getFornecedor());
        assertNull(dao.procurarPorId(id).orElseThrow().getFornecedor());
        assertTrue(fornecedores.procurarPorId(loja.getId()).orElseThrow().isAtivo());
        assertEquals("nova.pdf", faturas.consultarReferenciaPdf(casa.getId(), id).orElseThrow().nomeFicheiro());
        assertArrayEquals(conteudo, faturas.consultarConteudoPdf(casa.getId(), id));
    }

    @Test
    void classificarFaturaEmEdicaoExcluiOProprioMovimentoDoHistoricoDoNifEDoCae() {
        AuthService auth = autenticacao();
        Agregado casa = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Rubrica manual = inserirRubricaDespesa();
        RubricaDaoImpl rubricas = new RubricaDaoImpl();
        Rubrica agua = rubricas.inserir(new Rubrica("Água", manual.getTipoRubrica()));
        Rubrica luz = rubricas.inserir(new Rubrica("Eletricidade", manual.getTipoRubrica()));
        List<Rubrica> ativas = rubricas.listarAtivas();
        Fornecedor loja = new FornecedorDaoImpl().inserir(new Fornecedor("123456789", "Loja de teste", "99999"));
        MovimentoService movimentos = new MovimentoService(auth);
        RegistoFaturaService faturas = new RegistoFaturaService(auth);
        LocalDate dia = LocalDate.now();
        Movimento atual = movimentos.registarMovimento(casa, manual, BigDecimal.TEN, dia, "Manual", null, true, loja);
        Supplier<ClassificacaoFatura> reclassificar = () -> faturas.classificarFatura(casa.getId(), loja.getNif(),
                loja.getCae(), List.of(), ativas, agua.getNome(), atual.getId()).orElseThrow();

        assertEquals(manual.getId(), faturas.classificarFatura(casa.getId(), loja.getNif(),
                loja.getCae(), List.of(), ativas, agua.getNome()).orElseThrow().rubrica().getId());
        // Sem mapeamento do CAE nem outros gastos, só o texto da fatura dá uma indicação.
        ClassificacaoFatura semHistorico = reclassificar.get();
        assertEquals(agua.getId(), semHistorico.rubrica().getId());
        assertEquals("Texto da fatura", semHistorico.origem());

        Movimento anterior = movimentos.registarMovimento(casa, luz, BigDecimal.ONE,
                dia.minusDays(1), "Anterior", null, true, loja);
        ClassificacaoFatura comHistorico = reclassificar.get();
        assertEquals(luz.getId(), comHistorico.rubrica().getId());
        assertEquals("Histórico do fornecedor", comHistorico.origem());

        anterior.setVisivel(false);
        assertTrue(new MovimentoDaoImpl().atualizar(anterior));
        assertEquals(semHistorico, reclassificar.get());

        Fornecedor outra = new FornecedorDaoImpl().inserir(new Fornecedor("123456797", "Outra loja", loja.getCae()));
        movimentos.registarMovimento(casa, luz, BigDecimal.TEN, dia, "Mesma atividade", null, true, outra);
        ClassificacaoFatura porCae = reclassificar.get();
        assertEquals(luz.getId(), porCae.rubrica().getId());
        assertEquals("Atividade do fornecedor", porCae.origem());
    }

    @Test
    void historicoAceitaUmSoLimiteDeDataEReleAsReferenciasNaConsultaSeguinte() {
        AuthService auth = autenticacao();
        Agregado agregado = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Rubrica rubrica = inserirRubricaDespesa();
        Fornecedor loja = new FornecedorDaoImpl().inserir(new Fornecedor("123456789", "Loja de teste", "47111"));
        LocalDate data = LocalDate.of(2026, 3, 5);
        MovimentoService registo = new MovimentoService(auth);
        Movimento antiga = registo.registarMovimento(agregado, rubrica, BigDecimal.TEN,
                data.minusDays(1), "Anterior", null, true, loja);
        Movimento recente = registo.registarMovimento(agregado, rubrica, BigDecimal.ONE,
                data, "Recente", null, false, loja);
        ConsultaMovimentoService consulta = new ConsultaMovimentoService(auth);
        Long id = agregado.getId();
        List<Movimento> desde = consulta.consultar(id, data, null, null, null, null, null, false, null);
        assertEquals(1, desde.size());
        assertEquals(recente.getId(), desde.get(0).getId());
        List<Movimento> ate = consulta.consultar(id, null, data.minusDays(1), null, null, null, null, null, null);
        assertEquals(1, ate.size());
        assertEquals(antiga.getId(), ate.get(0).getId());
        assertEquals(recente.getId(), consulta.consultarUltimoMovimentoDoFornecedor(id, loja.getNif())
                .orElseThrow().getId());

        rubrica.setNome("Compras");
        assertTrue(new RubricaDaoImpl().atualizarNomeEEstado(rubrica));
        recente.setVisivel(false);
        MovimentoDaoImpl dao = new MovimentoDaoImpl();
        assertTrue(dao.atualizar(recente));
        assertEquals(2, dao.listarPorAgregado(id).size());
        List<Movimento> visiveis = consulta.consultar(id, null, null, null, null, null, null, null, null);
        assertEquals(1, visiveis.size());
        assertEquals("Compras", visiveis.get(0).getRubrica().getNome());
        assertEquals("Alimentação", ate.get(0).getRubrica().getNome());
        assertEquals(antiga.getId(), consulta.consultarUltimoMovimentoDoFornecedor(id, loja.getNif())
                .orElseThrow().getId());
    }

    @Test
    void historicoEExportacaoPartilhamOsMovimentosFiltrados(@TempDir Path pasta) throws Exception {
        AuthService auth = autenticacao();
        Agregado agregado = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Utilizador autor = auth.consultarParticipacaoPessoalPersistida().getUtilizador();
        Rubrica rubrica = inserirRubricaDespesa();
        Fornecedor loja = new FornecedorDaoImpl().inserir(new Fornecedor("123456789", "Loja de teste", "47111"));
        LocalDate data = LocalDate.of(2026, 3, 5);
        MovimentoService movimentos = new MovimentoService(auth);
        Movimento compra = movimentos.registarMovimento(agregado, rubrica, new BigDecimal("7.00"),
                data, "Compra principal", null, true, loja);
        movimentos.registarMovimento(agregado, rubrica, new BigDecimal("3.00"),
                data, "Compra opcional", null, false, loja);
        movimentos.registarMovimento(agregado, rubrica, new BigDecimal("2.00"),
                data, "Compra sem fornecedor", null, true);
        movimentos.registarMovimento(agregado, rubrica, new BigDecimal("4.00"),
                data.minusDays(1), "Compra anterior", null, true, loja);

        FiltroMovimentos filtro = new FiltroMovimentos().periodo(data, data).autor(autor).tipo(TipoRubrica.GASTO)
                .fornecedor(loja).necessario(true).rubrica(rubrica).pesquisa("Compra");
        ExportarMovimentosService servico = new ExportarMovimentosService(new ConsultaMovimentoService(auth));
        ResultadoExportacao resultado = servico.exportar(agregado.getId(), filtro);
        assertEquals(1, resultado.getQuantidade());
        assertEquals(compra.getId(), resultado.getMovimentos().get(0).getId());
        Path ficheiro = servico.guardar(resultado, pasta.resolve("movimentos.csv"));
        String texto = Files.readString(ficheiro);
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
        AuthService auth = autenticacao();
        Agregado casa = auth.registarContaPersistida("Titular", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Membro membro = auth.consultarParticipacaoPessoalPersistida();
        AgregadoService preferencias = AgregadoService.paraMySql(auth);
        preferencias.guardarPreferenciasPersistidas(casa.getId(), membro.getId(), null, null, 120, 150, false);
        YearMonth mes = YearMonth.now().minusMonths(1);
        Rubrica rubrica = inserirRubricaDespesa();
        OrcamentoService planos = new OrcamentoService(auth);
        OrcamentoAnual plano = planos.criarOrcamento(casa.getId(), mes.getYear());
        planos.adicionarLinha(plano.getId(), rubrica.getId(), new BigDecimal("120.00"));
        planos.confirmarOrcamento(plano.getId());
        MovimentoService movimentos = new MovimentoService(auth);
        MovimentoComAlerta aviso = movimentos.registarMovimentoComAlerta(casa, rubrica, new BigDecimal("8.00"),
                mes.atDay(1), "Aviso", null, true, null);
        MovimentoComAlerta excesso = movimentos.registarMovimentoComAlerta(casa, rubrica, new BigDecimal("2.00"),
                mes.atDay(2), "Excesso", null, true, null);
        assertEquals(2, AvisosFinanceiros.historico(auth, null).avisos().size());
        assertTrue(AvisosFinanceiros.historico(auth, null).avisos().get(0).mensagem().contains(excesso.mensagem()));
        assertEquals(Alerta.Tipo.AVISO, aviso.alerta().orElseThrow().tipo());
        assertEquals(Alerta.Tipo.EXCESSO, excesso.alerta().orElseThrow().tipo());
        FechoService fechos = new FechoService(new DespesaRecorrenteService(true), auth);
        LocalDateTime agora = LocalDateTime.now().withNano(0);
        ResultadoFechoMes fechado = fechos.fecharMes(casa.getId(), mes, agora);
        assertEquals(1, fechado.excessosPorJustificar().size());
        assertEquals(excesso.movimento().getId(), fechado.excessosPorJustificar().get(0).getId());
        ConfiguracaoAlertas guardada = preferencias.consultarPreferenciasPersistidas(casa.getId(), membro.getId()).alertas();
        assertFalse(guardada.isAtivo());
        assertEquals(120, guardada.getLimiarAviso());
        assertEquals(150, guardada.getLimiarExcesso());
        fechos.reabrirMes(casa.getId(), mes, agora.plusMinutes(1));
        preferencias.guardarPreferenciasPersistidas(casa.getId(), membro.getId(), null, null, 120, 150, true);
        assertTrue(fechos.fecharMes(casa.getId(), mes, agora.plusMinutes(2)).excessosPorJustificar().isEmpty());
    }

    @Test
    void alertasDoRegistoUsamOsLimiaresEOMesDosMovimentosGuardados() {
        AuthService auth = autenticacao();
        Agregado agregado = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Membro membro = auth.consultarParticipacaoPessoalPersistida();
        new ConfiguracaoAlertasDaoImpl().inserir(new ConfiguracaoAlertas(membro, 60, 90));

        Rubrica rubrica = inserirRubricaDespesa();
        LocalDate data = LocalDate.of(2026, 3, 5);
        OrcamentoService orcamentos = new OrcamentoService(auth);
        OrcamentoAnual plano = orcamentos.criarOrcamento(agregado.getId(), data.getYear());
        orcamentos.adicionarLinha(plano.getId(), rubrica.getId(), new BigDecimal("120.00"));
        orcamentos.confirmarOrcamento(plano.getId());

        MovimentoService movimentos = new MovimentoService(auth);
        movimentos.registarMovimento(agregado, rubrica, new BigDecimal("7.00"),
                data.minusMonths(1), "Despesa do mês anterior", null, true);
        movimentos.registarMovimento(agregado, rubrica, new BigDecimal("5.00"),
                data, "Despesa já registada", null, true);
        MovimentoComAlerta aviso = movimentos.registarMovimentoComAlerta(agregado, rubrica, new BigDecimal("1.00"),
                data, "Despesa que atinge o aviso", null, true, null);
        MovimentoComAlerta excesso = movimentos.registarMovimentoComAlerta(agregado, rubrica, new BigDecimal("3.00"),
                data, "Despesa que atinge o excesso", null, true, null);
        MovimentoComAlerta depoisDoExcesso = movimentos.registarMovimentoComAlerta(agregado, rubrica, new BigDecimal("1.00"),
                data, "Despesa após o excesso", null, true, null);
        Rubrica semOrcamento = new RubricaDaoImpl().inserir(new Rubrica("Outros gastos", rubrica.getTipoRubrica()));
        MovimentoComAlerta foraDoOrcamento = movimentos.registarMovimentoComAlerta(agregado, semOrcamento, new BigDecimal("12.00"),
                data, "Despesa sem previsão", null, true, null);

        assertEquals(Alerta.Tipo.AVISO, aviso.alerta().orElseThrow().tipo());
        assertEquals(Alerta.Tipo.EXCESSO, excesso.alerta().orElseThrow().tipo());
        assertTrue(depoisDoExcesso.alerta().isEmpty());
        assertEquals(Alerta.Tipo.SEM_ORCAMENTO, foraDoOrcamento.alerta().orElseThrow().tipo());
        assertTrue(new MovimentoDaoImpl().procurarPorId(excesso.movimento().getId()).isPresent());

        AlertaService alertas = new AlertaService();
        List<Movimento> lista = new MovimentoDaoImpl().listarPorAgregado(agregado.getId());
        YearMonth mes = YearMonth.from(data);
        List<Movimento> detalhe = alertas.movimentosDaRubrica(agregado, rubrica, mes, lista);
        assertEquals(4, detalhe.size());
        assertEquals(new BigDecimal("10.00"), alertas.gastoDoMes(agregado, rubrica, mes, detalhe));
        List<Movimento> outros = alertas.movimentosDaRubrica(agregado, semOrcamento, mes, lista);
        assertEquals(1, outros.size());
        assertEquals(foraDoOrcamento.movimento().getId(), outros.get(0).getId());
    }

    private Rubrica inserirRubricaDespesa() {
        TipoRubrica tipo = new TipoRubricaDaoImpl().listarTodos().stream()
                .filter(tipoRubrica -> TipoRubrica.GASTO.equals(tipoRubrica.getDesignacao())).findFirst().orElseThrow();
        return new RubricaDaoImpl().inserir(new Rubrica("Alimentação", tipo));
    }

    @Test
    void alteracaoAntigaDasPreferenciasNaoReabreParticipacaoEncerrada() {
        AuthService auth = autenticacao();
        auth.registarContaPersistida("Conta de teste", EMAIL, SENHA);
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        MembroDaoImpl dao = new MembroDaoImpl();
        Membro preferencias = auth.consultarParticipacaoPessoalPersistida();
        Membro encerramento = dao.procurarPorId(preferencias.getId()).orElseThrow();

        preferencias.setRendimentoMensal(new BigDecimal("1250.00"));
        assertTrue(dao.atualizar(preferencias));
        EstadoParticipacao estado = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Removido").orElseThrow();
        encerramento.registarSaida(estado, LocalDateTime.now().withNano(0).plusSeconds(1));
        assertTrue(dao.guardarEstadoParticipacao(encerramento));
        preferencias.setRendimentoMensal(new BigDecimal("1500.00"));
        assertFalse(dao.atualizar(preferencias));

        Membro guardada = dao.procurarPorId(preferencias.getId()).orElseThrow();
        assertEquals(new BigDecimal("1250.00"), guardada.getRendimentoMensal());
        assertEquals("Removido", guardada.getEstadoParticipacao().getDesignacao());
        assertEquals(encerramento.getDataSaida(), guardada.getDataSaida());
    }

    @Test
    void gestaoDeFaqsRespeitaOBloqueioDaContaEVisibilidadePublica() throws Exception {
        AuthService auth = autenticacao();
        GestaoContasService.paraMySql(auth)
                .criarPrimeiroAdministradorPersistido("Administrador", "admin@example.net", null, SENHA);
        Sessao admin = auth.iniciarSessaoPersistida("admin@example.net", SENHA);
        CategoriaAjudaDaoImpl categorias = new CategoriaAjudaDaoImpl();
        CategoriaAjuda pai = categorias.inserir(new CategoriaAjuda("Ajuda", null));
        CategoriaAjuda filha = categorias.inserir(new CategoriaAjuda("Orçamento", pai));
        AjudaESuporteService gestao = new AjudaESuporteService(auth, null);
        AjudaESuporteService publica = AjudaESuporteService.consultaPublica();

        FaqItem faq = gestao.criarFaq(admin, filha.getId(), "Como confirmar?", "Abre o detalhe do orçamento.");
        assertEquals(1, publica.consultarFaqs(null, filha.getId(), "confirmar", false).size());
        ConsultaAjuda consulta = publica.consultarAjuda(null, pai.getId(), "confirmar", false);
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

        try (Statement configurar = base.createStatement()) {
            configurar.execute("SET DEFAULT_LOCK_TIMEOUT 250");
        }
        base.setAutoCommit(false);
        try (PreparedStatement desativar = base.prepareStatement("UPDATE utilizador SET ativo = FALSE WHERE id = ?")) {
            desativar.setLong(1, admin.getUtilizador().getId());
            assertEquals(1, desativar.executeUpdate());
            DaoException falha = assertThrows(DaoException.class, () -> gestao.alternarAtivoFaq(admin, faq.getId()));
            assertEquals(50200, assertInstanceOf(SQLException.class, falha.getCause()).getErrorCode());
            base.commit();
        } finally {
            base.rollback();
            base.setAutoCommit(true);
        }
        assertThrows(SecurityException.class, () -> gestao.alternarAtivoFaq(admin, faq.getId()));
    }

    @Test
    void listaDeParcelasSoMostraAsPendentesEVisiveisDaContaNoAgregado() {
        AuthService autor = autenticacao();
        autor.registarContaPersistida("Autor", "autor@example.net", SENHA);
        autor.iniciarSessaoPersistida("autor@example.net", SENHA);
        Agregado agregado = AgregadoService.paraMySql(autor).criarAgregadoPersistido("Casa").getAgregado();
        AuthService membroAuth = autenticacao();
        ResultadoRegisto membroConta = membroAuth.registarContaPersistida("Membro", EMAIL, SENHA);
        Utilizador membro = membroAuth.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        PapelAgregado papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Membro").orElseThrow();
        EstadoParticipacao estado = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        new MembroDaoImpl().inserir(new Membro(membro, agregado, papel, estado));

        LocalDate data = LocalDate.of(2026, 3, 5);
        Rubrica rubrica = inserirRubricaDespesa();
        MovimentoService movimentos = new MovimentoService(autor);
        BigDecimal total = new BigDecimal("100.01");
        reverterDepoisDe(() -> {
            MovimentoDividido compra = movimentos.registarDespesaDivididaPorIgual(agregado, rubrica, total, data,
                    "Compra partilhada", null, false, null, List.of(membro));
            assertEquals(1, new DespesaDivididaDaoImpl().listarPorMovimento(compra.movimento().getId()).size());
        });
        assertTrue(new DespesaDivididaDaoImpl().listarTodos().isEmpty());
        assertTrue(new MovimentoDaoImpl().listarPorAgregado(agregado.getId()).isEmpty());

        MovimentoDividido resultado = movimentos.registarDespesaDivididaPorIgual(agregado, rubrica, total, data,
                "Compra partilhada", null, false, null, List.of(membro));
        IllegalArgumentException bloqueio = assertThrows(IllegalArgumentException.class,
                () -> movimentos.alterarMovimentoComFatura(resultado.movimento(), rubrica, BigDecimal.TEN,
                        data, "Nova fatura", null, false, null));
        assertTrue(bloqueio.getMessage().contains("gasto já dividido"));
        List<Movimento> gravadas = new MovimentoDaoImpl().listarPorAgregado(agregado.getId());
        assertEquals(1, gravadas.size());
        assertEquals(total, gravadas.get(0).getValor());
        assertEquals(Boolean.FALSE, gravadas.get(0).isNecessario());
        FechoService fechos = new FechoService(new DespesaRecorrenteService(true), membroAuth);
        LocalDateTime agora = data.atTime(12, 0);
        assertThrows(SecurityException.class, () -> fechos.fecharMes(agregado.getId(), YearMonth.from(data), agora));
        assertThrows(SecurityException.class, () -> fechos.reabrirMes(agregado.getId(), YearMonth.from(data), agora));
        assertThrows(SecurityException.class, () -> fechos.fecharAno(agregado.getId(), data.getYear(), agora));
        DespesaDivididaService servico = new DespesaDivididaService(membroAuth);
        assertTrue(servico.listarParcelasPendentes(membroConta.getAgregado().getId()).isEmpty());
        assertTrue(new DespesaDivididaService(autor).listarParcelasPendentes(agregado.getId()).isEmpty());

        List<ParcelaPendente> pendentes = servico.listarParcelasPendentes(agregado.getId());
        assertEquals(1, pendentes.size());
        ParcelaPendente parcela = pendentes.get(0);
        assertEquals(resultado.movimento().getId(), parcela.movimentoId());
        assertEquals("Compra partilhada", parcela.descricao());
        assertTrue(parcela.podeRecusar());
        assertEquals(total, parcela.valor());

        MovimentoDaoImpl dao = new MovimentoDaoImpl();
        Movimento movimento = dao.procurarPorId(parcela.movimentoId()).orElseThrow();
        movimento.setVisivel(false);
        assertTrue(dao.atualizar(movimento));
        assertTrue(servico.listarParcelasPendentes(agregado.getId()).isEmpty());
        assertThrows(SecurityException.class, () -> servico.responderParcela(agregado.getId(), parcela, true));
        movimento.setVisivel(true);
        assertTrue(dao.atualizar(movimento));
        assertEquals("Rejeitada", servico.responder(movimento, false).getEstadoDespesaDividida().getDesignacao());
        assertTrue(servico.listarParcelasPendentes(agregado.getId()).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> servico.responder(movimento, false));

        List<DespesaDividida> parcelas = new DespesaDivididaDaoImpl().listarPorMovimento(movimento.getId());
        assertEquals("Aprovada", parcelas.stream().filter(p -> p.getUtilizador().getEmail().equals("autor@example.net"))
                .findFirst().orElseThrow().getEstadoDespesaDividida().getDesignacao());
        assertThrows(SecurityException.class,
                () -> new DespesaDivididaService(autor).listarParcelasPendentes(membroConta.getAgregado().getId()));
    }

    @Test
    void autorTemDeReverAParcelaAposRecusaDeOutroMembro() {
        AuthService autor = autenticacao();
        autor.registarContaPersistida("Autor", "autor@example.net", SENHA);
        autor.iniciarSessaoPersistida("autor@example.net", SENHA);
        Agregado agregado = AgregadoService.paraMySql(autor).criarAgregadoPersistido("Casa").getAgregado();
        AuthService membroAuth = autenticacao();
        membroAuth.registarContaPersistida("Membro", EMAIL, SENHA);
        Utilizador membro = membroAuth.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador();
        PapelAgregado papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Membro").orElseThrow();
        EstadoParticipacao estado = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        new MembroDaoImpl().inserir(new Membro(membro, agregado, papel, estado));

        Utilizador titular = autor.obterSessaoAtiva().orElseThrow().getUtilizador();
        LinkedHashMap<Utilizador, BigDecimal> percentagens = new java.util.LinkedHashMap<com.gestaofinanceira.model.utilizador.Utilizador, BigDecimal>();
        percentagens.put(titular, new BigDecimal("25.00"));
        percentagens.put(membro, new BigDecimal("75.00"));
        new MovimentoService(autor).registarDespesaDividida(agregado, inserirRubricaDespesa(),
                new BigDecimal("20.00"), LocalDate.of(2026, 3, 5), "Compra", null, true, null, percentagens);
        DespesaDivididaService servico = new DespesaDivididaService(autor);
        DespesaDivididaService outro = new DespesaDivididaService(membroAuth);
        Long id = agregado.getId();
        ParcelaPendente inicial = servico.listarParcelasPendentes(id).get(0);
        assertEquals(new BigDecimal("5.00"), inicial.valor());
        assertFalse(inicial.podeRecusar());
        assertThrows(IllegalArgumentException.class, () -> servico.responderParcela(id, inicial, false));
        ParcelaPendente recusada = outro.listarParcelasPendentes(id).get(0);
        assertEquals(new BigDecimal("15.00"), recusada.valor());
        outro.responderParcela(id, recusada, false);
        assertThrows(IllegalStateException.class, () -> servico.responderParcela(id, inicial, true));
        ParcelaPendente atual = servico.listarParcelasPendentes(id).get(0);
        assertEquals(new BigDecimal("20.00"), atual.valor());
        assertEquals(new BigDecimal("100.00"), atual.percentagem());
        servico.responderParcela(id, atual, true);
        assertTrue(servico.listarParcelasPendentes(id).isEmpty());
    }

    @Test
    void duasRecusasConcorrentesPreservamOValorTotalDaDespesa() throws Exception {
        AuthService autor = autenticacao();
        autor.registarContaPersistida("Autor", "autor@example.net", SENHA);
        autor.iniciarSessaoPersistida("autor@example.net", SENHA);
        Agregado agregado = AgregadoService.paraMySql(autor).criarAgregadoPersistido("Casa").getAgregado();
        AuthService primeiro = autenticacao();
        AuthService segundo = autenticacao();
        MembroDaoImpl membros = new MembroDaoImpl();
        PapelAgregado papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Membro").orElseThrow();
        EstadoParticipacao estado = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        primeiro.registarContaPersistida("Primeiro", "primeiro@example.net", SENHA);
        segundo.registarContaPersistida("Segundo", "segundo@example.net", SENHA);
        Utilizador primeiroUtilizador = primeiro.iniciarSessaoPersistida("primeiro@example.net", SENHA).getUtilizador();
        Utilizador segundoUtilizador = segundo.iniciarSessaoPersistida("segundo@example.net", SENHA).getUtilizador();
        membros.inserir(new Membro(primeiroUtilizador, agregado, papel, estado));
        membros.inserir(new Membro(segundoUtilizador, agregado, papel, estado));
        BigDecimal total = new BigDecimal("100.01");
        MovimentoDividido dividido = new MovimentoService(autor).registarDespesaDivididaPorIgual(agregado, inserirRubricaDespesa(),
                total, LocalDate.of(2026, 3, 5), "Compra partilhada", null, true, null,
                List.of(primeiroUtilizador, segundoUtilizador));

        CountDownLatch inicio = new CountDownLatch(1);
        ExecutorService tarefas = Executors.newFixedThreadPool(2);
        try {
            Future<DespesaDividida> respostaPrimeiro = tarefas.submit(() -> {
                inicio.await();
                return new DespesaDivididaService(primeiro).responder(dividido.movimento(), false);
            });
            Future<DespesaDividida> respostaSegundo = tarefas.submit(() -> {
                inicio.await();
                return new DespesaDivididaService(segundo).responder(dividido.movimento(), false);
            });
            inicio.countDown();
            assertEquals("Rejeitada", respostaPrimeiro.get(5, TimeUnit.SECONDS).getEstadoDespesaDividida().getDesignacao());
            assertEquals("Rejeitada", respostaSegundo.get(5, TimeUnit.SECONDS).getEstadoDespesaDividida().getDesignacao());
        } finally {
            tarefas.shutdownNow();
        }

        List<DespesaDividida> parcelas = new DespesaDivididaDaoImpl().listarPorMovimento(dividido.movimento().getId());
        DespesaDividida parcelaAutor = parcelas.stream()
                .filter(parcela -> "Aprovada".equals(parcela.getEstadoDespesaDividida().getDesignacao())).findFirst().orElseThrow();
        assertEquals(3, parcelas.size());
        assertEquals("autor@example.net", parcelaAutor.getUtilizador().getEmail());
        assertEquals(total, parcelaAutor.getValor());
        assertEquals(new BigDecimal("100.00"), parcelaAutor.getPercentagem());
    }

    @Test
    void metaDeAnoFechadoNaoPodeSerDesativadaNemMovidaParaOutroAno() throws SQLException {
        AuthService auth = autenticacao();
        Long id = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado().getId();
        Sessao sessao = auth.iniciarSessaoPersistida(EMAIL, SENHA);
        OrcamentoService planos = new OrcamentoService(auth);
        LocalDate prazo = LocalDate.now().plusMonths(1);
        OrcamentoAnual origem = planos.criarOrcamento(id, prazo.getYear());
        OrcamentoAnual destino = planos.criarOrcamento(id, prazo.getYear() + 1);
        ObjetivosPoupancaService metas = new ObjetivosPoupancaService(auth);
        ObjetivoPoupanca meta = metas.criar(sessao, origem, "Curso", BigDecimal.TEN, prazo);
        // O plano fechou depois de o utilizador abrir a página.
        try (PreparedStatement sql = base.prepareStatement("UPDATE orcamento_anual SET data_confirmacao = CURRENT_TIMESTAMP, "
                + "data_fecho = CURRENT_TIMESTAMP WHERE id = ?")) {
            sql.setLong(1, origem.getId());
            assertEquals(1, sql.executeUpdate());
        }
        assertThrows(IllegalStateException.class, () -> metas.alternarAtivo(sessao, meta));
        assertThrows(IllegalStateException.class, () -> metas.editar(sessao, meta, destino,
                "Curso", BigDecimal.TEN, prazo.plusYears(1)));
        ObjetivoPoupanca relida = new ObjetivoPoupancaDaoImpl().procurarPorId(meta.getId()).orElseThrow();
        assertTrue(relida.isAtivo());
        assertEquals(origem.getId(), relida.getOrcamentoAnual().getId());
    }

    @Test
    void objetivosAguardamOAgregadoEPassamParaOutroOrcamentoEmConjunto() throws Exception {
        AuthService auth = autenticacao();
        Agregado pessoal = auth.registarContaPersistida("Gestor", EMAIL, SENHA).getAgregado();
        Sessao sessao = auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Agregado partilhado = AgregadoService.paraMySql(auth).criarAgregadoPersistido("Casa").getAgregado();
        OrcamentoService orcamentos = new OrcamentoService(auth);
        LocalDate prazo = LocalDate.now().plusMonths(3);
        OrcamentoAnual origem = orcamentos.criarOrcamento(pessoal.getId(), prazo.getYear());
        OrcamentoAnual destino = orcamentos.criarOrcamento(partilhado.getId(), prazo.getYear());
        ObjetivosPoupancaService objetivos = new ObjetivosPoupancaService(auth);
        ObjetivoPoupancaDaoImpl dao = new ObjetivoPoupancaDaoImpl();
        ObjetivoPoupanca guardado = objetivos.criar(sessao, origem, "Fundo inicial", new BigDecimal("200.00"), prazo);
        try (Statement configurar = base.createStatement()) {
            configurar.execute("SET DEFAULT_LOCK_TIMEOUT 250");
        }
        base.setAutoCommit(false);
        try (PreparedStatement bloquear = base.prepareStatement("SELECT id FROM agregado WHERE id = ? FOR UPDATE")) {
            bloquear.setLong(1, partilhado.getId());
            try (ResultSet resultado = bloquear.executeQuery()) {
                assertTrue(resultado.next());
            }
            DaoException falha = assertThrows(DaoException.class, () ->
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
        ObjetivoPoupanca relido = dao.procurarPorId(guardado.getId()).orElseThrow();
        assertEquals(destino.getId(), relido.getOrcamentoAnual().getId());
        assertEquals("Fundo partilhado", relido.getDescricao());
        assertEquals(new BigDecimal("300.00"), relido.getValorAlvo());
        assertFalse(relido.isAtivo());
    }

    @Test
    void apenasGestorDoAgregadoPodeRedefinirPalavraPasseDaCrianca() {
        AuthService gestor = autenticacao();
        gestor.registarContaPersistida("Gestor", "gestor@example.net", SENHA);
        gestor.iniciarSessaoPersistida("gestor@example.net", SENHA);
        Agregado casa = AgregadoService.paraMySql(gestor).criarAgregadoPersistido("Casa").getAgregado();
        TipoUtilizador tipo = new TipoUtilizadorDaoImpl().procurarPorDesignacao(TipoUtilizador.DESIGNACAO_CRIANCA).orElseThrow();
        Utilizador crianca = new UtilizadorDaoImpl().inserir(new Utilizador(tipo, "Criança", EMAIL,
                AuthService.criarHashPalavraPasse(SENHA)));
        PapelAgregado papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Crianca").orElseThrow();
        EstadoParticipacao ativa = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        new MembroDaoImpl().inserir(new Membro(crianca, casa, papel, ativa));
        AuthService outro = autenticacao();
        outro.registarContaPersistida("Outro", "outro@example.net", SENHA);
        outro.iniciarSessaoPersistida("outro@example.net", SENHA);
        assertThrows(SecurityException.class, () -> RecuperacaoPasswordService.redefinirPeloGestorPersistido(
                outro, casa.getId(), crianca.getId(), SENHA_NOVA));
        AuthService entrada = autenticacao();
        assertEquals(crianca.getId(), entrada.iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador().getId());
        entrada.terminarSessao();
        RecuperacaoPasswordService.redefinirPeloGestorPersistido(gestor, casa.getId(), crianca.getId(), SENHA_NOVA);
        assertEquals(crianca.getId(), autenticacao().iniciarSessaoPersistida(EMAIL, SENHA_NOVA).getUtilizador().getId());
    }

    @Test
    void instalacaoRecusaSegundoAdministrador() {
        GestaoContasService gestao = GestaoContasService.paraMySql(autenticacao());
        gestao.criarPrimeiroAdministradorPersistido("Administrador", EMAIL, null, SENHA);
        GestaoContasService outra = GestaoContasService.paraMySql(autenticacao());
        assertThrows(IllegalStateException.class, () ->
                outra.criarPrimeiroAdministradorPersistido("Segundo", "segundo@example.net", null, SENHA));
        assertTrue(new UtilizadorDaoImpl().procurarPorEmail("segundo@example.net").isEmpty());
    }

    private RecuperacaoPasswordService recuperacaoIsolada(NotificacaoService notificacao) {
        TemplateNotificacao template = new TemplateNotificacao(new TipoNotificacao("Recuperação", "Teste isolado"), "Teste", "{codigo}");
        byte[] chave = new byte[32];
        new SecureRandom().nextBytes(chave);
        return new RecuperacaoPasswordService(notificacao, template, new ArmazenamentoCodigosEmMemoria(), 15,
                Clock.systemDefaultZone(), Base64.getEncoder().encodeToString(chave));
    }

    @Test
    void recuperacaoSoGuardaEEnviaCodigoParaContaExistenteEAtiva() {
        AuthService auth = autenticacao();
        Utilizador ativa = auth.registarContaPersistida("Ativa", EMAIL, SENHA).getUtilizador();
        Utilizador desativada = auth.registarContaPersistida("Desativada", "desativada@example.net", SENHA).getUtilizador();
        assertTrue(new UtilizadorDaoImpl().eliminar(desativada.getId()));
        ConfiguracaoServicoEmail configuracao = new ConfiguracaoServicoEmail();
        configuracao.setAtivo(true);
        NotificacaoService notificacao = new NotificacaoService(configuracao);
        RecuperacaoPasswordService servico = recuperacaoIsolada(notificacao);
        CodigoRecuperacaoDaoImpl codigos = new CodigoRecuperacaoDaoImpl();

        IllegalArgumentException ausente = assertThrows(IllegalArgumentException.class,
                () -> servico.pedirRecuperacaoPersistida("inexistente@example.net"));
        assertEquals("Esta conta não existe.", ausente.getMessage());
        assertThrows(IllegalStateException.class, () -> servico.pedirRecuperacaoPersistida(desativada.getEmail()));
        assertTrue(notificacao.getEmailsEnviados().isEmpty());
        assertTrue(codigos.listarTodos().isEmpty());

        CodigoRecuperacao pedido = servico.pedirRecuperacaoPersistida(EMAIL);
        assertEquals(1, notificacao.getEmailsEnviados().size());
        assertEquals(EMAIL, notificacao.getUltimoEmail().getDestinatario());
        assertEquals(1, codigos.listarTodos().size());
        assertEquals(ativa.getId(), codigos.procurarPorId(pedido.getId()).orElseThrow().getUtilizadorId());
    }

    @Test
    void falhaNoReenvioReverteNovoPedidoEPermiteRecuperarComCodigoAnterior() {
        Utilizador conta = autenticacao().registarContaPersistida("Conta de teste", EMAIL, SENHA).getUtilizador();
        CodigoRecuperacaoDaoImpl codigos = new CodigoRecuperacaoDaoImpl();
        ConfiguracaoServicoEmail configuracao = new ConfiguracaoServicoEmail();
        configuracao.setAtivo(true);
        IllegalStateException falha = new IllegalStateException("Falha simulada no reenvio");
        NotificacaoService notificacao = new NotificacaoService(configuracao) {
            @Override
            public EmailEnviado enviarEmail(String destinatario, TemplateNotificacao template, Map<String, String> valores) {
                if (getUltimoEmail() != null) {
                    // A mesma transação já vê o novo pedido quando o envio falha.
                    assertEquals(2, codigos.listarPorUtilizador(conta.getId()).size());
                    throw falha;
                }
                return super.enviarEmail(destinatario, template, valores);
            }
        };
        RecuperacaoPasswordService servico = recuperacaoIsolada(notificacao);
        CodigoRecuperacao anterior = servico.pedirRecuperacaoPersistida(EMAIL);
        String codigo = notificacao.getUltimoEmail().getConteudo();

        assertSame(falha, assertThrows(IllegalStateException.class, () -> servico.pedirRecuperacaoPersistida(EMAIL)));
        assertEquals(1, notificacao.getEmailsEnviados().size());
        List<CodigoRecuperacao> pedidos = codigos.listarPorUtilizador(conta.getId());
        assertEquals(1, pedidos.size());
        assertEquals(anterior.getId(), pedidos.get(0).getId());
        servico.redefinirPalavraPassePersistida(EMAIL, codigo, SENHA_NOVA, SENHA_NOVA);
        assertEquals(conta.getId(), autenticacao().iniciarSessaoPersistida(EMAIL, SENHA_NOVA).getUtilizador().getId());
    }

    @Test
    void codigoExpiraNoLimiteEPermiteNovoPedidoNoutraInstancia() {
        Utilizador conta = autenticacao().registarContaPersistida("Conta de teste", EMAIL, SENHA).getUtilizador();
        ConfiguracaoServicoEmail configuracao = new ConfiguracaoServicoEmail();
        configuracao.setAtivo(true);
        NotificacaoService notificacao = new NotificacaoService(configuracao);
        TemplateNotificacao template = new TemplateNotificacao(new TipoNotificacao("Recuperação", "Teste isolado"), "Teste", "{codigo}");
        byte[] chave = new byte[32];
        new SecureRandom().nextBytes(chave);
        String segredo = Base64.getEncoder().encodeToString(chave);
        Clock inicio = Clock.tickSeconds(java.time.ZoneId.systemDefault());
        RecuperacaoPasswordService emissor = new RecuperacaoPasswordService(notificacao, template, new ArmazenamentoCodigosEmMemoria(),
                15, inicio, segredo);
        CodigoRecuperacao pedido = emissor.pedirRecuperacaoPersistida(EMAIL);
        String codigo = notificacao.getUltimoEmail().getConteudo();
        Clock limite = Clock.fixed(pedido.getDataExpiracao().atZone(inicio.getZone()).toInstant(), inicio.getZone());
        RecuperacaoPasswordService recetor = new RecuperacaoPasswordService(notificacao, template, new ArmazenamentoCodigosEmMemoria(),
                15, limite, segredo);
        assertNull(recetor.validarCodigoPersistido(EMAIL, codigo));
        assertThrows(IllegalArgumentException.class,
                () -> recetor.redefinirPalavraPassePersistida(EMAIL, codigo, SENHA_NOVA, SENHA_NOVA));
        assertEquals(conta.getId(), autenticacao().iniciarSessaoPersistida(EMAIL, SENHA).getUtilizador().getId());

        recetor.pedirRecuperacaoPersistida(EMAIL);
        String novo = notificacao.getUltimoEmail().getConteudo();
        RecuperacaoPasswordService outraInstancia = new RecuperacaoPasswordService(notificacao, template, new ArmazenamentoCodigosEmMemoria(),
                15, limite, segredo);
        outraInstancia.redefinirPalavraPassePersistida(EMAIL, novo, SENHA_NOVA, SENHA_NOVA);
        assertNull(recetor.validarCodigoPersistido(EMAIL, novo));
        assertEquals(conta.getId(), autenticacao().iniciarSessaoPersistida(EMAIL, SENHA_NOVA).getUtilizador().getId());
    }

    @Test
    void recuperarContaPreservaBloqueioAdministrativoEConsomeCodigo() {
        AuthService auth = autenticacao();
        Utilizador conta = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getUtilizador();
        AuthService adminAuth = autenticacao();
        GestaoContasService gestao = GestaoContasService.paraMySql(adminAuth);
        gestao.criarPrimeiroAdministradorPersistido("Administrador", "admin@example.net", null, SENHA);
        Sessao admin = adminAuth.iniciarSessaoPersistida("admin@example.net", SENHA);
        gestao.bloquearContaPersistida(admin, conta.getId());

        ConfiguracaoServicoEmail configuracao = new ConfiguracaoServicoEmail();
        configuracao.setAtivo(true);
        NotificacaoService notificacao = new NotificacaoService(configuracao);
        RecuperacaoPasswordService servico = recuperacaoIsolada(notificacao);
        CodigoRecuperacao pedido = servico.pedirRecuperacaoPersistida(EMAIL);
        String codigo = notificacao.getUltimoEmail().getConteudo();
        assertNotEquals(codigo, pedido.getCodigo());
        UtilizadorDaoImpl contas = new UtilizadorDaoImpl();
        CodigoRecuperacaoDaoImpl codigos = new CodigoRecuperacaoDaoImpl();
        CodigoRecuperacao ultimo = codigos.procurarUltimoValidoPorUtilizador(conta.getId()).orElseThrow();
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
        TipoUtilizador adulto = new TipoUtilizadorDaoImpl().procurarPorDesignacao(TipoUtilizador.DESIGNACAO_ADULTO).orElseThrow();
        PapelAgregado gestor = new PapelAgregadoDaoImpl().procurarPorDesignacao("Gestor").orElseThrow();
        EstadoParticipacao ativa = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        return new AuthService(adulto, gestor, ativa);
    }

    @Test
    void sugereSemHistoricoERecuperaPdfSemCaminhoLocal() throws Exception {
        AuthService auth = autenticacao();
        Agregado casa = auth.registarContaPersistida("Conta de teste", EMAIL, SENHA).getAgregado();
        auth.iniciarSessaoPersistida(EMAIL, SENHA);
        Rubrica rubrica = inserirRubricaDespesa();
        try (PreparedStatement instrucao = base.prepareStatement("INSERT INTO cae_rubrica (cae, rubrica_id) VALUES ('47111', ?)")) {
            instrucao.setLong(1, rubrica.getId());
            instrucao.executeUpdate();
        }
        RegistoFaturaService faturas = new RegistoFaturaService(auth);
        assertEquals(rubrica.getId(), faturas.sugerirPorCae(casa.getId(), "47111").orElseThrow().getId());
        MovimentoService movimentos = new MovimentoService(auth);
        Supplier<Movimento> registar = () -> movimentos.registarMovimento(casa, rubrica, BigDecimal.TEN,
                LocalDate.now(), "Compra", "Loja", true);
        assertThrows(IllegalArgumentException.class, () -> faturas.guardarComPdf(registar, "x.pdf", new byte[0]));
        try (PDDocument pdf = new org.apache.pdfbox.pdmodel.PDDocument(); ByteArrayOutputStream saida = new java.io.ByteArrayOutputStream()) {
            pdf.addPage(new org.apache.pdfbox.pdmodel.PDPage());
            pdf.save(saida);
            Movimento gravado = faturas.guardarComPdf(registar, "teste.pdf", saida.toByteArray());
            Long id = gravado.getId();
            assertTrue(faturas.consultarReferenciaPdf(casa.getId(), id).orElseThrow().partilhado());
            org.junit.jupiter.api.Assertions.assertArrayEquals(saida.toByteArray(), faturas.consultarConteudoPdf(casa.getId(), id));
            assertThrows(SecurityException.class, () -> faturas.consultarConteudoPdf(casa.getId() + 1, id));
            Long original = faturas.consultarReferenciaPdf(casa.getId(), id).orElseThrow().id();
            assertThrows(IllegalArgumentException.class,
                    () -> faturas.guardarComPdf(() -> gravado, "erro.pdf", new byte[0], original));
            assertThrows(IllegalStateException.class,
                    () -> faturas.guardarComPdf(() -> gravado, "duplicado.pdf", saida.toByteArray()));
            org.junit.jupiter.api.Assertions.assertArrayEquals(saida.toByteArray(), faturas.consultarConteudoPdf(casa.getId(), id));
            pdf.addPage(new org.apache.pdfbox.pdmodel.PDPage());
            ByteArrayOutputStream nova = new ByteArrayOutputStream();
            pdf.save(nova);
            // Falha após trocar os metadados, já durante a escrita do conteúdo novo.
            try (Statement sql = base.createStatement()) {
                sql.execute("ALTER TABLE documento_pdf_conteudo ADD CONSTRAINT falhar_escrita "
                        + "CHECK (documento_pdf_id = " + original + ")");
                Fornecedor loja = new FornecedorDaoImpl().inserir(new Fornecedor("123456789", "Outra loja", "47111"));
                assertThrows(DaoException.class, () -> faturas.guardarComPdf(
                        () -> movimentos.alterarMovimento(gravado, rubrica, BigDecimal.ONE,
                                LocalDate.now(), "Nova compra", "Outra loja", true, loja),
                        "substituicao.pdf", nova.toByteArray(), original));
                sql.execute("ALTER TABLE documento_pdf_conteudo DROP CONSTRAINT falhar_escrita");
            }
            Movimento aposFalha = new MovimentoDaoImpl().procurarPorId(id).orElseThrow();
            assertEquals("Loja", aposFalha.getNomeComercial());
            assertTrue(aposFalha.getFornecedor() == null);
            assertEquals(0, BigDecimal.TEN.compareTo(aposFalha.getValor()));
            assertEquals(original, faturas.consultarReferenciaPdf(casa.getId(), id).orElseThrow().id());
            org.junit.jupiter.api.Assertions.assertArrayEquals(saida.toByteArray(), faturas.consultarConteudoPdf(casa.getId(), id));
            faturas.guardarComPdf(() -> gravado, "nova.pdf", nova.toByteArray(), original);
            assertEquals("nova.pdf", faturas.consultarReferenciaPdf(casa.getId(), id).orElseThrow().nomeFicheiro());
            assertThrows(IllegalStateException.class,
                    () -> faturas.guardarComPdf(() -> gravado, "desatualizada.pdf", saida.toByteArray(), original));
            org.junit.jupiter.api.Assertions.assertArrayEquals(nova.toByteArray(), faturas.consultarConteudoPdf(casa.getId(), id));
        }
    }
}
