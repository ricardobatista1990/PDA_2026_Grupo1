package com.gestaofinanceira.view;

import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.service.AgregadoService;
import com.gestaofinanceira.config.IntegracoesConfig;
import com.gestaofinanceira.diagnostico.VerificarBaseDados;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import javax.imageio.ImageIO;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TextField;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.text.Font;
import javafx.stage.Screen;
import javafx.stage.Stage;

public final class AplicacaoPda extends Application {
    private static final Map<String, String> ECRAS = Map.ofEntries(
            Map.entry("dashboard", "preview.fxml"),
            Map.entry("movements", "movimentos.fxml"),
            Map.entry("budget", "orcamento.fxml"),
            Map.entry("goals", "objetivos.fxml"),
            Map.entry("analysis", "analise.fxml"),
            Map.entry("group", "agregado.fxml"),
            Map.entry("settings", "definicoes.fxml"),
            Map.entry("help", "ajuda.fxml"),
            Map.entry("entrar", "entrar.fxml"),
            Map.entry("criar-conta", "criar-conta.fxml"),
            Map.entry("recuperar-senha", "recuperar-senha.fxml"),
            Map.entry("perfil", "perfil.fxml"),
            Map.entry("notifications", "notificacoes.fxml"),
            Map.entry("membros", "membros.fxml"),
            Map.entry("propostas", "propostas.fxml"),
            Map.entry("proposta-detalhe", "proposta-detalhe.fxml"),
            Map.entry("proposta-criar", "proposta-criar.fxml"),
            Map.entry("orcamento-detalhe", "orcamento-detalhe.fxml"),
            Map.entry("registar-movimento", "registar-movimento.fxml"),
            Map.entry("movimento-detalhe", "movimento-detalhe.fxml"),
            Map.entry("fecho", "fecho.fxml"),
            Map.entry("rubricas", "rubricas.fxml"),
            Map.entry("orcamento-exportar", "orcamento-exportar.fxml"),
            Map.entry("ocr-preview", "ocr-preview.fxml"),
            Map.entry("integracoes", "integracoes.fxml"),
            Map.entry("utilizadores-admin", "utilizadores-admin.fxml"));

    private final ContaController conta = new ContaController();
    private final AjudaController ajuda = new AjudaController();
    private final MovimentosController movimentos = new MovimentosController(conta);
    private final OrcamentosController orcamentos = new OrcamentosController(movimentos);
    private final PropostasController propostas = new PropostasController(movimentos, orcamentos);
    private final AgregadosController agregados = new AgregadosController(conta, movimentos, orcamentos);
    private FileChannel canalInstancia;
    private boolean modoVerificacao;
    private boolean demonstracao;
    private BorderPane vistaAtiva;
    private String ecraAtivo;
    private boolean contextoAgregado;
    private String movimentoSelecionado = "movement-row-market";
    private final LayoutResponsivo layoutResponsivo = new LayoutResponsivo();
    private static final Map<String, MovimentoDemo> MOVIMENTOS_DEMO = Map.ofEntries(
            Map.entry("movement-row-market", new MovimentoDemo("Mercado Central", TipoRubrica.GASTO, "17 nov 2026", "−42,50 €", "Alimentação", "Sem anexo", "Não partilhada")),
            Map.entry("dashboard-transaction-market", new MovimentoDemo("Mercado Central", TipoRubrica.GASTO, "17 nov 2026", "−42,50 €", "Alimentação", "Sem anexo", "Não partilhada")),
            Map.entry("movement-row-salary", new MovimentoDemo("Salário", TipoRubrica.RENDIMENTO, "15 nov 2026", "+1.200,00 €", "Trabalho", "Sem anexo", "Não partilhada")),
            Map.entry("dashboard-transaction-salary", new MovimentoDemo("Salário", TipoRubrica.RENDIMENTO, "15 nov 2026", "+1.200,00 €", "Trabalho", "Sem anexo", "Não partilhada")),
            Map.entry("movement-row-transport", new MovimentoDemo("Transportes", TipoRubrica.GASTO, "12 nov 2026", "−18,00 €", "Transportes", "Sem anexo", "Não partilhada")),
            Map.entry("movement-row-subscription", new MovimentoDemo("Subscrição", TipoRubrica.GASTO, "10 nov 2026", "−9,99 €", "Serviços", "Sem anexo", "Não partilhada")),
            Map.entry("shared-expense-market", new MovimentoDemo("Compras para casa", TipoRubrica.GASTO, "18 nov 2026", "−60,00 €", "Habitação", "Sem anexo", "Partilhada · Ana · Pendente")),
            Map.entry("shared-expense-home", new MovimentoDemo("Luz e água", TipoRubrica.GASTO, "16 nov 2026", "−96,00 €", "Habitação", "Sem anexo", "Partilhada · Ryan · Aceite")));

    private record MovimentoDemo(
            String name, String type, String date, String amount, String category, String document, String sharing) { }

    @Override
    public void init() throws IOException {
        modoVerificacao = getParameters().getRaw().contains("--check");
        if (modoVerificacao) {
            return;
        }

        Path pasta = Path.of(System.getProperty("user.home"), ".pda-margem");
        Files.createDirectories(pasta);
        FileChannel canal = FileChannel.open(pasta.resolve("instancia.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            if (canal.tryLock() != null) {
                canalInstancia = canal;
            }
        } finally {
            if (canalInstancia == null) {
                canal.close();
            }
        }
    }

    @Override
    public void stop() throws IOException {
        if (canalInstancia != null) {
            // Ao fechar o canal, o sistema liberta a exclusividade para a próxima abertura.
            canalInstancia.close();
        }
    }

    @Override
    public void start(Stage stage) throws IOException {
        if (!modoVerificacao && canalInstancia == null) {
            System.out.println("A aplicação Margem — PDA já está aberta. Usa a janela que está em execução.");
            Platform.exit();
            return;
        }
        demonstracao = modoVerificacao || getParameters().getRaw().contains("--preview");
        if (!demonstracao && !getParameters().getRaw().contains("--memoria")) {
            conta.ativarPersistencia();
        }
        carregarFontes();

        var screen = Screen.getPrimary().getVisualBounds();
        boolean mac = System.getProperty("os.name").startsWith("Mac");
        double width = Math.min(1440, screen.getWidth() - 32);
        double height = Math.min(900, screen.getHeight() - 48);
        if (mac) {
            // Reserve espaço à esquerda para as janelas recentes do macOS.
            width = Math.min(1360, Math.min(screen.getWidth() - 124, height * 16 / 9));
            height = width * 9 / 16;
        }
        stage.setMinWidth(650);
        stage.setMinHeight(400);
        stage.setTitle(demonstracao ? "PDA — Pré-visualização da View" : "Margem — PDA");
        if (com.gestaofinanceira.dao.DatabaseConnection.demonstracaoLocal()) {
            stage.setTitle("Margem — Demonstração local");
        }
        if (modoVerificacao) {
            verificarEcras();
            Platform.runLater(Platform::exit);
            return;
        }

        var scene = new Scene(new VBox(), width, height);
        String initialScreen = getParameters().getNamed().getOrDefault("screen", demonstracao ? "dashboard" : "entrar");
        mostrarEcra(initialScreen, scene);
        scene.widthProperty().addListener((observable, oldWidth, newWidth) ->
                layoutResponsivo.atualizar(vistaAtiva, ecraAtivo, newWidth.doubleValue()));
        scene.heightProperty().addListener((observable, oldHeight, newHeight) ->
                layoutResponsivo.atualizarAltura(vistaAtiva, newHeight.doubleValue()));
        stage.setScene(scene);
        stage.show();
        if (mac) {
            stage.setX(screen.getMaxX() - stage.getWidth() - 24);
            stage.setY(screen.getMinY() + (screen.getHeight() - stage.getHeight()) / 2);
        }
    }

