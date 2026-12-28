package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.orcamento.OrcamentoService;
import com.gestaofinanceira.dao.AvisoDao;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.movimentos.MovimentoDaoImpl;
import com.gestaofinanceira.dao.orcamento.OrcamentoAnualDaoImpl;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.dao.rubrica.TipoRubricaDaoImpl;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;
import com.gestaofinanceira.model.notificacao.TipoNotificacao;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.service.AgregadoService;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.GestaoContasService;
import com.gestaofinanceira.service.MovimentoService;
import com.gestaofinanceira.service.gerirconvites.EmailConvite;
import com.gestaofinanceira.service.gerirconvites.GerirConvitesService;
import com.gestaofinanceira.service.lerpdf.FaturaPdfTeste;
import com.gestaofinanceira.service.lerpdf.LeituraFatura;
import com.gestaofinanceira.service.lerpdf.RegistoFaturaService.ReferenciaPdf;
import com.gestaofinanceira.service.validarnif.RespostaNifTeste;
import com.gestaofinanceira.view.MovimentosController.Rascunho;
import com.gestaofinanceira.view.MovimentosController.Revisao;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.prefs.Preferences;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart.Data;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NavegacaoIT {
    @org.junit.jupiter.api.io.TempDir
    Path pasta;

    private static <T> T naInterface(Callable<T> acao) throws Exception {
        FutureTask<T> tarefa = new FutureTask<>(acao);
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
        Preferences no = java.util.prefs.Preferences.userNodeForPackage(NavegacaoIT.class)
                .node("teste-" + java.util.UUID.randomUUID());
        try {
            naInterface(() -> {
                PreferenciaFechoView escolha = new PreferenciaFechoView(no);
                BorderPane definicoes = FXMLLoader.load(getClass().getResource("definicoes.fxml"));
                BorderPane movimentos = FXMLLoader.load(getClass().getResource("movimentos.fxml"));
                CheckBox opcao = (CheckBox) definicoes.lookup("#settings-close");
                Button atalho = (Button) movimentos.lookup("#go-fecho");
                escolha.ligar(movimentos, "movements", false);
                assertFalse(atalho.isVisible());
                assertNull(no.get("fechoManual", null));
                escolha.ligar(definicoes, "settings", true);
                assertFalse(opcao.isSelected());
                opcao.fire();
                PreferenciaFechoView novaSessao = new PreferenciaFechoView(no);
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
            Stage janela = new javafx.stage.Stage();
            BorderPane vista = new BorderPane();
            janela.setScene(new Scene(vista, 320, 200));
            janela.show();
            try {
                CheckBox marca = new CheckBox();
                marca.setSelected(true);
                ComboBox<String> frequencia = new ComboBox<String>();
                frequencia.getItems().addAll("Não se repete", "Mensal");
                frequencia.setValue("Não se repete");
                DatePicker fim = new DatePicker();
                fim.setId("fim");
                ValidacaoCampos.configurarData(new VBox(fim), "fim", null);
                LocalDate dia = java.time.LocalDate.of(2026, 1, 31);
                Revisao dados = new MovimentosController.Revisao("Casa", TipoRubrica.GASTO, "Lazer",
                        "Cinema", "10 €", dia, null, false, true, "", "", false, null);
                for (boolean confirmar : new boolean[]{false, true}) {
                    FutureTask<Void> interacao = new FutureTask<Void>(() -> {
                        DialogPane painel = javafx.stage.Window.getWindows().stream()
                                .map(w -> w.getScene().getRoot()).filter(DialogPane.class::isInstance)
                                .map(DialogPane.class::cast).findFirst().orElseThrow();
                        try {
                            Node corpo = painel.getContent();
                            ((CheckBox) corpo.lookup(".check-box")).fire();
                            @SuppressWarnings("unchecked")
                            var repetir = (ComboBox<String>) corpo.lookup(".combo-box");
                            repetir.setValue("Mensal");
                            DatePicker limite = (DatePicker) corpo.lookup(".date-picker");
                            Button ok = (Button) painel.lookupButton(ButtonType.OK);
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
        CountDownLatch entrou = new CountDownLatch(1);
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

    private void verificarCamposConta() throws Exception {
        ContaController conta = new ContaController();
        BorderPane login = carregar("entrar", v -> conta.ligarEntrada(v, e -> fail(e)));
        BorderPane registo = carregar("criar-conta", v -> conta.ligarRegisto(v, e -> fail(e)));
        BorderPane recuperar = carregar("recuperar-senha", v -> RecuperacaoView.ligar(v, e -> fail(e)));
        naInterface(() -> {
            ((Button) login.lookup("#login-submit")).fire();
            assertEquals(2, login.lookupAll(".input-invalid").size());
            assertSame(login.lookup("#login-email"), login.getScene().getFocusOwner());
            verificarVisibilidadeSenha((PasswordField) login.lookup("#login-password"));
            ((TextField) recuperar.lookup("#recovery-email")).setText("incompleto");
            ((Button) recuperar.lookup("#recovery-send")).fire();
            assertEquals(1, recuperar.lookupAll(".input-invalid").size());
            assertFalse(recuperar.isDisabled());

            TextField nome = (TextField) registo.lookup("#register-name");
            TextField email = (TextField) registo.lookup("#register-email");
            PasswordField senha = (PasswordField) registo.lookup("#register-password");
            PasswordField confirmar = (PasswordField) registo.lookup("#register-confirm");
            Button enviar = (Button) registo.lookup("#register-submit");
            enviar.fire();
            assertEquals(4, registo.lookupAll(".input-invalid").size());
            assertSame(nome, registo.getScene().getFocusOwner());
            nome.setText("Conta de teste");
            email.setText("conta@example.net");
            assertEquals("Pelo menos 8 caracteres", senha.getPromptText());
            assertEquals(senha.getPromptText(), senha.getAccessibleHelp());
            verificarVisibilidadeSenha(senha);
            verificarVisibilidadeSenha(confirmar);
            ((ToggleButton) registo.lookup("#register-password-toggle")).fire();
            senha.setText("a".repeat(7));
            assertEquals(senha.getPromptText(), senha.getAccessibleHelp());
            senha.setText("a".repeat(8));
            assertNull(senha.getAccessibleHelp());
            senha.setText("a".repeat(129));
            assertTrue(senha.getAccessibleHelp().contains("128"));
            senha.setText("a".repeat(128));
            assertNull(senha.getAccessibleHelp());
            premirEnter(senha);
            assertSame(confirmar, registo.getScene().getFocusOwner());
            senha.setText("PrimeiraSenha1!");
            confirmar.setText("SegundaSenha2!");
            enviar.fire();
            assertEquals(1, registo.lookupAll(".input-invalid").size());
            assertSame(confirmar, registo.getScene().getFocusOwner());
            assertEquals("PrimeiraSenha1!", senha.getText());
            assertEquals("SegundaSenha2!", confirmar.getText());
            senha.setText(confirmar.getText());
            assertTrue(registo.lookupAll(".input-invalid").isEmpty());
            assertTrue(registo.lookupAll(".input-error-message").stream().noneMatch(Node::isManaged));
            assertEquals("conta@example.net", email.getText());
            return null;
        });
    }

    private void premirEnter(Node controlo) {
        controlo.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED,
                "", "", javafx.scene.input.KeyCode.ENTER, false, false, false, false));
    }

    private void verificarVisibilidadeSenha(PasswordField senha) {
        ToggleButton olho = (ToggleButton) senha.getScene().lookup("#" + senha.getId() + "-toggle");
        assertTrue(olho.isFocusTraversable());
        assertEquals("Mostrar palavra-passe", olho.getAccessibleText());
        senha.setText("Exemplo123");
        assertFalse(textoDaSenhaVisivel(senha));
        olho.requestFocus();
        premirEnter(olho);
        assertEquals("Ocultar palavra-passe", olho.getAccessibleText());
        assertSame(senha, senha.getScene().getFocusOwner());
        assertTrue(textoDaSenhaVisivel(senha));
        olho.fire();
        assertFalse(textoDaSenhaVisivel(senha));
        assertEquals("Exemplo123", senha.getText());
        olho.fire();
        senha.clear();
        assertFalse(olho.isSelected());
        assertTrue(senha.getText().isEmpty());
    }

    private boolean textoDaSenhaVisivel(PasswordField senha) {
        return senha.lookupAll(".text").stream().anyMatch(n -> n instanceof javafx.scene.text.Text texto
                && texto.isVisible() && texto.getText().equals(senha.getText()));
    }

    private void verificarVoltarDistribuicao(PropostasController propostas, String origem, String rotulo) throws Exception {
        CompletableFuture<String> rota = new CompletableFuture<>();
        BorderPane vista = carregar("proposta-criar", v -> propostas.ligar(v, "proposta-criar", origem, rota::complete));
        naInterface(() -> {
            Button voltar = (Button) vista.lookup("#distribution-back");
            assertEquals(rotulo, voltar.getText());
            assertEquals(2, vista.lookupAll(".page-body .button").stream()
                    .filter(n -> n instanceof Button b && b.isManaged() && b.isVisible()).count());
            ((TextField) vista.lookup("#distribution-percent")).setText("10");
            ((CheckBox) vista.lookup("#distribution-categories .check-box")).fire();
            assertFalse(vista.lookup("#distribution-save").isDisabled());
            voltar.fire();
            return null;
        });
        assertEquals(origem, rota.get(5, TimeUnit.SECONDS));
    }

    private void verificarCamposProposta(ContaController conta) throws Exception {
        var grupo = conta.servicos().agregados().criarAgregadoPersistido("Proposta de teste");
        var servico = conta.servicos().orcamentos;
        int ano = LocalDate.now().getYear();
        Long casa = grupo.getAgregado().getId();
        Long plano = servico.criarOrcamento(casa, ano).getId();
        Long vazio = servico.criarOrcamento(casa, ano + 1).getId();
        RubricaDaoImpl dao = new RubricaDaoImpl();
        Rubrica agua = dao.procurarPorNome("Água").orElseThrow();
        Rubrica salario = dao.procurarPorNome("Salário").orElseThrow();
        for (int i = 1; i <= 9; i++) dao.inserir(new Rubrica("Opção " + i, agua.getTipoRubrica()));
        servico.adicionarLinha(plano, salario.getId(), new java.math.BigDecimal("319719.25"));
        servico.adicionarLinha(plano, agua.getId(), new java.math.BigDecimal("84225.68"));
        MovimentosController movimentos = new MovimentosController(conta);
        movimentos.selecionarAgregado(grupo.getMembroGestor());
        OrcamentosController editor = new OrcamentosController(movimentos);
        PropostasController propostas = new PropostasController(movimentos, editor);
        CompletableFuture<String> destino = new CompletableFuture<>();
        CompletableFuture<String> rota = new CompletableFuture<>();
        BorderPane lista = carregar("propostas", v -> propostas.ligar(v, "propostas", "budget", rota::complete));
        naInterface(() -> {
            ComboBox<?> anos = (ComboBox<?>) lista.lookup("#draft-year");
            assertEquals(2, anos.getItems().size());
            assertEquals(String.valueOf(ano), anos.getValue());
            assertEquals(1, lista.lookupAll("#draft-open").size());
            anos.getSelectionModel().select(anos.getItems().indexOf(String.valueOf(ano + 1)));
            ((Button) lista.lookup("#draft-open")).fire();
            return null;
        });
        assertEquals("orcamento-detalhe", rota.get(5, TimeUnit.SECONDS));
        assertEquals(ano + 1, editor.anoSelecionado());
        editor.selecionarAno(ano);
        verificarVoltarDistribuicao(propostas, "budget", "Voltar ao resumo");
        verificarVoltarDistribuicao(propostas, "orcamento-detalhe", "Voltar ao rascunho");
        assertEquals(2, servico.consultarDetalhe(plano).size());
        BorderPane vista = carregar("proposta-criar", v -> propostas.ligar(v, "proposta-criar", "orcamento-detalhe", destino::complete));
        naInterface(() -> {
            ComboBox<Integer> anos = editor.escolha(vista, "proposal-year");
            assertEquals(ano, anos.getValue());
            TextField total = (TextField) vista.lookup("#distribution-percent");
            Button adicionar = (Button) vista.lookup("#distribution-save");
            assertTrue(adicionar.isDisabled());
            List<CheckBox> opcoes = vista.lookupAll("#distribution-categories .check-box")
                    .stream().map(CheckBox.class::cast).toList();
            assertTrue(opcoes.stream().noneMatch(c -> c.getText().equals("Água") || c.getText().equals("Salário")));
            List<TextField> parcelas = vista.lookupAll("#distribution-categories .text-field")
                    .stream().map(TextField.class::cast).toList();
            TextField pesquisa = (TextField) vista.lookup("#distribution-search");
            pesquisa.setText("opcao 9");
            assertEquals(1, vista.lookupAll("#distribution-categories .check-box").size());
            CheckBox resultado = (CheckBox) vista.lookup("#distribution-categories .check-box");
            assertEquals("Opção 9", resultado.getText());
            resultado.fire();
            pesquisa.setText("nada");
            assertSame(resultado, vista.lookup("#distribution-categories .check-box"));
            resultado.fire();
            assertNull(vista.lookup("#distribution-categories .check-box"));
            pesquisa.clear();
            assertEquals(opcoes.size(), vista.lookupAll("#distribution-categories .check-box").size());
            CheckBox individual = (CheckBox) vista.lookup("#distribution-individual");
            assertFalse(individual.isSelected());
            total.setText("50");
            assertTrue(((Label) vista.lookup("#distribution-amount")).getText()
                    .contains(editor.moeda(new java.math.BigDecimal("159859.63"))));
            opcoes.get(0).fire();
            assertFalse(adicionar.isDisabled());
            opcoes.get(1).fire();
            assertTrue(temValor(vista, "distribution-new", editor.moeda(new java.math.BigDecimal("79929.82"))));
            assertTrue(temValor(vista, "distribution-new", editor.moeda(new java.math.BigDecimal("79929.81"))));
            individual.fire();
            assertTrue(adicionar.isDisabled());
            assertTrue(((Label) vista.lookup("#distribution-status")).getText().contains(opcoes.get(0).getText()));
            assertTrue(temValor(vista, "distribution-added", "—"));
            assertTrue(vista.lookupAll(".distribution-share").stream().allMatch(n -> !n.isManaged()));
            parcelas.get(0).setText("10");
            parcelas.get(1).setText("20");
            assertTrue(temValor(vista, "distribution-added", "+ " + editor.moeda(new java.math.BigDecimal("95915.78"))));
            total.setText("65");
            parcelas.get(0).setText("25,");
            parcelas.get(1).setText("101");
            assertEquals(2, vista.lookupAll(".input-invalid").size());
            assertTrue(adicionar.isDisabled());
            individual.fire();
            assertTrue(vista.lookupAll(".input-invalid").isEmpty());
            assertFalse(adicionar.isDisabled());
            individual.fire();
            assertEquals("25,", parcelas.get(0).getText());
            parcelas.get(0).setText("30");
            parcelas.get(1).setText("40");
            assertTrue(total.getStyleClass().contains("input-invalid"));
            parcelas.get(1).setText("35");
            assertTrue(vista.lookupAll(".input-invalid").isEmpty());
            assertEquals(2, vista.lookupAll("#distribution-new .data-row").size());
            individual.fire();
            opcoes.get(1).fire();
            total.setText("100");
            assertNotNull(vista.lookup("#distribution-balance.deficit"));
            total.setText("50");
            assertNotNull(vista.lookup("#distribution-balance.surplus"));
            assertTrue(temValor(vista, "distribution-added", "+ " + editor.moeda(new java.math.BigDecimal("159859.63"))));
            assertTrue(temValor(vista, "distribution-balance", editor.moeda(new java.math.BigDecimal("75633.94"))));
            ComboBox<?> periodo = (ComboBox<?>) vista.lookup("#distribution-period");
            periodo.getSelectionModel().select(1);
            assertFalse(temValor(vista, "distribution-new", editor.moeda(new java.math.BigDecimal("159859.63"))));
            assertTrue(temValor(vista, "distribution-balance", editor.moeda(new java.math.BigDecimal("75633.94"))));
            anos.setValue(ano + 1);
            assertNull(vista.lookup("#distribution-save"));
            anos.setValue(ano);
            assertEquals("50", ((TextField) vista.lookup("#distribution-percent")).getText());
            assertFalse(adicionar.isDisabled());
            return null;
        });
        assertEquals(2, servico.consultarDetalhe(plano).size());
        naInterface(() -> { ((Button) vista.lookup("#distribution-save")).fire(); return null; });
        assertEquals("orcamento-detalhe", destino.get(5, TimeUnit.SECONDS));
        var finais = servico.consultarDetalhe(plano);
        assertEquals(3, finais.size());
        assertEquals(new java.math.BigDecimal("244085.31"), servico.calcularResumo(finais).totalGastos());
        assertTrue(finais.stream().anyMatch(l -> new java.math.BigDecimal("50.00").equals(l.getPercentagemRendimento())));
        assertTrue(servico.consultarDetalhe(vazio).isEmpty());
    }

    private boolean temValor(BorderPane vista, String painel, String valor) {
        return vista.lookupAll("#" + painel + " .label").stream().anyMatch(n -> ((Label) n).getText().equals(valor));
    }

    private void verificarRubricas() throws Exception {
        ContaController conta = new ContaController();
        conta.ativarPersistencia();
        AuthService auth = conta.autenticacao();
        Agregado casa = auth.registarContaPersistida("Teste Local", "teste@example.net", "SenhaFicticia123!").getAgregado();
        TipoRubricaDaoImpl tipos = new TipoRubricaDaoImpl();
        RubricaDaoImpl dao = new RubricaDaoImpl();
        Rubrica agua = dao.inserir(new Rubrica("Água", tipos.procurarPorDesignacao(TipoRubrica.GASTO).orElseThrow()));
        dao.inserir(new Rubrica("Salário", tipos.procurarPorDesignacao(TipoRubrica.RENDIMENTO).orElseThrow()));
        entrar(conta, "teste@example.net");
        OrcamentosController semPlanos = new OrcamentosController(new MovimentosController(conta));
        BorderPane vazio = carregar("orcamento", v -> semPlanos.ligarResumo(v, ecra -> {}));
        naInterface(() -> {
            assertTrue(((ComboBox<?>) vazio.lookup("#budget-year")).getItems().isEmpty());
            ((Button) vazio.lookup("#budget-new")).fire();
            ComboBox<?> anos = (ComboBox<?>) vazio.lookup("#budget-new-year");
            int atual = java.time.Year.now().getValue();
            assertEquals(atual, anos.getValue());
            assertEquals(atual - 5, anos.getItems().get(0));
            assertEquals(atual + 5, anos.getItems().get(10));
            assertFalse(vazio.lookup("#budget-generate").isVisible());
            return null;
        });
        OrcamentoService servico = new OrcamentoService(auth);
        OrcamentoAnual plano = servico.criarOrcamento(casa.getId(), java.time.Year.now().getValue());
        servico.adicionarLinha(plano.getId(), agua.getId(), new java.math.BigDecimal("120.00"));
        MovimentosController movimentos = new MovimentosController(conta);
        OrcamentosController orcamentos = new OrcamentosController(movimentos);
        BorderPane painel = carregar("orcamento-detalhe", v -> orcamentos.ligarDetalhe(v, ecra -> {}));
        assertTrue(naInterface(() -> ((Label) painel.lookup("#page-subtitle")).getText().endsWith("Pessoal · Teste Local")));
        ComboBox<?> tipo = naInterface(() -> (ComboBox<?>) painel.lookup("#budget-line-type"));
        ComboBox<?> rubrica = naInterface(() -> (ComboBox<?>) painel.lookup("#budget-line-rubric"));
        naInterface(() -> { tipo.getSelectionModel().selectFirst(); return null; });
        aguardar(() -> rubrica.getItems().size() == 1);
        naInterface(() -> {
            TextField valor = (TextField) painel.lookup("#budget-line-value");
            rubrica.getSelectionModel().selectFirst();
            assertEquals("Água", ((Rubrica) rubrica.getValue()).getNome());
            assertEquals("120,00", valor.getText());
            assertNull(painel.lookup("#annual-month-projection"));
            HBox cabecalho = (HBox) painel.lookup("#budget-detail-table .budget-columns");
            assertEquals("Tipo", ((Label) cabecalho.getChildren().get(0)).getText());
            assertEquals("Categoria", ((Label) cabecalho.getChildren().get(1)).getText());
            HBox linha = (HBox) painel.lookup("#budget-detail-table .budget-row");
            assertEquals(4, linha.getChildren().size());
            assertEquals("Gasto", ((Label) linha.getChildren().get(0)).getText());
            assertEquals("Água", ((Label) linha.getChildren().get(1)).getText());
            assertTrue(((Button) linha.getChildren().get(2)).getText().contains("120,00"));
            assertTrue(((Label) linha.getChildren().get(3)).getText().contains("10,00"));
            tipo.getSelectionModel().selectLast();
            assertNull(rubrica.getValue());
            assertTrue(painel.lookup("#budget-detail-table").isVisible());
            assertTrue(valor.getText().isEmpty());
            assertEquals(1, rubrica.getItems().size());
            assertEquals("Salário", ((Rubrica) rubrica.getItems().get(0)).getNome());
            rubrica.getSelectionModel().selectFirst();
            valor.setText("1200,00");
            // Adicionar Salário e passar diretamente para o lápis de Água.
            ((Button) linha.getChildren().get(2)).fire();
            assertNotNull(painel.lookup("#budget-row-value"));
            ((TextField) painel.lookup("#budget-row-value")).fireEvent(new javafx.event.ActionEvent());
            verificarTrocaDeLinha(painel, valor);
            return null;
        });
        ContaController admin = new ContaController();
        admin.ativarPersistencia();
        GestaoContasService.paraMySql(admin.autenticacao()).criarPrimeiroAdministradorPersistido(
                "Administrador", "admin@example.net", null, "SenhaFicticia123!");
        entrar(admin, "admin@example.net");
        verificarDesativacaoDeContas(admin, conta);
        BorderPane gestao = carregar("rubricas", new MovimentosController(admin)::ligarCatalogo);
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
            Parent linha = gestao.lookupAll("#rubric-list .label").stream()
                    .filter(n -> "Internet".equals(((Label) n).getText())).findFirst().orElseThrow().getParent();
            ((Button) linha.lookup(".button")).fire();
            ((CheckBox) gestao.lookup("#rubric-create .check-box")).setSelected(false);
            ((Button) gestao.lookup("#rubric-save")).fire();
            return null;
        });
        aguardar(() -> gestao.lookupAll("#rubric-list .label").stream()
                .anyMatch(n -> "Inativa".equals(((Label) n).getText())));
        verificarCatalogoAoEntrar(movimentos, orcamentos, false);
        PropostasController propostas = new PropostasController(movimentos, orcamentos);
        BorderPane lista = carregar("propostas", v -> propostas.ligar(v, "propostas", "budget", e -> {}));
        assertTrue(naInterface(() -> lista.lookupAll(".button").stream()
                .anyMatch(n -> n instanceof Button b && b.getText().contains("Abrir rascunho"))));
        servico.confirmarOrcamento(plano.getId());
        new MovimentoService(auth).registarMovimento(casa, agua, new java.math.BigDecimal("13.20"),
                java.time.LocalDate.now(), "Fatura", "Loja", true);
        verificarAjudaEAvisos(conta);
        verificarMetas(conta);
        verificarExecucaoEHistorico(conta);
        verificarContaERegisto(conta);
        verificarClassificacaoWorten(conta, agua.getTipoRubrica());
        verificarTrocaDeAgregado(conta, agua);
        verificarFaturaDeDesign(conta, agua);
        verificarCamposProposta(conta);
        verificarFiltrosPessoais(conta, casa, agua);
    }

    private void verificarTrocaDeLinha(BorderPane vista, TextField formulario) {
        List<Button> botoes = vista.lookupAll(".budget-edit-value").stream().map(Button.class::cast).toList();
        assertEquals(2, botoes.size());
        Button agua = botoes.stream().filter(b -> b.getAccessibleText().contains("Água")).findFirst().orElseThrow();
        Button salario = botoes.stream().filter(b -> b.getAccessibleText().contains("Salário")).findFirst().orElseThrow();
        assertNotNull(agua.getGraphic());
        agua.fire();
        TextField campo = (TextField) vista.lookup("#budget-row-value");
        assertEquals("120,00", campo.getText());
        campo.setText("240,00");
        salario.fire();
        assertTrue(agua.getText().contains("240,00"));
        assertEquals("1200,00", formulario.getText());
        assertEquals(1, vista.lookupAll("#budget-row-value").size());
        campo = (TextField) vista.lookup("#budget-row-value");
        assertEquals("1200,00", campo.getText());
        campo.setText("1440,00");
        // Clicar fora também funciona quando o destino não recebe o foco.
        vista.lookup("#budget-detail-summary").fireEvent(new javafx.scene.input.MouseEvent(
                javafx.scene.input.MouseEvent.MOUSE_PRESSED, 0, 0, 0, 0, javafx.scene.input.MouseButton.PRIMARY,
                1, false, false, false, false, true, false, false, false, false, false, null));
        assertNull(vista.lookup("#budget-row-value"));
        assertEquals("1440,00", formulario.getText());
        assertTrue(salario.getText().contains("440,00"));
        assertTrue(vista.lookupAll("#budget-detail-summary .label").stream()
                .anyMatch(n -> ((Label) n).getText().replaceAll("[^0-9,]", "").equals("1200,00")));
    }

    private void verificarRascunhoLocal(String url) throws Exception {
        ContaController conta = new ContaController();
        conta.ativarPersistencia();
        String email = "rascunho@example.invalid";
        Agregado casa = conta.autenticacao().registarContaPersistida("Gestor Local", email, "SenhaFicticia123!").getAgregado();
        entrar(conta, email);
        TipoRubrica tipo = new TipoRubricaDaoImpl().procurarPorDesignacao(TipoRubrica.GASTO).orElseThrow();
        Rubrica categoria = new RubricaDaoImpl().inserir(new Rubrica("Energia do escritório", tipo));
        OrcamentoService servico = conta.servicos().orcamentos;
        Long plano = servico.criarOrcamento(casa.getId(), LocalDate.now().getYear()).getId();
        servico.adicionarLinha(plano, categoria.getId(), new java.math.BigDecimal("120.00"));
        long utilizador = conta.sessao().orElseThrow().getUtilizador().getId();
        AvisoDao avisos = new AvisoDao();
        int avisosIniciais = avisos.recentes(utilizador).size();
        OrcamentosController editor = new OrcamentosController(new MovimentosController(conta));
        BorderPane vista = carregar("orcamento-detalhe", v -> editor.ligarDetalhe(v, e -> fail(e)));
        TextField valor = naInterface(() -> (TextField) vista.lookup("#budget-line-value"));
        naInterface(() -> {
            assertNull(vista.lookup("#budget-distribute"), "O rascunho é pessoal.");
            assertEquals("120,00", valor.getText());
            valor.setText("144,00");
            ((Button) vista.lookup("#budget-line-apply")).fire();
            assertTrue(((Label) vista.lookup("#budget-line-status")).getText().contains("Valor aplicado"));
            assertTrue(((Label) vista.lookup("#budget-draft-status")).getText().contains("Alterações por guardar"));
            HBox linha = (HBox) vista.lookup("#budget-detail-table .budget-row");
            Button editar = (Button) linha.getChildren().get(2);
            assertTrue(editar.getText().contains("144,00"));
            assertTrue(((Label) linha.getChildren().get(3)).getText().contains("12,00"));
            editar.fire();
            TextField anual = (TextField) vista.lookup("#budget-row-value");
            anual.setText("63,");
            editor.antesDeSair(vista, () -> fail("Não pode sair com uma edição de linha inválida."));
            assertTrue(anual.getStyleClass().contains("input-invalid"));
            anual.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED,
                    "", "", javafx.scene.input.KeyCode.ESCAPE, false, false, false, false));
            assertNull(vista.lookup("#budget-row-value"));
            assertTrue(((Label) vista.lookup("#budget-draft-error")).getText().isBlank());
            assertNull(vista.lookup("#budget-detail-table .input-error-message"));
            assertTrue(editar.getText().contains("144,00"));
            editar.fire();
            anual = (TextField) vista.lookup("#budget-row-value");
            anual.setText("10000000000,00");
            anual.fireEvent(new javafx.event.ActionEvent());
            assertTrue(anual.getStyleClass().contains("input-invalid"));
            assertEquals("144,00", valor.getText());
            anual.setText("168,00");
            anual.fireEvent(new javafx.event.ActionEvent());
            assertEquals("168,00", valor.getText());
            assertTrue(editar.getText().contains("168,00"));
            assertTrue(((Label) linha.getChildren().get(3)).getText().contains("14,00"));
            assertNull(vista.lookup("#budget-detail-table .input-error-message"));
            valor.setText("63,");
            editor.antesDeSair(vista, () -> fail("Não pode sair com um valor incompleto."));
            assertFalse(((Label) vista.lookup("#budget-draft-error")).getText().isBlank());
            assertEquals("63,", valor.getText());
            assertTrue(valor.getStyleClass().contains("input-invalid"));
            valor.setText("168,00");
            assertFalse(valor.getStyleClass().contains("input-invalid"));
            assertTrue(((Label) vista.lookup("#budget-draft-error")).getText().isBlank());
            valor.clear();
            editor.antesDeSair(vista, () -> fail("Uma linha existente exige valor ou remoção explícita."));
            assertTrue(valor.getAccessibleHelp().contains("Retirar categoria"));
            ((Button) vista.lookup("#budget-line-remove")).fire();
            assertNull(vista.lookup("#budget-detail-table .budget-row"));
            assertTrue(valor.getText().isEmpty());
            valor.setText("150,00");
            valor.fireEvent(new javafx.event.ActionEvent());
            assertNotNull(vista.lookup("#budget-detail-table .budget-row"));
            return null;
        });
        assertEquals(new java.math.BigDecimal("120.00"), servico.consultarDetalhe(plano).get(0).getValorPrevisto());
        assertEquals(avisosIniciais, avisos.recentes(utilizador).size());

        // Sair sem carregar em Enter também deve recolher o último valor do campo.
        AtomicInteger saidas = new AtomicInteger();
        try {
            DatabaseConnection.configure("jdbc:h2:mem:ausente;IFEXISTS=TRUE", "sa", "");
            naInterface(() -> {
                ((Button) vista.lookup(".budget-edit-value")).fire();
                ((TextField) vista.lookup("#budget-row-value")).setText("156,25");
                editor.antesDeSair(vista, saidas::incrementAndGet);
                return null;
            });
            aguardar(() -> !vista.isDisabled() && !((Label) vista.lookup("#budget-draft-error")).getText().isBlank());
            assertEquals(0, saidas.get());
            assertEquals("156,25", naInterface(valor::getText));
        } finally {
            DatabaseConnection.configure(url, "sa", "");
        }
        assertEquals(new java.math.BigDecimal("120.00"), servico.consultarDetalhe(plano).get(0).getValorPrevisto());
        naInterface(() -> {
            editor.antesDeSair(vista, saidas::incrementAndGet);
            return null;
        });
        aguardar(() -> saidas.get() == 1);
        assertFalse(servico.consultarOrcamentos(casa.getId()).get(0).isConfirmado());
        assertEquals(new java.math.BigDecimal("156.25"), servico.consultarDetalhe(plano).get(0).getValorPrevisto());
        assertEquals(avisosIniciais + 1, avisos.recentes(utilizador).size());

        CompletableFuture<String> destino = new CompletableFuture<>();
        BorderPane reaberto = carregar("orcamento-detalhe", v -> editor.ligarDetalhe(v, destino::complete));
        naInterface(() -> {
            TextField ultimo = (TextField) reaberto.lookup("#budget-line-value");
            assertEquals("156,25", ultimo.getText());
            ((Button) reaberto.lookup(".budget-edit-value")).fire();
            ((TextField) reaberto.lookup("#budget-row-value")).setText("180,50");
            Platform.runLater(() -> javafx.stage.Window.getWindows().stream().map(w -> w.getScene().getRoot())
                    .filter(DialogPane.class::isInstance).map(DialogPane.class::cast).findFirst()
                    .ifPresent(dialogo -> ((Button) dialogo.lookupButton(ButtonType.OK)).fire()));
            ((Button) reaberto.lookup("#budget-confirm")).fire();
            return null;
        });
        assertEquals("orcamento-detalhe", destino.get(10, TimeUnit.SECONDS));
        assertTrue(servico.consultarOrcamentos(casa.getId()).get(0).isConfirmado());
        assertEquals(new java.math.BigDecimal("180.50"), servico.consultarDetalhe(plano).get(0).getValorPrevisto());
        assertEquals(avisosIniciais + 2, avisos.recentes(utilizador).size());
        assertTrue(avisos.recentes(utilizador).get(0).mensagem().contains("Orçamento confirmado"));
        BorderPane bloqueado = carregar("orcamento-detalhe", v -> editor.ligarDetalhe(v, e -> fail(e)));
        naInterface(() -> {
            assertNull(bloqueado.lookup(".budget-edit-value"));
            assertNull(bloqueado.lookup("#budget-line-value"));
            HBox linha = (HBox) bloqueado.lookup("#budget-detail-table .budget-row");
            assertTrue(((Label) linha.getChildren().get(2)).getText().contains("180,50"));
            return null;
        });
        verificarRecuperacaoDoRascunho(conta, casa, categoria);
        verificarAtalhoDistribuicao(conta, categoria);
    }

    private void verificarAtalhoDistribuicao(ContaController conta, Rubrica categoria) throws Exception {
        var grupo = conta.servicos().agregados().criarAgregadoPersistido("Teste de distribuição");
        Long casa = grupo.getAgregado().getId();
        int ano = LocalDate.now().getYear();
        OrcamentoService planos = conta.servicos().orcamentos;
        Long confirmado = planos.criarOrcamento(casa, ano).getId();
        planos.adicionarLinha(confirmado, categoria.getId(), new java.math.BigDecimal("120.00"));
        planos.confirmarOrcamento(confirmado);
        planos.criarOrcamento(casa, ano + 1);
        MovimentosController movimentos = new MovimentosController(conta);
        movimentos.selecionarAgregado(grupo.getMembroGestor());
        OrcamentosController editor = new OrcamentosController(movimentos);
        BorderPane bloqueado = carregar("orcamento-detalhe", v -> editor.ligarDetalhe(v, e -> fail(e)));
        assertNull(naInterface(() -> bloqueado.lookup("#budget-distribute")));

        CompletableFuture<String> rota = new CompletableFuture<>();
        BorderPane resumo = carregar("orcamento", v -> editor.ligarResumo(v, rota::complete));
        assertNull(naInterface(() -> resumo.lookup("#budget-distribute")));
        for (int destino : new int[]{ano + 1, ano, ano + 1}) {
            naInterface(() -> {
                editor.<Integer>escolha(resumo, "budget-year").setValue(destino);
                return null;
            });
            aguardar(() -> resumo.lookup("#page-load-status") == null);
            naInterface(() -> {
                assertEquals(destino, editor.anoSelecionado());
                assertEquals(destino == ano ? 0 : 1, resumo.lookupAll("#budget-distribute").size());
                return null;
            });
        }
        naInterface(() -> {
            assertEquals("Editar rascunho", ((Button) resumo.lookup("#go-orcamento-detalhe")).getText());
            assertEquals("Rascunhos e propostas", ((Button) resumo.lookup("#go-propostas")).getText());
            for (int largura : new int[]{790, 1000, 1200}) {
                new LayoutResponsivo().atualizar(resumo, "budget", largura);
                assertTrue(GridPane.getRowIndex(resumo.lookup("#annual-plan"))
                        <= GridPane.getRowIndex(resumo.lookup("#budget-execution")));
            }
            ((Button) resumo.lookup("#budget-distribute")).fire();
            return null;
        });
        assertEquals("proposta-criar", rota.get(5, TimeUnit.SECONDS));

        CompletableFuture<String> atalho = new CompletableFuture<>();
        BorderPane detalhe = carregar("orcamento-detalhe", v -> editor.ligarDetalhe(v, atalho::complete));
        naInterface(() -> {
            assertNull(detalhe.lookup("#go-propostas"));
            assertNotNull(detalhe.lookup("#budget-import"));
            Button botao = (Button) detalhe.lookup("#budget-distribute");
            assertTrue(botao.isVisible() && botao.isManaged());
            assertEquals(ano + 1, editor.anoSelecionado());
            botao.fire();
            return null;
        });
        assertEquals("proposta-criar", atalho.get(5, TimeUnit.SECONDS));
    }

    private void verificarRecuperacaoDoRascunho(ContaController conta, Agregado casa, Rubrica categoria) throws Exception {
        int ano = LocalDate.now().getYear() + 1;
        OrcamentoService servico = conta.servicos().orcamentos;
        Long id = servico.criarOrcamento(casa.getId(), ano).getId();
        var valor = new java.math.BigDecimal("321.50");
        servico.adicionarLinha(id, categoria.getId(), valor);
        // Simular um rascunho desativado antes da introdução da eliminação definitiva.
        var dao = new OrcamentoAnualDaoImpl();
        var legado = dao.procurarPorId(id).orElseThrow();
        legado.desativar();
        assertTrue(dao.atualizar(legado));
        MovimentosController movimentos = new MovimentosController(conta);
        OrcamentosController editor = new OrcamentosController(movimentos);
        CompletableFuture<String> rota = new CompletableFuture<>();
        BorderPane resumo = carregar("orcamento", v -> editor.ligarResumo(v, rota::complete));
        naInterface(() -> {
            ((Button) resumo.lookup("#budget-new")).fire();
            ComboBox<?> anos = (ComboBox<?>) resumo.lookup("#budget-new-year");
            assertEquals(ano, anos.getValue());
            Button gerar = (Button) resumo.lookup("#budget-generate");
            Button abrir = (Button) resumo.lookup("#budget-manual");
            assertFalse(gerar.isVisible() || gerar.isManaged());
            assertNull(gerar.getOnAction());
            assertEquals("Abrir rascunho de " + ano, abrir.getText());
            int selecionado = anos.getSelectionModel().getSelectedIndex();
            anos.getSelectionModel().selectLast();
            anos.fireEvent(new javafx.event.ActionEvent());
            assertEquals("Preparar manualmente", abrir.getText());
            anos.getSelectionModel().select(selecionado);
            anos.fireEvent(new javafx.event.ActionEvent());
            assertTrue(((Label) resumo.lookup("#budget-new-status")).getText().contains("desativado"));
            abrir.fire();
            return null;
        });
        assertEquals("orcamento-detalhe", rota.get(5, TimeUnit.SECONDS));
        CompletableFuture<String> reativado = new CompletableFuture<>();
        BorderPane detalhe = carregar("orcamento-detalhe", v -> editor.ligarDetalhe(v, reativado::complete));
        assertNotNull(naInterface(() -> detalhe.lookup("#budget-reactivate")));
        assertFalse(servico.consultarParaGestao(casa.getId(), ano).orElseThrow().isAtivo());

        PropostasController propostas = new PropostasController(movimentos, editor);
        CompletableFuture<String> atalho = new CompletableFuture<>();
        BorderPane lista = carregar("propostas", v -> propostas.ligar(v, "propostas", "budget", atalho::complete));
        naInterface(() -> {
            editor.selecionarAno(ano - 1);
            if (lista.lookup("#draft-year") instanceof ComboBox<?> anos) {
                int indice = anos.getItems().indexOf(ano + " · desativado");
                assertTrue(indice >= 0);
                anos.getSelectionModel().select(indice);
            } else {
                assertTrue(temValor(lista, "draft-open-row", ano + " · desativado"));
            }
            ((Button) lista.lookup("#draft-open")).fire();
            return null;
        });
        assertEquals("orcamento-detalhe", atalho.get(5, TimeUnit.SECONDS));
        BorderPane recuperacao = carregar("orcamento-detalhe", v -> editor.ligarDetalhe(v, reativado::complete));
        naInterface(() -> {
            Platform.runLater(() -> javafx.stage.Window.getWindows().stream().map(w -> w.getScene().getRoot())
                    .filter(DialogPane.class::isInstance).map(DialogPane.class::cast).findFirst()
                    .ifPresent(dialogo -> ((Button) dialogo.lookupButton(ButtonType.OK)).fire()));
            ((Button) recuperacao.lookup("#budget-reactivate")).fire();
            return null;
        });
        assertEquals("orcamento-detalhe", reativado.get(10, TimeUnit.SECONDS));
        assertEquals(id, servico.consultarParaGestao(casa.getId(), ano).orElseThrow().getId());
        assertEquals(valor, servico.consultarDetalhe(id).get(0).getValorPrevisto());
        CompletableFuture<String> regresso = new CompletableFuture<>();
        BorderPane aberto = carregar("orcamento-detalhe", v -> editor.ligarDetalhe(v, regresso::complete));
        assertNotNull(naInterface(() -> aberto.lookup("#budget-import")));
        naInterface(() -> {
            ((TextField) aberto.lookup("#budget-line-value")).setText("45,15");
            return null;
        });
        responderAoApagar(aberto, false);
        assertFalse(regresso.isDone());
        assertEquals(valor, servico.consultarDetalhe(id).get(0).getValorPrevisto());
        responderAoApagar(aberto, true);
        assertEquals("budget", regresso.get(10, TimeUnit.SECONDS));
        assertTrue(servico.consultarParaGestao(casa.getId(), ano).isEmpty());
        assertTrue(dao.procurarPorId(id).isEmpty());
        Long utilizador = conta.sessao().orElseThrow().getUtilizador().getId();
        assertTrue(new AvisoDao().recentes(utilizador).get(0).mensagem().contains("Rascunho apagado"));
        BorderPane livre = carregar("orcamento", v -> editor.ligarResumo(v, e -> fail(e)));
        naInterface(() -> {
            ((Button) livre.lookup("#budget-new")).fire();
            assertEquals(ano, ((ComboBox<?>) livre.lookup("#budget-new-year")).getValue());
            assertTrue(livre.lookup("#budget-generate").isVisible());
            assertEquals("Preparar manualmente", ((Button) livre.lookup("#budget-manual")).getText());
            return null;
        });
        assertNotEquals(id, servico.criarOrcamento(casa.getId(), ano).getId());
    }

    private void responderAoApagar(BorderPane vista, boolean aceitar) throws Exception {
        naInterface(() -> {
            FutureTask<Void> resposta = new FutureTask<>(() -> {
                DialogPane painel = javafx.stage.Window.getWindows().stream().map(w -> w.getScene().getRoot())
                        .filter(DialogPane.class::isInstance).map(DialogPane.class::cast).findFirst().orElseThrow();
                Button apagar = (Button) painel.lookupButton(ButtonType.OK);
                Button cancelar = (Button) painel.lookupButton(ButtonType.CANCEL);
                try {
                    assertEquals("Apagar rascunho", apagar.getText());
                    assertEquals("Apagar rascunho", painel.getHeaderText());
                    assertTrue(painel.getContentText().contains("irreversível"));
                    assertTrue(cancelar.isDefaultButton());
                    assertFalse(apagar.isDefaultButton());
                } finally {
                    (aceitar ? apagar : cancelar).fire();
                }
                return null;
            });
            Platform.runLater(resposta);
            ((Button) vista.lookup("#budget-delete")).fire();
            return resposta.get(5, TimeUnit.SECONDS);
        });
    }

    private void verificarDesativacaoDeContas(ContaController admin, ContaController adulto) throws Exception {
        var sessao = admin.sessao().orElseThrow();
        var servico = admin.servicos().contas();
        var tipo = adulto.sessao().orElseThrow().getUtilizador().getTipoUtilizador();
        String email = "inativa@example.net";
        var criada = servico.criarContaPersistida(sessao, "Inativa", email, null, "SenhaFicticia123!", tipo);
        servico.desativarContaPersistida(sessao, criada.getId());

        BorderPane vista = carregar("utilizadores-admin", new AdministracaoController(admin)::ligar);
        aguardar(() -> vista.lookupAll(".data-row").stream()
                .anyMatch(n -> String.valueOf(n.getUserData()).contains(email)));
        naInterface(() -> {
            Node inativa = vista.lookupAll(".data-row").stream()
                    .filter(n -> String.valueOf(n.getUserData()).contains(email)).findFirst().orElseThrow();
            assertTrue(inativa.lookupAll(".button").isEmpty());
            assertTrue(vista.lookupAll(".button").stream().anyMatch(n -> "Bloquear".equals(((Button) n).getText())));
            assertNotNull(vista.lookup(".data-row .danger-button"));
            for (boolean administrativa : new boolean[]{true, false}) {
                var aviso = ContaController.confirmarDesativacao(vista, "teste@example.net", administrativa);
                var painel = aviso.getDialogPane();
                assertTrue(((Button) painel.lookupButton(ButtonType.CANCEL)).isDefaultButton());
                assertFalse(((Button) painel.lookupButton(ButtonType.OK)).isDefaultButton());
                assertTrue(painel.getContent().lookupAll(".label").stream()
                        .anyMatch(n -> ((Label) n).getText().contains("criar outra conta com este e-mail")));
            }
            return null;
        });
    }

    private void verificarCatalogoAoEntrar(MovimentosController movimentos, OrcamentosController orcamentos,
                                           boolean ativa) throws Exception {
        BorderPane detalhe = carregar("orcamento-detalhe", v -> orcamentos.ligarDetalhe(v, e -> {}));
        BorderPane registo = carregar("registar-movimento", v -> {
            ValidacaoCampos.configurarData(v, "movement-date", null);
            movimentos.ligarFormulario(v, e -> {});
        });
        BorderPane catalogo = carregar("rubricas", movimentos::ligarCatalogo);
        naInterface(() -> {
            for (BorderPane vista : java.util.List.of(detalhe, registo, catalogo)) {
                assertFalse(vista.lookupAll(".button").stream().anyMatch(n -> n instanceof Button b
                        && ("Atualizar catálogo".equals(b.getText()) || "Atualizar rubricas".equals(b.getText()))));
            }
            @SuppressWarnings("unchecked")
            var tipo = (ComboBox<String>) registo.lookup("#movement-type");
            tipo.setValue(TipoRubrica.GASTO);
            assertTrue(registo.lookupAll(".label").stream()
                    .anyMatch(n -> n instanceof Label l && "Tipo (obrigatório)".equals(l.getText())));
            assertTrue(registo.lookupAll(".label").stream()
                    .anyMatch(n -> n instanceof Label l && "Categoria (obrigatória)".equals(l.getText())));
            assertEquals("Marcar este gasto como necessário", ((CheckBox) registo.lookup("#movement-necessary")).getText());
            ComboBox<?> previstas = (ComboBox<?>) detalhe.lookup("#budget-line-rubric");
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
        BorderPane vista = naInterface(() -> {
            BorderPane painel = FXMLLoader.load(getClass().getResource(ficheiro + ".fxml"));
            new Scene(painel, 1150, 760);
            ligar.accept(painel);
            ScrollPane scroll = new ScrollPane(painel.getCenter());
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
        LocalDate hoje = java.time.LocalDate.of(2026, 12, 18);
        assertEquals("Hoje", MovimentosController.grupoAviso(hoje, hoje));
        assertEquals("Esta semana", MovimentosController.grupoAviso(hoje.minusDays(4), hoje));
        assertEquals("Este mês", MovimentosController.grupoAviso(hoje.minusDays(5), hoje));
        assertEquals("Este ano", MovimentosController.grupoAviso(hoje.minusMonths(1), hoje));
        assertEquals("2025", MovimentosController.grupoAviso(hoje.minusYears(1), hoje));
    }

    private void verificarAjudaEAvisos(ContaController conta) throws Exception {
        try (Connection base = DatabaseConnection.getConnection(); Statement sql = base.createStatement()) {
            sql.execute("INSERT INTO categoria_ajuda VALUES (1, 'Conta', NULL, TRUE)");
            sql.execute("INSERT INTO pergunta_frequente VALUES (1, 1, 'Como mudar a palavra-passe?', 'Abre o perfil.', TRUE),"
                    + "(2, 1, 'Como alterar o endereço de correio eletrónico associado à minha conta pessoal?', 'Edita o perfil.', TRUE)");
        }
        BorderPane ajuda = carregar("ajuda", v -> new AjudaController().ligar(v, conta));
        aguardar(() -> !ajuda.lookup("#faq-find").isDisabled());
        naInterface(() -> {
            assertEquals(1, ajuda.lookupAll(".faq-group").size());
            assertEquals(2, ajuda.lookupAll(".titled-pane").size());
            TitledPane pergunta = (TitledPane) ajuda.lookup(".titled-pane");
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
        AvisoDao dao = new com.gestaofinanceira.dao.AvisoDao();
        Long id = conta.sessao().orElseThrow().getUtilizador().getId();
        int existentes = dao.listar(id, null).avisos().size();
        for (int i = 1; i <= 28; i++) dao.guardar(id, "Aviso " + i + " · Casa · Limite atingido");
        MovimentosController movimentos = new MovimentosController(conta);
        BorderPane historico = carregar("notificacoes", movimentos::ligarNotificacoes);
        VBox lista = naInterface(() -> {
            assertEquals(25, historico.lookupAll(".notification-row").size());
            ((ScrollPane) historico.getCenter()).setVvalue(1);
            historico.layout();
            ((Button) historico.lookup("#more-notifications")).fire();
            ContextMenu menu = new ContextMenu();
            MenuItem mais = new MenuItem("Ver mais");
            movimentos.mostrarRecentes(historico, menu, mais);
            assertSame(mais, menu.getItems().get(2));
            return (VBox) ((CustomMenuItem) menu.getItems().get(0)).getContent();
        });
        aguardar(() -> historico.lookup("#more-notifications") == null);
        aguardar(() -> lista.getChildren().size() == 3);
        naInterface(() -> {
            historico.layout();
            ScrollPane scroll = (ScrollPane) historico.getCenter();
            assertTrue(scroll.getVvalue() > 0 && scroll.getVvalue() < 1, "Manter a leitura ao expandir");
            assertEquals(existentes + 28, historico.lookupAll(".notification-row").size());
            assertEquals(1, historico.lookupAll(".notification-period").size());
            for (int i = 0; i < 3; i++) {
                VBox linha = (VBox) lista.getChildren().get(i);
                assertEquals("Aviso " + (28 - i) + " · Casa", ((Label) linha.getChildren().get(1)).getText());
            }
            return null;
        });
    }

    private void verificarMetas(ContaController conta) throws Exception {
        MovimentosController movimentos = new MovimentosController(conta);
        BorderPane vista = carregar("objetivos", v -> {
            ValidacaoCampos.configurarData(v, "goal-deadline", null);
            movimentos.ligarPoupanca(v);
        });
        naInterface(() -> {
            Button nova = (javafx.scene.control.Button) vista.lookup("#goal-new");
            Node formulario = vista.lookup("#create-goal");
            assertNull(vista.lookup("#savings-balance"));
            assertNull(vista.lookup("#savings-rate"));
            assertEquals("0", ((Label) vista.lookup("#savings-goals")).getText());
            assertFalse(vista.lookup("#goal-history").isManaged());
            assertFalse(formulario.isManaged());
            assertTrue(nova.isVisible());
            nova.fire();
            assertTrue(formulario.isVisible());
            assertFalse(nova.isManaged());
            ((Button) vista.lookup("#goal-save")).fire();
            assertEquals(3, formulario.lookupAll(".input-error-message").stream().filter(Node::isVisible).count());
            assertEquals("Orçamento de " + LocalDate.now().getYear(), ((Label) vista.lookup("#goal-status")).getText());
            ((TextField) vista.lookup("#goal-description")).setText("Viagem");
            DatePicker prazo = (DatePicker) vista.lookup("#goal-deadline");
            prazo.getEditor().setText("31/02/2028");
            assertTrue(prazo.getStyleClass().contains("input-invalid"));
            prazo.getEditor().setText("31/12/" + (LocalDate.now().getYear() + 1));
            assertEquals(1, formulario.lookupAll(".input-error-message").stream().filter(Node::isVisible).count());
            ((TextField) vista.lookup("#goal-target")).setText("250,50");
            assertTrue(formulario.lookupAll(".input-invalid").isEmpty());
            ((TextField) vista.lookup("#goal-target")).clear();
            ((Button) vista.lookup("#goal-save")).fire();
            ((Button) vista.lookup("#goal-cancel")).fire();
            nova.fire();
            assertTrue(formulario.lookupAll(".input-invalid").isEmpty());
            ((javafx.scene.control.Button) vista.lookup("#goal-cancel")).fire();
            assertFalse(formulario.isManaged());
            assertTrue(nova.isVisible());
            return null;
        });
    }

    private void verificarFaturaDeDesign(ContaController conta, Rubrica agua) throws Exception {
        String local = System.getenv("PDA_TESTE_PDF_DESIGN");
        Path fonte = local == null ? FaturaPdfTeste.criar(pasta, "Website 1,00 un   Shooting fotográfico")
                : Path.of(local);
        Path pdf = java.nio.file.Files.copy(fonte, pasta.resolve("fatura-revista.pdf"));
        LeituraFatura leitura = selecionarFatura(conta, pdf);
        assertEquals(LeituraFatura.ORIGEM_QR, leitura.getOrigem());
        assertNotNull(leitura.getNif());
        assertNotNull(leitura.getData());
        assertTrue(leitura.getTotal().signum() > 0);
        assertEquals("Serviços de design e fotografia", leitura.getIndicioRubrica());
        verificarConsultaDoPdf(conta, leitura);
        // O fornecedor já existe no H2, sem histórico nem mapeamento para o CAE.
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement sql = ligacao.prepareStatement(
                     "INSERT INTO fornecedor (nif, denominacao, cae) VALUES (?, 'Fornecedor de teste', '74100')")) {
            sql.setString(1, leitura.getNif());
            sql.executeUpdate();
        }
        // A nova fatura tem o mesmo NIF, mas a compra anterior tinha outro nome e categoria manual.
        Membro pessoal = conta.membroPersistido();
        var rascunho = new Rascunho(null, pessoal, TipoRubrica.GASTO, agua,
                "Compra", "10,00", "Nome antigo", "01/02/2025", true, null,
                MovimentosController.SEM_REPETICAO, "", new FornecedorView.Dados(leitura.getNif(), "Nome antigo", "47191"),
                leitura.getAnexo(), null, "Nota pessoal", false, false, null);
        BorderPane form = reverFatura(conta, rascunho, leitura, null, previa -> {
            assertNull(previa.lookup("#ocr-supplier"));
            assertTrue(((CheckBox) previa.lookup("#ocr-use-nif")).isSelected());
            ((Button) previa.lookup("#ocr-apply")).fire();
        }, e -> {});
        naInterface(() -> {
            ComboBox<?> caixa = (ComboBox<?>) form.lookup("#movement-rubric");
            ComboBox<?> destino = (ComboBox<?>) form.lookup("#movement-destination");
            assertEquals(pessoal.getId(), ((Membro) destino.getValue()).getId());
            assertEquals("", ((TextField) form.lookup("#movement-description")).getText());
            assertEquals("Outras despesas", ((Rubrica) caixa.getValue()).getNome());
            assertEquals("Outras despesas", caixa.getButtonCell().getText());
            assertTrue(form.lookupAll("#supplier-panel .label").stream()
                    .anyMatch(n -> ((Label) n).getText().contains("Serviços de design e fotografia")));
            assertTrue(destino.getItems().size() > 1);
            destino.getSelectionModel().selectFirst();
            destino.getSelectionModel().selectLast();
            assertEquals("Outras despesas", ((Rubrica) caixa.getValue()).getNome());
            assertEquals(leitura.getNif(), ((TextField) form.lookup("#supplier-nif")).getText());
            assertEquals("Fornecedor de teste", ((TextField) form.lookup("#movement-commercial-name")).getText());
            assertEquals(leitura.getTotal().toPlainString().replace('.', ','),
                    ((TextField) form.lookup("#movement-amount")).getText());
            DatePicker data = (DatePicker) form.lookup("#movement-date");
            assertEquals(leitura.getData(), data.getConverter().fromString(data.getEditor().getText()));
            Button escolher = (Button) form.lookup("#movement-pdf");
            Button retirar = (Button) form.lookup("#movement-pdf-remove");
            assertEquals("Substituir PDF", escolher.getText());
            assertTrue(retirar.isVisible());
            retirar.fire();
            assertEquals("Escolher PDF", escolher.getText());
            assertFalse(retirar.isVisible());
            assertEquals(leitura.getNif(), ((TextField) form.lookup("#supplier-nif")).getText());
            return null;
        });
        verificarDivisaoComFatura(conta, leitura);
        verificarTrocaDeLoja(conta, pdf, leitura, agua);
    }

    @SuppressWarnings("unchecked")
    private void verificarDivisaoComFatura(ContaController conta, LeituraFatura leitura) throws Exception {
        Membro familia = conta.servicos().agregados().destinosDeDespesa().stream()
                .filter(m -> !m.getId().equals(conta.membroPersistido().getId())).findFirst().orElseThrow();
        for (boolean antesDoPdf : List.of(false, true)) {
            var dados = new Rascunho(null, antesDoPdf ? familia : null, antesDoPdf ? TipoRubrica.GASTO : null,
                    null, "", "", "", "", false, null, MovimentosController.SEM_REPETICAO, "",
                    new FornecedorView.Dados("", "", ""), leitura.getAnexo(), null, "", false, false, null);
            BorderPane form = reverFatura(conta, dados, leitura, null,
                    previa -> ((Button) previa.lookup("#ocr-apply")).fire(), e -> fail(e));
            Node opcoes = naInterface(() -> {
                assertEquals(TipoRubrica.GASTO, ((ComboBox<?>) form.lookup("#movement-type")).getValue());
                TitledPane painel = (TitledPane) form.lookup("#movement-options");
                assertFalse(painel.isDisabled(), "O PDF já preencheu Gasto. Não é preciso mudar o tipo.");
                painel.setExpanded(true);
                Node conteudo = painel.getContent();
                CheckBox dividir = (CheckBox) conteudo.lookup("#movement-share-toggle");
                var destino = (ComboBox<Membro>) form.lookup("#movement-destination");
                if (!antesDoPdf) {
                    assertTrue(dividir.isDisabled());
                    destino.setValue(destino.getItems().stream()
                            .filter(m -> familia.getId().equals(m.getId())).findFirst().orElseThrow());
                }
                assertEquals(familia.getId(), destino.getValue().getId());
                assertFalse(dividir.isDisabled());
                assertTrue(conteudo.lookup("#movement-recurrence").isDisabled());
                dividir.fire();
                return conteudo;
            });
            aguardar(() -> opcoes.lookup("#split-rows .check-box") != null);
            naInterface(() -> {
                ((CheckBox) opcoes.lookup("#split-rows .check-box")).fire();
                assertTrue(((Label) opcoes.lookup("#split-status")).getText().contains("Total"));
                Button retirar = (Button) form.lookup("#movement-pdf-remove");
                assertTrue(retirar.isVisible());
                ((CheckBox) opcoes.lookup("#movement-share-toggle")).fire();
                assertTrue(opcoes.lookup("#movement-recurrence").isDisabled());
                retirar.fire();
                assertFalse(opcoes.lookup("#movement-recurrence").isDisabled());
                return null;
            });
        }
    }

    private BorderPane reverFatura(ContaController conta, Rascunho dados, LeituraFatura leitura,
                                   Rascunho restaurar, Consumer<BorderPane> decidir, Consumer<String> navegar) throws Exception {
        MovimentosController movimentos = new MovimentosController(conta);
        CompletableFuture<String> pagina = new CompletableFuture<>();
        BorderPane previa = carregar("ocr-preview", v -> {
            movimentos.prepararLeitura(dados, leitura, restaurar);
            ValidacaoCampos.configurarData(v, "ocr-date", null);
            movimentos.ligarLeitura(v, pagina::complete);
        });
        naInterface(() -> {
            assertEquals("", ((TextField) previa.lookup("#ocr-description")).getText());
            decidir.accept(previa);
            return null;
        });
        assertEquals("registar-movimento", pagina.get(5, TimeUnit.SECONDS));
        BorderPane form = carregar("registar-movimento", v -> {
            ValidacaoCampos.configurarData(v, "movement-date", null);
            movimentos.ligarFormulario(v, navegar);
        });
        aguardar(() -> !form.isDisabled());
        naInterface(() -> {
            assertEquals(dados.nota(), ((TextArea) form.lookup("#movement-note")).getText());
            assertEquals(dados.necessaria(), ((CheckBox) form.lookup("#movement-necessary")).isSelected());
            return null;
        });
        return form;
    }

    private LeituraFatura selecionarFatura(ContaController conta, Path pdf) throws Exception {
        BorderPane vista = carregar("registar-movimento", v -> {});
        CompletableFuture<LeituraFatura> resultado = new CompletableFuture<>();
        DocumentoView documento = naInterface(() -> {
            DocumentoView anexo = new DocumentoView(vista, conta);
            anexo.mostrar(null, null);
            anexo.ler(vista, pdf, resultado::complete);
            return anexo;
        });
        LeituraFatura leitura = resultado.get(10, TimeUnit.SECONDS);
        naInterface(() -> {
            assertSame(leitura.getAnexo(), documento.anexo());
            documento.ler(vista, null, ignorado -> fail("Seleção cancelada"));
            assertSame(leitura.getAnexo(), documento.anexo());
            documento.ler(vista, pasta.resolve("inexistente.pdf"), ignorado -> fail("PDF inválido"));
            return null;
        });
        aguardar(() -> !vista.isDisabled());
        assertSame(leitura.getAnexo(), naInterface(documento::anexo));
        assertEquals("Anexo a guardar · fatura-revista.pdf", naInterface(documento::resumoAnexo));
        return leitura;
    }

    private Rascunho editarCompra(Movimento original, ReferenciaPdf referencia, LeituraFatura.Anexo pdf) {
        // Há alterações por guardar que devem sobreviver ao cancelamento e à reposição.
        return new Rascunho(original, null, TipoRubrica.GASTO, original.getRubrica(),
                "Compra por rever", "11,00", "Worten Centro", "01/02/2025", true, null,
                MovimentosController.SEM_REPETICAO, "", new FornecedorView.Dados("503630330", "Worten", "47191"),
                pdf, referencia, "Nota pessoal", false, false, null);
    }

    private void verificarReposicao(BorderPane form, Rascunho antes) {
        assertEquals(antes.descricao(), ((TextField) form.lookup("#movement-description")).getText());
        assertEquals(antes.nomeComercial(), ((TextField) form.lookup("#movement-commercial-name")).getText());
        assertEquals(antes.valor(), ((TextField) form.lookup("#movement-amount")).getText());
        assertEquals(antes.data(), ((DatePicker) form.lookup("#movement-date")).getEditor().getText());
        assertEquals(antes.rubrica(), ((ComboBox<?>) form.lookup("#movement-rubric")).getValue());
        assertTrue(((Label) form.lookup("#movement-ocr-status")).getText().contains("antiga.pdf"));
        assertFalse(form.lookup("#movement-pdf-remove").isVisible());
    }

    private void verificarTrocaDeLoja(ContaController conta, Path pdf, LeituraFatura leitura, Rubrica agua) throws Exception {
        ServicosMySql servicos = conta.servicos();
        Agregado casa = conta.membroPersistido().getAgregado();
        var fornecedor = servicos.consultas.consultarFornecedor(casa.getId(), "503630330").orElseThrow();
        var anterior = FaturaPdfTeste.criar(java.nio.file.Files.createTempDirectory(pasta, "anterior"), "Compra");
        Movimento original = servicos.faturas.guardarComPdf(() -> servicos.movimentos.registarMovimentoComFornecedor(
                casa, agua, java.math.BigDecimal.TEN, LocalDate.now(), "Compra", "Worten", false, () -> fornecedor),
                "antiga.pdf", java.nio.file.Files.readAllBytes(anterior));
        var referencia = servicos.faturas.consultarReferenciaPdf(casa.getId(), original.getId()).orElseThrow();
        var guardado = editarCompra(original, referencia, null);
        var substituto = editarCompra(original, referencia, leitura.getAnexo());
        BorderPane semTroca = reverFatura(conta, substituto, leitura, guardado, previa -> {
            ((TextField) previa.lookup("#ocr-description")).setText("Descartar");
            Button voltar = (Button) previa.lookup("#go-registar-movimento");
            assertEquals("Cancelar substituição", voltar.getText());
            voltar.fire();
        }, e -> {});
        naInterface(() -> {
            verificarReposicao(semTroca, guardado);
            return null;
        });

        Path vazio = pasta.resolve("sem-qr.pdf");
        try (var documento = new org.apache.pdfbox.pdmodel.PDDocument()) {
            documento.addPage(new org.apache.pdfbox.pdmodel.PDPage());
            documento.save(vazio.toFile());
        }
        LeituraFatura emBranco = LeituraFatura.lerParaAnexar(vazio);
        var semQr = editarCompra(original, referencia, emBranco.getAnexo());
        BorderPane manual = reverFatura(conta, semQr, emBranco, guardado, previa -> {
            assertFalse(((CheckBox) previa.lookup("#ocr-use-nif")).isSelected());
            ((Button) previa.lookup("#ocr-apply")).fire();
        }, e -> {});
        naInterface(() -> {
            for (String id : List.of("#movement-description", "#movement-amount", "#movement-commercial-name", "#supplier-nif")) {
                assertEquals("", ((TextField) manual.lookup(id)).getText(), id);
            }
            DatePicker data = (DatePicker) manual.lookup("#movement-date");
            assertNull(data.getValue());
            assertEquals("", data.getEditor().getText());
            assertNull(((ComboBox<?>) manual.lookup("#movement-rubric")).getValue());
            Button repor = (Button) manual.lookup("#movement-pdf-remove");
            assertEquals("Manter original", repor.getText());
            repor.fire();
            verificarReposicao(manual, guardado);
            assertEquals(fornecedor.getNif(), ((TextField) manual.lookup("#supplier-nif")).getText());
            return null;
        });

        // A própria compra em edição não deve servir de histórico para sugerir «Água».
        BorderPane mesmaLoja = reverFatura(conta, semQr, emBranco, guardado, previa -> {
            ((TextField) previa.lookup("#ocr-nif")).setText(fornecedor.getNif());
            ((TextField) previa.lookup("#ocr-description")).setText("Compra revista");
            ((TextField) previa.lookup("#ocr-amount")).setText("19,95");
            ((DatePicker) previa.lookup("#ocr-date")).getEditor().setText("03/09/2026");
            ((Button) previa.lookup("#ocr-apply")).fire();
        }, e -> {});
        naInterface(() -> {
            ComboBox<?> categoria = (ComboBox<?>) mesmaLoja.lookup("#movement-rubric");
            assertEquals("Outras compras", ((Rubrica) categoria.getValue()).getNome());
            assertEquals("Worten", ((TextField) mesmaLoja.lookup("#movement-commercial-name")).getText());
            assertEquals("19,95", ((TextField) mesmaLoja.lookup("#movement-amount")).getText());
            assertEquals(LocalDate.of(2026, 9, 3), ((DatePicker) mesmaLoja.lookup("#movement-date")).getValue());
            ((Button) mesmaLoja.lookup("#movement-pdf-remove")).fire();
            verificarReposicao(mesmaLoja, guardado);
            return null;
        });

        CompletableFuture<String> destino = new CompletableFuture<>();
        BorderPane form = reverFatura(conta, substituto, leitura, guardado, previa -> {
            assertTrue(((CheckBox) previa.lookup("#ocr-use-nif")).isSelected());
            ((TextField) previa.lookup("#ocr-description")).setText("Sessão fotográfica");
            ((Button) previa.lookup("#ocr-apply")).fire();
        }, destino::complete);
        // Outra fatura no mesmo caminho, depois da leitura, nunca deve substituir a que foi revista.
        byte[] bytesLidos = java.nio.file.Files.readAllBytes(pdf);
        java.nio.file.Files.copy(vazio, pdf, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        assertFalse(java.util.Arrays.equals(bytesLidos, java.nio.file.Files.readAllBytes(pdf)));
        CompletableFuture<String> revisao = new CompletableFuture<>();
        naInterface(() -> {
            assertEquals("Sessão fotográfica", ((TextField) form.lookup("#movement-description")).getText());
            assertEquals("Fornecedor de teste", ((TextField) form.lookup("#movement-commercial-name")).getText());
            assertEquals(leitura.getNif(), ((TextField) form.lookup("#supplier-nif")).getText());
            assertEquals("Manter original", ((Button) form.lookup("#movement-pdf-remove")).getText());
            assertTrue(form.lookup("#movement-options").isDisabled(), "O movimento já estava guardado.");
            ComboBox<?> categoria = (ComboBox<?>) form.lookup("#movement-rubric");
            assertEquals("Outras despesas", ((Rubrica) categoria.getValue()).getNome());
            Platform.runLater(() -> javafx.stage.Window.getWindows().stream().map(w -> w.getScene().getRoot())
                    .filter(DialogPane.class::isInstance).map(DialogPane.class::cast).findFirst()
                    .ifPresent(dialogo -> {
                        try {
                            revisao.complete(dialogo.getContent().lookupAll(".label").stream()
                                    .filter(Label.class::isInstance).map(Label.class::cast).map(Label::getText)
                                    .collect(java.util.stream.Collectors.joining(" ")));
                        } finally {
                            ((Button) dialogo.lookupButton(ButtonType.OK)).fire();
                        }
                    }));
            ((Button) form.lookup("#movement-save")).fire();
            return null;
        });
        String texto = revisao.get(5, TimeUnit.SECONDS);
        assertTrue(texto.contains("Nome comercial · Fornecedor de teste"), texto);
        assertTrue(texto.contains("NIF · " + leitura.getNif()), texto);
        assertTrue(texto.contains("Substituir «antiga.pdf» por «fatura-revista.pdf»"), texto);
        assertFalse(texto.contains(pasta.toString()));
        aguardar(() -> destino.isDone() || !form.isDisabled());
        assertTrue(destino.isDone(), naInterface(() -> ((Label) form.lookup("#movement-form-status")).getText()));
        assertEquals("movimento-detalhe", destino.get(5, TimeUnit.SECONDS));
        var detalhe = servicos.consultas.consultarInformacao(casa.getId(), original.getId());
        Movimento alterado = detalhe.movimento();
        assertEquals("Sessão fotográfica", alterado.getDescricao());
        assertEquals("Outras despesas", alterado.getRubrica().getNome());
        assertEquals(casa.getId(), alterado.getAgregado().getId());
        assertTrue(alterado.isNecessario());
        assertEquals(guardado.nota(), detalhe.nota());
        assertEquals("Fornecedor de teste", alterado.getNomeComercial());
        assertEquals(leitura.getNif(), alterado.getFornecedor().getNif());
        assertEquals("74100", alterado.getFornecedor().getCae());
        assertEquals(leitura.getTotal(), alterado.getValor());
        assertEquals(leitura.getData(), alterado.getDataDocumento());
        assertArrayEquals(bytesLidos,
                servicos.faturas.consultarConteudoPdf(casa.getId(), original.getId()));
    }

    private void verificarConsultaDoPdf(ContaController conta, LeituraFatura leitura) throws Exception {
        AtomicInteger tentativas = new java.util.concurrent.atomic.AtomicInteger();
        BorderPane vista = carregar("registar-movimento", v -> {});
        List<Rubrica> gastos = new RubricaDaoImpl().listarAtivas();
        Membro membro = conta.membroPersistido();
        FornecedorView fornecedor = naInterface(() -> {
            @SuppressWarnings("unchecked")
            var lista = (ComboBox<Rubrica>) vista.lookup("#movement-rubric");
            MovimentosController.prepararRubricas(lista, "Selecionar categoria");
            lista.getItems().setAll(gastos);
            FornecedorView painel = new FornecedorView(vista, conta, membro, null, lista, false, nif -> {
                if (leitura.getNif().equals(nif)) return RespostaNifTeste.variasAtividades(nif, "74100", "47730", "47121");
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
            ComboBox<?> caixa = (ComboBox<?>) vista.lookup("#movement-rubric");
            assertEquals("Outras compras", ((Rubrica) caixa.getValue()).getNome());
            fornecedor.preencher(new FornecedorView.Dados(leitura.getNif(), "", ""));
            fornecedor.consultarFatura(true, null);
            return null;
        });
        aguardar(() -> !vista.isDisabled());
        naInterface(() -> {
            ComboBox<?> caixa = (ComboBox<?>) vista.lookup("#movement-rubric");
            assertEquals("Outras despesas", ((Rubrica) caixa.getValue()).getNome());
            assertEquals("74100", fornecedor.dados().cae());
            fornecedor.consultarFatura(true, leitura.getIndicioRubrica());
            return null;
        });
        aguardar(() -> !vista.isDisabled());
        naInterface(() -> {
            ComboBox<?> caixa = (ComboBox<?>) vista.lookup("#movement-rubric");
            assertEquals("Outras despesas", caixa.getButtonCell().getText());
            assertEquals("Outras despesas", ((Rubrica) caixa.getValue()).getNome());
            assertTrue(vista.lookupAll("#supplier-panel .label").stream()
                    .anyMatch(n -> ((Label) n).getText().contains("Serviços de design e fotografia")));
            fornecedor.preencher(new FornecedorView.Dados("505304775", "", ""));
            fornecedor.consultarFatura(true, null);
            return null;
        });
        aguardar(() -> !vista.isDisabled());
        naInterface(() -> {
            ComboBox<?> caixa = (ComboBox<?>) vista.lookup("#movement-rubric");
            assertEquals("Outras compras", caixa.getButtonCell().getText());
            assertEquals("Outras compras", ((Rubrica) caixa.getValue()).getNome());
            assertEquals("74100", fornecedor.dados().cae());
            fornecedor.preencher(new FornecedorView.Dados("500221103", "", ""));
            fornecedor.consultarFatura(true, "Educação");
            return null;
        });
        aguardar(() -> tentativas.get() == 2 && !vista.isDisabled());
        naInterface(() -> {
            ComboBox<?> caixa = (ComboBox<?>) vista.lookup("#movement-rubric");
            assertEquals("Educação", ((Rubrica) caixa.getValue()).getNome());
            return null;
        });
    }

    private void verificarClassificacaoWorten(ContaController conta, TipoRubrica gasto) throws Exception {
        try (Connection ligacao = DatabaseConnection.getConnection(); Statement sql = ligacao.createStatement()) {
            sql.executeUpdate("INSERT INTO fornecedor (nif, denominacao, cae) VALUES ('503630330','Worten','47191')");
            try (PreparedStatement instrucao = ligacao.prepareStatement("INSERT INTO rubrica (tipo_rubrica_id,nome,categoria,ativo) VALUES (?,'Outras despesas','Outros',TRUE),(?,'Educação','Educação',TRUE)")) {
                instrucao.setLong(1, gasto.getId());
                instrucao.setLong(2, gasto.getId());
                instrucao.executeUpdate();
            }
            for (String nome : java.util.List.of("Roupa e calçado", "Outras compras")) {
                try (PreparedStatement ps = ligacao.prepareStatement("INSERT INTO rubrica (tipo_rubrica_id,nome,categoria,ativo) VALUES (?,?,'Compras',TRUE)")) {
                    ps.setLong(1, gasto.getId());
                    ps.setString(2, nome);
                    ps.executeUpdate();
                }
            }
        }
        MovimentosController movimentos = new MovimentosController(conta);
        BorderPane vista = carregar("registar-movimento", v -> {
            // Mesmas opções iniciais de AplicacaoPda.
            @SuppressWarnings("unchecked")
            var tipo = (ComboBox<String>) v.lookup("#movement-type");
            tipo.getItems().setAll(TipoRubrica.GASTO, TipoRubrica.RENDIMENTO);
            ValidacaoCampos.configurarData(v, "movement-date", null);
            ValidacaoCampos.configurarCampoNumerico(v, "movement-amount", true, 12,
                    ValidacaoCampos.MAXIMO_MOVIMENTO, ValidacaoCampos.CENTIMO, true);
            movimentos.ligarFormulario(v, e -> {});
            DatePicker data = (DatePicker) v.lookup("#movement-date");
            assertNull(tipo.getValue());
            assertNull(data.getValue());
            assertNull(((ComboBox<?>) v.lookup("#movement-rubric")).getValue());
            assertTrue(v.lookup("#movement-rubric").isDisabled());
            ((Button) v.lookup("#movement-today")).fire();
            assertEquals(java.time.LocalDate.now(), data.getValue());
            tipo.setValue(TipoRubrica.GASTO);
        });
        ComboBox<?> caixa = naInterface(() -> (ComboBox<?>) vista.lookup("#movement-rubric"));
        aguardar(() -> !caixa.getItems().isEmpty());
        TextField campo = naInterface(() -> (TextField) vista.lookup("#supplier-nif"));
        naInterface(() -> {
            ComboBox<?> destino = (ComboBox<?>) vista.lookup("#movement-destination");
            assertTrue(destino.getParent().isVisible());
            assertNull(destino.getValue());
            TextField valor = (TextField) vista.lookup("#movement-amount");
            TextField descricao = (TextField) vista.lookup("#movement-description");
            valor.setText("25,00");
            Button rever = (Button) vista.lookup("#movement-save");
            rever.fire();
            assertTrue(((Label) vista.lookup("#movement-form-status")).getText().contains("agregado"));
            assertEquals(3, vista.lookupAll(".input-invalid").size());
            assertSame(destino, vista.getScene().getFocusOwner());
            assertEquals("25,00", valor.getText());
            assertFalse(valor.getStyleClass().contains("input-invalid"));
            descricao.setText("Água");
            assertEquals(2, vista.lookupAll(".input-invalid").size());
            valor.setText("25,");
            rever.fire();
            assertTrue(valor.getStyleClass().contains("input-invalid"));
            assertEquals("25,", valor.getText());
            valor.setText("10000000000");
            assertTrue(valor.getAccessibleHelp().contains("máximo"));
            valor.setText("25,00");
            DatePicker data = (DatePicker) vista.lookup("#movement-date");
            data.getEditor().setText("31/02/2026");
            assertTrue(data.getStyleClass().contains("input-invalid"));
            ((Button) vista.lookup("#movement-today")).fire();
            assertFalse(data.getStyleClass().contains("input-invalid"));
            assertEquals("25,00", valor.getText());
            assertFalse(destino.getItems().isEmpty());
            destino.getSelectionModel().selectFirst();
            assertEquals(1, vista.lookupAll(".input-invalid").size());
            assertFalse(campo.isDisabled());
            campo.setText("503630330");
            assertTrue(campo.getStyleClass().contains("input-invalid"));
            campo.fireEvent(new javafx.event.ActionEvent());
            return null;
        });
        aguardar(() -> !vista.isDisabled());
        naInterface(() -> {
            vista.applyCss();
            vista.layout();
            assertEquals("Outras compras", ((Rubrica) caixa.getValue()).getNome());
            assertTrue(vista.lookupAll(".input-invalid").isEmpty());
            assertTrue(vista.lookupAll(".input-error-message").stream().noneMatch(Node::isVisible));
            assertEquals("Compras", ((Rubrica) caixa.getValue()).getCategoriaCatalogo());
            assertEquals("Outras compras", caixa.getButtonCell().getText());
            return null;
        });
        try (Connection conn = DatabaseConnection.getConnection(); Statement sql = conn.createStatement()) {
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
        MovimentosController movimentos = new MovimentosController(conta);
        BorderPane perfil = carregar("perfil", vista -> {
            ValidacaoCampos.configurarCampoNif(vista);
            conta.ligarPerfil(vista, ecra -> {});
        });
        BorderPane formulario = carregar("registar-movimento", vista -> movimentos.ligarFormulario(vista, ecra -> {}));
        BorderPane avisos = carregar("notificacoes", movimentos::ligarNotificacoes);
        naInterface(() -> {
            assertNotNull(perfil.lookup("#logout"));
            assertNotNull(perfil.lookup("#go-definicoes"));
            ((TextField) perfil.lookup("#profile-name")).clear();
            ((TextField) perfil.lookup("#profile-email")).clear();
            TextField nif = (TextField) perfil.lookup("#profile-nif");
            nif.setText("123");
            ((TextField) perfil.lookup("#profile-new-password")).setText("curta");
            ((Button) perfil.lookup("#profile-save")).fire();
            assertEquals(5, perfil.lookupAll(".input-invalid").size());
            nif.setText("1234");
            assertTrue(nif.getStyleClass().contains("input-invalid"));
            nif.clear();
            assertEquals(4, perfil.lookupAll(".input-invalid").size());
            assertEquals("curta", ((TextField) perfil.lookup("#profile-new-password")).getText());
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
            VBox linhasGrupo = new VBox();
            FlowPane acoesGrupo = new FlowPane();
            for (int i = 0; i < 3; i++) linhasGrupo.getChildren().add(new Label("Rubrica " + i));
            AgregadosController.limitarRubricas(linhasGrupo, acoesGrupo);
            assertTrue(acoesGrupo.getChildren().isEmpty());
            for (int i = 3; i < 20; i++) linhasGrupo.getChildren().add(new Label("Rubrica " + i));
            AgregadosController.limitarRubricas(linhasGrupo, acoesGrupo);
            Button mais = (Button) acoesGrupo.lookup("#group-budget-more");
            assertEquals(3, linhasGrupo.getChildren().stream().filter(n -> n.isManaged()).count());
            assertTrue(mais.getText().contains("17"));
            mais.fire();
            assertTrue(linhasGrupo.getChildren().stream().allMatch(n -> n.isManaged() && n.isVisible()));
            mais.fire();
            assertEquals(3, linhasGrupo.getChildren().stream().filter(n -> n.isManaged()).count());
            BorderPane vista = FXMLLoader.load(getClass().getResource("analise.fxml"));
            new Scene(vista, 1360, 765);
            VBox categorias = (VBox) vista.lookup("#category-execution");
            VBox painel = (VBox) vista.lookup("#forecast-alerts");
            Button botao = (Button) vista.lookup("#analysis-expand");
            categorias.getChildren().clear();
            painel.getChildren().clear();
            for (int i = 0; i < 12; i++) {
                VBox linha = new VBox(new Label("Rubrica " + i));
                linha.getStyleClass().add("budget-row");
                categorias.getChildren().add(linha);
                VBox aviso = new VBox(new Label("Aviso " + i));
                aviso.getStyleClass().add("alert-entry");
                painel.getChildren().add(aviso);
            }
            Runnable atualizar = FiltroExecucaoView.prepararResumo(categorias, painel, botao);
            vista.applyCss();
            vista.layout();
            Node grafico = vista.lookup("#monthly-expenses-chart");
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
            List<Node> linhas = java.util.List.copyOf(categorias.getChildren());
            List<Node> avisos = java.util.List.copyOf(painel.getChildren());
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

    private void verificarFiltrosPessoais(ContaController conta, Agregado casa, Rubrica agua) throws Exception {
        int anterior = LocalDate.now().getYear() - 1;
        OrcamentoService planos = new OrcamentoService(conta.autenticacao());
        var plano = planos.criarOrcamento(casa.getId(), anterior);
        planos.adicionarLinha(plano.getId(), agua.getId(), new java.math.BigDecimal("240.00"));
        planos.confirmarOrcamento(plano.getId());
        MovimentoService servico = new MovimentoService(conta.autenticacao());
        servico.registarMovimento(casa, agua, new java.math.BigDecimal("9.00"),
                LocalDate.of(anterior, 1, 8), "Fatura de janeiro", null, true);
        servico.registarMovimento(casa, agua, new java.math.BigDecimal("11.00"),
                LocalDate.of(anterior, 9, 8), "Fatura de setembro", null, true);
        MovimentosController movimentos = new MovimentosController(conta);
        OrcamentosController orcamentos = new OrcamentosController(movimentos);
        CompletableFuture<String> destino = new CompletableFuture<>();
        BorderPane vista = carregar("preview", v -> movimentos.ligarPainel(v, destino::complete, orcamentos));
        naInterface(() -> {
            ComboBox<?> anos = (ComboBox<?>) vista.lookup("#dashboard-calendar-year");
            ComboBox<?> periodo = (ComboBox<?>) vista.lookup("#dashboard-period");
            Label saldo = (Label) vista.lookup("#dashboard-balance");
            assertNull(vista.lookup("#group-selector"));
            assertTrue(anos.getItems().contains(anterior));
            anos.getSelectionModel().select(anos.getItems().indexOf(anterior));
            assertTrue(saldo.getText().contains("-20,00"));
            assertTrue(((Label) vista.lookup("#dashboard-difference")).getText().startsWith("+220,00"));
            assertEquals(2, vista.lookupAll("#recent-activity .transaction").size());
            periodo.getSelectionModel().select(9);
            assertEquals("Setembro", periodo.getValue());
            assertTrue(saldo.getText().contains("-11,00"));
            assertEquals(1, vista.lookupAll("#recent-activity .transaction").size());
            assertTrue(vista.lookup("#recent-activity .transaction").getAccessibleText().contains("Fatura de setembro"));
            periodo.getSelectionModel().select(2);
            assertNull(vista.lookup("#recent-activity .transaction"));
            assertNull(vista.lookup("#dashboard-plot .bar-chart"));
            ((Button) vista.lookup("#dashboard-year")).fire();
            assertEquals(anterior, anos.getValue());
            assertEquals("Ano completo", periodo.getValue());
            assertTrue(saldo.getText().contains("-20,00"));
            ((Button) vista.lookup("#go-budget")).fire();
            return null;
        });
        assertEquals("budget", destino.get(5, TimeUnit.SECONDS));
        BorderPane resumo = carregar("orcamento", v -> orcamentos.ligarResumo(v, ecra -> {}));
        assertEquals(anterior, naInterface(() -> ((ComboBox<?>) resumo.lookup("#budget-year")).getValue()));
    }

    private void verificarExecucaoEHistorico(ContaController conta) throws Exception {
        MovimentosController movimentos = new MovimentosController(conta);
        OrcamentosController orcamentos = new OrcamentosController(movimentos);
        BorderPane inicio = carregar("preview", vista -> movimentos.ligarPainel(vista, ecra -> {}, orcamentos));
        naInterface(() -> {
            ComboBox<?> periodo = (ComboBox<?>) inicio.lookup("#dashboard-period");
            ComboBox<?> anos = (ComboBox<?>) inicio.lookup("#dashboard-calendar-year");
            assertNotNull(anos);
            assertTrue(anos.isVisible() && anos.isManaged());
            assertEquals(LocalDate.now().getYear(), anos.getValue());
            assertEquals(List.of(anos, periodo), ((FlowPane) inicio.lookup("#dashboard-filters")).getChildren());
            assertEquals("Ano completo", periodo.getValue());
            assertEquals(13, periodo.getItems().size());
            Label sinal = (Label) inicio.lookup("#traffic-light-value");
            Label previsao = (Label) inicio.lookup("#dashboard-forecast-title");
            assertEquals(0, periodo.getSelectionModel().getSelectedIndex());
            assertEquals("Gasto previsto", previsao.getText());
            assertEquals("11%", sinal.getText());
            assertTrue(sinal.getParent().getStyleClass().contains("positive"));
            assertTrue(((Label) inicio.lookup("#dashboard-difference")).getText().startsWith("+106,80"));
            assertEquals("Saldo acima do orçamentado", ((Label) inicio.lookup("#dashboard-difference-help")).getText());
            BarChart<?, ?> grafico = (javafx.scene.chart.BarChart<?, ?>) inicio.lookup("#dashboard-plot .bar-chart");
            assertNull(grafico.getYAxis().getLabel());
            assertNotNull(inicio.lookup("#dashboard-grid #traffic-light-value"));
            assertEquals(12, grafico.getData().get(0).getData().size());
            int mes = java.time.LocalDate.now().getMonthValue();
            assertEquals(-13.2, ((Number) grafico.getData().get(0).getData().get(mes - 1).getYValue()).doubleValue());
            Node coluna = grafico.getData().get(0).getData().get(mes - 1).getNode();
            assertNotNull(coluna.getAccessibleHelp());
            Color cor = (javafx.scene.paint.Color) ((Region) coluna).getBackground().getFills().get(0).getFill();
            assertTrue(cor.getRed() > cor.getGreen(), "O saldo negativo deve ser vermelho.");
            coluna.getOnMouseClicked().handle(null);
            assertEquals(mes, periodo.getSelectionModel().getSelectedIndex());
            assertEquals("Gasto previsto", previsao.getText());
            BarChart<?, ?> semanal = (javafx.scene.chart.BarChart<?, ?>) inicio.lookup("#dashboard-plot .bar-chart");
            assertEquals(-13.2, semanal.getData().get(0).getData().stream()
                    .mapToDouble(d -> ((Number) d.getYValue()).doubleValue()).sum(), 0.001);
            assertEquals("132%", sinal.getText());
            assertTrue(((Label) inicio.lookup("#dashboard-difference")).getText().startsWith("-3,20"));
            assertEquals("Saldo abaixo do orçamentado", ((Label) inicio.lookup("#dashboard-difference-help")).getText());
            assertFalse(sinal.getParent().getStyleClass().contains("positive"));
            assertTrue(sinal.getParent().getStyleClass().contains("negative"));
            periodo.getSelectionModel().select(mes == 1 ? 2 : 1);
            assertEquals("Gasto orçamentado", previsao.getText());
            assertNull(inicio.lookup("#dashboard-plot .bar-chart"));
            ((Button) inicio.lookup("#dashboard-year")).fire();
            assertEquals("Gasto previsto", previsao.getText());
            assertEquals(0, periodo.getSelectionModel().getSelectedIndex());
            assertEquals("11%", sinal.getText());
            assertFalse(sinal.getParent().getStyleClass().contains("negative"));
            return null;
        });
        BorderPane resumo = carregar("orcamento", v -> orcamentos.ligarResumo(v, ecra -> {}));
        naInterface(() -> {
            int atual = java.time.Year.now().getValue();
            assertEquals(java.util.List.of(atual), ((ComboBox<?>) resumo.lookup("#budget-year")).getItems());
            Button novo = (Button) resumo.lookup("#budget-new");
            novo.fire();
            ComboBox<?> anos = (ComboBox<?>) resumo.lookup("#budget-new-year");
            assertEquals(atual + 1, anos.getValue());
            assertEquals(10, anos.getItems().size());
            assertTrue(resumo.lookup("#budget-generate").isVisible());
            anos.getSelectionModel().selectLast();
            anos.fireEvent(new javafx.event.ActionEvent());
            assertFalse(resumo.lookup("#budget-generate").isVisible());
            novo.fire();
            assertTrue(((Label) resumo.lookup("#budget-expected-value")).getText().contains("120,00"));
            assertNull(resumo.lookup("#go-fecho"));
            assertTrue(((Label) resumo.lookup("#budget-annual-status")).getText()
                    .startsWith("Orçamento confirmado · edição bloqueada"));
            assertTrue(resumo.lookup("#budget-annual-balance").getStyleClass().contains("negative"));
            HBox prevista = (HBox) resumo.lookup("#budget-execution .budget-row");
            assertTrue(((Label) prevista.getChildren().get(2)).getText().contains("120,00"));
            return null;
        });
        BorderPane analise = carregar("analise", vista -> {
            vista.lookup("#show-export").setDisable(true);
            orcamentos.ligarAnalise(vista, ecra -> {});
        });
        naInterface(() -> {
            Button exportar = (Button) analise.lookup("#show-export");
            Node opcoes = analise.lookup("#analysis-export");
            assertFalse(opcoes.isManaged());
            exportar.fire();
            assertTrue(opcoes.isVisible());
            assertTrue(analise.lookup("#execution-year").isManaged());
            exportar.fire();
            assertFalse(opcoes.isManaged());
            BarChart<?, ?> totais = (BarChart<?, ?>) analise.lookup("#analysis-totals");
            assertEquals(2, totais.getData().get(0).getData().size());
            assertEquals("Rendimentos", totais.getData().get(0).getData().get(0).getXValue());
            assertEquals("Gastos", totais.getData().get(0).getData().get(1).getXValue());
            assertEquals(13.2, ((Number) totais.getData().get(0).getData().get(1).getYValue()).doubleValue(), 0.001);
            assertTrue(((Label) analise.lookup("#actual-balance")).getText().contains("-13,20"));
            assertNull(analise.lookup("#analysis-chart-caption"));
            BarChart<?, ?> fluxos = (javafx.scene.chart.BarChart<?, ?>) analise.lookup("#analysis-flows .bar-chart");
            assertEquals(2, fluxos.getData().size());
            assertEquals(6, fluxos.getData().get(0).getData().size());
            ComboBox<?> medida = (ComboBox<?>) analise.lookup("#analysis-measure");
            assertTrue(analise.lookup("#analysis-difference").getParent().getStyleClass().contains("negative"));
            VBox desvios = (VBox) analise.lookup("#analysis-deviations");
            HBox mes = (HBox) desvios.getChildren().get(0);
            assertTrue(((Label) mes.getChildren().get(2)).getText().contains("-3,20"));
            HBox ano = (HBox) desvios.getChildren().get(1);
            double acumulado = java.time.LocalDate.now().getMonthValue() * 10 - 13.20;
            String valor = String.format(java.util.Locale.forLanguageTag("pt-PT"), "%+.2f", acumulado);
            assertTrue(((Label) ano.getChildren().get(2)).getText().contains(valor));
            LineChart<?, ?> grafico = (LineChart<?, ?>) analise.lookup("#monthly-expenses-chart");
            assertEquals(6, grafico.getData().get(0).getData().size());
            assertTrue(grafico.getAccessibleText().contains("13,20"));
            medida.getSelectionModel().selectLast();
            assertEquals("Saldo", grafico.getData().get(0).getName());
            Data<?, ?> mesAtual = grafico.getData().get(0).getData().get(5);
            assertEquals(-13.2, ((Number) mesAtual.getYValue()).doubleValue(), 0.001);
            assertTrue(mesAtual.getNode().getAccessibleHelp().contains("13,20"));
            assertTrue(((Label) mesAtual.getNode().lookup(".point-amount")).getText().contains("-13,20"));
            ComboBox<?> modo = (ComboBox<?>) analise.lookup("#analysis-type");
            ComboBox<?> meses = (ComboBox<?>) analise.lookup("#analysis-month");
            assertEquals(java.time.LocalDate.now().getMonthValue() - 1, meses.getSelectionModel().getSelectedIndex());
            ((ComboBox<?>) analise.lookup("#execution-state")).getSelectionModel().selectLast();
            modo.getSelectionModel().selectLast();
            assertFalse(meses.isManaged());
            assertEquals(12, grafico.getData().get(0).getData().size());
            assertEquals(12, grafico.lookupAll(".point-amount").size());
            assertTrue(((Label) analise.lookup("#analysis-actuals-title")).getText().contains("Ano "));
            assertFalse(analise.lookup("#actual-empty").isManaged());
            assertEquals(1, ((VBox) analise.lookup("#analysis-deviations")).getChildren().size());
            assertEquals("Excesso", ((ComboBox<?>) analise.lookup("#execution-state")).getValue());
            assertTrue(((Label) analise.lookup("#page-subtitle")).getText().startsWith("Ano "));
            assertTrue(((Label) analise.lookup("#page-subtitle")).getText().contains(" · Pessoal · "));
            modo.getSelectionModel().selectFirst();
            meses.getSelectionModel().select(LocalDate.now().getMonthValue() == 1 ? 1 : 0);
            assertTrue(analise.lookup("#actual-empty").isManaged());
            assertEquals(0.0, ((Number) totais.getData().get(0).getData().get(1).getYValue()).doubleValue());
            meses.getSelectionModel().select(3);
            assertTrue(meses.isManaged());
            assertTrue(((Label) analise.lookup("#page-subtitle")).getText().startsWith("abril "));
            assertEquals(1, analise.lookupAll("#execution-state").size());
            assertEquals(((Label) analise.lookup("#page-subtitle")).getText().split(" · ")[0],
                    ((Label) analise.lookup("#execution-year")).getText());
            meses.getSelectionModel().selectFirst();
            ((Button) analise.lookup("#go-fecho")).fire();
            assertEquals(6, grafico.getData().get(0).getData().size());
            return null;
        });
        BorderPane fechoAnalise = carregar("fecho", vista -> orcamentos.ligarFechos(vista, ecra -> {}));
        naInterface(() -> {
            ComboBox<?> periodos = (ComboBox<?>) fechoAnalise.lookup("#close-period");
            assertEquals(java.time.YearMonth.now().withMonth(1), periodos.getValue());
            assertEquals("janeiro " + LocalDate.now().getYear(), periodoSelecionado(periodos));
            periodos.getSelectionModel().selectFirst();
            return null;
        });
        aguardar(() -> fechoAnalise.lookup("#page-load-status") == null);
        naInterface(() -> {
            ComboBox<?> periodos = (ComboBox<?>) fechoAnalise.lookup("#close-period");
            assertEquals(java.time.YearMonth.now(), periodos.getValue());
            assertTrue(fechoAnalise.lookup("#close-month").isDisabled());
            assertTrue(fechoAnalise.lookup("#close-year").isDisabled());
            String primeiroDia = LocalDate.now().plusMonths(1).withDayOfMonth(1)
                    .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu"));
            assertTrue(fechoAnalise.lookupAll("#close-month-card .label").stream()
                    .anyMatch(no -> ((Label) no).getText().contains(primeiroDia)));
            periodos.getSelectionModel().select(1);
            return null;
        });
        aguardar(() -> fechoAnalise.lookup("#page-load-status") == null);
        naInterface(() -> {
            assertFalse(fechoAnalise.lookup("#close-month").isDisabled());
            assertTrue(fechoAnalise.lookup("#reopen-month").isDisabled());
            return null;
        });
        BorderPane historico = carregar("movimentos", vista -> movimentos.ligarHistorico(vista, ecra -> {}));
        naInterface(() -> {
            BarChart<?, ?> grafico = (javafx.scene.chart.BarChart<?, ?>) historico.lookup("#movement-plot .bar-chart");
            assertEquals(2, grafico.getData().size());
            assertEquals("Gastos", grafico.getData().get(1).getName());
            Data<?, ?> gasto = grafico.getData().get(1).getData().get(0);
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
            Button linha = (Button) historico.lookup("#movement-rows .history-row");
            assertTrue(linha.getAccessibleHelp().contains("Loja"));
            linha.fire();
            return null;
        });
        BorderPane detalhe = carregar("movimento-detalhe", vista -> movimentos.ligarDetalhe(vista, ecra -> {}));
        naInterface(() -> {
            assertEquals("Autor · Teste Local", ((Label) detalhe.lookup("#movement-detail-author")).getText());
            assertTrue(((Label) detalhe.lookup("#movement-detail-commercial")).getText().contains("Loja"));
            Button remover = (Button) detalhe.lookup("#movement-risk #movement-remove");
            assertEquals("Desativar movimento", remover.getText());
            assertTrue(remover.getStyleClass().contains("danger-button"));
            var aviso = new Alert(Alert.AlertType.CONFIRMATION);
            ControlosView.prepararConfirmacao(detalhe, aviso, "Confirmar");
            ControlosView.destacarPerigo(aviso, "Cancelar convite");
            var painel = aviso.getDialogPane();
            assertTrue(((Button) painel.lookupButton(ButtonType.CANCEL)).isDefaultButton());
            assertEquals("Voltar", ((Button) painel.lookupButton(ButtonType.CANCEL)).getText());
            assertFalse(((Button) painel.lookupButton(ButtonType.OK)).isDefaultButton());
            assertTrue(painel.lookupButton(ButtonType.OK).getStyleClass().contains("danger-button"));
            return null;
        });
    }

    private void verificarTrocaDeAgregado(ContaController conta, Rubrica agua) throws Exception {
        MovimentosController movimentos = new MovimentosController(conta);
        AgregadosController grupos = new AgregadosController(conta, movimentos, new OrcamentosController(movimentos));
        AgregadoService servico = conta.servicos().agregados();
        Agregado primeiro = servico.criarAgregadoPersistido("Primeira casa").getAgregado();
        new MovimentoService(conta.autenticacao()).registarMovimento(primeiro, agua,
                new java.math.BigDecimal("27.50"), java.time.LocalDate.now(), "Água", null, true);
        BorderPane inicial = carregar("agregado", vista -> grupos.ligar(vista, "group", ecra -> {}));
        naInterface(() -> {
            assertEquals(primeiro.getId(), movimentos.partilhado().getAgregado().getId());
            assertTrue(((Label) inicial.lookup("#dashboard-balance")).getText().contains("-27,50"));
            assertNotNull(inicial.lookup("#dashboard-plot .bar-chart"));
            assertNotNull(inicial.lookup("#dashboard-period"));
            assertTrue(inicial.lookup("#recent-activity .transaction").getAccessibleText().contains("Teste Local"));
            return null;
        });
        Agregado segundo = servico.criarAgregadoPersistido("Segunda casa").getAgregado();
        CompletableFuture<String> destino = new CompletableFuture<String>();
        BorderPane painel = carregar("agregado", vista -> grupos.ligar(vista, "group", destino::complete));
        naInterface(() -> {
            ComboBox<?> gruposAtivos = (ComboBox<?>) painel.lookup("#group-selector");
            assertEquals(2, gruposAtivos.getItems().size());
            assertEquals("Primeira casa", gruposAtivos.getValue().toString());
            gruposAtivos.getSelectionModel().select(1 - gruposAtivos.getSelectionModel().getSelectedIndex());
            assertEquals(segundo.getId(), movimentos.partilhado().getAgregado().getId());
            return null;
        });
        assertEquals("group", destino.get(5, TimeUnit.SECONDS));
        BorderPane outro = carregar("agregado", vista -> grupos.ligar(vista, "group", ecra -> {}));
        naInterface(() -> {
            assertEquals("Segunda casa", ((ComboBox<?>) outro.lookup("#group-selector")).getValue().toString());
            assertTrue(((Label) outro.lookup("#dashboard-balance")).getText().startsWith("0,00"));
            return null;
        });

        // A segunda casa está ativa. A escolha de destino não deve apagar a fatura.
        CompletableFuture<String> confirmado = new CompletableFuture<String>();
        BorderPane form = carregar("registar-movimento", v -> {
            ValidacaoCampos.configurarData(v, "movement-date", null);
            movimentos.ligarFormulario(v, confirmado::complete);
        });
        @SuppressWarnings("unchecked")
        var casa = naInterface(() -> (ComboBox<com.gestaofinanceira.model.membro.Membro>) form.lookup("#movement-destination"));
        @SuppressWarnings("unchecked")
        var rubrica = naInterface(() -> (ComboBox<Rubrica>) form.lookup("#movement-rubric"));
        TextField nif = naInterface(() -> (TextField) form.lookup("#supplier-nif"));
        TextField nome = naInterface(() -> (TextField) form.lookup("#movement-commercial-name"));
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
            Membro pessoal = casa.getItems().stream().filter(membro -> conta.membroPersistido().getId().equals(membro.getId()))
                    .findFirst().orElseThrow();
            Membro familia = casa.getItems().stream().filter(membroDaLista -> primeiro.getId().equals(membroDaLista.getAgregado().getId()))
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
            rubrica.setValue(rubrica.getItems().stream().filter(rubricaDaLista -> "Roupa e calçado".equals(rubricaDaLista.getNome()))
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
        MovimentoDaoImpl dao = conta.servicos().movimentoDao;
        Movimento compra = dao.listarPorAgregado(primeiro.getId()).stream()
                .filter(movimento -> "Escolha de destino".equals(movimento.getDescricao())).findFirst().orElseThrow();
        assertEquals("503630330", compra.getFornecedor().getNif());
        assertEquals("Loja escolhida", compra.getNomeComercial());
        assertEquals("Roupa e calçado", compra.getRubrica().getNome());
        assertTrue(dao.listarPorAgregado(conta.membroPersistido().getAgregado().getId()).stream()
                .noneMatch(movimentoDaLista -> "Escolha de destino".equals(movimentoDaLista.getDescricao())));
        assertTrue(dao.listarPorAgregado(segundo.getId()).stream()
                .noneMatch(m -> "Escolha de destino".equals(m.getDescricao())));
        verificarDivisaoNoFormulario(conta, primeiro);
        verificarConviteInfantil(conta, primeiro);
        verificarPropostaRecebida(conta, primeiro, agua);
    }

    @SuppressWarnings("unchecked")
    private void verificarDivisaoNoFormulario(ContaController conta, Agregado familia) throws Exception {
        MovimentosController movimentos = new MovimentosController(conta);
        BorderPane form = carregar("registar-movimento", v -> movimentos.ligarFormulario(v, e -> fail(e)));
        Node opcoes = naInterface(() -> {
            ((ComboBox<String>) form.lookup("#movement-type")).setValue(TipoRubrica.GASTO);
            ((TextField) form.lookup("#movement-amount")).setText("60,01");
            ComboBox<Membro> destino = (ComboBox<Membro>) form.lookup("#movement-destination");
            destino.setValue(destino.getItems().stream().filter(m -> familia.getId().equals(m.getAgregado().getId()))
                    .findFirst().orElseThrow());
            TitledPane painel = (TitledPane) form.lookup("#movement-options");
            painel.setExpanded(true);
            Node conteudo = painel.getContent();
            ((CheckBox) conteudo.lookup("#movement-share-toggle")).fire();
            assertTrue(conteudo.lookup("#movement-split-panel").isManaged());
            assertFalse(conteudo.lookup("#movement-repeat-panel").isManaged());
            return conteudo;
        });
        aguardar(() -> opcoes.lookup("#split-rows .check-box") != null);
        naInterface(() -> {
            Label estado = (Label) opcoes.lookup("#split-status");
            ((CheckBox) opcoes.lookup("#split-rows .check-box")).fire();
            assertTrue(estado.getText().contains("60,01"));
            ((ComboBox<String>) opcoes.lookup("#movement-split")).setValue("Por percentagem");
            TextField percentagem = (TextField) opcoes.lookup("#split-rows .text-field");
            percentagem.setText("99");
            assertTrue(estado.getText().contains("somar 100"));
            percentagem.setText("100");
            assertTrue(estado.getText().contains("60,01"));
            ((TextField) form.lookup("#movement-amount")).setText("42");
            assertTrue(estado.getText().contains("42,00"));
            ComboBox<Membro> destino = (ComboBox<Membro>) form.lookup("#movement-destination");
            destino.setValue(destino.getItems().stream().filter(m -> conta.membroPersistido().getId().equals(m.getId()))
                    .findFirst().orElseThrow());
            assertFalse(((CheckBox) opcoes.lookup("#movement-share-toggle")).isSelected());
            assertFalse(opcoes.lookup("#movement-split-panel").isManaged());
            assertTrue(opcoes.lookup("#movement-repeat-panel").isManaged());
            assertNull(opcoes.lookup("#split-rows .check-box"));
            return null;
        });
    }

    private void verificarEstadoEntrada(ContaController conta, Agregado gerido, String presente, String ausente) throws Exception {
        MovimentosController movimentos = new MovimentosController(conta);
        if (gerido != null) {
            var detalhe = conta.servicos().agregados().consultarAgregadoPersistido(gerido.getId());
            movimentos.selecionarAgregado(detalhe.getGestorAtivo());
        }
        AgregadosController grupos = new AgregadosController(conta, movimentos, new OrcamentosController(movimentos));
        BorderPane vista = carregar("membros", v -> grupos.ligar(v, "membros", ecra -> {}));
        naInterface(() -> {
            assertNotNull(vista.lookup(presente), presente);
            assertNull(vista.lookup(ausente), ausente);
            if (presente.startsWith(".manager")) assertNotNull(vista.lookup(".active-member"));
            if (presente.startsWith(".entry")) assertNull(vista.lookup(".active-member"));
            return null;
        });
    }

    private void verificarEmailsDosConvites(ContaController gestor, Agregado casa, String emailCrianca) throws Exception {
        MovimentosController movimentos = new MovimentosController(gestor);
        movimentos.selecionarAgregado(gestor.servicos().agregados().consultarAgregadoPersistido(casa.getId()).getGestorAtivo());
        AgregadosController grupos = new AgregadosController(gestor, movimentos, new OrcamentosController(movimentos));
        BorderPane vista = carregar("membros", v -> grupos.ligar(v, "membros", ecra -> {}));
        naInterface(() -> {
            assertEquals("Adulto", ((ComboBox<?>) vista.lookup("#member-role")).getValue());
            return null;
        });
        verificarAvisoConvite(vista, "sem-conta@example.net", "Esta conta não existe.");
        naInterface(() -> {
            ((ComboBox<?>) vista.lookup("#member-role")).getSelectionModel().select(1);
            assertFalse(vista.lookup("#invite-status").isVisible());
            return null;
        });
        verificarAvisoConvite(vista, gestor.sessao().orElseThrow().getUtilizador().getEmail(),
                "Este e-mail já pertence a uma conta de adulto. Usa outro e-mail.");
        verificarAvisoConvite(vista, emailCrianca,
                "Este e-mail já pertence a uma conta de criança. Usa outro e-mail.");
    }

    private void verificarAvisoConvite(BorderPane vista, String email, String aviso) throws Exception {
        naInterface(() -> {
            ((TextField) vista.lookup("#invite-email")).setText(email);
            assertFalse(vista.lookup("#invite-status").isVisible());
            ((Button) vista.lookup("#invite-send")).fire();
            return null;
        });
        aguardar(() -> !vista.isDisabled());
        naInterface(() -> {
            Label estado = (Label) vista.lookup("#invite-status");
            assertEquals(aviso, estado.getText());
            assertTrue(estado.isVisible() && estado.isManaged());
            assertTrue(estado.getStyleClass().contains("feedback-error"));
            assertFalse(vista.lookup("#invite-send").isDisabled());
            return null;
        });
    }

    private void verificarPropostaRecebida(ContaController gestor, Agregado casa, Rubrica categoria) throws Exception {
        ContaController convidado = new ContaController();
        convidado.ativarPersistencia();
        String email = "proposta@example.net";
        convidado.autenticacao().registarContaPersistida("Convidado", email, "SenhaFicticia123!");
        entrar(convidado, email);
        TemplateNotificacao modelo = new TemplateNotificacao(new TipoNotificacao("Convite", "Teste"),
                "Convite", "{gestor}");
        EmailConvite simulado = new EmailConvite((destino, template, valores) -> {}, modelo);
        Long convite = GerirConvitesService.paraMySql(gestor.autenticacao(), simulado)
                .convidarAdultoPersistido(casa.getId(), email).conviteId();
        var convites = GerirConvitesService.paraMySql(convidado.autenticacao(), simulado);
        verificarEstadoEntrada(convidado, null, ".invite-received", ".entry-awaiting-budget");
        verificarEstadoEntrada(gestor, casa, ".invite-sent", ".manager-awaiting-budget");
        convites.responderConvitePersistido(convite, true);
        assertThrows(SecurityException.class, () -> convites.consultarCaixa(casa.getId()));
        verificarEstadoEntrada(convidado, null, ".entry-awaiting-budget", ".invite-received");
        verificarEstadoEntrada(gestor, casa, ".manager-awaiting-budget", ".manager-awaiting-answer");
        OrcamentoService planos = new OrcamentoService(gestor.autenticacao());
        OrcamentoAnual plano = planos.criarOrcamento(casa.getId(), java.time.Year.now().getValue());
        planos.adicionarLinha(plano.getId(), categoria.getId(), new java.math.BigDecimal("360.00"));
        planos.confirmarOrcamento(plano.getId());
        verificarEstadoEntrada(convidado, null, ".entry-review-budget", ".entry-awaiting-budget");
        verificarEstadoEntrada(gestor, casa, ".manager-awaiting-answer", ".manager-awaiting-budget");

        MovimentosController movimentos = new MovimentosController(convidado);
        PropostasController propostas = new PropostasController(movimentos, new OrcamentosController(movimentos));
        CompletableFuture<String> destino = new CompletableFuture<>();
        BorderPane lista = carregar("propostas", v -> propostas.ligar(v, "propostas", "budget", destino::complete));
        naInterface(() -> {
            lista.lookupAll(".button").stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(b -> b.getText().equals("Ver proposta · " + casa.getNome() + " · " + plano.getAno())).findFirst().orElseThrow().fire();
            return null;
        });
        assertEquals("proposta-detalhe", destino.get(5, TimeUnit.SECONDS));
        BorderPane detalhe = carregar("proposta-detalhe", v -> propostas.ligar(v, "proposta-detalhe", "propostas", e -> {}));
        aguardar(() -> detalhe.lookup("#proposal-actions .button") != null);
        naInterface(() -> {
            Node corpo = detalhe.lookup(".page-body");
            assertEquals(List.of("Aceitar proposta", "Recusar proposta"),
                    ((FlowPane) corpo.lookup("#proposal-actions")).getChildren().stream()
                            .map(n -> ((Button) n).getText()).toList());
            assertNull(corpo.lookup(".text-field"));
            assertEquals(1, corpo.lookupAll(".combo-box").size());
            ComboBox<?> periodo = (ComboBox<?>) corpo.lookup(".combo-box");
            assertEquals(13, periodo.getItems().size());
            assertEquals("Janeiro", periodo.getItems().get(1));
            verificarLinhaProposta(corpo, categoria.getNome(), "360,00");
            periodo.getSelectionModel().select(1);
            verificarLinhaProposta(corpo, categoria.getNome(), "30,00");
            return null;
        });
    }

    private static <T> String periodoSelecionado(ComboBox<T> seletor) {
        return seletor.getConverter().toString(seletor.getValue());
    }

    private static void verificarLinhaProposta(Node corpo, String categoria, String valor) {
        assertTrue(corpo.lookupAll(".budget-row").stream().anyMatch(linha -> {
            List<String> campos = linha.lookupAll(".label").stream().map(no -> ((Label) no).getText()).toList();
            return campos.contains(categoria) && campos.stream().anyMatch(c -> c.startsWith(valor) && c.endsWith("€"));
        }));
    }

    private void verificarConviteInfantil(ContaController gestor, Agregado casa) throws Exception {
        TemplateNotificacao modelo = new TemplateNotificacao(new TipoNotificacao("Convite", "Teste"),
                "Convite", "{gestor}");
        EmailConvite simulado = new EmailConvite((destino, template, valores) -> {}, modelo);
        String email = "crianca@example.net";
        GerirConvitesService.paraMySql(gestor.autenticacao(), simulado)
                .convidarCriancaPersistida(casa.getId(), "Criança", email, "SenhaFicticia123!");
        verificarEmailsDosConvites(gestor, casa, email);
        ContaController crianca = new ContaController();
        crianca.ativarPersistencia();
        entrar(crianca, email);
        MovimentosController movimentos = new MovimentosController(crianca);
        AgregadosController grupos = new AgregadosController(crianca, movimentos, new OrcamentosController(movimentos));
        BorderPane vista = carregar("membros", v -> grupos.ligar(v, "membros", ecra -> {}));
        naInterface(() -> {
            List<String> acoes = vista.lookupAll(".button").stream().filter(Button.class::isInstance)
                    .map(no -> ((Button) no).getText()).toList();
            assertTrue(acoes.contains("Aceitar"));
            assertTrue(acoes.contains("Recusar"));
            assertFalse(acoes.contains("Rascunhos e propostas"));
            assertFalse(acoes.contains("Propostas recebidas"));
            assertNotNull(vista.lookup(".invite-received"));
            assertNull(vista.lookup(".entry-awaiting-budget"));
            assertNull(vista.lookup(".entry-review-budget"));
            return null;
        });
    }

    private void verificarNovaTentativa() throws Exception {
        AtomicBoolean primeira = new java.util.concurrent.atomic.AtomicBoolean(true);
        BorderPane painel = naInterface(() -> {
            Label conteudo = new Label("Exemplo");
            BorderPane vista = new BorderPane(conteudo);
            new Scene(vista);
            ControlosView.carregarPagina(vista, () -> {
                if (primeira.getAndSet(false)) throw new IllegalStateException("Leitura interrompida.");
                return "Recuperado";
            }, conteudo::setText);
            assertFalse(conteudo.isVisible());
            ScrollPane scroll = new ScrollPane(vista.getCenter());
            vista.setCenter(scroll);
            vista.applyCss();
            return vista;
        });
        aguardar(() -> painel.lookup("#page-retry") != null);
        naInterface(() -> { ((Button) painel.lookup("#page-retry")).fire(); return null; });
        aguardar(() -> painel.lookup("#page-load-status") == null);
        naInterface(() -> {
            StackPane camada = (StackPane) ((ScrollPane) painel.getCenter()).getContent();
            assertEquals(1, camada.getChildren().size());
            Label resultado = (Label) camada.getChildren().get(0);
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
        try (Connection base = DriverManager.getConnection(url, "sa", "");
             Statement sql = base.createStatement();
             InputStream dados = getClass().getResourceAsStream("/persistencia-isolada.sql")) {
            for (String instrucao : new String(dados.readAllBytes(), StandardCharsets.UTF_8).split(";")) {
                if (!instrucao.isBlank()) sql.execute(instrucao);
            }
            for (String id : new String[]{"login", "register"}) {
                DatabaseConnection.configure("jdbc:h2:mem:ausente;IFEXISTS=TRUE", "sa", "");
                BorderPane vista = naInterface(() -> {
                    boolean entrar = id.equals("login");
                    BorderPane painel = FXMLLoader.load(getClass().getResource(entrar ? "entrar.fxml" : "criar-conta.fxml"));
                    ContaController conta = new ContaController();
                    conta.ativarPersistencia();
                    if (entrar) conta.ligarEntrada(painel, ecra -> {});
                    else conta.ligarRegisto(painel, ecra -> {});
                    ((TextField) painel.lookup("#" + id + "-email")).setText("teste@example.invalid");
                    return painel;
                });
                Button repetir = naInterface(() -> (Button) vista.lookup("#verificar-ligacao"));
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
            verificarCamposConta();
            verificarRubricas();
            verificarRascunhoLocal(url);
            verificarNovaTentativa();
            naInterface(() -> {
                TextField nif = new TextField();
                VBox caixa = new VBox(nif);
                ValidacaoCampos.configurarNifPessoal(nif);
                nif.replaceText(0, 0, "5094420130");
                assertTrue(nif.getText().isEmpty());
                assertTrue(caixa.getChildren().get(1).isVisible());
                nif.replaceText(0, 0, "509442013");
                assertFalse(caixa.getChildren().get(1).isVisible());
                return null;
            });
            CountDownLatch libertar = new CountDownLatch(1);
            AtomicBoolean anterior = new java.util.concurrent.atomic.AtomicBoolean();
            CountDownLatch terminou = new CountDownLatch(1);
            naInterface(() -> {
                BorderPane pagina = new BorderPane(new VBox());
                Scene cena = new Scene(pagina);
                ControlosView.carregarPagina(pagina, () -> libertar.await(3, TimeUnit.SECONDS), x -> anterior.set(true));
                assertFalse(pagina.isDisabled());
                BorderPane outra = new BorderPane(new VBox());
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
