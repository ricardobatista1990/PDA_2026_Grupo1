package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.orcamento.OrcamentoService;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.dao.rubrica.TipoRubricaDaoImpl;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.service.MovimentoService;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/** Ensaio opcional em JVM própria. Executar com -Pjdbc-isolado -Dtest=MedirCarregamentoIT test. */
class MedirCarregamentoIT {
    private static final String H2 = "jdbc:h2:mem:desempenho;MODE=MySQL";
    private static final String URL_TESTE = "jdbc:pda:medicao";
    private static final String EMAIL = "ensaio@example.invalid";
    private static final String SENHA = "SenhaFicticia123!";
    private record Ecra(String nome, Consumer<BorderPane> ligar, Consumer<BorderPane> verificar) {}

    // Conta apenas aberturas físicas da aplicação. As vistas da transação não abrem uma ligação.
    private static final class Contador implements Driver {
        final AtomicInteger ligacoes = new AtomicInteger();

        @Override public boolean acceptsURL(String url) { return URL_TESTE.equals(url); }
        @Override public Connection connect(String url, Properties info) throws SQLException {
            if (!acceptsURL(url)) return null;
            Connection c = DriverManager.getConnection(H2, info);
            ligacoes.incrementAndGet();
            return c;
        }
        @Override public DriverPropertyInfo[] getPropertyInfo(String url, Properties p) { return new DriverPropertyInfo[0]; }
        @Override public int getMajorVersion() { return 1; }
        @Override public int getMinorVersion() { return 0; }
        @Override public boolean jdbcCompliant() { return false; }
        @Override public Logger getParentLogger() { return Logger.getGlobal(); }
    }

    private static long consultas(Statement sql) throws SQLException {
        long total = 0;
        try (ResultSet r = sql.executeQuery("SELECT SQL_STATEMENT, EXECUTION_COUNT FROM INFORMATION_SCHEMA.QUERY_STATISTICS")) {
            while (r.next()) {
                String texto = r.getString(1).stripLeading().toUpperCase(Locale.ROOT);
                if (texto.startsWith("SELECT") && !texto.contains("INFORMATION_SCHEMA")) total += r.getLong(2);
            }
        }
        return total;
    }

    private static <T> T fx(Callable<T> acao) throws Exception {
        FutureTask<T> tarefa = new FutureTask<>(acao);
        Platform.runLater(tarefa);
        return tarefa.get(15, TimeUnit.SECONDS);
    }

    private static BorderPane carregar(String nome) throws Exception {
        BorderPane p = FXMLLoader.load(MedirCarregamentoIT.class.getResource(nome + ".fxml"));
        new Scene(p, 1150, 760);
        return p;
    }

    private static void entrar(ContaController conta) throws Exception {
        CountDownLatch entrou = new CountDownLatch(1);
        fx(() -> {
            AplicacaoPda.carregarFontes();
            BorderPane p = carregar("entrar");
            conta.ligarEntrada(p, ecra -> entrou.countDown());
            ((TextField) p.lookup("#login-email")).setText(EMAIL);
            ((TextField) p.lookup("#login-password")).setText(SENHA);
            ((Button) p.lookup("#login-submit")).fire();
            return null;
        });
        assertTrue(entrou.await(15, TimeUnit.SECONDS));
    }

    private static double abrir(Ecra ecra) throws Exception {
        long inicio = System.nanoTime();
        BorderPane p = fx(() -> {
            BorderPane vista = carregar(ecra.nome());
            ecra.ligar().accept(vista);
            ScrollPane scroll = new ScrollPane(vista.getCenter());
            scroll.setFitToWidth(true);
            vista.setCenter(scroll);
            vista.applyCss();
            vista.layout();
            return vista;
        });
        // A área do agregado pode lançar uma segunda leitura logo a seguir à primeira.
        while (true) {
            Long fim = fx(() -> {
                assertNull(p.lookup("#page-retry"), ecra.nome());
                if (p.lookup("#page-load-status") != null) return null;
                p.applyCss();
                p.layout();
                long pronto = System.nanoTime();
                ecra.verificar().accept(p);
                return pronto;
            });
            if (fim != null) return (fim - inicio) / 1e6;
            if (System.nanoTime() - inicio > TimeUnit.SECONDS.toNanos(15)) fail(ecra.nome());
            TimeUnit.MICROSECONDS.sleep(500);
        }
    }

    private static void saldo(BorderPane p, String valor) {
        String texto = ((Label) p.lookup("#dashboard-balance")).getText();
        assertTrue(texto.contains(valor), texto);
    }