    private void mostrarEcra(String nomeEcra, Scene scene) throws IOException {
        boolean autenticado = conta.sessao().isPresent();
        if (!demonstracao && autenticado && nomeEcra.equals("fecho") && (conta.administrador()
                || !movimentos.gestorAtual() || !preferenciaFecho().ativa())) {
            nomeEcra = "settings";
        }
        if (!demonstracao && !autenticado) {
            contextoAgregado = false;
            movimentos.selecionarAgregado(null);
            orcamentos.limparPeriodo();
            propostas.limpar();
        }
        if (!demonstracao && nomeEcra.equals("movimento-detalhe") && !movimentos.temSelecao()) {
            nomeEcra = "movements";
        }
        if (!demonstracao && !autenticado && !List.of("entrar", "criar-conta", "recuperar-senha", "help").contains(nomeEcra)) {
            nomeEcra = "entrar";
        }
        if (!demonstracao && autenticado && conta.usaPersistencia()) {
            if (conta.administrador() && !List.of("settings", "perfil", "help", "rubricas",
                    "integracoes", "utilizadores-admin").contains(nomeEcra)) {
                nomeEcra = "utilizadores-admin";
            } else if (nomeEcra.equals("dashboard") && !conta.temPessoal()) {
                nomeEcra = conta.inicio();
            }
            if (nomeEcra.equals("dashboard") && contextoAgregado) {
                movimentos.selecionarAgregado(null);
            }
        }
        String resource = ECRAS.get(nomeEcra);
        if (resource == null) {
            throw new IllegalArgumentException("Ecrã desconhecido: " + nomeEcra);
        }

        var location = Objects.requireNonNull(getClass().getResource(resource));
        BorderPane view = FXMLLoader.load(location);
        if (nomeEcra.equals("dashboard")) {
            contextoAgregado = false;
        } else if (nomeEcra.equals("group") || nomeEcra.equals("membros")) {
            contextoAgregado = true;
        }
        if (demonstracao && nomeEcra.equals("dashboard")) {
            painelDemo(view);
        }
        if (nomeEcra.equals("movimento-detalhe") && conta.usaPersistencia()) {
            contextoAgregado = movimentos.partilhado() != null;
        }
        if (contextoAgregado) {
            definirContextoAgregado(view);
            view.getStyleClass().add("agregado");
        }
        configurarControlos(view);
        if (demonstracao) {
            preencherGraficosDemo(view);
        }
        if (demonstracao && nomeEcra.equals("movimento-detalhe")) {
            preencherDetalheMovimento(view);
        }
        desativarAcoesSemLigacao(view);

        vistaAtiva = view;
        ecraAtivo = nomeEcra;
        definirTitulo(view, nomeEcra);
        marcarNavegacao(view, nomeEcra);
        ligarNavegacao(view, scene);
        if (demonstracao && nomeEcra.equals("membros")) {
            ligarSelecaoMembro(view);
        }
        if (!demonstracao) {
            ligarEcra(view, nomeEcra, scene, autenticado);
            if (autenticado && !conta.administrador() && List.of("settings", "movements", "analysis", "budget").contains(nomeEcra)) {
                preferenciaFecho().ligar(view, nomeEcra, movimentos.gestorAtual());
            } else if (view.lookup("#settings-close-section") instanceof VBox bloco) {
                bloco.setVisible(false);
                bloco.setManaged(false);
            }
            if (autenticado) {
                String nome = conta.sessao().orElseThrow().getUtilizador().getNome();
                definirTexto(view, ".avatar", nome.substring(0, 1).toUpperCase(java.util.Locale.ROOT));
                if (contextoAgregado && movimentos.partilhado() != null) {
                    definirTexto(view, "#context-subtitle", movimentos.partilhado().getAgregado().getNome());
                }
            }
        }
        layoutResponsivo.atualizar(vistaAtiva, ecraAtivo, scene.getWidth());
        layoutResponsivo.atualizarAltura(vistaAtiva, scene.getHeight());

        if (view.getLeft() != null) {
            ScrollPane sidebarScroll = new ScrollPane(view.getLeft());
            sidebarScroll.setFitToWidth(true);
            sidebarScroll.setFitToHeight(true);
            sidebarScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            sidebarScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
            sidebarScroll.setPrefWidth(((VBox) sidebarScroll.getContent()).getPrefWidth());
            sidebarScroll.getStyleClass().add("sidebar-scroll");
            view.setLeft(sidebarScroll);
        }

        Node pageContent = view.getCenter();
        var scroll = new ScrollPane(pageContent);
        scroll.setFitToWidth(true);
        // Só os formulários de acesso precisam de ficar centrados na vertical.
        // Nas restantes páginas, as listas determinam a altura do conteúdo.
        scroll.setFitToHeight(pageContent.lookup("#auth-shell") != null);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.getStyleClass().add("page-scroll");
        view.setCenter(scroll);
        scene.setRoot(view);
        // O ScrollPane só coloca o conteúdo na árvore visual quando o CSS é aplicado.
        // Uma consulta rápida pode terminar antes do primeiro desenho da janela.
        view.applyCss();
        for (Node campo : pageContent.lookupAll(".soft-field")) {
            if (campo.getParent() instanceof VBox caixa) {
                int indice = caixa.getChildren().indexOf(campo);
                if (indice > 0 && caixa.getChildren().get(indice - 1) instanceof Label rotulo) {
                    rotulo.setLabelFor(campo);
                }
            }
        }
        if (!demonstracao && pageContent.lookup("#auth-shell") != null) {
            Platform.runLater(() -> {
                if (scene.getRoot() != view) return;
                if (view.lookup("#login-email") instanceof TextField email && !email.getText().isEmpty()) {
                    view.lookup("#login-password").requestFocus();
                } else if (view.lookup(".soft-field") instanceof TextField campo) {
                    campo.requestFocus();
                }
            });
        }
    }

    private void ligarEcra(BorderPane vista, String ecra, Scene cena, boolean autenticado) {
        java.util.function.Consumer<String> navegar = destino -> this.navegar(destino, cena);
        if (contextoAgregado && movimentos.partilhado() == null && List.of("movements", "registar-movimento", "movimento-detalhe", "analysis",
                "budget", "orcamento-detalhe", "orcamento-exportar", "ocr-preview", "fecho", "goals").contains(ecra)) {
            if (conta.usaPersistencia()) {
                agregados.pedirSelecao(vista, navegar);
            } else {
                mostrarIndisponivel(vista, ecra);
            }
            return;
        }
        switch (ecra) {
            case "propostas", "proposta-detalhe", "proposta-criar" -> {
                if (conta.usaPersistencia()) propostas.ligar(vista, ecra, navegar);
                else mostrarIndisponivel(vista, ecra);
            }
            case "group", "membros" -> {
                if (conta.usaPersistencia()) agregados.ligar(vista, ecra, navegar);
                else mostrarIndisponivel(vista, ecra);
            }
            case "utilizadores-admin" -> {
                if (conta.usaPersistencia() && conta.administrador()) new AdministracaoController(conta).ligar(vista);
                else mostrarIndisponivel(vista, ecra);
            }
            case "entrar" -> {
                if (autenticado) {
                    var voltar = (Button) vista.lookup("#login-submit");
                    voltar.setText("Voltar à sessão");
                    ControlosView.acao(voltar, () -> navegar.accept("dashboard"));
                    vista.lookup("#login-email").setDisable(true);
                    vista.lookup("#login-password").setDisable(true);
                    vista.lookup("#go-criar-conta").setDisable(true);
                } else {
                    conta.ligarEntrada(vista, navegar);
                }
            }
            case "criar-conta" -> conta.ligarRegisto(vista, navegar);
            case "notifications" -> {
                definirTexto(vista, "#page-subtitle", "Histórico de avisos da tua conta");
                movimentos.ligarNotificacoes(vista);
            }
            case "perfil" -> {
                ligarSaida(vista, navegar);
                definirTexto(vista, "#page-subtitle", conta.usaPersistencia()
                        ? "Dados pessoais e acesso à conta" : "Dados da conta nesta execução");
                conta.ligarPerfil(vista, navegar);
            }
            case "help" -> {
                if (!autenticado) {
                    vista.setLeft(null);
                    Node atalhos = vista.lookup(".page-header-actions");
                    atalhos.setManaged(false);
                    atalhos.setVisible(false);
                    definirTexto(vista, "#page-subtitle", "Respostas rápidas e formas de pedir apoio");
                }
                ajuda.ligar(vista, conta);
            }
            case "movements" -> {
                movimentos.ligarHistorico(vista, navegar);
                ControlosView.acao((Button) vista.lookup("#go-fecho"), () -> {
                    orcamentos.selecionarMesAtual();
                    navegar.accept("fecho");
                });
            }
            case "registar-movimento" -> movimentos.ligarFormulario(vista, navegar);
            case "movimento-detalhe" -> movimentos.ligarDetalhe(vista, navegar);
            case "ocr-preview" -> {
                if (movimentos.temFaturaParaRever()) {
                    movimentos.ligarLeitura(vista, navegar);
                } else {
                    mostrarIndisponivel(vista, ecra);
                }
            }
            case "dashboard" -> movimentos.ligarPainel(vista, navegar, orcamentos::linhasPessoais);
            case "analysis" -> orcamentos.ligarAnalise(vista, navegar);
            case "goals" -> movimentos.ligarPoupanca(vista, orcamentos::linhasPessoais);
            case "budget" -> orcamentos.ligarResumo(vista, navegar);
            case "orcamento-detalhe" -> orcamentos.ligarDetalhe(vista, navegar);
            case "orcamento-exportar" -> orcamentos.ligarExportacao(vista);
            case "fecho" -> orcamentos.ligarFechos(vista, navegar);
            case "settings" -> {
                definirTexto(vista, "#page-subtitle", "Preferências financeiras, avisos e segurança da conta");
                var atalho = vista.lookup(conta.administrador() ? "#go-membros" : "#go-utilizadores-admin");
                ((GridPane) atalho.getParent()).getChildren().remove(atalho);
                ligarPreferencias(vista);
                conta.ligarDesativacao(vista, navegar);
                ligarSaida(vista, navegar);
            }
            case "recuperar-senha" -> {
                if (conta.usaPersistencia()) RecuperacaoView.ligar(vista, navegar);
                else mostrarIndisponivel(vista, ecra);
            }
            case "rubricas" -> movimentos.ligarCatalogo(vista);
            case "integracoes" -> ligarIntegracoes(vista);
            default -> mostrarIndisponivel(vista, ecra);
        }
    }

