package com.gestaofinanceira.view;

import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.controller.orcamento.OrcamentoService;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.dao.rubrica.TipoRubricaDaoImpl;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.service.MovimentoService;
import com.gestaofinanceira.service.validarnif.RespostaNifTeste;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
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

    private void verificarPreferenciaFecho() throws Exception {
        var no = java.util.prefs.Preferences.userNodeForPackage(NavegacaoIT.class)
                .node("teste-" + java.util.UUID.randomUUID());
        try {
            naInterface(() -> {
                var escolha = new PreferenciaFechoView(no);
                BorderPane definicoes = FXMLLoader.load(getClass().getResource("definicoes.fxml"));
                BorderPane movimentos = FXMLLoader.load(getClass().getResource("movimentos.fxml"));
                var opcao = (CheckBox) definicoes.lookup("#settings-close");
                var atalho = (Button) movimentos.lookup("#go-fecho");
                escolha.ligar(movimentos, "movements", false);
                assertFalse(atalho.isVisible());
                assertNull(no.get("fechoManual", null));
                escolha.ligar(definicoes, "settings", true);
                assertFalse(opcao.isSelected());
                opcao.fire();
                var novaSessao = new PreferenciaFechoView(no);
                assertTrue(novaSessao.ativa());
                novaSessao.ligar(movimentos, "movements", true);
                assertTrue(atalho.isVisible() && atalho.isManaged());
                novaSessao.ligar(movimentos, "movements", false);
                assertFalse(atalho.isVisible());
                assertTrue(novaSessao.ativa());
                opcao.fire();
                assertEquals("false", no.get("fechoManual", null));
                novaSessao.ligar(movimentos, "movements", true);
                assertFalse(atalho.isManaged());
                return null;
            });
        } finally {
            no.removeNode();
        }
    }

    private void verificarRevisao() throws Exception {
        naInterface(() -> {
            var janela = new javafx.stage.Stage();
            var vista = new BorderPane();
            janela.setScene(new Scene(vista, 320, 200));
            janela.show();
            try {
                var marca = new CheckBox();
                marca.setSelected(true);
                var frequencia = new ComboBox<String>();
                frequencia.getItems().addAll("Não se repete", "Mensal");
                frequencia.setValue("Não se repete");
                var fim = new DatePicker();
                fim.setId("fim");
                ValidacaoCampos.configurarData(new VBox(fim), "fim", null);
                var dia = java.time.LocalDate.of(2026, 1, 31);
                var dados = new MovimentosController.Revisao("Casa", TipoRubrica.GASTO, "Lazer",
                        "Cinema", "10 €", dia, null, false, true);
                for (boolean confirmar : new boolean[]{false, true}) {
                    var interacao = new FutureTask<Void>(() -> {
                        var painel = javafx.stage.Window.getWindows().stream()
                                .map(w -> w.getScene().getRoot()).filter(DialogPane.class::isInstance)
                                .map(DialogPane.class::cast).findFirst().orElseThrow();
                        try {
                            var corpo = painel.getContent();
                            ((CheckBox) corpo.lookup(".check-box")).fire();
                            @SuppressWarnings("unchecked")
                            var repetir = (ComboBox<String>) corpo.lookup(".combo-box");
                            repetir.setValue("Mensal");
                            var limite = (DatePicker) corpo.lookup(".date-picker");
                            var ok = (Button) painel.lookupButton(ButtonType.OK);
                            for (String data : new String[]{"30/01/2026", "31/02/2026"}) {
                                limite.getEditor().setText(data);
                                ok.fire();
                                assertTrue(painel.getScene().getWindow().isShowing());
                            }
                            limite.getEditor().setText("28/02/2026");
                            if (confirmar) ok.fire();
                        } finally {
                            if (painel.getScene() != null && painel.getScene().getWindow().isShowing()) {
                                ((Button) painel.lookupButton(ButtonType.CANCEL)).fire();
                            }
                        }
                        return null;
                    });
                    Platform.runLater(interacao);
                    boolean aceite = MovimentosController.reverMovimento(vista, dados, marca, frequencia, fim);
                    interacao.get(1, TimeUnit.SECONDS);
                    assertEquals(confirmar, aceite);
                    assertEquals(!confirmar, marca.isSelected());
                    assertEquals(confirmar ? "Mensal" : "Não se repete", frequencia.getValue());
                    assertEquals(confirmar ? dia.plusMonths(1) : null, fim.getValue());
                }
            } finally {
                janela.close();
            }
            return null;
        });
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
        var semPlanos = new OrcamentosController(new MovimentosController(conta));
        var vazio = carregar("orcamento", v -> semPlanos.ligarResumo(v, ecra -> {}));
        naInterface(() -> {
            assertTrue(((ComboBox<?>) vazio.lookup("#budget-year")).getItems().isEmpty());
            ((Button) vazio.lookup("#budget-new")).fire();
            var anos = (ComboBox<?>) vazio.lookup("#budget-new-year");
            int atual = java.time.Year.now().getValue();
            assertEquals(atual, anos.getValue());
            assertEquals(atual - 5, anos.getItems().get(0));
            assertEquals(atual + 5, anos.getItems().get(10));
            assertFalse(vazio.lookup("#budget-generate").isVisible());
            return null;
        });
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
            var meses = (GridPane) painel.lookup("#annual-month-projection");
            assertTrue(meses.isVisible());
            assertEquals(12, meses.getChildren().size());
            for (var mes : meses.getChildren()) {
                assertTrue(((Label) ((HBox) mes).getChildren().get(2)).getText().contains("10,00"));
            }
            tipo.getSelectionModel().selectLast();
            assertNull(rubrica.getValue());
            assertFalse(meses.isVisible());
            assertFalse(meses.isManaged());
            assertTrue(valor.getText().isEmpty());
            assertEquals(1, rubrica.getItems().size());
            assertEquals("Salário", ((Rubrica) rubrica.getItems().get(0)).getNome());
            return null;
        });
        var mov = new MovimentosController(conta);
        var propostas = new PropostasController(mov, new OrcamentosController(mov));
        var lista = carregar("propostas", v -> propostas.ligar(v, "propostas", e -> {}));
        assertTrue(naInterface(() -> lista.lookupAll(".button").stream()
                .anyMatch(n -> n instanceof Button b && b.getText().contains("Rever proposta"))));
        servico.confirmarOrcamento(plano.getId());
        new MovimentoService(auth).registarMovimento(casa, agua, new java.math.BigDecimal("13.20"),
                java.time.LocalDate.now(), "Fatura", "Loja", true);
        verificarAjudaEAvisos(conta);
        verificarMetas(conta);
        verificarExecucaoEHistorico(conta);
        verificarContaERegisto(conta);
        verificarClassificacaoWorten(conta, agua.getTipoRubrica());
        verificarConsultaDoPdf(conta);
        verificarTrocaDeAgregado(conta, agua);
    }

    private BorderPane carregar(String ficheiro, java.util.function.Consumer<BorderPane> ligar) throws Exception {
        var vista = naInterface(() -> {
            BorderPane painel = FXMLLoader.load(getClass().getResource(ficheiro + ".fxml"));
            new Scene(painel, 1150, 760);
            ligar.accept(painel);
            var scroll = new ScrollPane(painel.getCenter());
            scroll.setFitToWidth(true);
            painel.setCenter(scroll);
            painel.applyCss();
            painel.layout();
            return painel;
        });
        aguardar(() -> vista.lookup("#page-load-status") == null || vista.lookup("#page-retry") != null);
        return naInterface(() -> {
            assertNull(vista.lookup("#page-retry"), ficheiro);
            vista.applyCss();
            vista.layout();
            return vista;
        });
    }

    @Test
    void gruposDoHistorico() {
        var hoje = java.time.LocalDate.of(2026, 12, 18);
        assertEquals("Hoje", MovimentosController.grupoAviso(hoje, hoje));
        assertEquals("Esta semana", MovimentosController.grupoAviso(hoje.minusDays(4), hoje));
        assertEquals("Este mês", MovimentosController.grupoAviso(hoje.minusDays(5), hoje));
        assertEquals("Este ano", MovimentosController.grupoAviso(hoje.minusMonths(1), hoje));
        assertEquals("2025", MovimentosController.grupoAviso(hoje.minusYears(1), hoje));
    }

    private void verificarAjudaEAvisos(ContaController conta) throws Exception {
        try (var base = DatabaseConnection.getConnection(); var sql = base.createStatement()) {
            sql.execute("INSERT INTO categoria_ajuda VALUES (1, 'Conta', NULL, TRUE)");
            sql.execute("INSERT INTO pergunta_frequente VALUES (1, 1, 'Como mudar a palavra-passe?', 'Abre o perfil.', TRUE),"
                    + "(2, 1, 'Como alterar o endereço de correio eletrónico associado à minha conta pessoal?', 'Edita o perfil.', TRUE)");
        }
        var ajuda = carregar("ajuda", v -> new AjudaController().ligar(v, conta));
        aguardar(() -> !ajuda.lookup("#faq-find").isDisabled());
        naInterface(() -> {
            assertEquals(1, ajuda.lookupAll(".faq-group").size());
            assertEquals(2, ajuda.lookupAll(".titled-pane").size());
            var pergunta = (TitledPane) ajuda.lookup(".titled-pane");
            assertFalse(pergunta.isExpanded());
            pergunta.setExpanded(true);
            ajuda.resize(650, 400);
            ajuda.applyCss();
            ajuda.layout();
            assertTrue(pergunta.isExpanded());
            ((TextField) ajuda.lookup("#faq-search")).setText("perfil");
            ((Button) ajuda.lookup("#faq-clear-search")).fire();
            assertTrue(((TextField) ajuda.lookup("#faq-search")).getText().isEmpty());
            return null;
        });
        aguardar(() -> !ajuda.lookup("#faq-find").isDisabled());
        var dao = new com.gestaofinanceira.dao.AvisoDao();
        var id = conta.sessao().orElseThrow().getUtilizador().getId();
        int existentes = dao.listar(id, null).avisos().size();
        for (int i = 1; i <= 28; i++) dao.guardar(id, "Aviso " + i + " · Casa · Limite atingido");
        var movimentos = new MovimentosController(conta);
        var historico = carregar("notificacoes", movimentos::ligarNotificacoes);
        var lista = naInterface(() -> {
            assertEquals(25, historico.lookupAll(".notification-row").size());
            ((ScrollPane) historico.getCenter()).setVvalue(1);
            historico.layout();
            ((Button) historico.lookup("#more-notifications")).fire();
            var menu = new ContextMenu();
            var mais = new MenuItem("Ver mais");
            movimentos.mostrarRecentes(historico, menu, mais);
            assertSame(mais, menu.getItems().get(2));
            return (VBox) ((CustomMenuItem) menu.getItems().get(0)).getContent();
        });
        aguardar(() -> historico.lookup("#more-notifications") == null);
        aguardar(() -> lista.getChildren().size() == 3);
        naInterface(() -> {
            historico.layout();
            var scroll = (ScrollPane) historico.getCenter();
            assertTrue(scroll.getVvalue() > 0 && scroll.getVvalue() < 1, "Manter a leitura ao expandir");
            assertEquals(existentes + 28, historico.lookupAll(".notification-row").size());
            assertEquals(1, historico.lookupAll(".notification-period").size());
            for (int i = 0; i < 3; i++) {
                var linha = (VBox) lista.getChildren().get(i);
                assertEquals("Aviso " + (28 - i) + " · Casa", ((Label) linha.getChildren().get(1)).getText());
            }
            return null;
        });
    }

    private void verificarMetas(ContaController conta) throws Exception {
        var movimentos = new MovimentosController(conta);
        var orcamentos = new OrcamentosController(movimentos);
        var vista = carregar("objetivos", painel -> movimentos.ligarPoupanca(painel, orcamentos::linhasPessoais));
        naInterface(() -> {
            var nova = (javafx.scene.control.Button) vista.lookup("#goal-new");
            var formulario = vista.lookup("#create-goal");
            assertFalse(vista.lookup("#goal-history").isManaged());
            assertFalse(formulario.isManaged());
            assertTrue(nova.isVisible());
            nova.fire();
            assertTrue(formulario.isVisible());
            assertFalse(nova.isManaged());
            ((javafx.scene.control.Button) vista.lookup("#goal-cancel")).fire();
            assertFalse(formulario.isManaged());
            assertTrue(nova.isVisible());
            return null;
        });
    }

    private void verificarConsultaDoPdf(ContaController conta) throws Exception {
        var tentativas = new java.util.concurrent.atomic.AtomicInteger();
        var vista = carregar("registar-movimento", v -> {});
        var gastos = new RubricaDaoImpl().listarAtivas();
        var membro = conta.membroPersistido();
        var fornecedor = naInterface(() -> {
            @SuppressWarnings("unchecked")
            var lista = (ComboBox<Rubrica>) vista.lookup("#movement-rubric");
            MovimentosController.prepararRubricas(lista, "Selecionar rubrica");
            lista.getItems().setAll(gastos);
            var painel = new FornecedorView(vista, conta, membro, null, lista, nif -> {
                if ("518159302".equals(nif)) return RespostaNifTeste.variasAtividades(nif, "74100", "47730", "47121");
                if ("505304775".equals(nif)) return RespostaNifTeste.variasAtividades(nif, "74100", "47191", "47121");
                tentativas.incrementAndGet();
                throw new com.gestaofinanceira.service.validarnif.NifPt.LimiteMinuto();
            }, javafx.util.Duration.millis(100));
            painel.preencher(new FornecedorView.Dados("503630330", "", ""));
            painel.consultarFatura(true, null);
            return painel;
        });
        aguardar(() -> !vista.isDisabled());
        assertEquals(0, tentativas.get());
        naInterface(() -> {
            var caixa = (ComboBox<?>) vista.lookup("#movement-rubric");
            assertEquals("Outras compras", ((Rubrica) caixa.getValue()).getNome());
            fornecedor.preencher(new FornecedorView.Dados("518159302", "", ""));
            fornecedor.consultarFatura(true, null);
            return null;
        });
        aguardar(() -> !vista.isDisabled());
        naInterface(() -> {
            var caixa = (ComboBox<?>) vista.lookup("#movement-rubric");
            assertNull(caixa.getValue());
            assertEquals("74100", fornecedor.dados().cae());
            fornecedor.consultarFatura(true, "Serviços de design e fotografia");
            return null;
        });
        aguardar(() -> !vista.isDisabled());
        naInterface(() -> {
            var caixa = (ComboBox<?>) vista.lookup("#movement-rubric");
            assertEquals("Outros", caixa.getButtonCell().getText());
            assertEquals("Outras despesas", ((Rubrica) caixa.getValue()).getNome());
            fornecedor.preencher(new FornecedorView.Dados("505304775", "", ""));
            fornecedor.consultarFatura(true, null);
            return null;
        });
        aguardar(() -> !vista.isDisabled());
        naInterface(() -> {
            var caixa = (ComboBox<?>) vista.lookup("#movement-rubric");
            assertEquals("Compras", caixa.getButtonCell().getText());
            assertEquals("Outras compras", ((Rubrica) caixa.getValue()).getNome());
            assertEquals("74100", fornecedor.dados().cae());
            fornecedor.preencher(new FornecedorView.Dados("500221103", "", ""));
            fornecedor.consultarFatura(true, "Educação");
            return null;
        });
        aguardar(() -> tentativas.get() == 2 && !vista.isDisabled());
        naInterface(() -> {
            var caixa = (ComboBox<?>) vista.lookup("#movement-rubric");
            assertEquals("Educação", ((Rubrica) caixa.getValue()).getNome());
            return null;
        });
    }

    private void verificarClassificacaoWorten(ContaController conta, TipoRubrica gasto) throws Exception {
        try (var conn = DatabaseConnection.getConnection(); var sql = conn.createStatement()) {
            sql.executeUpdate("INSERT INTO fornecedor (nif, denominacao, cae) VALUES ('503630330','Worten','47191')");
            try (var ps = conn.prepareStatement("INSERT INTO rubrica (tipo_rubrica_id,nome,categoria,ativo) VALUES (?,'Outras despesas','Outros',TRUE),(?,'Educação','Educação',TRUE)")) {
                ps.setLong(1, gasto.getId());
                ps.setLong(2, gasto.getId());
                ps.executeUpdate();
            }
            for (String nome : java.util.List.of("Roupa e calçado", "Outras compras")) {
                try (var ps = conn.prepareStatement("INSERT INTO rubrica (tipo_rubrica_id,nome,categoria,ativo) VALUES (?,?,'Compras',TRUE)")) {
                    ps.setLong(1, gasto.getId());
                    ps.setString(2, nome);
                    ps.executeUpdate();
                }
            }
        }
        var movimentos = new MovimentosController(conta);
        var vista = carregar("registar-movimento", v -> {
            // Mesmas opções iniciais de AplicacaoPda.
            @SuppressWarnings("unchecked")
            var tipo = (ComboBox<String>) v.lookup("#movement-type");
            tipo.getItems().setAll(TipoRubrica.GASTO, TipoRubrica.RENDIMENTO);
            ValidacaoCampos.configurarData(v, "movement-date", null);
            movimentos.ligarFormulario(v, e -> {});
            var data = (DatePicker) v.lookup("#movement-date");
            assertNull(tipo.getValue());
            assertNull(data.getValue());
            assertNull(((ComboBox<?>) v.lookup("#movement-rubric")).getValue());
            assertTrue(v.lookup("#movement-rubric").isDisabled());
            ((Button) v.lookup("#movement-today")).fire();
            assertEquals(java.time.LocalDate.now(), data.getValue());
            tipo.setValue(TipoRubrica.GASTO);
        });
        var caixa = naInterface(() -> (ComboBox<?>) vista.lookup("#movement-rubric"));
        aguardar(() -> !vista.lookup("#movement-refresh").isDisabled() && !caixa.getItems().isEmpty());
        var campo = naInterface(() -> (TextField) vista.lookup("#supplier-nif"));
        naInterface(() -> {
            campo.setText("503630330");
            campo.fireEvent(new javafx.event.ActionEvent());
            return null;
        });
        aguardar(() -> !vista.isDisabled());
        naInterface(() -> {
            vista.applyCss();
            vista.layout();
            assertEquals("Compras", caixa.getButtonCell().getText());
            assertEquals("Outras compras", ((Rubrica) caixa.getValue()).getNome());
            return null;
        });
        try (var conn = DatabaseConnection.getConnection(); var sql = conn.createStatement()) {
            sql.executeUpdate("DELETE FROM cae_categoria WHERE cae='47191'");
            naInterface(() -> {
                campo.fireEvent(new javafx.event.ActionEvent());
                return null;
            });
            aguardar(() -> !vista.isDisabled());
            assertNull(naInterface(caixa::getValue));
            sql.executeUpdate("INSERT INTO cae_categoria (cae, categoria) VALUES ('47191','Compras')");
        }
        naInterface(() -> {
            campo.clear();
            assertNull(caixa.getValue());
            int indice = caixa.getItems().stream().map(r -> ((Rubrica) r).getNome()).toList().indexOf("Roupa e calçado");
            caixa.getSelectionModel().select(indice);
            campo.setText("503630330");
            campo.fireEvent(new javafx.event.ActionEvent());
            return null;
        });
        aguardar(() -> !vista.isDisabled());
        assertEquals("Roupa e calçado", naInterface(() -> ((Rubrica) caixa.getValue()).getNome()));
        assertEquals("Roupa e calçado", naInterface(() -> {
            vista.applyCss();
            vista.layout();
            return caixa.getButtonCell().getText();
        }));
    }

    private void verificarContaERegisto(ContaController conta) throws Exception {
        var movimentos = new MovimentosController(conta);
        var perfil = carregar("perfil", vista -> conta.ligarPerfil(vista, ecra -> {}));
        var formulario = carregar("registar-movimento", vista -> movimentos.ligarFormulario(vista, ecra -> {}));
        var avisos = carregar("notificacoes", movimentos::ligarNotificacoes);
        naInterface(() -> {
            assertNotNull(perfil.lookup("#logout"));
            assertNotNull(perfil.lookup("#go-definicoes"));
            assertNotNull(formulario.lookup("#movement-commercial-name"));
            assertNotNull(formulario.lookup("#supplier-nif"));
            assertNull(formulario.lookup("#supplier-cae"));
            assertNull(formulario.lookup("#movement-supplier"));
            assertFalse(((VBox) avisos.lookup("#notification-list")).getChildren().isEmpty());
            return null;
        });
    }

    private void verificarResumoAnalise() throws Exception {
        naInterface(() -> {
            var linhasGrupo = new VBox();
            var acoesGrupo = new FlowPane();
            for (int i = 0; i < 3; i++) linhasGrupo.getChildren().add(new Label("Rubrica " + i));
            AgregadosController.limitarRubricas(linhasGrupo, acoesGrupo);
            assertTrue(acoesGrupo.getChildren().isEmpty());
            for (int i = 3; i < 20; i++) linhasGrupo.getChildren().add(new Label("Rubrica " + i));
            AgregadosController.limitarRubricas(linhasGrupo, acoesGrupo);
            var mais = (Button) acoesGrupo.lookup("#group-budget-more");
            assertEquals(3, linhasGrupo.getChildren().stream().filter(n -> n.isManaged()).count());
            assertTrue(mais.getText().contains("17"));
            mais.fire();
            assertTrue(linhasGrupo.getChildren().stream().allMatch(n -> n.isManaged() && n.isVisible()));
            mais.fire();
            assertEquals(3, linhasGrupo.getChildren().stream().filter(n -> n.isManaged()).count());
            BorderPane vista = FXMLLoader.load(getClass().getResource("analise.fxml"));
            new Scene(vista, 1360, 765);
            var categorias = (VBox) vista.lookup("#category-execution");
            var painel = (VBox) vista.lookup("#forecast-alerts");
            var botao = (Button) vista.lookup("#analysis-expand");
            categorias.getChildren().clear();
            painel.getChildren().clear();
            for (int i = 0; i < 12; i++) {
                var linha = new VBox(new Label("Rubrica " + i));
                linha.getStyleClass().add("budget-row");
                categorias.getChildren().add(linha);
                var aviso = new VBox(new Label("Aviso " + i));
                aviso.getStyleClass().add("alert-entry");
                painel.getChildren().add(aviso);
            }
            var atualizar = FiltroExecucaoView.prepararResumo(categorias, painel, botao);
            vista.applyCss();
            vista.layout();
            var grafico = vista.lookup("#monthly-expenses-chart");
            double topo = grafico.localToScene(0, 0).getY();
            assertEquals(categorias.getBoundsInParent().getMaxY(), painel.getBoundsInParent().getMaxY(), 1);
            assertEquals(6, botao.getLayoutY() - painel.getBoundsInParent().getMaxY(), 1);
            assertEquals(3, categorias.getChildren().stream().filter(n -> n.isManaged()).count());
            assertEquals(1, painel.getChildren().stream().filter(n -> n.isManaged()).count());
            botao.fire();
            vista.layout();
            assertTrue(grafico.localToScene(0, 0).getY() > topo);
            assertTrue(categorias.getChildren().stream().allMatch(n -> n.isVisible()));
            assertTrue(painel.getChildren().stream().allMatch(n -> n.isVisible()));
            botao.fire();
            vista.layout();
            assertEquals(topo, grafico.localToScene(0, 0).getY(), 1);
            categorias.getChildren().get(0).getStyleClass().add("filtered-out");
            atualizar.run();
            assertFalse(categorias.getChildren().get(0).isVisible());
            assertTrue(categorias.getChildren().get(3).isVisible());
            categorias.getChildren().clear();
            painel.getChildren().clear();
            FiltroExecucaoView.prepararResumo(categorias, painel, botao);
            assertFalse(botao.isManaged());
            return null;
        });
    }

    private void verificarExecucaoEHistorico(ContaController conta) throws Exception {
        var movimentos = new MovimentosController(conta);
        var orcamentos = new OrcamentosController(movimentos);
        var inicio = carregar("preview", vista -> movimentos.ligarPainel(vista, ecra -> {}, orcamentos::linhasPessoais));
        naInterface(() -> {
            var periodo = (ComboBox<?>) inicio.lookup("#dashboard-period");
            var sinal = (Label) inicio.lookup("#traffic-light-value");
            assertEquals(0, periodo.getSelectionModel().getSelectedIndex());
            assertEquals("11%", sinal.getText());
            assertTrue(sinal.getParent().getStyleClass().contains("positive"));
            var grafico = (javafx.scene.chart.BarChart<?, ?>) inicio.lookup("#dashboard-plot .bar-chart");
            assertNull(grafico.getYAxis().getLabel());
            assertNotNull(inicio.lookup("#dashboard-grid #traffic-light-value"));
            assertEquals(12, grafico.getData().get(0).getData().size());
            int mes = java.time.LocalDate.now().getMonthValue();
            assertEquals(-13.2, ((Number) grafico.getData().get(0).getData().get(mes - 1).getYValue()).doubleValue());
            var coluna = grafico.getData().get(0).getData().get(mes - 1).getNode();
            assertNotNull(coluna.getAccessibleHelp());
            var cor = (javafx.scene.paint.Color) ((Region) coluna).getBackground().getFills().get(0).getFill();
            assertTrue(cor.getRed() > cor.getGreen(), "O saldo negativo deve ser vermelho.");
            coluna.getOnMouseClicked().handle(null);
            assertEquals(mes, periodo.getSelectionModel().getSelectedIndex());
            var semanal = (javafx.scene.chart.BarChart<?, ?>) inicio.lookup("#dashboard-plot .bar-chart");
            assertEquals(-13.2, semanal.getData().get(0).getData().stream()
                    .mapToDouble(d -> ((Number) d.getYValue()).doubleValue()).sum(), 0.001);
            assertEquals("132%", sinal.getText());
            assertFalse(sinal.getParent().getStyleClass().contains("positive"));
            assertTrue(sinal.getParent().getStyleClass().contains("negative"));
            periodo.getSelectionModel().select(mes == 1 ? 2 : 1);
            assertNull(inicio.lookup("#dashboard-plot .bar-chart"));
            ((Button) inicio.lookup("#dashboard-year")).fire();
            assertEquals(0, periodo.getSelectionModel().getSelectedIndex());
            assertEquals("11%", sinal.getText());
            assertFalse(sinal.getParent().getStyleClass().contains("negative"));
            return null;
        });
        var resumo = carregar("orcamento", v -> orcamentos.ligarResumo(v, ecra -> {}));
        naInterface(() -> {
            int atual = java.time.Year.now().getValue();
            assertEquals(java.util.List.of(atual), ((ComboBox<?>) resumo.lookup("#budget-year")).getItems());
            var novo = (Button) resumo.lookup("#budget-new");
            novo.fire();
            var anos = (ComboBox<?>) resumo.lookup("#budget-new-year");
            assertEquals(atual + 1, anos.getValue());
            assertEquals(10, anos.getItems().size());
            assertTrue(resumo.lookup("#budget-generate").isVisible());
            anos.getSelectionModel().selectLast();
            anos.fireEvent(new javafx.event.ActionEvent());
            assertFalse(resumo.lookup("#budget-generate").isVisible());
            novo.fire();
            assertTrue(((Label) resumo.lookup("#budget-expected-value")).getText().contains("120,00"));
            assertTrue(resumo.lookup("#budget-annual-balance").getStyleClass().contains("negative"));
            var prevista = (HBox) resumo.lookup("#budget-execution .budget-row");
            assertTrue(((Label) prevista.getChildren().get(2)).getText().contains("120,00"));
            return null;
        });
        var analise = carregar("analise", vista -> {
            vista.lookup("#show-export").setDisable(true);
            orcamentos.ligarAnalise(vista, ecra -> {});
        });
        naInterface(() -> {
            var exportar = (Button) analise.lookup("#show-export");
            var opcoes = analise.lookup("#analysis-export");
            assertFalse(opcoes.isManaged());
            exportar.fire();
            assertTrue(opcoes.isVisible());
            assertTrue(analise.lookup("#execution-year").isManaged());
            exportar.fire();
            assertFalse(opcoes.isManaged());
            var fluxos = (javafx.scene.chart.BarChart<?, ?>) analise.lookup("#analysis-flows .bar-chart");
            assertEquals(2, fluxos.getData().size());
            assertEquals(6, fluxos.getData().get(0).getData().size());
            var medida = (ComboBox<?>) analise.lookup("#analysis-measure");
            assertTrue(analise.lookup("#analysis-difference").getParent().getStyleClass().contains("negative"));
            var desvios = (VBox) analise.lookup("#analysis-deviations");
            var mes = (HBox) desvios.getChildren().get(0);
            assertTrue(((Label) mes.getChildren().get(2)).getText().contains("+3,20"));
            var ano = (HBox) desvios.getChildren().get(1);
            double acumulado = 13.20 - java.time.LocalDate.now().getMonthValue() * 10;
            String valor = String.format(java.util.Locale.forLanguageTag("pt-PT"), "%+.2f", acumulado);
            assertTrue(((Label) ano.getChildren().get(2)).getText().contains(valor));
            var grafico = (LineChart<?, ?>) analise.lookup("#monthly-expenses-chart");
            assertEquals(6, grafico.getData().get(0).getData().size());
            assertTrue(grafico.getAccessibleText().contains("13,20"));
            medida.getSelectionModel().selectLast();
            assertEquals("Saldo", grafico.getData().get(0).getName());
            var mesAtual = grafico.getData().get(0).getData().get(5);
            assertEquals(-13.2, ((Number) mesAtual.getYValue()).doubleValue(), 0.001);
            assertTrue(mesAtual.getNode().getAccessibleHelp().contains("13,20"));
            var modo = (ComboBox<?>) analise.lookup("#analysis-type");
            var meses = (ComboBox<?>) analise.lookup("#analysis-month");
            assertEquals(java.time.LocalDate.now().getMonthValue() - 1, meses.getSelectionModel().getSelectedIndex());
            ((ComboBox<?>) analise.lookup("#execution-state")).getSelectionModel().selectLast();
            modo.getSelectionModel().selectLast();
            assertFalse(meses.isManaged());
            assertEquals(12, grafico.getData().get(0).getData().size());
            assertEquals(1, ((VBox) analise.lookup("#analysis-deviations")).getChildren().size());
            assertEquals("Excesso", ((ComboBox<?>) analise.lookup("#execution-state")).getValue());
            assertTrue(((Label) analise.lookup("#page-subtitle")).getText().startsWith("Ano "));
            modo.getSelectionModel().selectFirst();
            meses.getSelectionModel().select(3);
            assertTrue(meses.isManaged());
            assertTrue(((Label) analise.lookup("#page-subtitle")).getText().startsWith("abril "));
            assertEquals(1, analise.lookupAll("#execution-state").size());
            assertTrue(((Label) analise.lookup("#execution-year")).getText().endsWith("-04"));
            meses.getSelectionModel().selectFirst();
            ((Button) analise.lookup("#go-fecho")).fire();
            assertEquals(6, grafico.getData().get(0).getData().size());
            return null;
        });
        var fechoAnalise = carregar("fecho", vista -> orcamentos.ligarFechos(vista, ecra -> {}));
        naInterface(() -> {
            assertEquals(java.time.YearMonth.now().withMonth(1), ((ComboBox<?>) fechoAnalise.lookup("#close-period")).getValue());
            return null;
        });
        var historico = carregar("movimentos", vista -> movimentos.ligarHistorico(vista, ecra -> {}));
        naInterface(() -> {
            var grafico = (javafx.scene.chart.BarChart<?, ?>) historico.lookup("#movement-plot .bar-chart");
            assertEquals(2, grafico.getData().size());
            assertEquals("Gastos", grafico.getData().get(1).getName());
            var gasto = grafico.getData().get(1).getData().get(0);
            assertEquals(13.20, ((Number) gasto.getYValue()).doubleValue(), 0.001);
            assertTrue(gasto.getNode().getAccessibleHelp().contains("13,20"));
            ((TextField) historico.lookup("#movement-search")).setText("inexistente");
            ((Button) historico.lookup("#movement-filter")).fire();
            return null;
        });
        aguardar(() -> !historico.lookup("#movement-plot").isManaged());
        naInterface(() -> {
            assertNull(historico.lookup("#movement-plot .bar-chart"));
            ((TextField) historico.lookup("#movement-search")).clear();
            ((Button) historico.lookup("#movement-filter")).fire();
            return null;
        });
        aguardar(() -> historico.lookup("#movement-plot .bar-chart") != null);
        naInterface(() -> {
            var linha = (Button) historico.lookup("#movement-rows .history-row");
            assertTrue(linha.getAccessibleHelp().contains("Loja"));
            linha.fire();
            return null;
        });
        var detalhe = carregar("movimento-detalhe", vista -> movimentos.ligarDetalhe(vista, ecra -> {}));
        naInterface(() -> {
            assertEquals("Autor · Teste Local", ((Label) detalhe.lookup("#movement-detail-author")).getText());
            assertTrue(((Label) detalhe.lookup("#movement-detail-commercial")).getText().contains("Loja"));
            return null;
        });
    }

    private void verificarTrocaDeAgregado(ContaController conta, Rubrica agua) throws Exception {
        var movimentos = new MovimentosController(conta);
        var grupos = new AgregadosController(conta, movimentos, new OrcamentosController(movimentos));
        var servico = conta.servicos().agregados();
        var primeiro = servico.criarAgregadoPersistido("Primeira casa").getAgregado();
        new MovimentoService(conta.autenticacao()).registarMovimento(primeiro, agua,
                new java.math.BigDecimal("27.50"), java.time.LocalDate.now(), "Água", null, true);
        var inicial = carregar("agregado", vista -> grupos.ligar(vista, "group", ecra -> {}));
        naInterface(() -> {
            assertEquals(primeiro.getId(), movimentos.partilhado().getAgregado().getId());
            assertTrue(((Label) inicial.lookup("#group-grid .metric-value")).getText().contains("-27,50"));
            return null;
        });
        var segundo = servico.criarAgregadoPersistido("Segunda casa").getAgregado();
        var destino = new CompletableFuture<String>();
        var painel = carregar("agregado", vista -> grupos.ligar(vista, "group", destino::complete));
        naInterface(() -> {
            var gruposAtivos = (ComboBox<?>) painel.lookup("#group-selector");
            assertEquals(2, gruposAtivos.getItems().size());
            assertEquals("Primeira casa", gruposAtivos.getValue().toString());
            gruposAtivos.getSelectionModel().select(1 - gruposAtivos.getSelectionModel().getSelectedIndex());
            assertEquals(segundo.getId(), movimentos.partilhado().getAgregado().getId());
            return null;
        });
        assertEquals("group", destino.get(5, TimeUnit.SECONDS));
        var outro = carregar("agregado", vista -> grupos.ligar(vista, "group", ecra -> {}));
        naInterface(() -> {
            assertEquals("Segunda casa", ((ComboBox<?>) outro.lookup("#group-selector")).getValue().toString());
            assertTrue(((Label) outro.lookup("#group-grid .metric-value")).getText().startsWith("0,00"));
            return null;
        });
    }

    private void verificarNovaTentativa() throws Exception {
        var primeira = new java.util.concurrent.atomic.AtomicBoolean(true);
        var painel = naInterface(() -> {
            var conteudo = new Label("Exemplo");
            var vista = new BorderPane(conteudo);
            new Scene(vista);
            ControlosView.carregarPagina(vista, () -> {
                if (primeira.getAndSet(false)) throw new IllegalStateException("Leitura interrompida.");
                return "Recuperado";
            }, conteudo::setText);
            assertFalse(conteudo.isVisible());
            var scroll = new ScrollPane(vista.getCenter());
            vista.setCenter(scroll);
            vista.applyCss();
            return vista;
        });
        aguardar(() -> painel.lookup("#page-retry") != null);
        naInterface(() -> { ((Button) painel.lookup("#page-retry")).fire(); return null; });
        aguardar(() -> painel.lookup("#page-load-status") == null);
        naInterface(() -> {
            var camada = (StackPane) ((ScrollPane) painel.getCenter()).getContent();
            assertEquals(1, camada.getChildren().size());
            var resultado = (Label) camada.getChildren().get(0);
            assertTrue(resultado.isVisible() && resultado.isManaged());
            assertEquals("Recuperado", resultado.getText());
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
                aguardar(() -> ((Label) vista.lookup("#" + id + "-status")).getText().startsWith("Ligação disponível ·"));
                assertFalse(naInterface(repetir::isVisible));
                assertEquals("teste@example.invalid", naInterface(() -> ((TextField) vista.lookup("#" + id + "-email")).getText()));
            }
            Platform.setImplicitExit(false);
            verificarPreferenciaFecho();
            verificarRevisao();
            verificarResumoAnalise();
            verificarRubricas();
            verificarNovaTentativa();
            naInterface(() -> {
                var nif = new TextField();
                var caixa = new VBox(nif);
                ValidacaoCampos.configurarNifPessoal(nif);
                nif.replaceText(0, 0, "5094420130");
                assertTrue(nif.getText().isEmpty());
                assertTrue(caixa.getChildren().get(1).isVisible());
                nif.replaceText(0, 0, "509442013");
                assertFalse(caixa.getChildren().get(1).isVisible());
                return null;
            });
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
