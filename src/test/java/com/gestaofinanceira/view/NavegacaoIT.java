package com.gestaofinanceira.view;

import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.controller.orcamento.OrcamentoService;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.dao.rubrica.TipoRubricaDaoImpl;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.service.GestaoContasService;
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

    private void entrar(ContaController conta, String email) throws Exception {
        var entrou = new CountDownLatch(1);
        naInterface(() -> {
            BorderPane login = FXMLLoader.load(getClass().getResource("entrar.fxml"));
            new Scene(login);
            conta.ligarEntrada(login, ecra -> entrou.countDown());
            ((TextField) login.lookup("#login-email")).setText(email);
            ((TextField) login.lookup("#login-password")).setText("SenhaFicticia123!");
            ((Button) login.lookup("#login-submit")).fire();
            return null;
        });
        assertTrue(entrou.await(10, TimeUnit.SECONDS));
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
        for (String email : new String[]{"", "teste@example.net"}) {
            var tentativa = carregar("entrar", v -> conta.ligarEntrada(v, e -> fail("Entrada inesperada")));
            aguardar(() -> ((Label) tentativa.lookup("#login-status")).getText().startsWith("Ligação disponível"));
            naInterface(() -> {
                ((TextField) tentativa.lookup("#login-email")).setText(email);
                if (!email.isBlank()) ((TextField) tentativa.lookup("#login-password")).setText("Inválida");
                ((Button) tentativa.lookup("#login-submit")).fire();
                return null;
            });
            aguardar(() -> !tentativa.isDisabled());
            assertTrue(naInterface(() -> tentativa.lookup("#login-status").getStyleClass().contains("feedback-error")));
        }
        entrar(conta, "teste@example.net");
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
        var movimentos = new MovimentosController(conta);
        var orcamentos = new OrcamentosController(movimentos);
        var painel = carregar("orcamento-detalhe", v -> orcamentos.ligarDetalhe(v, ecra -> {}));
        assertTrue(naInterface(() -> ((Label) painel.lookup("#page-subtitle")).getText().endsWith("Pessoal · Teste Local")));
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
        var admin = new ContaController();
        admin.ativarPersistencia();
        GestaoContasService.paraMySql(admin.autenticacao()).criarPrimeiroAdministradorPersistido(
                "Administrador", "admin@example.net", null, "SenhaFicticia123!");
        entrar(admin, "admin@example.net");
        var gestao = carregar("rubricas", new MovimentosController(admin)::ligarCatalogo);
        naInterface(() -> {
            ((TextField) gestao.lookup("#rubric-create .text-field")).setText("Internet");
            @SuppressWarnings("unchecked")
            var tipoRubrica = (ComboBox<String>) gestao.lookup("#rubric-type");
            tipoRubrica.setValue(TipoRubrica.GASTO);
            ((Button) gestao.lookup("#rubric-save")).fire();
            return null;
        });
        aguardar(() -> gestao.lookupAll("#rubric-list .label").stream()
                .anyMatch(n -> "Internet".equals(((Label) n).getText())));
        verificarCatalogoAoEntrar(movimentos, orcamentos, true);
        naInterface(() -> {
            var linha = gestao.lookupAll("#rubric-list .label").stream()
                    .filter(n -> "Internet".equals(((Label) n).getText())).findFirst().orElseThrow().getParent();
            ((Button) linha.lookup(".button")).fire();
            ((CheckBox) gestao.lookup("#rubric-create .check-box")).setSelected(false);
            ((Button) gestao.lookup("#rubric-save")).fire();
            return null;
        });
        aguardar(() -> gestao.lookupAll("#rubric-list .label").stream()
                .anyMatch(n -> "Inativa".equals(((Label) n).getText())));
        verificarCatalogoAoEntrar(movimentos, orcamentos, false);
        var propostas = new PropostasController(movimentos, orcamentos);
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
        ensaio(conta, agua);
    }

    private void verificarCatalogoAoEntrar(MovimentosController movimentos, OrcamentosController orcamentos,
                                           boolean ativa) throws Exception {
        var detalhe = carregar("orcamento-detalhe", v -> orcamentos.ligarDetalhe(v, e -> {}));
        var registo = carregar("registar-movimento", v -> {
            ValidacaoCampos.configurarData(v, "movement-date", null);
            movimentos.ligarFormulario(v, e -> {});
        });
        var catalogo = carregar("rubricas", movimentos::ligarCatalogo);
        naInterface(() -> {
            for (var vista : java.util.List.of(detalhe, registo, catalogo)) {
                assertFalse(vista.lookupAll(".button").stream().anyMatch(n -> n instanceof Button b
                        && ("Atualizar catálogo".equals(b.getText()) || "Atualizar rubricas".equals(b.getText()))));
            }
            @SuppressWarnings("unchecked")
            var tipo = (ComboBox<String>) registo.lookup("#movement-type");
            tipo.setValue(TipoRubrica.GASTO);
            var previstas = (ComboBox<?>) detalhe.lookup("#budget-line-rubric");
            assertEquals("Água", ((Rubrica) previstas.getValue()).getNome());
            assertEquals("120,00", ((TextField) detalhe.lookup("#budget-line-value")).getText());
            for (var lista : java.util.List.of(previstas, (ComboBox<?>) registo.lookup("#movement-rubric"))) {
                assertEquals(ativa, lista.getItems().stream().anyMatch(r -> "Internet".equals(((Rubrica) r).getNome())));
            }
            assertEquals(ativa, catalogo.lookupAll("#rubric-list .label").stream()
                    .anyMatch(n -> "Internet".equals(((Label) n).getText())));
            return null;
        });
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
        var janela = naInterface(() -> {
            var palco = new javafx.stage.Stage();
            palco.setScene(vista.getScene());
            palco.show();
            novaMeta(vista, "Viagem", "300", java.time.LocalDate.now().plusDays(2));
            return palco;
        });
        try {
            aguardar(() -> vista.lookup("#goal-cards .goal-entry") != null && vista.lookup("#page-load-status") == null);
            naInterface(() -> {
                acaoMeta(vista, "Editar").fire();
                novaMeta(vista, "Viagem revista", "450", java.time.LocalDate.now().minusDays(1));
                return null;
            });
            aguardar(() -> vista.lookup("#page-load-status") == null && vista.lookupAll("#goal-cards .label").stream()
                    .anyMatch(n -> "Viagem revista".equals(((Label)n).getText())));
            naInterface(() -> {
                assertTrue(vista.lookupAll("#goal-cards .label").stream()
                        .anyMatch(n -> ((Label)n).getText().contains("450,00")));
                assertTrue(vista.lookupAll("#goal-cards .label").stream()
                        .anyMatch(n -> ((Label)n).getText().contains("Prazo ultrapassado")));
                Platform.runLater(() -> {
                    var caixa = javafx.stage.Window.getWindows().stream().map(w -> w.getScene().getRoot())
                            .filter(DialogPane.class::isInstance).map(DialogPane.class::cast).findFirst().orElseThrow();
                    ((Button) caixa.lookupButton(ButtonType.OK)).fire();
                });
                acaoMeta(vista, "Desativar").fire();
                return null;
            });
            aguardar(() -> vista.lookup("#goal-inactive .goal-entry") != null);
        } finally {
            naInterface(() -> { janela.close(); return null; });
        }
    }

    private Button acaoMeta(BorderPane vista, String texto) {
        return vista.lookupAll("#goal-cards .button").stream().filter(n -> n instanceof Button b && texto.equals(b.getText()))
                .map(Button.class::cast).findFirst().orElseThrow();
    }

    private void novaMeta(BorderPane vista, String nome, String alvo, java.time.LocalDate prazo) {
        if (vista.lookup("#goal-new").isVisible()) ((Button) vista.lookup("#goal-new")).fire();
        ((TextField) vista.lookup("#goal-description")).setText(nome);
        ((TextField) vista.lookup("#goal-target")).setText(alvo);
        ((DatePicker) vista.lookup("#goal-deadline")).setValue(prazo);
        ((Button) vista.lookup("#goal-save")).fire();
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
        aguardar(() -> !caixa.getItems().isEmpty());
        var campo = naInterface(() -> (TextField) vista.lookup("#supplier-nif"));
        naInterface(() -> {
            var destino = (ComboBox<?>) vista.lookup("#movement-destination");
            assertTrue(destino.getParent().isVisible());
            assertNull(destino.getValue());
            ((Button) vista.lookup("#movement-save")).fire();
            assertTrue(((Label) vista.lookup("#movement-form-status")).getText().contains("agregado"));
            assertFalse(destino.getItems().isEmpty());
            destino.getSelectionModel().selectFirst();
            assertFalse(campo.isDisabled());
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
            assertTrue(((Label) formulario.lookup("#page-subtitle")).getText().startsWith("Pessoal"));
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
            // Uma mudança de período pode passar por um mês sem dados.
            var linhas = java.util.List.copyOf(categorias.getChildren());
            var avisos = java.util.List.copyOf(painel.getChildren());
            categorias.getChildren().clear();
            painel.getChildren().clear();
            FiltroExecucaoView.prepararResumo(categorias, painel, botao);
            assertFalse(botao.isManaged());
            categorias.getChildren().setAll(linhas);
            painel.getChildren().setAll(avisos);
            FiltroExecucaoView.prepararResumo(categorias, painel, botao);
            assertEquals("Recolher detalhes", botao.getText());
            assertTrue(linhas.stream().allMatch(n -> n.isManaged()));
            assertTrue(avisos.stream().allMatch(n -> n.isManaged()));
            botao.fire();
            atualizar = FiltroExecucaoView.prepararResumo(categorias, painel, botao);
            assertEquals(3, linhas.stream().filter(n -> n.isManaged()).count());
            assertEquals(1, avisos.stream().filter(n -> n.isManaged()).count());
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
            medida.getSelectionModel().select(1);
            assertEquals("Rendimentos", grafico.getData().get(0).getName());
            assertTrue(grafico.getStyleClass().contains("chart-income"));
            medida.getSelectionModel().selectFirst();
            assertTrue(grafico.getStyleClass().contains("chart-expense"));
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
            assertTrue(((Label) analise.lookup("#page-subtitle")).getText().contains(" · Pessoal · "));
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

    private static void responderDialogo(ButtonType resposta) {
        Platform.runLater(() -> {
            var caixa = javafx.stage.Window.getWindows().stream().map(w -> w.getScene().getRoot())
                    .filter(DialogPane.class::isInstance).map(DialogPane.class::cast).findFirst().orElseThrow();
            ((Button) caixa.lookupButton(resposta)).fire();
        });
    }

    private static void captura(javafx.scene.Node no, String nome) throws Exception {
        if (!Boolean.getBoolean("view.capturas")) return;
        no.getScene().getRoot().applyCss();
        no.getScene().getRoot().layout();
        var img = no.snapshot(null, null);
        int w = (int) img.getWidth(), h = (int) img.getHeight();
        var saida = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) saida.setRGB(x, y, img.getPixelReader().getArgb(x, y));
        javax.imageio.ImageIO.write(saida, "png", new java.io.File("target/" + nome + ".png"));
    }

    private void reverPdf(MovimentosController movimentos) throws Exception {
        var pasta = java.nio.file.Files.createTempDirectory("view-faturas");
        for (String nome : new String[]{"a.pdf","a.pdf","b.pdf"}) {
            var pdf = pasta.resolve(nome);
            try (var doc = new org.apache.pdfbox.pdmodel.PDDocument()) {
                var folha = new org.apache.pdfbox.pdmodel.PDPage();
                doc.addPage(folha);
                try (var c = new org.apache.pdfbox.pdmodel.PDPageContentStream(doc, folha)) {
                    c.beginText();
                    c.setFont(new org.apache.pdfbox.pdmodel.font.PDType1Font(
                            org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA), 12);
                    c.newLineAtOffset(50, 700);
                    c.showText("Fatura de teste " + nome + " 31/12/2026 Total 100,00 EUR");
                    c.endText();
                }
                doc.save(pdf.toFile());
            }
            var destino = new CompletableFuture<String>();
            var formulario = carregar("registar-movimento", v -> {
                ValidacaoCampos.configurarData(v, "movement-date", null);
                @SuppressWarnings("unchecked")
                var tipos = (ComboBox<String>) v.lookup("#movement-type");
                tipos.getItems().setAll(TipoRubrica.GASTO, TipoRubrica.RENDIMENTO);
                movimentos.ligarFormulario(v, destino::complete, documento -> {
                    documento.selecionar(pdf);
                    return pdf;
                });
            });
            aguardar(() -> !formulario.lookup("#movement-save").isDisabled());
            naInterface(() -> {
                assertTrue(((Label) formulario.lookup("#page-subtitle")).getText().contains("Família Silva"));
                var data = (DatePicker) formulario.lookup("#movement-date");
                var tipo = (ComboBox<?>) formulario.lookup("#movement-type");
                if (tipo.getValue() == null) {
                    assertNull(data.getValue());
                    tipo.getSelectionModel().selectFirst();
                    @SuppressWarnings("unchecked")
                    var agregado = (ComboBox<com.gestaofinanceira.model.membro.Membro>) formulario.lookup("#movement-destination");
                    assertNull(agregado.getValue());
                    agregado.setValue(agregado.getItems().stream().filter(m ->
                            movimentos.membro().getId().equals(m.getId())).findFirst().orElseThrow());
                    ((TextField) formulario.lookup("#movement-description")).setText("Compra revista");
                    var lista = (ComboBox<?>) formulario.lookup("#movement-rubric");
                    for (int i = 0; i < lista.getItems().size(); i++) {
                        if ("Supermercado".equals(((Rubrica) lista.getItems().get(i)).getNome())) lista.getSelectionModel().select(i);
                    }
                    ((CheckBox) formulario.lookup("#movement-necessary")).setSelected(true);
                } else {
                    assertEquals("01/01/2027", data.getEditor().getText());
                    assertEquals("Loja revista", ((TextField) formulario.lookup("#movement-commercial-name")).getText());
                    assertEquals("99,00", ((TextField) formulario.lookup("#movement-amount")).getText());
                }
                ((Button) formulario.lookup("#movement-pdf")).fire();
                return null;
            });
            assertEquals("ocr-preview", destino.get(10, TimeUnit.SECONDS));
            var previa = carregar("ocr-preview", v -> {
                ValidacaoCampos.configurarData(v, "ocr-date", null);
                movimentos.ligarLeitura(v, e -> {});
            });
            naInterface(() -> {
                assertEquals("Compra revista", ((TextField) previa.lookup("#ocr-description")).getText());
                ((DatePicker) previa.lookup("#ocr-date")).getEditor().setText("01/01/2027");
                ((TextField) previa.lookup("#ocr-amount")).setText("99,00");
                ((TextField) previa.lookup("#ocr-supplier")).setText("Loja revista");
                if ("b.pdf".equals(nome)) {
                    ((DatePicker) previa.lookup("#ocr-date")).getEditor().setText("31/12/2026");
                    ((TextField) previa.lookup("#ocr-amount")).setText("100,00");
                    ((TextField) previa.lookup("#ocr-supplier")).setText("Mercado");
                }
                captura(previa.lookup("#ocr-status").getParent(), "fatura");
                ((Button) previa.lookup("#ocr-apply")).fire();
                return null;
            });
        }
        var destino = new CompletableFuture<String>();
        var finalizado = carregar("registar-movimento", v -> {
            ValidacaoCampos.configurarData(v, "movement-date", null);
            @SuppressWarnings("unchecked")
            var tipos = (ComboBox<String>) v.lookup("#movement-type");
            tipos.getItems().setAll(TipoRubrica.GASTO, TipoRubrica.RENDIMENTO);
            movimentos.ligarFormulario(v, destino::complete);
        });
        aguardar(() -> !finalizado.lookup("#movement-save").isDisabled());
        var dono = naInterface(() -> {
            var palco = new javafx.stage.Stage();
            palco.setScene(finalizado.getScene());
            palco.show();
            return palco;
        });
        try {
            naInterface(() -> {
                assertTrue(((CheckBox) finalizado.lookup("#movement-necessary")).isSelected());
                var destinoEscolhido = (com.gestaofinanceira.model.membro.Membro)
                        ((ComboBox<?>) finalizado.lookup("#movement-destination")).getValue();
                assertEquals(movimentos.membro().getId(), destinoEscolhido.getId());
                assertEquals("Supermercado", ((Rubrica) ((ComboBox<?>) finalizado.lookup("#movement-rubric")).getValue()).getNome());
                assertEquals("31/12/2026", ((DatePicker) finalizado.lookup("#movement-date")).getEditor().getText());
                var rever = (Button) finalizado.lookup("#movement-save");
                responderDialogo(ButtonType.CANCEL);
                rever.fire();
                assertFalse(destino.isDone());
                responderDialogo(ButtonType.OK);
                rever.fire();
                return null;
            });
            assertEquals("movimento-detalhe", destino.get(10, TimeUnit.SECONDS));
        } finally {
            naInterface(() -> { dono.close(); return null; });
        }
        java.nio.file.Files.delete(pasta.resolve("a.pdf"));
        java.nio.file.Files.delete(pasta.resolve("b.pdf"));
        java.nio.file.Files.delete(pasta);
    }

    private void ensaio(ContaController conta, Rubrica base) throws Exception {
        var familia = conta.servicos().agregados().criarAgregadoPersistido("Família Silva");
        var casa = familia.getAgregado();
        var pessoal = conta.membroPersistido().getAgregado();
        var movimentos = new MovimentosController(conta);
        var servico = new MovimentoService(conta.autenticacao());
        var dez = java.time.YearMonth.of(2026, 12);
        var jan = dez.plusMonths(1);
        var compras = new RubricaDaoImpl().inserir(new Rubrica("Supermercado", base.getTipoRubrica()));
        var net = new RubricaDaoImpl().inserir(new Rubrica("Internet e telefone", base.getTipoRubrica()));
        var planos = new OrcamentoService(conta.autenticacao());
        movimentos.selecionarAgregado(familia.getMembroGestor());
        var editor = new OrcamentosController(movimentos);
        var manual = new CompletableFuture<String>();
        var iniciar = carregar("orcamento", v -> editor.ligarResumo(v, manual::complete));
        naInterface(() -> {
            ((Button) iniciar.lookup("#budget-new")).fire();
            var anos = (ComboBox<?>) iniciar.lookup("#budget-new-year");
            anos.getSelectionModel().select(anos.getItems().indexOf(2026));
            ((Button) iniciar.lookup("#budget-manual")).fire();
            return null;
        });
        assertEquals("orcamento-detalhe", manual.get(5, TimeUnit.SECONDS));
        var criado = new CompletableFuture<String>();
        var vazio = carregar("orcamento-detalhe", v -> editor.ligarDetalhe(v, criado::complete));
        naInterface(() -> {
            vazio.lookupAll(".button").stream().filter(n -> n instanceof Button b && b.getText().startsWith("Criar orçamento para 2026"))
                    .map(Button.class::cast).findFirst().orElseThrow().fire();
            return null;
        });
        assertEquals("orcamento-detalhe", criado.get(5, TimeUnit.SECONDS));
        var plano = planos.consultarParaGestao(casa.getId(), 2026).orElseThrow();
        planos.adicionarLinha(plano.getId(), net.getId(), new java.math.BigDecimal("240"));
        var supermercado = planos.adicionarLinha(plano.getId(), compras.getId(), new java.math.BigDecimal("120"));
        editor.selecionarAno(2026);
        var mudou = new CompletableFuture<String>();
        var painel = carregar("orcamento-detalhe", v -> editor.ligarDetalhe(v, mudou::complete));
        aguardar(() -> ((ComboBox<?>) painel.lookup("#budget-line-rubric")).getItems().size() >= 2);
        naInterface(() -> {
            var caixa = (ComboBox<?>) painel.lookup("#budget-line-rubric");
            caixa.getSelectionModel().select(1);
            assertEquals("Supermercado", ((Rubrica) caixa.getValue()).getNome());
            var valor = (TextField) painel.lookup("#annual-value-" + supermercado.getId());
            var guardar = (Button) painel.lookup("#budget-save-values");
            assertTrue(guardar.isDisabled());
            valor.setText("abc");
            assertTrue(guardar.isDisabled());
            assertTrue(valor.getStyleClass().contains("input-invalid"));
            valor.setText("240");
            ((Button) painel.lookup("#budget-sort-name")).fire();
            assertEquals("240", valor.getText());
            assertEquals("Supermercado", ((Rubrica) caixa.getValue()).getNome());
            assertFalse(guardar.isDisabled());
            guardar.fire();
            return null;
        });
        assertEquals("orcamento-detalhe", mudou.get(5, TimeUnit.SECONDS));
        var confirmado = new CompletableFuture<String>();
        var depois = carregar("orcamento-detalhe", v -> editor.ligarDetalhe(v, confirmado::complete));
        aguardar(() -> ((ComboBox<?>) depois.lookup("#budget-line-rubric")).getValue() != null);
        assertEquals("Supermercado", naInterface(() -> ((Rubrica) ((ComboBox<?>) depois.lookup("#budget-line-rubric")).getValue()).getNome()));
        assertEquals("240,00", naInterface(() -> ((TextField) depois.lookup("#annual-value-" + supermercado.getId())).getText()));
        assertTrue(naInterface(() -> ((Label) ((HBox) ((GridPane) depois.lookup("#annual-month-projection"))
                .getChildren().get(0)).getChildren().get(2)).getText().contains("20,00")));
        naInterface(() -> { captura(depois.lookup("#budget-table"), "orcamento"); return null; });
        var confirmacao = naInterface(() -> {
            var dono = new javafx.stage.Stage();
            dono.setScene(depois.getScene());
            dono.show();
            responderDialogo(ButtonType.OK);
            ((Button) depois.lookup("#budget-confirm")).fire();
            return dono;
        });
        try {
            assertEquals("orcamento-detalhe", confirmado.get(5, TimeUnit.SECONDS));
        } finally {
            naInterface(() -> { confirmacao.close(); return null; });
        }
        var consulta = carregar("orcamento-detalhe", v -> editor.ligarDetalhe(v, e -> {}));
        assertNull(naInterface(() -> consulta.lookup("#budget-save-values")));
        assertTrue(naInterface(() -> consulta.lookupAll("#budget-detail-summary .label").stream()
                .anyMatch(n -> ((Label)n).getText().contains("Confirmado (aberto)"))));
        reverPdf(movimentos);
        var gerado = new CompletableFuture<String>();
        var resumo = carregar("orcamento", v -> editor.ligarResumo(v, gerado::complete));
        var janela = naInterface(() -> {
            var palco = new javafx.stage.Stage();
            palco.setScene(resumo.getScene());
            palco.show();
            ((Button) resumo.lookup("#budget-new")).fire();
            var anos = (ComboBox<?>) resumo.lookup("#budget-new-year");
            anos.getSelectionModel().select(anos.getItems().indexOf(2027));
            ((Button) resumo.lookup("#budget-generate")).fire();
            return palco;
        });
        try {
            aguardar(() -> javafx.stage.Window.getWindows().stream().anyMatch(w -> w.getScene().getRoot() instanceof DialogPane));
            naInterface(() -> {
                var caixa = javafx.stage.Window.getWindows().stream().map(w -> w.getScene().getRoot())
                        .filter(DialogPane.class::isInstance).map(DialogPane.class::cast).findFirst().orElseThrow();
                assertTrue(caixa.getHeaderText().contains("2027"));
                ((Button) caixa.lookupButton(ButtonType.OK)).fire();
                return null;
            });
            assertEquals("orcamento-detalhe", gerado.get(10, TimeUnit.SECONDS));
        } finally {
            naInterface(() -> { janela.close(); return null; });
        }
        var seguinte = planos.consultarParaGestao(casa.getId(), 2027).orElseThrow();
        assertFalse(seguinte.isConfirmado());
        planos.confirmarOrcamento(seguinte.getId());
        movimentos.selecionarAgregado(null);
        var antes = movimentos.indicadores(jan, java.util.List.of()).gastos();
        var primeiro = conta.servicos().exportarMovimentos.exportar(casa.getId(),
                new com.gestaofinanceira.service.exportarmovimentos.FiltroMovimentos());
        assertEquals(1, primeiro.getQuantidade());
        var compra = primeiro.getMovimentos().get(0);
        assertEquals("b.pdf", conta.servicos().faturas.consultarReferenciaPdf(casa.getId(), compra.getId()).orElseThrow().nomeFicheiro());
        for (int i = 0; i < 4; i++) {
            if (i == 1) servico.registarMovimento(casa, net, new java.math.BigDecimal("20"), jan.atDay(1), "Internet", null, true);
            if (i == 2) servico.registarMovimento(pessoal, compras, new java.math.BigDecimal("7"), jan.atDay(1), "Pessoal", null, false);
            if (i == 3) {
                movimentos.selecionarAgregado(familia.getMembroGestor());
                var filtro = new com.gestaofinanceira.service.exportarmovimentos.FiltroMovimentos()
                        .periodo(dez.atDay(1), dez.atEndOfMonth());
                var csv = conta.servicos().exportarMovimentos.exportar(casa.getId(), filtro).getConteudo();
                assertTrue(csv.contains("Nome comercial") && csv.contains("Mercado"));
                var fechos = conta.servicos().fechos;
                var agora = java.time.LocalDateTime.of(2028, 1, 1, 12, 0);
                fechos.fecharMes(casa.getId(), jan, agora);
                assertThrows(IllegalArgumentException.class, () -> servico.alterarMovimento(compra, compras,
                        compra.getValor(), jan.atDay(1), "Compra", null, true));
                fechos.reabrirMes(casa.getId(), jan, agora.plusDays(1));
                fechos.fecharMes(casa.getId(), dez, agora.plusDays(2));
                assertThrows(IllegalArgumentException.class, () -> servico.alterarMovimento(compra, compras,
                        compra.getValor(), jan.atDay(1), "Compra", null, true));
                verificarBloqueio(movimentos);
                fechos.reabrirMes(casa.getId(), dez, agora.plusDays(3));
                conta.autenticacao().terminarSessao();
                conta.autenticacao().iniciarSessaoPersistida("teste@example.net", "SenhaFicticia123!");
                servico.alterarMovimento(compra, compras, compra.getValor(), jan.atDay(1), "Compra", null, true);
            }
            movimentos.selecionarAgregado(familia.getMembroGestor());
            var d = movimentos.indicadores(dez, editor.linhasPessoais()).gastos();
            var j = movimentos.indicadores(jan, editor.linhasPessoais()).gastos();
            if (i >= 2) {
                var grupo = new AgregadosController(conta, movimentos, editor);
                var painelGrupo = carregar("agregado", v -> grupo.ligar(v, "group", e -> {}));
                var periodo = java.time.YearMonth.now();
                while (!periodo.equals(dez)) {
                    boolean avancar = periodo.isBefore(dez);
                    naInterface(() -> {
                        ((Button) painelGrupo.lookup(avancar ? "#group-next" : "#group-previous")).fire();
                        return null;
                    });
                    aguardar(() -> painelGrupo.lookup("#page-load-status") == null);
                    periodo = periodo.plusMonths(avancar ? 1 : -1);
                }
                String esperado = i == 3 ? "0,00" : "100,00";
                assertTrue(naInterface(() -> ((Label) painelGrupo.lookup("#group-expenses")).getText().startsWith(esperado)));
                naInterface(() -> { ((Button) painelGrupo.lookup("#group-next")).fire(); return null; });
                aguardar(() -> painelGrupo.lookup("#page-load-status") == null);
                String janeiro = i == 3 ? "120,00" : "20,00";
                assertTrue(naInterface(() -> ((Label) painelGrupo.lookup("#group-expenses")).getText().startsWith(janeiro)));
                naInterface(() -> { captura(painelGrupo.lookup("#group-grid"), "grupo"); return null; });
                var dezembro = conta.servicos().exportarMovimentos.exportar(casa.getId(),
                        new com.gestaofinanceira.service.exportarmovimentos.FiltroMovimentos().periodo(dez.atDay(1), dez.atEndOfMonth()));
                assertEquals(i == 3 ? 0 : 1, dezembro.getQuantidade());
                var historico = carregar("movimentos", v -> movimentos.ligarHistorico(v, e -> {}));
                assertEquals("2", naInterface(() -> ((Label) historico.lookup("#movement-count")).getText()));
                var analise = carregar("analise", v -> editor.ligarAnalise(v, e -> {}));
                naInterface(() -> {
                    var anos = (ComboBox<?>) analise.lookup("#analysis-year");
                    anos.getSelectionModel().select(anos.getItems().indexOf(2027));
                    ((ComboBox<?>) analise.lookup("#analysis-month")).getSelectionModel().selectFirst();
                    var alertas = analise.lookup("#forecast-alerts");
                    assertTrue(alertas.lookupAll(".label").stream().anyMatch(n -> ((Label)n).getText().contains("01/01/2027")));
                    var grid = (GridPane) analise.lookup("#analysis-grid");
                    captura(grid, "analise");
                    new LayoutResponsivo().atualizar(analise, "analysis", 800);
                    analise.resize(800, 620);
                    analise.applyCss();
                    analise.layout();
                    captura(analise.lookup("#forecast-alerts"), "estreito");
                    return null;
                });
            }
            movimentos.selecionarAgregado(null);
            var p = movimentos.indicadores(jan, editor.linhasPessoais()).gastos().subtract(antes);
            System.out.println("Ensaio " + i + " " + d + " / " + j + " / " + p);
            assertEquals(i == 3 ? 0 : 100, d.intValueExact());
            assertEquals(new int[]{0,20,20,120}[i], j.intValueExact());
            assertEquals(i < 2 ? 0 : 7, p.intValueExact());
        }
        movimentos.selecionarAgregado(familia.getMembroGestor());
        var fechos = conta.servicos().fechos;
        var agora = java.time.LocalDateTime.of(2028, 2, 1, 12, 0);
        for (int mes = 1; mes <= 12; mes++) fechos.fecharMes(casa.getId(), dez.withMonth(mes), agora);
        fechos.fecharAno(casa.getId(), 2026, agora.plusDays(1));
        editor.selecionarAno(2026);
        var fechado = carregar("orcamento-detalhe", v -> editor.ligarDetalhe(v, e -> {}));
        assertNull(naInterface(() -> fechado.lookup("#budget-confirm")));
        assertTrue(naInterface(() -> fechado.lookupAll("#budget-detail-summary .label").stream()
                .anyMatch(n -> ((Label)n).getText().contains("Fechado"))));
        verificarBloqueio(movimentos);
        var exportar = carregar("orcamento-exportar", editor::ligarExportacao);
        naInterface(() -> {
            assertTrue(((ComboBox<?>) exportar.lookup("#export-period")).getValue().toString().contains("2026"));
            assertTrue(exportar.lookupAll("#budget-export-state .label").stream()
                    .anyMatch(no -> "Fechado".equals(((Label) no).getText())));
            var mensal = (CheckBox) exportar.lookup("#budget-export-monthly");
            var previa = (Button) exportar.lookup("#budget-export-preview");
            previa.fire();
            var longo = ((TextArea) exportar.lookup("#budget-export-state .text-area")).getText();
            mensal.fire();
            previa.fire();
            var curto = ((TextArea) exportar.lookup("#budget-export-state .text-area")).getText();
            assertTrue(longo.length() > curto.length());
            assertTrue(curto.contains("Supermercado") && curto.contains("240,00"));
            return null;
        });
        var encerrado = planos.consultarParaGestao(casa.getId(), 2026).orElseThrow();
        var linhasPdf = new java.util.ArrayList<>(planos.consultarDetalhe(plano.getId()));
        for (int i = 0; i < 10; i++) {
            var r = new Rubrica("Rubrica de ensaio " + i, net.getTipoRubrica());
            linhasPdf.add(new com.gestaofinanceira.model.orcamento.LinhaOrcamento(null, encerrado, r, java.math.BigDecimal.TEN, null));
        }
        var pdf = new com.gestaofinanceira.service.exportarorcamento.ExportarOrcamentoService()
                .gerarPdf(encerrado, linhasPdf, true);
        try (var doc = org.apache.pdfbox.Loader.loadPDF(pdf)) {
            assertTrue(doc.getNumberOfPages() > 1);
            for (int i = 1; i <= doc.getNumberOfPages(); i++) {
                var extrator = new org.apache.pdfbox.text.PDFTextStripper();
                extrator.setStartPage(i);
                extrator.setEndPage(i);
                var pagina = extrator.getText(doc);
                assertTrue(pagina.toLowerCase(java.util.Locale.ROOT).contains("margem"));
                assertTrue(pagina.contains("2026") && pagina.contains("Fechado"));
                System.out.println("PDF · página " + i + " · " + pagina.lines().findFirst().orElse(""));
            }
            var texto = new org.apache.pdfbox.text.PDFTextStripper().getText(doc);
            assertTrue(texto.contains("Supermercado") && texto.contains("240,00"));
        }
        var lote = planos.criarOrcamento(casa.getId(), 2028);
        var um = planos.adicionarLinha(lote.getId(), net.getId(), java.math.BigDecimal.TEN);
        var dois = planos.adicionarLinha(lote.getId(), compras.getId(), java.math.BigDecimal.TEN);
        var tres = planos.adicionarLinha(lote.getId(), base.getId(), java.math.BigDecimal.TEN);
        editor.selecionarAno(2028);
        var salvo = new CompletableFuture<String>();
        var conjunto = carregar("orcamento-detalhe", v -> editor.ligarDetalhe(v, salvo::complete));
        aguardar(() -> ((ComboBox<?>) conjunto.lookup("#budget-line-rubric")).getValue() != null);
        naInterface(() -> {
            var meio = (TextField) conjunto.lookup("#annual-value-" + dois.getId());
            ((TextField) conjunto.lookup("#annual-value-" + um.getId())).setText("120");
            meio.setText("-1");
            ((TextField) conjunto.lookup("#annual-value-" + tres.getId())).setText("360");
            var guardar = (Button) conjunto.lookup("#budget-save-values");
            assertTrue(guardar.isDisabled());
            assertTrue(conjunto.lookup("#budget-confirm").isDisabled());
            assertTrue(meio.getStyleClass().contains("input-invalid"));
            meio.setText("240");
            guardar.fire();
            return null;
        });
        aguardar(() -> !conjunto.isDisabled());
        assertEquals("orcamento-detalhe", salvo.get(5, TimeUnit.SECONDS));
        assertEquals(java.util.List.of(120, 240, 360), planos.consultarDetalhe(lote.getId()).stream()
                .map(l -> l.getValorPrevisto().intValueExact()).sorted().toList());

        // A tabela está aberta quando outra operação retira a linha do meio.
        var destino = new CompletableFuture<String>();
        var antiga = carregar("orcamento-detalhe", v -> editor.ligarDetalhe(v, destino::complete));
        aguardar(() -> antiga.lookup("#annual-value-" + dois.getId()) != null);
        planos.removerLinha(lote.getId(), dois.getId());
        naInterface(() -> {
            ((Button) antiga.lookup("#budget-sort-name")).fire();
            ((TextField) antiga.lookup("#annual-value-" + dois.getId())).setText("241");
            ((TextField) antiga.lookup("#annual-value-" + um.getId())).setText("121");
            ((Button) antiga.lookup("#budget-save-values")).fire();
            return null;
        });
        aguardar(() -> !antiga.isDisabled());
        naInterface(() -> {
            var rejeitada = (TextField) antiga.lookup("#annual-value-" + dois.getId());
            assertTrue(rejeitada.getStyleClass().contains("input-invalid"));
            assertEquals("241", rejeitada.getText());
            assertEquals("121", ((TextField) antiga.lookup("#annual-value-" + um.getId())).getText());
            assertFalse(destino.isDone());
            return null;
        });
        assertEquals(java.util.List.of(120, 360), planos.consultarDetalhe(lote.getId()).stream()
                .map(l -> l.getValorPrevisto().intValueExact()).sorted().toList());
        verificarMembro(conta, casa.getId(), net);
    }

    private void verificarMembro(ContaController gestor, Long id, Rubrica rubrica) throws Exception {
        var outra = new ContaController();
        outra.ativarPersistencia();
        var email = "membro@example.invalid";
        outra.autenticacao().registarContaPersistida("Membro Teste", email, "SenhaFicticia123!");
        var canal = new com.gestaofinanceira.service.gerirconvites.EmailConvite((destino, modelo, campos) -> {},
                new com.gestaofinanceira.model.notificacao.TemplateNotificacao());
        var convite = com.gestaofinanceira.service.gerirconvites.GerirConvitesService
                .paraMySql(gestor.autenticacao(), canal).convidarAdultoPersistido(id, email);
        var entrou = new CompletableFuture<String>();
        var login = carregar("entrar", v -> outra.ligarEntrada(v, entrou::complete));
        naInterface(() -> {
            ((TextField) login.lookup("#login-email")).setText(email);
            ((TextField) login.lookup("#login-password")).setText("SenhaFicticia123!");
            ((Button) login.lookup("#login-submit")).fire();
            return null;
        });
        entrou.get(10, TimeUnit.SECONDS);
        com.gestaofinanceira.service.gerirconvites.GerirConvitesService.paraMySql(outra.autenticacao(), canal)
                .responderConvitePersistido(convite.conviteId(), true);
        var propostas = outra.servicos().propostas;
        propostas.responderProposta(propostas.listarPropostasPendentes().get(0), true);
        var detalhe = outra.servicos().agregados().consultarAgregadoPersistido(id);
        var membro = detalhe.getMembrosAtivos().stream().filter(m -> m.getUtilizador().getId()
                .equals(outra.membroPersistido().getUtilizador().getId())).findFirst().orElseThrow();
        var mov = new MovimentosController(outra);
        mov.selecionarAgregado(membro);
        assertFalse(mov.gestorAtual());
        verificarBloqueio(mov);
        var orc = new OrcamentosController(mov);
        orc.selecionarAno(2027);
        var painel = carregar("orcamento-detalhe", v -> orc.ligarDetalhe(v, e -> {}));
        assertNull(naInterface(() -> painel.lookup("#budget-confirm")));
        assertNull(naInterface(() -> painel.lookup("#budget-save-values")));
        var jan = java.time.YearMonth.of(2027, 1);
        var servico = new MovimentoService(gestor.autenticacao());
        var pessoal = new MovimentosController(gestor);
        var antes = pessoal.indicadores(jan, java.util.List.of()).gastos();
        naInterface(() -> {
            var janela = new javafx.stage.Stage();
            janela.setScene(painel.getScene());
            janela.show();
            try {
                responderDialogo(ButtonType.CANCEL);
                assertNull(DivisaoView.escolher(painel, detalhe.getMembrosAtivos(), true));
            } finally { janela.close(); }
            return null;
        });
        servico.registarDespesaDivididaPorIgual(detalhe.getAgregado(), rubrica, new java.math.BigDecimal("100"),
                jan.atDay(2), "Compra partilhada", null, true, null,
                detalhe.getMembrosAtivos().stream().map(m -> m.getUtilizador()).toList());
        assertEquals(220, mov.indicadores(jan, orc.linhasPessoais()).gastos().intValueExact());
        assertEquals(antes, pessoal.indicadores(jan, java.util.List.of()).gastos());
        mov.selecionarAgregado(null);
        assertEquals(0, mov.indicadores(jan, java.util.List.of()).gastos().signum());
        mov.selecionarAgregado(membro);
        var analise = carregar("analise", v -> orc.ligarAnalise(v, e -> {}));
        naInterface(() -> {
            var anos = (ComboBox<?>) analise.lookup("#analysis-year");
            anos.getSelectionModel().select(anos.getItems().indexOf(2027));
            ((ComboBox<?>) analise.lookup("#analysis-month")).getSelectionModel().selectFirst();
            ((Button) analise.lookup("#analysis-expand")).fire();
            var avisos = analise.lookup("#forecast-alerts");
            assertTrue(avisos.lookupAll(".label").stream().anyMatch(n -> ((Label)n).getText().contains("Excesso 100,00")));
            captura(avisos, "excesso");
            return null;
        });
        var inicio = java.time.LocalDate.of(2027, 12, 1);
        servico.registarSerie(detalhe.getAgregado(), rubrica, java.math.BigDecimal.TEN, "Série", null, true,
                gestor.servicos().periodicidadeDao.listarTodos().get(0).getId(), inicio, inicio.plusMonths(1),
                inicio.plusMonths(1), gestor.servicos().recorrencias);
        mov.selecionarAgregado(membro);
        for (int i = 0; i < 2; i++) assertEquals(10, mov.indicadores(java.time.YearMonth.from(inicio.plusMonths(i)),
                orc.linhasPessoais()).gastos().intValueExact());
        for (int i = 0; i < 50; i++) servico.registarMovimento(detalhe.getAgregado(), rubrica,
                java.math.BigDecimal.ONE, jan.atDay(3), "Histórico " + i, null, false);
        var historico = carregar("movimentos", v -> mov.ligarHistorico(v, e -> {}));
        naInterface(() -> {
            var paginas = (HBox) historico.lookup("#movement-pages");
            assertTrue(paginas.isVisible());
            assertEquals(50, historico.lookupAll("#movement-rows .history-row").size());
            ((Button) paginas.getChildren().get(2)).fire();
            assertEquals(5, historico.lookupAll("#movement-rows .history-row").size());
            ((Button) paginas.getChildren().get(0)).fire();
            assertEquals(50, historico.lookupAll("#movement-rows .history-row").size());
            return null;
        });
    }

    private void verificarBloqueio(MovimentosController movimentos) throws Exception {
        var formulario = carregar("registar-movimento", v -> {
            ValidacaoCampos.configurarData(v, "movement-date", null);
            movimentos.ligarFormulario(v, e -> {});
        });
        aguardar(() -> !formulario.lookup("#movement-save").isDisabled());
        naInterface(() -> {
            var campo = ((DatePicker) formulario.lookup("#movement-date")).getEditor();
            var bloqueio = formulario.lookup("#movement-locked");
            campo.setText("31/12/2026");
            assertTrue(bloqueio.isVisible());
            campo.setText("01/01/2027");
            assertFalse(bloqueio.isVisible());
            campo.setText("31/12/2026");
            @SuppressWarnings("unchecked")
            var tipo = (ComboBox<String>) formulario.lookup("#movement-type");
            tipo.setValue(TipoRubrica.GASTO);
            @SuppressWarnings("unchecked")
            var destinos = (ComboBox<com.gestaofinanceira.model.membro.Membro>) formulario.lookup("#movement-destination");
            destinos.setValue(destinos.getItems().stream().filter(m ->
                    !m.getId().equals(movimentos.membro().getId())).findFirst().orElseThrow());
            return null;
        });
        aguardar(() -> ((Label) formulario.lookup("#movement-form-status")).getText().isEmpty());
        naInterface(() -> {
            assertFalse(formulario.lookup("#movement-locked").isVisible());
            @SuppressWarnings("unchecked")
            var destinos = (ComboBox<com.gestaofinanceira.model.membro.Membro>) formulario.lookup("#movement-destination");
            destinos.setValue(destinos.getItems().stream().filter(m ->
                    m.getId().equals(movimentos.membro().getId())).findFirst().orElseThrow());
            return null;
        });
        aguardar(() -> formulario.lookup("#movement-locked").isVisible());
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
            var filtro = (ComboBox<?>) painel.lookup("#group-category");
            filtro.getSelectionModel().selectLast();
            assertTrue(painel.lookupAll("#group-budget .budget-row").isEmpty());
            filtro.getSelectionModel().select(1);
            assertFalse(painel.lookupAll("#group-budget .budget-row").isEmpty());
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

        // A segunda casa está ativa. A escolha de destino não deve apagar a fatura.
        var confirmado = new CompletableFuture<String>();
        var form = carregar("registar-movimento", v -> {
            ValidacaoCampos.configurarData(v, "movement-date", null);
            movimentos.ligarFormulario(v, confirmado::complete);
        });
        @SuppressWarnings("unchecked")
        var casa = naInterface(() -> (ComboBox<com.gestaofinanceira.model.membro.Membro>) form.lookup("#movement-destination"));
        @SuppressWarnings("unchecked")
        var rubrica = naInterface(() -> (ComboBox<Rubrica>) form.lookup("#movement-rubric"));
        var nif = naInterface(() -> (TextField) form.lookup("#supplier-nif"));
        var nome = naInterface(() -> (TextField) form.lookup("#movement-commercial-name"));
        naInterface(() -> {
            @SuppressWarnings("unchecked")
            var tipo = (ComboBox<String>) form.lookup("#movement-type");
            tipo.setValue(TipoRubrica.GASTO);
            assertNull(casa.getValue());
            assertFalse(nif.isDisabled());
            nif.setText("503630330");
            nif.fireEvent(new javafx.event.ActionEvent());
            return null;
        });
        aguardar(() -> !form.isDisabled());
        naInterface(() -> {
            var pessoal = casa.getItems().stream().filter(m -> conta.membroPersistido().getId().equals(m.getId()))
                    .findFirst().orElseThrow();
            var familia = casa.getItems().stream().filter(m -> primeiro.getId().equals(m.getAgregado().getId()))
                    .findFirst().orElseThrow();
            assertEquals("Outras compras", rubrica.getValue().getNome());
            casa.setValue(pessoal);
            assertEquals("503630330", nif.getText());
            assertEquals("Outras compras", rubrica.getValue().getNome());
            casa.setValue(familia);
            assertEquals("503630330", nif.getText());
            assertEquals("Worten", nome.getText());
            assertEquals("Outras compras", rubrica.getValue().getNome());
            nome.setText("Loja escolhida");
            rubrica.setValue(rubrica.getItems().stream().filter(r -> "Roupa e calçado".equals(r.getNome()))
                    .findFirst().orElseThrow());
            casa.setValue(pessoal);
            casa.setValue(familia);
            assertEquals("503630330", nif.getText());
            assertEquals("Loja escolhida", nome.getText());
            assertEquals("Roupa e calçado", rubrica.getValue().getNome());
            ((Button) form.lookup("#movement-today")).fire();
            ((TextField) form.lookup("#movement-description")).setText("Escolha de destino");
            ((TextField) form.lookup("#movement-amount")).setText("3,50");
            javafx.application.Platform.runLater(() -> javafx.stage.Window.getWindows().stream()
                    .map(w -> w.getScene().getRoot()).filter(DialogPane.class::isInstance)
                    .map(DialogPane.class::cast).findFirst().ifPresent(dialogo ->
                            ((Button) dialogo.lookupButton(ButtonType.OK)).fire()));
            ((Button) form.lookup("#movement-save")).fire();
            return null;
        });
        assertEquals("movimento-detalhe", confirmado.get(5, TimeUnit.SECONDS));
        assertEquals(primeiro.getId(), movimentos.membro().getAgregado().getId());
        var dao = conta.servicos().movimentoDao;
        var compra = dao.listarPorAgregado(primeiro.getId()).stream()
                .filter(m -> "Escolha de destino".equals(m.getDescricao())).findFirst().orElseThrow();
        assertEquals("503630330", compra.getFornecedor().getNif());
        assertEquals("Loja escolhida", compra.getNomeComercial());
        assertEquals("Roupa e calçado", compra.getRubrica().getNome());
        assertTrue(dao.listarPorAgregado(conta.membroPersistido().getAgregado().getId()).stream()
                .noneMatch(m -> "Escolha de destino".equals(m.getDescricao())));
        assertTrue(dao.listarPorAgregado(segundo.getId()).stream()
                .noneMatch(m -> "Escolha de destino".equals(m.getDescricao())));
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
        naInterface(() -> {
            AplicacaoPda.carregarFontes();
            return null;
        });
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