    private void ligarIntegracoes(BorderPane vista) {
        definirTexto(vista, "#page-subtitle", "Configuração local de SMTP e NIF");
        var estado = (Label) vista.lookup("#integration-status");
        var verificar = (Button) vista.lookup("#integration-check");
        var ajuda = ControlosView.mensagem("");
        ajuda.setId("integration-help");
        ajuda.managedProperty().bind(ajuda.textProperty().isNotEmpty());
        ((VBox) estado.getParent()).getChildren().add(ajuda);
        var smtp = ligarServicoLocal(vista, "SMTP", ajuda,
                "Indica servidor, porta, autenticação (LOGIN, PLAIN ou XOAUTH2), STARTTLS ou SSL/TLS, "
                        + "e-mail do remetente e palavra-passe. A recuperação também requer RECUPERACAO_OTP_HMAC_SECRET no ambiente.");
        var nif = ligarServicoLocal(vista, "NIF", ajuda,
                "Indica o endereço da API nif.pt, a chave e o limite de pedidos. O segredo é opcional.");
        boolean verificarModelo = conta.usaPersistencia() && conta.administrador();
        ControlosView.acao(verificar, () -> {
            smtp.setText("A verificar…");
            nif.setText("A verificar…");
            ControlosView.executar(vista, verificar, estado, () -> {
                IntegracoesConfig.EstadoLocal local;
                try {
                    local = IntegracoesConfig.verificar();
                } catch (IllegalStateException erro) {
                    return new EstadoIntegracoes(null, "Não foi possível ler o ficheiro local de integrações.");
                }
                String modelo = verificarModelo ? VerificarBaseDados.verificarNotificacoes() : "";
                return new EstadoIntegracoes(local, modelo);
            }, resultado -> {
                if (resultado.local() == null) {
                    smtp.setText("Por verificar");
                    nif.setText("Por verificar");
                    estado.setText(resultado.modelo());
                    return;
                }
                smtp.setText(resultado.local().smtpValido() ? "Configuração válida" : "Configuração incompleta ou inválida");
                nif.setText(resultado.local().nifValido() ? "Configuração válida" : "Configuração incompleta ou inválida");
                estado.setText(("Verificação local sem contactar os serviços externos. " + resultado.modelo()).strip());
            });
        });
        verificar.fire();
    }

    private record EstadoIntegracoes(IntegracoesConfig.EstadoLocal local, String modelo) {}

    private Label ligarServicoLocal(BorderPane vista, String nome, Label ajuda, String campos) {
        for (Node no : vista.lookupAll(".data-row")) {
            if (!(no instanceof HBox linha) || linha.getChildren().stream().noneMatch(
                    filho -> filho instanceof Label etiqueta && nome.equals(etiqueta.getText()))) continue;
            var cartao = (VBox) linha.getParent();
            ((Label) cartao.getChildren().get(0)).setText("Configuração dos serviços");
            var descricao = (VBox) linha.getChildren().get(0);
            var situacao = (Label) descricao.getChildren().get(1);
            situacao.setWrapText(true);
            situacao.setId("integration-" + nome.toLowerCase(Locale.ROOT));
            var instrucoes = (Button) linha.lookup(".button");
            instrucoes.setText("Como configurar");
            ControlosView.acao(instrucoes, () -> ajuda.setText(nome + " · " + campos
                    + " Usa as variáveis de ambiente ou o ficheiro integracoes.properties na raiz do projeto. "
                    + "Consulta integracoes.properties.example e volta a verificar."));
            return situacao;
        }
        throw new IllegalStateException("Falta a linha de configuração de " + nome + ".");
    }

