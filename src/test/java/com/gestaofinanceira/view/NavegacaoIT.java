package com.gestaofinanceira.view;

import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.controller.orcamento.OrcamentoService;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.dao.rubrica.TipoRubricaDaoImpl;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class NavegacaoIT {
    private static <T> T naInterface(Callable<T> acao) throws Exception {
        var tarefa = new FutureTask<>(acao);
        Platform.runLater(tarefa);
        return tarefa.get(10, TimeUnit.SECONDS);
    }

    private static void aguardar(Callable<Boolean> pronto) throws Exception {
        for (int i = 0; i < 150; i++) {
            if (naInterface(pronto)) return;
            Thread.sleep(50);
        }
        fail("O ecrã não terminou a operação.");
    }

    private void verificarRubricas() throws Exception {
        var conta = new ContaController();
        conta.ativarPersistencia();
        var auth = conta.autenticacao();
        var casa = auth.registarContaPersistida("Teste Local", "teste@example.net", "SenhaFicticia123!").getAgregado();
        var tipos = new TipoRubricaDaoImpl();
        var dao = new RubricaDaoImpl();
        var agua = dao.inserir(new Rubrica("Água", tipos.procurarPorDesignacao(TipoRubrica.GASTO).orElseThrow()));
        dao.inserir(new Rubrica("Salário", tipos.procurarPorDesignacao(TipoRubrica.RENDIMENTO).orElseThrow()));
        var entrou = new CountDownLatch(1);
        naInterface(() -> {
            BorderPane login = FXMLLoader.load(getClass().getResource("entrar.fxml"));
            new Scene(login);
            conta.ligarEntrada(login, ecra -> entrou.countDown());
            ((TextField) login.lookup("#login-email")).setText("teste@example.net");
            ((TextField) login.lookup("#login-password")).setText("SenhaFicticia123!");
            ((Button) login.lookup("#login-submit")).fire();
            return null;
        });
        assertTrue(entrou.await(10, TimeUnit.SECONDS));
        var servico = new OrcamentoService(auth);
        var plano = servico.criarOrcamento(casa.getId(), java.time.Year.now().getValue());
        servico.adicionarLinha(plano.getId(), agua.getId(), new java.math.BigDecimal("120.00"));
        var painel = naInterface(() -> {
            BorderPane vista = FXMLLoader.load(getClass().getResource("orcamento-detalhe.fxml"));
            new Scene(vista);
            new OrcamentosController(new MovimentosController(conta)).ligarDetalhe(vista, ecra -> {});
            return vista;
        });
        aguardar(() -> painel.lookup("#budget-line-type") != null);
        var tipo = naInterface(() -> (ComboBox<?>) painel.lookup("#budget-line-type"));
        var rubrica = naInterface(() -> (ComboBox<?>) painel.lookup("#budget-line-rubric"));
        naInterface(() -> { tipo.getSelectionModel().selectFirst(); return null; });
        aguardar(() -> rubrica.getItems().size() == 1);
        naInterface(() -> {
            var valor = (TextField) painel.lookup("#budget-line-value");
            rubrica.getSelectionModel().selectFirst();
            assertEquals("Água", ((Rubrica) rubrica.getValue()).getNome());
            assertEquals("120,00", valor.getText());
            tipo.getSelectionModel().selectLast();
            assertNull(rubrica.getValue());
            assertTrue(valor.getText().isEmpty());
            assertEquals(1, rubrica.getItems().size());
            assertEquals("Salário", ((Rubrica) rubrica.getItems().get(0)).getNome());
            return null;
        });
    }

    @Test
    void reconectarSemPerderEmailENavegarDuranteLeitura() throws Exception {
        Platform.startup(() -> {});
        String url = "jdbc:h2:mem:reconexao;MODE=MySQL";
        try (var base = DriverManager.getConnection(url, "sa", "");
             var sql = base.createStatement();
             var dados = getClass().getResourceAsStream("/persistencia-isolada.sql")) {
            for (var instrucao : new String(dados.readAllBytes(), StandardCharsets.UTF_8).split(";")) {
                if (!instrucao.isBlank()) sql.execute(instrucao);
            }
            for (String id : new String[]{"login", "register"}) {
                DatabaseConnection.configure("jdbc:h2:mem:ausente;IFEXISTS=TRUE", "sa", "");
                var vista = naInterface(() -> {
                    boolean entrar = id.equals("login");
                    BorderPane painel = FXMLLoader.load(getClass().getResource(entrar ? "entrar.fxml" : "criar-conta.fxml"));
                    var conta = new ContaController();
                    conta.ativarPersistencia();
                    if (entrar) conta.ligarEntrada(painel, ecra -> {});
                    else conta.ligarRegisto(painel, ecra -> {});
                    ((TextField) painel.lookup("#" + id + "-email")).setText("teste@example.invalid");
                    return painel;
                });
                var repetir = naInterface(() -> (Button) vista.lookup("#verificar-ligacao"));
                aguardar(repetir::isVisible);
                DatabaseConnection.configure(url, "sa", "");
                naInterface(() -> { repetir.fire(); return null; });
                aguardar(() -> ((Label) vista.lookup("#" + id + "-status")).getText().startsWith("MySQL ·"));
                assertFalse(naInterface(repetir::isVisible));
                assertEquals("teste@example.invalid", naInterface(() -> ((TextField) vista.lookup("#" + id + "-email")).getText()));
            }
            verificarRubricas();
            var libertar = new CountDownLatch(1);
            var anterior = new java.util.concurrent.atomic.AtomicBoolean();
            var terminou = new CountDownLatch(1);
            naInterface(() -> {
                var pagina = new BorderPane(new VBox());
                var cena = new Scene(pagina);
                ControlosView.carregarPagina(pagina, () -> libertar.await(3, TimeUnit.SECONDS), x -> anterior.set(true));
                assertFalse(pagina.isDisabled());
                var outra = new BorderPane(new VBox());
                cena.setRoot(outra);
                libertar.countDown();
                ControlosView.carregarPagina(outra, true, DatabaseConnection::emTransacao, emTransacao -> {
                    if (emTransacao) terminou.countDown();
                });
                return null;
            });
            assertTrue(terminou.await(5, TimeUnit.SECONDS));
            assertFalse(anterior.get());
        } finally {
            Platform.exit();
        }
    }
}