    @Test
    void medirEcraAteAoConteudo() throws Exception {
        Contador contador = new Contador();
        Platform.startup(() -> {});
        Platform.setImplicitExit(false);
        DriverManager.registerDriver(contador);
        try (Connection base = DriverManager.getConnection(H2, "sa", "");
             Statement sql = base.createStatement();
             var dados = getClass().getResourceAsStream("/persistencia-isolada.sql")) {
            DatabaseConnection.configure(URL_TESTE, "sa", "");
            for (String cmd : new String(dados.readAllBytes(), StandardCharsets.UTF_8).split(";")) {
                if (!cmd.isBlank()) sql.execute(cmd);
            }
            ContaController conta = new ContaController();
            conta.ativarPersistencia();
            var auth = conta.autenticacao();
            var pessoal = auth.registarContaPersistida("Teste Local", EMAIL, SENHA).getAgregado();
            entrar(conta);
            var tipos = new TipoRubricaDaoImpl();
            var agua = new RubricaDaoImpl().inserir(new Rubrica("Água",
                    tipos.procurarPorDesignacao(TipoRubrica.GASTO).orElseThrow()));
            LocalDate hoje = LocalDate.now();
            var planos = new OrcamentoService(auth);
            for (int ano = hoje.getYear() - 2; ano <= hoje.getYear(); ano++) {
                var plano = planos.criarOrcamento(pessoal.getId(), ano);
                planos.adicionarLinha(plano.getId(), agua.getId(), new BigDecimal("120.00"));
                planos.confirmarOrcamento(plano.getId());
            }
            var grupos = conta.servicos().agregados();
            var casa = grupos.criarAgregadoPersistido("Casa A").getAgregado();
            grupos.criarAgregadoPersistido("Casa B");
            grupos.criarAgregadoPersistido("Casa C");
            var gestor = grupos.consultarAgregadoPersistido(casa.getId()).getMembrosAtivos().get(0);
            sql.executeUpdate("INSERT INTO configuracao_alertas (membro_id, limiar_aviso, limiar_excesso, ativo) "
                    + "SELECT id, 75, 100, TRUE FROM membro");
            var registos = new MovimentoService(auth);
            registos.registarMovimento(pessoal, agua, new BigDecimal("13.20"), hoje, "Água", "Loja", true);
            registos.registarMovimento(casa, agua, new BigDecimal("27.50"), hoje, "Água", null, true);
            var mov = new MovimentosController(conta);
            var orc = new OrcamentosController(mov);
            var partilha = new MovimentosController(conta);
            partilha.selecionarAgregado(gestor);
            var familia = new AgregadosController(conta, partilha, new OrcamentosController(partilha));
            Consumer<BorderPane> seletor = p -> assertEquals(3, ((ComboBox<?>) p.lookup("#group-selector")).getItems().size());
            Consumer<BorderPane> painel = p -> mov.ligarPainel(p, e -> {}, orc::linhasPessoais);
            var ecras = List.of(
                    new Ecra("agregado", p -> familia.ligar(p, "group", e -> {}), seletor.andThen(p -> saldo(p, "-27,50"))),
                    new Ecra("membros", p -> familia.ligar(p, "membros", e -> {}), seletor),
                    new Ecra("preview", painel, p -> saldo(p, "-13,20")),
                    new Ecra("analise", p -> orc.ligarAnalise(p, e -> {}), p -> assertTrue(p.lookup("#execution-year").isManaged())),
                    new Ecra("orcamento", p -> orc.ligarResumo(p, e -> {}),
                            p -> assertEquals(3, ((ComboBox<?>) p.lookup("#budget-year")).getItems().size())),
                    new Ecra("orcamento-detalhe", p -> orc.ligarDetalhe(p, e -> {}),
                            p -> assertTrue(((Label) p.lookup("#page-subtitle")).getText().contains("Teste Local"))),
                    new Ecra("registar-movimento", p -> mov.ligarFormulario(p, e -> {}), p -> {
                        assertFalse(p.lookup("#movement-save").isDisabled());
                        assertEquals(4, ((ComboBox<?>) p.lookup("#movement-destination")).getItems().size());
                    }),
                    new Ecra("movimentos", p -> mov.ligarHistorico(p, e -> {}), p -> assertNotNull(p.lookup("#movement-plot .bar-chart"))));

            sql.execute("SET QUERY_STATISTICS_MAX_ENTRIES 5000");
            sql.execute("SET QUERY_STATISTICS TRUE");
            for (int ronda = -2; ronda <= 15; ronda++) {
                for (Ecra ecra : ecras) {
                    long inicio = consultas(sql);
                    int ligacoes = contador.ligacoes.get();
                    double ms = abrir(ecra);
                    long leituras = consultas(sql) - inicio;
                    int abertas = contador.ligacoes.get() - ligacoes;
                    assertTrue(leituras > 0 && abertas > 0, ecra.nome());
                    if (ronda > 0) System.out.printf(Locale.ROOT, "PDA_MEDICAO|%s|%d|%d|%d|%.3f%n",
                            ecra.nome(), ronda, leituras, abertas, ms);
                }
            }

            // Uma nova entrada deve ver alterações posteriores à leitura, mantendo a separação dos agregados.
            registos.registarMovimento(pessoal, agua, new BigDecimal("1.00"), hoje, "Novo", null, true);
            abrir(new Ecra("preview", painel, p -> saldo(p, "-14,20")));
            abrir(ecras.get(0));
            assertEquals(75, mov.configuracaoAlertas(conta.membroPersistido()).getLimiarAviso());
            sql.executeUpdate("UPDATE configuracao_alertas SET limiar_aviso = 65");
            assertEquals(65, mov.configuracaoAlertas(conta.membroPersistido()).getLimiarAviso());
        } finally {
            DriverManager.deregisterDriver(contador);
            Platform.exit();
        }
    }
}