    private void ligarSaida(BorderPane vista, java.util.function.Consumer<String> navegar) {
        ControlosView.acao((Button) vista.lookup("#logout"), () -> {
            var aviso = new Alert(Alert.AlertType.CONFIRMATION);
            ControlosView.prepararConfirmacao(vista, aviso, "Terminar sessão");
            aviso.setTitle("Terminar sessão");
            aviso.setHeaderText("Queres terminar a sessão?");
            aviso.setContentText("As alterações que ainda não guardaste serão perdidas.");
            var sair = (Button) aviso.getDialogPane().lookupButton(ButtonType.OK);
            sair.getStyleClass().setAll("button", "logout-button");
            sair.setDefaultButton(false);
            ((Button) aviso.getDialogPane().lookupButton(ButtonType.CANCEL)).setDefaultButton(true);
            if (aviso.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
            propostas.limpar();
            conta.terminarSessao();
            contextoAgregado = false;
            movimentos.selecionarAgregado(null);
            navegar.accept("entrar");
        });
    }

    private PreferenciaFechoView preferenciaFecho() {
        var id = conta.sessao().orElseThrow().getUtilizador().getId();
        return PreferenciaFechoView.daConta(id == null ? 0L : id, conta.usaPersistencia());
    }

    private void ligarPreferencias(BorderPane vista) {
        var status = (Label) vista.lookup(".settings-status");
        var guardar = (Button) vista.lookup("#settings-save");
        for (String id : List.of("settings-worker-type", "settings-income", "budget-alert-mode",
                "budget-warning-percent", "budget-warning-euros")) {
            Node campo = vista.lookup("#" + id);
            campo.setDisable(true);
            if (campo instanceof TextField texto) texto.clear();
            if (campo instanceof ComboBox<?> escolha) escolha.setValue(null);
        }
        if (!conta.usaPersistencia() || (contextoAgregado ? movimentos.partilhado() == null : !conta.temPessoal())) {
            for (String id : List.of("#settings-fields", "#settings-save-row")) {
                var bloco = vista.lookup(id);
                bloco.setVisible(false);
                bloco.setManaged(false);
            }
            boolean escolher = conta.usaPersistencia() && !conta.administrador();
            status.setText(escolher ? "Escolhe um agregado para definir o rendimento e os avisos de orçamento."
                    : "As preferências de orçamento estão disponíveis para membros com uma participação ativa.");
            var abrir = vista.lookup("#go-group");
            abrir.setVisible(escolher);
            abrir.setManaged(escolher);
            guardar.setDisable(true);
            return;
        }
        var selecionado = movimentos.membro();
        var agregadoId = selecionado.getAgregado().getId();
        definirTexto(vista, "#page-subtitle", "Preferências · " + movimentos.nomeContexto(selecionado));
        guardar.setText("Voltar a carregar");
        ControlosView.acao(guardar, () -> ligarPreferencias(vista));
        ControlosView.executar(vista, guardar, status,
                () -> conta.servicos().agregados()
                        .consultarPreferenciasPersistidas(agregadoId, selecionado.getId()),
                dados -> preencherPreferencias(vista, guardar, status, dados));
    }

    private void preencherPreferencias(BorderPane vista, Button guardar, Label status, AgregadoService.Preferencias dados) {
        var configuracao = dados.alertas();
        var membro = configuracao.getMembro();
        var tipos = dados.tipos();
        @SuppressWarnings("unchecked")
        ComboBox<String> trabalhador = (ComboBox<String>) vista.lookup("#settings-worker-type");
        trabalhador.getItems().setAll("Não indicado");
        for (var tipo : tipos) trabalhador.getItems().add(tipo.getDesignacao());
        trabalhador.setValue(membro.getTipoTrabalhador() == null ? "Não indicado" : membro.getTipoTrabalhador().getDesignacao());
        trabalhador.setDisable(tipos.isEmpty());
        TextField rendimento = (TextField) vista.lookup("#settings-income");
        rendimento.setDisable(false);
        rendimento.setText(membro.getRendimentoMensal() == null ? ""
                : membro.getRendimentoMensal().toPlainString().replace('.', ','));

        @SuppressWarnings("unchecked")
        ComboBox<String> modo = (ComboBox<String>) vista.lookup("#budget-alert-mode");
        modo.setDisable(false);
        modo.getItems().setAll("Personalizados", "Predefinidos");
        modo.setValue(configuracao.isAtivo() ? "Personalizados" : "Predefinidos");
        modo.setAccessibleText("Limites dos avisos de orçamento");
        var campoAviso = (TextField) vista.lookup("#budget-warning-percent");
        var campoExcesso = (TextField) vista.lookup("#budget-warning-euros");
        Runnable mostrarLimites = () -> {
            boolean personalizados = "Personalizados".equals(modo.getValue());
            campoAviso.setDisable(!personalizados);
            campoExcesso.setDisable(!personalizados);
            campoAviso.setText(Integer.toString(personalizados ? configuracao.getLimiarAviso()
                    : ConfiguracaoAlertas.LIMIAR_AVISO_PREDEFINIDO));
            campoExcesso.setText(Integer.toString(personalizados ? configuracao.getLimiarExcesso()
                    : ConfiguracaoAlertas.LIMIAR_EXCESSO_PREDEFINIDO));
            status.setText(personalizados ? "Estes limites aplicam-se apenas à tua participação."
                    : "Os limites personalizados ficam guardados enquanto usas os predefinidos.");
        };
        modo.setOnAction(e -> mostrarLimites.run());
        mostrarLimites.run();
        guardar.setText("Guardar preferências");
        ControlosView.acao(guardar, () -> {
            try {
                String textoRendimento = rendimento.getText().trim().replace(',', '.');
                BigDecimal valor = textoRendimento.isEmpty() ? null : new BigDecimal(textoRendimento);
                boolean ativo = "Personalizados".equals(modo.getValue());
                int aviso = ativo ? Integer.parseInt(campoAviso.getText().trim()) : configuracao.getLimiarAviso();
                int excesso = ativo ? Integer.parseInt(campoExcesso.getText().trim()) : configuracao.getLimiarExcesso();
                var tipoEscolhido = tipos.stream().filter(tipo -> tipo.getDesignacao().equals(trabalhador.getValue()))
                        .findFirst().orElse(null);
                ControlosView.executarConta(vista, guardar, status, () -> {
                    var servico = conta.servicos().agregados();
                    servico.guardarPreferenciasPersistidas(membro.getAgregado().getId(), membro.getId(),
                            tipoEscolhido, valor, aviso, excesso, ativo);
                    return "Preferências guardadas.";
                }, mensagem -> {
                    configuracao.definirLimiares(aviso, excesso);
                    configuracao.setAtivo(ativo);
                    movimentos.membro().setTipoTrabalhador(tipoEscolhido);
                    movimentos.membro().setRendimentoMensal(valor);
                    status.setText(mensagem);
                });
            } catch (NumberFormatException erro) {
                status.setText("Indica rendimento e limiares em formato válido.");
            } catch (RuntimeException erro) {
                status.setText(erro.getMessage());
            }
        });
    }

    private void mostrarIndisponivel(BorderPane vista, String ecra) {
        String motivo = switch (ecra) {
            case "recuperar-senha" -> "A recuperação por e-mail só está disponível no modo com base de dados.";
            case "ocr-preview" -> "Escolhe um PDF no formulário de registo para rever os campos do documento.";
            case "utilizadores-admin" -> "A administração requer uma sessão persistida de Administrador.";
            default -> conta.usaPersistencia() ? "Esta funcionalidade ainda não está disponível."
                    : "Este ecrã requer uma conta e um agregado ligados à base de dados.";
        };
        definirTexto(vista, "#page-subtitle", "Funcionalidade indisponível nesta execução");
        // Guardamos o cabeçalho, o menu e as rotas do ecrã. Os valores demonstrativos ficam na pré-visualização.
        VBox corpo = (VBox) vista.lookup(".page-body");
        boolean incluiCabecalho = corpo == null;
        if (incluiCabecalho) {
            corpo = (VBox) vista.getCenter();
        }
        var acoes = new javafx.scene.layout.FlowPane(12, 8);
        var rotas = new java.util.HashSet<String>();
        for (Node node : corpo.lookupAll(".button")) {
            if (node instanceof Button modelo && modelo.getId() != null && modelo.getId().startsWith("go-")
                    && modelo.getOnAction() != null && rotas.add(modelo.getId())) {
                var botao = new Button(modelo.getText());
                botao.getStyleClass().setAll(modelo.getStyleClass());
                botao.setOnAction(modelo.getOnAction());
                acoes.getChildren().add(botao);
            }
        }
        var cartao = new VBox(10, ControlosView.mensagem(motivo), acoes);
        cartao.getStyleClass().add("card");
        if (incluiCabecalho) {
            Node cabecalho = corpo.getChildren().get(0);
            corpo.getChildren().setAll(cabecalho, cartao);
        } else {
            corpo.getChildren().setAll(cartao);
        }
    }

    private void definirTitulo(BorderPane view, String nomeEcra) {
        var title = (Label) view.lookup("#page-title");
        if (title == null) {
            return;
        }
        title.setText(switch (nomeEcra) {
            case "dashboard" -> "Visão geral";
            case "movements" -> "Movimentos";
            case "budget" -> "Orçamento";
            case "goals" -> "Objetivos de poupança";
            case "analysis" -> "Análise e alertas";
            case "group" -> "Visão geral · Agregado";
            case "settings" -> "Definições";
            case "help" -> "Ajuda e suporte";
            case "entrar" -> "Iniciar sessão";
            case "criar-conta" -> "Criar conta";
            case "recuperar-senha" -> "Recuperar palavra-passe";
            case "perfil" -> "Perfil";
            case "notifications" -> "Notificações";
            case "membros" -> "Membros e convites";
            case "propostas" -> "Propostas de orçamento";
            case "proposta-detalhe" -> "Rever proposta de orçamento";
            case "proposta-criar" -> "Criar ou alterar proposta";
            case "orcamento-detalhe" -> "Detalhe do orçamento";
            case "registar-movimento" -> "Registar movimento";
            case "movimento-detalhe" -> "Detalhe do movimento";
            case "fecho" -> "Fecho de períodos";
            case "rubricas" -> "Gestão de rubricas";
            case "orcamento-exportar" -> "Exportar orçamento";
            case "ocr-preview" -> "Rever dados do PDF";
            case "integracoes" -> "Integrações";
            case "utilizadores-admin" -> "Utilizadores e permissões";
            default -> "Margem";
        });
        if (nomeEcra.equals("criar-conta")) {
            definirTexto(view, "#auth-headline", "Não precisas de uma conta bancária.");
        } else if (nomeEcra.equals("recuperar-senha")) {
            definirTexto(view, "#auth-headline", "Volta a aceder à tua conta.");
        }
        var subtitle = (Label) view.lookup("#page-subtitle");
        if (subtitle != null) {
            subtitle.setText(switch (nomeEcra) {
                case "group" -> "Dados do agregado · Novembro de 2026";
                case "membros" -> "Agregado Casa · convites e membros de demonstração";
                case "proposta-detalhe" -> "Proposta equilibrada · criada por Sebastian · dados de demonstração";
                case "proposta-criar" -> "Define valores anuais por rubrica · dados de demonstração";
                case "settings" -> "Preferências pessoais, avisos e segurança da conta · dados de demonstração";
                case "help" -> "Respostas rápidas e formas de pedir apoio";
                case "entrar" -> "Consulta o teu orçamento e acompanha os movimentos pessoais e do agregado.";
                case "criar-conta" -> "Regista os teus movimentos e planeia o teu orçamento. Podes completar o perfil mais tarde.";
                case "recuperar-senha" -> "Recebe instruções no endereço de e-mail associado à tua conta.";
                case "perfil" -> "Dados demonstrativos · o NIF é opcional e guardar ainda não altera a conta";
                case "propostas" -> "Planeamento anual por rubrica · valores de exemplo";
                case "orcamento-detalhe" -> "2026 · previsão anual por rubrica e valores mensais calculados";
                case "budget" -> "Plano anual por rubrica · dados de demonstração";
                case "registar-movimento" -> "Dados de exemplo · o PDF é opcional e não é enviado nem guardado";
                case "movimento-detalhe" -> "Dados demonstrativos · nenhum valor é gravado";
                case "fecho" -> "Fecho mensal e anual são ações separadas";
            case "rubricas" -> "Classifica cada rubrica como rendimento ou gasto · gravação ainda desligada";
                case "orcamento-exportar" -> "Resumo anual · formato e conteúdos";
                case "ocr-preview" -> "Pré-visualização fictícia · revê os valores antes de continuar";
                case "integracoes" -> "Estado dos serviços ligados · nenhum segredo é apresentado";
                case "utilizadores-admin" -> "Administração de utilizadores · dados de demonstração";
                default -> subtitle.getText();
            });
            if (!List.of("group", "membros", "entrar", "criar-conta", "recuperar-senha").contains(nomeEcra)) {
                String contextName = contextoAgregado ? (demonstracao ? "Agregado Casa" : "Agregado") : "Pessoal";
                String currentSubtitle = subtitle.getText().replaceFirst("^(Pessoal|Agregado Casa) · ", "");
                subtitle.setText(contextName + " · " + currentSubtitle);
            }
        }
    }

    private void definirContextoAgregado(BorderPane view) {
        definirTexto(view, "#context-short", "Agregado");
        var title = (Label) view.lookup("#context-title");
        var subtitle = (Label) view.lookup("#context-subtitle");
        if (title != null) {
            title.setText(demonstracao ? "AGREGADO · CASA" : "AGREGADO");
        }
        if (subtitle != null) {
            subtitle.setText("Finanças partilhadas");
        }
    }

    private void marcarNavegacao(BorderPane view, String nomeEcra) {
        String selected = switch (nomeEcra) {
            case "dashboard", "group" -> "nav-dashboard";
            case "membros" -> "nav-group";
            case "movements", "registar-movimento", "movimento-detalhe", "ocr-preview" -> "nav-movements";
            case "budget", "propostas", "proposta-detalhe", "proposta-criar", "orcamento-detalhe", "orcamento-exportar" -> "nav-budget";
            case "goals" -> "nav-goals";
            case "analysis", "fecho" -> "nav-analysis";
            case "help" -> "nav-help";
            default -> "";
        };

        for (String id : List.of("nav-dashboard", "nav-movements", "nav-budget", "nav-goals", "nav-analysis", "nav-group", "nav-help")) {
            Node item = view.lookup("#" + id);
            if (item != null) {
                item.getStyleClass().remove("nav-selected");
                if (id.equals(selected)) {
                    item.getStyleClass().add("nav-selected");
                }
            }
        }
    }

    private MenuItem destinoMenu(String texto, String destino, Scene cena) {
        var item = new MenuItem(texto);
        item.setOnAction(e -> navegar(destino, cena));
        return item;
    }

    private Node iconeMenu(String caminho) {
        var forma = new javafx.scene.shape.SVGPath();
        forma.setContent(caminho);
        forma.setFill(null);
        forma.setStroke(javafx.scene.paint.Color.web("#005b55"));
        forma.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        forma.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
        double escala = 16 / forma.getLayoutBounds().getHeight();
        forma.setStrokeWidth(1.6 / escala);
        forma.setScaleX(escala);
        forma.setScaleY(escala);
        var caixa = new javafx.scene.layout.StackPane(new javafx.scene.Group(forma));
        caixa.setPrefSize(20, 20);
        return caixa;
    }

    private void ligarMenu(Node alvo, ContextMenu menu) {
        alvo.setFocusTraversable(true);
        alvo.getProperties().put("menu-cabecalho", menu);
        menu.getStyleClass().add("header-menu");
        Runnable abrir = () -> {
            if (menu.isShowing()) menu.hide();
            else {
                var limites = alvo.localToScreen(alvo.getLayoutBounds());
                menu.setAnchorLocation(javafx.stage.PopupWindow.AnchorLocation.CONTENT_TOP_RIGHT);
                menu.show(alvo, limites.getMaxX(), limites.getMaxY() + 8);
            }
        };
        alvo.setOnMouseClicked(e -> abrir.run());
        alvo.setOnKeyPressed(e -> {
            switch (e.getCode()) {
                case ENTER, SPACE, DOWN -> {
                    abrir.run();
                    e.consume();
                }
                default -> { }
            }
        });
    }

    private void ligarNavegacao(BorderPane view, Scene scene) {
        Node contextSelector = view.lookup("#active-context");
        if (contextSelector != null) {
            contextSelector.setAccessibleText(contextoAgregado
                    ? "Agregado · mudar para Pessoal" : "Pessoal · mudar para Agregado");
            Tooltip.install(contextSelector, new Tooltip(contextSelector.getAccessibleText()));
            contextSelector.setOnMouseClicked(event -> alternarContexto(scene));
            contextSelector.setOnKeyPressed(event -> {
                if (event.getCode().toString().equals("ENTER") || event.getCode().toString().equals("SPACE")) {
                    alternarContexto(scene);
                }
            });
        }

        if (view.lookup("#header-profile") != null) {
            var preferencias = destinoMenu("Definições", "settings", scene);
            var perfil = destinoMenu("Perfil", "perfil", scene);
            perfil.setGraphic(iconeMenu("M12 3a4 4 0 1 0 0 8a4 4 0 1 0 0 -8 M4 21v-2a5 5 0 0 1 5 -5h6a5 5 0 0 1 5 5v2"));
            preferencias.setGraphic(iconeMenu("M10 2h4l.6 2.5 2 .9 2.3-1.2 2.9 2.9-1.2 2.3.9 2 2.5.6v4l-2.5.6-.9 2 1.2 2.3-2.9 2.9-2.3-1.2-2 .9L14 26h-4l-.6-2.5-2-.9-2.3 1.2-2.9-2.9 1.2-2.3-.9-2L0 16v-4l2.5-.6.9-2-1.2-2.3 2.9-2.9 2.3 1.2 2-.9Z M12 10a4 4 0 1 0 0 8a4 4 0 1 0 0 -8"));
            ligarMenu(view.lookup("#header-profile"), new ContextMenu(perfil, preferencias));
            var mais = destinoMenu("Ver mais", "notifications", scene);
            var recentes = new ContextMenu(mais);
            recentes.setOnShowing(e -> movimentos.mostrarRecentes(view, recentes, mais));
            ligarMenu(view.lookup("#header-alerts"), recentes);
        }
        if (view.lookup(".page-header-actions") != null && !demonstracao && conta.administrador()) {
            Node alertas = view.lookup("#header-alerts");
            alertas.setManaged(false);
            alertas.setVisible(false);
        }
        Map<String, String> destinations = Map.ofEntries(
                Map.entry("nav-dashboard", contextoAgregado ? "group" : "dashboard"),
                Map.entry("nav-movements", "movements"),
                Map.entry("nav-budget", "budget"),
                Map.entry("nav-goals", "goals"),
                Map.entry("nav-analysis", "analysis"),
                Map.entry("nav-group", "membros"),
                Map.entry("nav-help", "help"),
                Map.entry("go-dashboard", "dashboard"),
                Map.entry("go-movements", "movements"),
                Map.entry("go-budget", "budget"),
                Map.entry("go-goals", "goals"),
                Map.entry("go-analysis", "analysis"),
                Map.entry("go-group", "group"),
                Map.entry("go-settings", "settings"),
                Map.entry("go-definicoes", "settings"),
                Map.entry("go-help", "help"),
                Map.entry("go-ajuda", "help"),
                Map.entry("go-entrar", "entrar"),
                Map.entry("go-criar-conta", "criar-conta"),
                Map.entry("go-recuperar-senha", "recuperar-senha"),
                Map.entry("go-perfil", "perfil"),
                Map.entry("go-membros", "membros"),
                Map.entry("go-propostas", "propostas"),
                Map.entry("go-proposta-detalhe", "proposta-detalhe"),
                Map.entry("go-proposta-criar", "proposta-criar"),
                Map.entry("go-orcamento-detalhe", "orcamento-detalhe"),
                Map.entry("go-registar-movimento", "registar-movimento"),
                Map.entry("go-fecho", "fecho"),
                Map.entry("go-rubricas", "rubricas"),
                Map.entry("go-orcamento-exportar", "orcamento-exportar"),
                Map.entry("movement-pdf", "ocr-preview"),
                Map.entry("go-integracoes", "integracoes"),
                Map.entry("go-utilizadores-admin", "utilizadores-admin"));

        if (demonstracao) {
            destinations = new java.util.HashMap<>(destinations);
            destinations.put("movement-row-market", "movimento-detalhe");
            destinations.put("movement-row-salary", "movimento-detalhe");
            destinations.put("movement-row-transport", "movimento-detalhe");
            destinations.put("movement-row-subscription", "movimento-detalhe");
            destinations.put("dashboard-transaction-market", "movimento-detalhe");
            destinations.put("dashboard-transaction-salary", "movimento-detalhe");
            destinations.put("shared-expense-market", "movimento-detalhe");
            destinations.put("shared-expense-home", "movimento-detalhe");
        }
        destinations.forEach((id, destination) -> {
            for (Node item : view.lookupAll("#" + id)) {
                item.setFocusTraversable(true);
                if (item.getAccessibleText() != null && !(item instanceof Button)) {
                    var dica = new Tooltip(item.getAccessibleText());
                    dica.setShowDelay(javafx.util.Duration.millis(250));
                    Tooltip.install(item, dica);
                }
                if (!demonstracao && item instanceof Button botao) {
                    botao.setOnAction(event -> navegar(destination, scene));
                    continue;
                }
                item.setOnMouseClicked(event -> {
                    if (destination.equals("movimento-detalhe")) {
                        movimentoSelecionado = id;
                    }
                    navegar(destination, scene);
                });
                item.setOnKeyPressed(event -> {
                    if (event.getCode().toString().equals("ENTER") || event.getCode().toString().equals("SPACE")) {
                        if (destination.equals("movimento-detalhe")) {
                            movimentoSelecionado = id;
                        }
                        navegar(destination, scene);
                    }
                });
            }
        });
    }

    private void ligarSelecaoMembro(BorderPane view) {
        Node ryan = view.lookup("#member-row-ryan");
        Node sebastian = view.lookup("#member-row-sebastian");
        if (ryan == null || sebastian == null) {
            return;
        }
        ryan.setOnMouseClicked(event -> selecionarMembro(view, "Ryan Possan Rubi", null, ""));
        ryan.setOnKeyPressed(event -> {
            if (event.getCode().toString().equals("ENTER") || event.getCode().toString().equals("SPACE")) {
                selecionarMembro(view, "Ryan Possan Rubi", null, "");
            }
        });
        sebastian.setOnMouseClicked(event -> selecionarMembro(
                view, "Sebastian", "Trabalhador por conta de outrem", "1250,00"));
        sebastian.setOnKeyPressed(event -> {
            if (event.getCode().toString().equals("ENTER") || event.getCode().toString().equals("SPACE")) {
                selecionarMembro(view, "Sebastian", "Trabalhador por conta de outrem", "1250,00");
            }
        });
    }

    private void selecionarMembro(BorderPane view, String name, String workerType, String income) {
        definirTexto(view, "#member-detail-title", "Dados de " + name);
        Node ryan = view.lookup("#member-row-ryan");
        Node sebastian = view.lookup("#member-row-sebastian");
        if (ryan != null) {
            ryan.getStyleClass().remove("member-selected");
        }
        if (sebastian != null) {
            sebastian.getStyleClass().remove("member-selected");
        }
        Node selected = name.equals("Sebastian") ? sebastian : ryan;
        if (selected != null) {
            selected.getStyleClass().add("member-selected");
        }
        if (view.lookup("#member-worker-type") instanceof ComboBox<?> rawType) {
            @SuppressWarnings("unchecked")
            ComboBox<String> type = (ComboBox<String>) rawType;
            type.setValue(workerType);
        }
        if (view.lookup("#member-income") instanceof TextField field) {
            field.setText(income);
        }
    }

    private void alternarContexto(Scene scene) {
        navegar(contextoAgregado ? "dashboard" : "group", scene);
    }

    private void configurarControlos(BorderPane view) {
        definirOpcoes(view, "member-role", List.of("Gestor", "Membro", "Criança"), "Membro");
        definirOpcoes(view, "member-worker-type", List.of(
                "Trabalhador por conta de outrem", "Trabalhador independente"), "Trabalhador por conta de outrem");
        definirOpcoes(view, "movement-period-filter", List.of(
                "Este mês", "Novembro de 2026", "Últimos 3 meses", "Ano 2026"), "Novembro de 2026");
        definirOpcoes(view, "movement-category-filter", List.of(
                "Todas", "Alimentação", "Habitação", "Transportes", "Serviços", "Trabalho"), "Todas");
        if (demonstracao) {
            definirOpcoes(view, "budget-year", List.of("2025", "2026", "2027"), "2026");
            if (view.lookup("#budget-year") instanceof ComboBox<?> period) {
                period.setDisable(true);
            }
        }
        definirOpcoes(view, "movement-type", List.of(TipoRubrica.GASTO, TipoRubrica.RENDIMENTO), null);
        definirOpcoes(view, "movement-rubric", List.of(
                "Alimentação", "Habitação", "Transportes", "Serviços"), null);
        definirOpcoes(view, "movement-recurrence", List.of(
                "Não se repete", "Semanal", "Mensal", "Anual"), "Não se repete");
        definirOpcoes(view, "movement-split", List.of(
                "Divisão igual", "Por percentagem", "Por valor"), "Divisão igual");
        definirOpcoes(view, "settings-worker-type", List.of(
                "Conta de outrem", "Trabalhador independente"), "Conta de outrem");
        definirOpcoes(view, "budget-alert-mode", List.of("Ativados", "Desativados"), "Ativados");
        definirOpcoes(view, "proposal-year", List.of("2025", "2026", "2027"), "2026");
        definirOpcoes(view, "rubric-type", List.of(TipoRubrica.GASTO, TipoRubrica.RENDIMENTO), TipoRubrica.GASTO);
        definirOpcoes(view, "export-format", List.of("PDF", "Excel"), "PDF");
        definirOpcoes(view, "export-period", List.of("Ano completo · 2026", "Novembro · 2026"), "Ano completo · 2026");

        ValidacaoCampos.configurarData(view, "movement-date", null);
        ValidacaoCampos.configurarData(view, "ocr-date", demonstracao ? LocalDate.of(2026, 11, 17) : null);
        ValidacaoCampos.configurarData(view, "movement-end-date", null);
        ValidacaoCampos.configurarData(view, "goal-deadline", null);

        var amountFields = List.of(
                "movement-amount", "member-income", "ocr-amount", "proposal-income-annual",
                "proposal-housing-annual", "proposal-food-annual", "proposal-transport-annual",
                "proposal-other-annual", "goal-target", "settings-income");
        for (String id : amountFields) {
            boolean mustBePositive = List.of("movement-amount", "ocr-amount", "goal-target").contains(id);
            ValidacaoCampos.configurarCampoNumerico(view, id, true, 12, null,
                    mustBePositive ? new BigDecimal("0.01") : BigDecimal.ZERO, mustBePositive);
        }
        for (String id : List.of("budget-warning-percent", "budget-warning-euros")) {
            ValidacaoCampos.configurarCampoNumerico(view, id, false, 10,
                    BigDecimal.valueOf(Integer.MAX_VALUE), BigDecimal.ONE, true);
        }
        ValidacaoCampos.configurarCampoNif(view);

        CheckBox sharing = (CheckBox) view.lookup("#movement-share-toggle");
        ComboBox<?> split = (ComboBox<?>) view.lookup("#movement-split");
        if (demonstracao && sharing != null && split != null) {
            sharing.setSelected(contextoAgregado);
            split.setDisable(!sharing.isSelected());
            sharing.selectedProperty().addListener((observable, oldValue, selected) -> split.setDisable(!selected));
        }

        CheckBox necessary = (CheckBox) view.lookup("#movement-necessary");
        ComboBox<?> movementType = (ComboBox<?>) view.lookup("#movement-type");
        if (necessary != null && movementType != null) {
            necessary.setDisable(TipoRubrica.RENDIMENTO.equals(movementType.getValue()));
            movementType.valueProperty().addListener((observable, oldValue, newValue) ->
                    necessary.setDisable(TipoRubrica.RENDIMENTO.equals(newValue)));
        }

        @SuppressWarnings("unchecked")
        ComboBox<String> rubric = (ComboBox<String>) view.lookup("#movement-rubric");
        if (demonstracao && rubric != null && movementType != null) {
            movementType.valueProperty().addListener((observable, oldValue, newValue) -> {
                boolean income = TipoRubrica.RENDIMENTO.equals(newValue);
                rubric.getItems().setAll(income
                        ? List.of("Trabalho")
                        : List.of("Alimentação", "Habitação", "Transportes", "Serviços"));
                rubric.setValue(income ? "Trabalho" : "Alimentação");
            });
        }

        ComboBox<?> recurrence = (ComboBox<?>) view.lookup("#movement-recurrence");
        DatePicker endDate = (DatePicker) view.lookup("#movement-end-date");
        if (recurrence != null && endDate != null) {
            ValidacaoCampos.atualizarDataRecorrencia(recurrence, endDate);
            recurrence.valueProperty().addListener((observable, oldValue, newValue) ->
                    ValidacaoCampos.atualizarDataRecorrencia(recurrence, endDate));
        }
    }

    private void preencherGraficosDemo(BorderPane view) {
        if (!(view.lookup("#monthly-expenses-chart") instanceof LineChart<?, ?> rawChart)) {
            return;
        }

        @SuppressWarnings("unchecked")
        LineChart<String, Number> chart = (LineChart<String, Number>) rawChart;
        XYChart.Series<String, Number> expenses = new XYChart.Series<>();
        expenses.setName("Gastos");
        expenses.getData().addAll(
                new XYChart.Data<>("Jun", 980),
                new XYChart.Data<>("Jul", 1120),
                new XYChart.Data<>("Ago", 1040),
                new XYChart.Data<>("Set", 1320),
                new XYChart.Data<>("Out", 1190),
                new XYChart.Data<>("Nov", 1215));
        chart.getData().setAll(expenses);
        ControlosView.detalhesGrafico(expenses);
    }

    private void preencherDetalheMovimento(BorderPane view) {
        MovimentoDemo movement = MOVIMENTOS_DEMO.getOrDefault(
                movimentoSelecionado, MOVIMENTOS_DEMO.get("movement-row-market"));
        definirTexto(view, "#movement-detail-name", movement.name());
        definirTexto(view, "#movement-detail-type", movement.type());
        definirTexto(view, "#movement-detail-date", movement.date());
        definirTexto(view, "#movement-detail-amount", movement.amount());
        definirTexto(view, "#movement-detail-category", movement.category());
        definirTexto(view, "#movement-detail-document", movement.document());
        definirTexto(view, "#movement-detail-sharing", movement.sharing());
        if (view.lookup("#movement-detail-amount") instanceof Label amount) {
            amount.getStyleClass().removeAll("negative", "positive");
            amount.getStyleClass().add(movement.type().equals(TipoRubrica.RENDIMENTO) ? "positive" : "negative");
        }
    }

    private void definirTexto(Node root, String selector, String value) {
        if (root.lookup(selector) instanceof Label label) {
            label.setText(value);
        }
    }

    private void definirOpcoes(BorderPane view, String id, List<String> options, String selected) {
        if (view.lookup("#" + id) instanceof ComboBox<?> rawChoice) {
            @SuppressWarnings("unchecked")
            ComboBox<String> choice = (ComboBox<String>) rawChoice;
            choice.getItems().setAll(options);
            choice.setValue(selected);
        }
    }

    private void desativarAcoesSemLigacao(BorderPane view) {
        for (Node node : view.lookupAll(".button")) {
            if (node instanceof Button button
                    && (button.getId() == null || !button.getId().startsWith("go-"))) {
                button.setDisable(true);
                button.setTooltip(new Tooltip(demonstracao ? "Ação visual da demonstração." : "Ação ainda indisponível."));
                button.setAccessibleText(button.getText() + ". Ação indisponível.");
            }
        }
    }

    private void navegar(String destination, Scene scene) {
        if (vistaAtiva != null && "orcamento-detalhe".equals(ecraAtivo)
                && vistaAtiva.lookup("#budget-table") instanceof TabelaAnual tabela
                && tabela.pendenteProperty().get()) {
            var aviso = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION);
            ControlosView.prepararConfirmacao(vistaAtiva, aviso, "Sair sem guardar");
            aviso.setHeaderText("Tens valores anuais por guardar.");
            aviso.setContentText("Se saíres agora, perdes as alterações da tabela.");
            ((Button) aviso.getDialogPane().lookupButton(javafx.scene.control.ButtonType.OK)).setDefaultButton(false);
            ((Button) aviso.getDialogPane().lookupButton(javafx.scene.control.ButtonType.CANCEL)).setDefaultButton(true);
            if (aviso.showAndWait().orElse(null) != javafx.scene.control.ButtonType.OK) return;
        }
        var vistaAnterior = vistaAtiva;
        var ecraAnterior = ecraAtivo;
        var membroAnterior = movimentos.partilhado();
        boolean contextoAnterior = contextoAgregado;
        try {
            mostrarEcra(destination, scene);
        } catch (com.gestaofinanceira.dao.DaoException | SecurityException erro) {
            // Evita deixar os controlos do ecrã anterior ligados a outro agregado.
            vistaAtiva = vistaAnterior;
            ecraAtivo = ecraAnterior;
            contextoAgregado = contextoAnterior;
            if (movimentos.partilhado() != membroAnterior) movimentos.selecionarAgregado(membroAnterior);
            var alerta = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
            alerta.initOwner(scene.getWindow());
            alerta.setHeaderText("Não foi possível abrir o ecrã.");
            alerta.setContentText(erro instanceof SecurityException ? erro.getMessage()
                    : "Verifica a ligação e tenta novamente.");
            alerta.showAndWait();
        } catch (IOException exception) {
            throw new IllegalStateException("Não foi possível abrir o ecrã " + destination, exception);
        }
    }

    private void verificarEcras() throws IOException {
        File outputDirectory = new File("target/view-previews");
        if (!outputDirectory.exists() && !outputDirectory.mkdirs()) {
            throw new IOException("Não foi possível criar target/view-previews.");
        }

        for (String nomeEcra : ECRAS.keySet()) {
            for (double[] size : new double[][] {{1366, 768}, {1360, 765}, {1000, 700}, {650, 400}}) {
                // Cada captura de referência começa no mesmo contexto pessoal.
                contextoAgregado = false;
                var testScene = new Scene(new VBox(), size[0], size[1]);
                mostrarEcra(nomeEcra, testScene);
                testScene.getRoot().applyCss();
                testScene.getRoot().resize(size[0], size[1]);
                testScene.getRoot().layout();
                boolean publicScreen = List.of("entrar", "criar-conta", "recuperar-senha").contains(nomeEcra);
                boolean missingShell = publicScreen
                        ? vistaAtiva.lookup("#auth-shell") == null
                        : vistaAtiva.lookup("#dashboard-sidebar") == null;
                if (missingShell || vistaAtiva.lookup("#page-title") == null) {
                    throw new IllegalStateException("Falta a estrutura principal ou o título em " + nomeEcra);
                }
                verificarConteudoEcra(nomeEcra);
                guardarCaptura(testScene, outputDirectory, nomeEcra, (int) size[0]);
            }
            System.out.println("FXML/CSS e tamanhos verificados: " + nomeEcra);
        }

        var contextScene = new Scene(new VBox(), 1360, 765);
        mostrarEcra("dashboard", contextScene);
        var perfil = (ContextMenu) vistaAtiva.lookup("#header-profile").getProperties().get("menu-cabecalho");
        if (perfil.getItems().size() != 2 || vistaAtiva.lookup("#nav-settings") != null) {
            throw new IllegalStateException("Verifica os atalhos da conta.");
        }
        perfil.getItems().get(1).fire();
        if (!ecraAtivo.equals("settings")) throw new IllegalStateException("Faltam as definições.");
        perfil = (ContextMenu) vistaAtiva.lookup("#header-profile").getProperties().get("menu-cabecalho");
        perfil.getItems().get(0).fire();
        if (!ecraAtivo.equals("perfil")) throw new IllegalStateException("Falta o perfil.");
        var sino = (ContextMenu) vistaAtiva.lookup("#header-alerts").getProperties().get("menu-cabecalho");
        sino.getItems().get(0).fire();
        if (!ecraAtivo.equals("notifications") || vistaAtiva.lookup("#notification-list") == null) {
            throw new IllegalStateException("O sino não abriu as notificações.");
        }
        System.out.println("Atalhos do perfil e das notificações verificados");
        mostrarEcra("movements", contextScene);
        verificarLimpezaFiltros();
        mostrarEcra("dashboard", contextScene);
        contextScene.getRoot().applyCss();
        contextScene.getRoot().layout();
        alternarContexto(contextScene);
        contextScene.getRoot().applyCss();
        contextScene.getRoot().layout();
        if (!ecraAtivo.equals("group")
                || !"AGREGADO · CASA".equals(((Label) vistaAtiva.lookup("#context-title")).getText())) {
            throw new IllegalStateException("A troca para Agregado falhou.");
        }
        alternarContexto(contextScene);
        contextScene.getRoot().applyCss();
        contextScene.getRoot().layout();
        if (!ecraAtivo.equals("dashboard")
                || !"PESSOAL".equals(((Label) vistaAtiva.lookup("#context-title")).getText())) {
            throw new IllegalStateException("A troca para Pessoal falhou.");
        }
        System.out.println("Seletor de contexto verificado: Pessoal ↔ Agregado");

        navegar("group", contextScene);
        navegar("budget", contextScene);
        contextScene.getRoot().applyCss();
        contextScene.getRoot().layout();
        if (!contextoAgregado || !vistaAtiva.getStyleClass().contains("agregado")
                || !"AGREGADO · CASA".equals(((Label) vistaAtiva.lookup("#context-title")).getText())) {
            throw new IllegalStateException("O contexto Agregado não se manteve ao abrir outro ecrã.");
        }
        vistaAtiva.lookup("#nav-dashboard").getOnMouseClicked().handle(null);
        contextScene.getRoot().applyCss();
        contextScene.getRoot().layout();
        if (!ecraAtivo.equals("group")) {
            throw new IllegalStateException("Visão geral no contexto Agregado não abriu o painel do agregado.");
        }
        vistaAtiva.lookup("#nav-group").getOnMouseClicked().handle(null);
        contextScene.getRoot().applyCss();
        contextScene.getRoot().layout();
        if (!ecraAtivo.equals("membros")) {
            throw new IllegalStateException("A aba Agregado não abriu membros e convites.");
        }
        vistaAtiva.lookup("#member-row-ryan").getOnMouseClicked().handle(null);
        if (!"Dados de Ryan Possan Rubi".equals(((Label) vistaAtiva.lookup("#member-detail-title")).getText())) {
            throw new IllegalStateException("A seleção do membro não atualizou o formulário de edição.");
        }
        alternarContexto(contextScene);
        contextScene.getRoot().applyCss();
        contextScene.getRoot().layout();
        if (!ecraAtivo.equals("dashboard") || contextoAgregado) {
            throw new IllegalStateException("A troca do contexto Agregado para Pessoal falhou.");
        }
        navegar("registar-movimento", contextScene);
        // A navegação troca o FXML da Scene; aplica o CSS antes de procurar os controlos.
        contextScene.getRoot().applyCss();
        contextScene.getRoot().layout();
        ComboBox<?> movementType = (ComboBox<?>) vistaAtiva.lookup("#movement-type");
        ComboBox<?> movementRubric = (ComboBox<?>) vistaAtiva.lookup("#movement-rubric");
        CheckBox necessary = (CheckBox) vistaAtiva.lookup("#movement-necessary");
        CheckBox shared = (CheckBox) vistaAtiva.lookup("#movement-share-toggle");
        CheckBox visible = (CheckBox) vistaAtiva.lookup("#movement-visible");
        if (movementType == null || movementRubric == null || necessary == null || shared == null || visible == null) {
            throw new IllegalStateException("Faltam controlos do formulário de movimento na pré-visualização.");
        }
        movementType.getSelectionModel().select(1);
        if (!necessary.isDisabled() || !movementRubric.getItems().equals(List.of("Trabalho"))) {
            throw new IllegalStateException("A marca de despesa necessária deve ficar inativa num rendimento.");
        }
        movementType.getSelectionModel().select(0);
        if (movementRubric.getItems().contains("Trabalho")) {
            throw new IllegalStateException("Uma rubrica de rendimento não deve aparecer num gasto.");
        }
        shared.setSelected(true);
        if (necessary.isDisabled() || !visible.isSelected()) {
            throw new IllegalStateException("Divisão e visibilidade devem continuar independentes.");
        }
        System.out.println("Campos do movimento verificados: necessária, visibilidade e divisão independentes");

        TextField amount = (TextField) vistaAtiva.lookup("#movement-amount");
        amount.replaceText(0, amount.getLength(), "-12");
        if (!amount.getText().isEmpty()) {
            throw new IllegalStateException("O valor do movimento não deve aceitar números negativos.");
        }
        amount.replaceText(0, amount.getLength(), "12,345");
        if (!amount.getText().isEmpty()) {
            throw new IllegalStateException("O valor não deve aceitar mais de duas casas decimais.");
        }
        amount.replaceText(0, amount.getLength(), "12,30");
        if (!"12,30".equals(amount.getText())) {
            throw new IllegalStateException("O valor deve aceitar a vírgula decimal usada em Portugal.");
        }
        DatePicker movementDate = (DatePicker) vistaAtiva.lookup("#movement-date");
        if (movementDate.getConverter().fromString("31/02/2026") != null
                || !LocalDate.of(2026, 11, 17).equals(movementDate.getConverter().fromString("17/11/2026"))) {
            throw new IllegalStateException("A data do movimento deve aceitar datas válidas e rejeitar dias impossíveis.");
        }

        navegar("movements", contextScene);
        contextScene.getRoot().applyCss();
        contextScene.getRoot().layout();
        vistaAtiva.lookup("#movement-row-salary").getOnMouseClicked().handle(null);
        contextScene.getRoot().applyCss();
        contextScene.getRoot().layout();
        if (!"Salário".equals(((Label) vistaAtiva.lookup("#movement-detail-name")).getText())
                || !TipoRubrica.RENDIMENTO.equals(((Label) vistaAtiva.lookup("#movement-detail-type")).getText())) {
            throw new IllegalStateException("O detalhe deve corresponder ao movimento selecionado no histórico.");
        }

        navegar("settings", contextScene);
        contextScene.getRoot().applyCss();
        contextScene.getRoot().layout();
        TextField percentage = (TextField) vistaAtiva.lookup("#budget-warning-percent");
        TextField excess = (TextField) vistaAtiva.lookup("#budget-warning-euros");
        percentage.setText("120");
        excess.setText("150");
        percentage.replaceText(0, percentage.getLength(), "2147483648");
        excess.replaceText(0, excess.getLength(), "150,5");
        if (!"120".equals(percentage.getText()) || !"150".equals(excess.getText())) {
            throw new IllegalStateException("Os limiares têm de aceitar percentagens inteiras representáveis.");
        }

        navegar("perfil", contextScene);
        contextScene.getRoot().applyCss();
        contextScene.getRoot().layout();
        TextField nif = (TextField) vistaAtiva.lookup("#profile-nif");
        nif.replaceText(0, nif.getLength(), "1234567890");
        if (!nif.getText().isEmpty()) {
            throw new IllegalStateException("O NIF não deve aceitar mais de nove algarismos.");
        }
        System.out.println("Proteções de entrada verificadas: negativos, casas decimais, percentagem e NIF");
        System.out.println("Contexto Agregado verificado entre ecrãs e ao alternar de volta");
    }

    private void verificarLimpezaFiltros() {
        var pesquisa = (TextField) vistaAtiva.lookup("#movement-search");
        @SuppressWarnings("unchecked")
        var periodo = (ComboBox<String>) vistaAtiva.lookup("#movement-period-filter");
        var rubrica = (ComboBox<?>) vistaAtiva.lookup("#movement-category-filter");
        periodo.getItems().add(FiltrosHistorico.INTERVALO);
        periodo.setValue(FiltrosHistorico.INTERVALO);
        pesquisa.setText("pesquisa");
        rubrica.getSelectionModel().selectLast();
        var painel = (VBox) vistaAtiva.lookup(".filter-panel");
        var filtros = new FiltrosHistorico(painel, periodo, List.of());
        vistaAtiva.applyCss();
        var inicio = (DatePicker) painel.lookup("#movement-start");
        inicio.setValue(LocalDate.now());
        var consultas = new javafx.beans.property.SimpleIntegerProperty();
        filtros.ligar(pesquisa, periodo, rubrica, () -> consultas.set(consultas.get() + 1));
        ((Button) painel.lookup("#movement-clear")).fire();
        if (consultas.get() != 1 || !pesquisa.getText().isEmpty() || inicio.getValue() != null
                || rubrica.getValue() != null || periodo.getSelectionModel().getSelectedIndex() != 0) {
            throw new IllegalStateException("Limpar filtros deve repor a pesquisa com uma única consulta.");
        }
        System.out.println("Limpeza dos filtros do histórico verificada");
    }

    private void verificarConteudoEcra(String nomeEcra) {
        for (Node node : vistaAtiva.lookupAll("*")) {
            if (node.getId() != null && node.getId().startsWith("go-")
                    && node.getOnMouseClicked() == null) {
                throw new IllegalStateException("A rota " + node.getId() + " não foi ligada em " + nomeEcra);
            }
        }
        boolean publicScreen = List.of("entrar", "criar-conta", "recuperar-senha").contains(nomeEcra);
        Node contextSelector = vistaAtiva.lookup("#active-context");
        if (publicScreen) {
            GridPane paineis = (GridPane) vistaAtiva.lookup("#auth-panels");
            boolean estreita = vistaAtiva.getStyleClass().contains("narrow");
            if (paineis.getColumnConstraints().size() != (estreita ? 1 : 2)
                    || vistaAtiva.lookup("#auth-intro").isManaged() == estreita) {
                throw new IllegalStateException("O acesso não se adaptou à janela em " + nomeEcra);
            }
            for (Node node : vistaAtiva.lookupAll(".field-label")) {
                if (((Label) node).getLabelFor() == null) {
                    throw new IllegalStateException("Rótulo sem campo em " + nomeEcra);
                }
            }
            if (contextSelector != null || vistaAtiva.lookup("#dashboard-sidebar") != null) {
                throw new IllegalStateException("O ecrã público não deve mostrar o menu de uma sessão iniciada.");
            }
        } else {
            if (vistaAtiva.getStyleClass().contains("narrow") && vistaAtiva.getLeft().getBoundsInParent().getWidth() > 100) {
                throw new IllegalStateException("O menu não recolheu em " + nomeEcra);
            }
            if (contextSelector == null || contextSelector.getOnMouseClicked() == null
                    || contextSelector.getOnKeyPressed() == null) {
                throw new IllegalStateException("O seletor Pessoal/Agregado não está ativo em " + nomeEcra);
            }
            for (String id : List.of("nav-dashboard", "nav-movements", "nav-budget", "nav-goals", "nav-analysis", "nav-group", "nav-help")) {
                Node item = vistaAtiva.lookup("#" + id);
                if (item == null || item.getOnMouseClicked() == null) {
                    throw new IllegalStateException("A navegação " + id + " não foi preparada em " + nomeEcra);
                }
            }
        }
        if (nomeEcra.equals("movements") && vistaAtiva.lookup("#nav-movements") == null
                || nomeEcra.equals("budget") && vistaAtiva.lookup("#budget-grid") == null
                || nomeEcra.equals("goals") && vistaAtiva.lookup("#goals-grid") == null
                || nomeEcra.equals("analysis") && vistaAtiva.lookup("#analysis-grid") == null
                || nomeEcra.equals("group") && vistaAtiva.lookup("#group-grid") == null) {
            throw new IllegalStateException("O conteúdo principal não foi carregado em " + nomeEcra);
        }
        if (nomeEcra.equals("membros") && vistaAtiva.lookup("#member-form-grid") == null) {
            throw new IllegalStateException("Os campos opcionais do membro não foram carregados.");
        }
        if (nomeEcra.equals("membros")
                && (!(vistaAtiva.lookup("#member-role") instanceof ComboBox<?> roles)
                || !roles.getItems().containsAll(List.of("Gestor", "Membro", "Criança")))) {
            throw new IllegalStateException("A seleção de papel não cobre os tipos do agregado.");
        }
        if (nomeEcra.equals("registar-movimento")
                && (vistaAtiva.lookup("#movement-necessary") == null
                || vistaAtiva.lookup("#movement-visible") == null
                || vistaAtiva.lookup("#movement-date") == null
                || vistaAtiva.lookup("#movement-rubric") == null
                || vistaAtiva.lookup("#movement-commercial-name") == null)) {
            throw new IllegalStateException("O formulário não tem todos os campos pedidos no cartão V04.");
        }
        if (nomeEcra.equals("analysis")
                && (!(vistaAtiva.lookup("#monthly-expenses-chart") instanceof LineChart<?, ?> chart)
                || chart.getData().size() != 1 || chart.getData().get(0).getData().size() != 6)) {
            throw new IllegalStateException("O ecrã de análise não tem os dados do gráfico de evolução previsto em V06.");
        }
        if (nomeEcra.equals("orcamento-detalhe")
                && (!(vistaAtiva.lookup("#annual-month-projection") instanceof GridPane projection)
                || projection.getChildren().size() != 12)) {
            throw new IllegalStateException("A previsão anual deve apresentar os doze meses calculados.");
        }
    }

    private void guardarCaptura(Scene scene, File outputDirectory, String nomeEcra, int width) throws IOException {
        WritableImage snapshot = scene.snapshot(null);
        int imageWidth = (int) snapshot.getWidth();
        int imageHeight = (int) snapshot.getHeight();
        BufferedImage image = new BufferedImage(imageWidth, imageHeight, BufferedImage.TYPE_INT_ARGB);
        var reader = snapshot.getPixelReader();
        for (int y = 0; y < imageHeight; y++) {
            for (int x = 0; x < imageWidth; x++) {
                image.setRGB(x, y, reader.getArgb(x, y));
            }
        }
        ImageIO.write(image, "png", new File(outputDirectory, nomeEcra + "-" + width + ".png"));
    }

    static void carregarFontes() throws IOException {
        for (String file : new String[] {
                "Inter-Regular.ttf", "Inter-SemiBold.ttf",
                "PlusJakartaSans-SemiBold.ttf", "Poppins-SemiBold.ttf"
        }) {
            try (var font = AplicacaoPda.class.getResourceAsStream("fonts/" + file)) {
                if (font == null || Font.loadFont(font, 16) == null) {
                    throw new IOException("Não foi possível carregar a fonte " + file);
                }
            }
        }
    }

    private void painelDemo(BorderPane vista) {
        var periodo = (ComboBox<?>) vista.lookup("#dashboard-period");
        periodo.setPromptText("Ano de 2026 · demonstração");
        periodo.setDisable(true);
        var sinal = (Label) vista.lookup("#traffic-light-value");
        sinal.setText("71,67%");
        sinal.getParent().getStyleClass().add("positive");
        ControlosView.detalhe(sinal.getParent(), "Execução dos gastos · 71,67%");
        var serie = new XYChart.Series<String, Number>();
        int[] saldos = {1280, 1480, 1150, 1330, 1405, 1420, 1280, 1360, 1080, 1210, 1185, 0};
        for (int i = 0; i < saldos.length; i++) {
            serie.getData().add(new XYChart.Data<>(MovimentosController.MESES_PAINEL.get(i), saldos[i]));
        }
        MovimentosController.colunasPainel(vista, serie);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
