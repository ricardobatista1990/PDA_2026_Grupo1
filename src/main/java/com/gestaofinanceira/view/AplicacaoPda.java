package com.gestaofinanceira.view;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Bounds;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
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
    private final DefinicoesView definicoes = new DefinicoesView(conta, movimentos);
    private final OrcamentosController orcamentos = new OrcamentosController(movimentos);
    private final PropostasController propostas = new PropostasController(movimentos, orcamentos);
    private final AgregadosController agregados = new AgregadosController(conta, movimentos, orcamentos);
    private boolean demonstracao;
    private BorderPane vistaAtiva;
    private String ecraAtivo;
    private boolean contextoAgregado;
    private String movimentoSelecionado = "movement-row-market";
    private final LayoutResponsivo layoutResponsivo = new LayoutResponsivo();

    @Override
    public void start(Stage janela) throws IOException {
        List<String> argumentos = getParameters().getRaw();
        boolean modoVerificacao = argumentos.contains("--check");
        demonstracao = modoVerificacao || argumentos.contains("--preview");
        if (!demonstracao && !argumentos.contains("--memoria")) {
            conta.ativarPersistencia();
        }
        carregarFontes();

        Rectangle2D ecra = Screen.getPrimary().getVisualBounds();
        boolean mac = System.getProperty("os.name").startsWith("Mac");
        double largura = Math.min(1440, ecra.getWidth() - 32);
        double altura = Math.min(900, ecra.getHeight() - 48);
        if (mac) {
            // Reserve espaço à esquerda para as janelas recentes do macOS.
            largura = Math.min(1360, Math.min(ecra.getWidth() - 124, altura * 16 / 9));
            altura = largura * 9 / 16;
        }
        janela.setMinWidth(650);
        janela.setMinHeight(400);
        janela.setTitle(demonstracao ? "Margem — Pré-visualização" : "Margem — PDA");
        if (DatabaseConnection.demonstracaoLocal()) {
            janela.setTitle("Margem — Demonstração local");
        }
        if (modoVerificacao) {
            new VerificacaoEcras(this).verificarEcras(ECRAS.keySet());
            Platform.runLater(Platform::exit);
            return;
        }

        Scene cena = new Scene(new VBox(), largura, altura);
        String ecraInicial = getParameters().getNamed().getOrDefault("screen", demonstracao ? "dashboard" : "entrar");
        mostrarEcra(ecraInicial, cena);
        cena.widthProperty().addListener((propriedade, larguraAnterior, novaLargura) ->
                layoutResponsivo.atualizar(vistaAtiva, ecraAtivo, novaLargura.doubleValue()));
        cena.heightProperty().addListener((propriedade, alturaAnterior, novaAltura) ->
                layoutResponsivo.atualizarAltura(vistaAtiva, novaAltura.doubleValue()));
        janela.setScene(cena);
        janela.setOnCloseRequest(evento -> {
            if ("orcamento-detalhe".equals(ecraAtivo)) {
                evento.consume();
                orcamentos.antesDeSair(vistaAtiva, janela::hide);
            }
        });
        janela.show();
        if (mac) {
            janela.setX(ecra.getMaxX() - janela.getWidth() - 24);
            janela.setY(ecra.getMinY() + (ecra.getHeight() - janela.getHeight()) / 2);
        }
    }

    void mostrarEcra(String nomeEcra, Scene cena) throws IOException {
        boolean autenticado = conta.sessao().isPresent();
        String destino = escolherEcra(nomeEcra, autenticado);
        BorderPane vista = carregarVista(destino);
        prepararVista(vista, destino);
        // Ao sair pelo menu sem aplicar nem cancelar, descartar a leitura e o anexo pendentes.
        if ("ocr-preview".equals(ecraAtivo) && !destino.equals("ocr-preview") && movimentos.temFaturaParaRever()) {
            movimentos.limparSelecao();
        }

        String origem = ecraAtivo;
        vistaAtiva = vista;
        ecraAtivo = destino;
        definirTitulo(vista, destino);
        marcarNavegacao(vista, destino);
        ligarNavegacao(vista, cena);
        if (!demonstracao) {
            ligarEcra(vista, destino, origem, cena, autenticado);
            configurarConta(vista, destino, autenticado);
        } else if (destino.equals("membros")) {
            PreVisualizacao.ligarSelecaoMembro(vista);
        }

        layoutResponsivo.atualizar(vistaAtiva, ecraAtivo, cena.getWidth());
        layoutResponsivo.atualizarAltura(vistaAtiva, cena.getHeight());
        montarPagina(vista, cena);
    }

    private boolean propostaIndisponivel(String destino) {
        return !demonstracao && conta.usaPersistencia()
                && List.of("propostas", "proposta-detalhe", "proposta-criar").contains(destino)
                && !conta.adulto();
    }

    private String escolherEcra(String nomeEcra, boolean autenticado) {
        if (demonstracao) {
            return nomeEcra;
        }
        if (!autenticado) {
            contextoAgregado = false;
            movimentos.selecionarAgregado(null);
            orcamentos.limparPeriodo();
            propostas.limpar();
            if (List.of("entrar", "criar-conta", "recuperar-senha", "help").contains(nomeEcra)) {
                return nomeEcra;
            }
            return "entrar";
        }
        if (nomeEcra.equals("fecho") && (conta.administrador() || !movimentos.gestorAtual()
                || !preferenciaFecho().ativa())) {
            nomeEcra = "settings";
        }
        if (nomeEcra.equals("movimento-detalhe") && !movimentos.temSelecao()) {
            nomeEcra = "movements";
        }
        if (!conta.usaPersistencia()) {
            return nomeEcra;
        }
        if (conta.administrador() && !List.of("settings", "perfil", "help", "rubricas",
                "integracoes", "utilizadores-admin").contains(nomeEcra)) {
            return "utilizadores-admin";
        }
        if (propostaIndisponivel(nomeEcra)) {
            propostas.limpar();
            return conta.inicio();
        }
        if (nomeEcra.equals("dashboard") && !conta.temPessoal()) {
            nomeEcra = conta.inicio();
        }
        if (nomeEcra.equals("dashboard") && contextoAgregado) {
            movimentos.selecionarAgregado(null);
        }
        return nomeEcra;
    }

    private BorderPane carregarVista(String nomeEcra) throws IOException {
        String recurso = ECRAS.get(nomeEcra);
        if (recurso == null) {
            throw new IllegalArgumentException("Ecrã desconhecido: " + nomeEcra);
        }
        return FXMLLoader.load(Objects.requireNonNull(getClass().getResource(recurso)));
    }

    private void prepararVista(BorderPane vista, String nomeEcra) {
        if (nomeEcra.equals("dashboard")) {
            contextoAgregado = false;
        } else if (nomeEcra.equals("group") || nomeEcra.equals("membros")) {
            contextoAgregado = true;
        }
        if (nomeEcra.equals("group")) {
            Button membros = (Button) vista.lookup("#go-group");
            membros.setId("go-membros");
            membros.setText("Membros e convites");
        }
        if (demonstracao && (nomeEcra.equals("dashboard") || nomeEcra.equals("group"))) {
            PreVisualizacao.painelDemo(vista, nomeEcra.equals("group"));
        }
        if (nomeEcra.equals("movimento-detalhe") && conta.usaPersistencia()) {
            contextoAgregado = movimentos.partilhado() != null;
        }
        if (contextoAgregado) {
            definirContextoAgregado(vista);
            vista.getStyleClass().add("agregado");
        }
        if (!demonstracao && conta.administrador() && vista.lookup("#dashboard-sidebar") instanceof VBox menu) {
            prepararMenuAdministrativo(menu);
        }
        configurarControlos(vista);
        if (demonstracao) {
            PreVisualizacao.preencherGraficosDemo(vista);
        }
        if (demonstracao && nomeEcra.equals("movimento-detalhe")) {
            PreVisualizacao.preencherDetalheMovimento(vista, movimentoSelecionado);
        }
        desativarAcoesSemLigacao(vista);
    }

    /** Nesta sessão o administrador não tem um ambiente pessoal ou familiar. */
    private static void prepararMenuAdministrativo(VBox menu) {
        menu.getChildren().removeAll(menu.lookup("#context-caption"), menu.lookup(".sidebar-context-gap"),
                menu.lookup("#active-context"), menu.lookup(".sidebar-section-gap"));
        definirTexto(menu, "#menu-caption", "ADMINISTRAÇÃO");
        VBox atalhos = (VBox) menu.lookup(".sidebar-menu");
        Node utilizadores = atalhos.lookup("#nav-group");
        utilizadores.setId("nav-users");
        utilizadores.setAccessibleText("Abrir utilizadores e permissões");
        definirTexto(utilizadores, ".menu-text", "Utilizadores");
        atalhos.getChildren().setAll(utilizadores);
    }

    private void configurarConta(BorderPane vista, String nomeEcra, boolean autenticado) {
        if (autenticado && (!conta.usaPersistencia() || !conta.adulto())
                && vista.lookup("#go-recuperar-senha") instanceof Button recuperar) {
            recuperar.setManaged(false);
            recuperar.setVisible(false);
        }
        if (autenticado && !conta.administrador() && List.of("settings", "movements", "analysis", "budget").contains(nomeEcra)) {
            preferenciaFecho().ligar(vista, nomeEcra, movimentos.gestorAtual());
        } else if (vista.lookup("#settings-close-section") instanceof VBox bloco) {
            bloco.setVisible(false);
            bloco.setManaged(false);
        }
        if (autenticado) {
            String nome = conta.sessao().orElseThrow().getUtilizador().getNome();
            definirTexto(vista, ".avatar", nome.substring(0, 1).toUpperCase(Locale.ROOT));
            if (contextoAgregado && movimentos.partilhado() != null) {
                definirTexto(vista, "#context-subtitle", movimentos.partilhado().getAgregado().getNome());
            }
        }
    }

    private void montarPagina(BorderPane vista, Scene cena) {
        if (vista.getLeft() != null) {
            ScrollPane barraLateral = new ScrollPane(vista.getLeft());
            barraLateral.setFitToWidth(true);
            barraLateral.setFitToHeight(true);
            barraLateral.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            barraLateral.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
            barraLateral.setPrefWidth(((VBox) barraLateral.getContent()).getPrefWidth());
            barraLateral.getStyleClass().add("sidebar-scroll");
            vista.setLeft(barraLateral);
        }

        Node conteudo = vista.getCenter();
        ScrollPane pagina = new ScrollPane(conteudo);
        pagina.setFitToWidth(true);
        // Só os formulários de acesso precisam de ficar centrados na vertical.
        // Nas restantes páginas, as listas determinam a altura do conteúdo.
        pagina.setFitToHeight(conteudo.lookup("#auth-shell") != null);
        pagina.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        pagina.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        pagina.getStyleClass().add("page-scroll");
        vista.setCenter(pagina);
        cena.setRoot(vista);
        // O ScrollPane só coloca o conteúdo na árvore visual quando o CSS é aplicado.
        // Uma consulta rápida pode terminar antes do primeiro desenho da janela.
        vista.applyCss();
        associarRotulos(conteudo);
        if (!demonstracao && conteudo.lookup("#auth-shell") != null) {
            Platform.runLater(() -> focarFormulario(vista, cena));
        }
    }

    private void associarRotulos(Node conteudo) {
        for (Node campo : conteudo.lookupAll(".soft-field")) {
            if (campo.getParent() instanceof VBox caixa) {
                int indice = caixa.getChildren().indexOf(campo);
                if (indice > 0 && caixa.getChildren().get(indice - 1) instanceof Label rotulo) {
                    rotulo.setLabelFor(campo);
                }
            }
        }
    }

    private void focarFormulario(BorderPane vista, Scene cena) {
        if (cena.getRoot() != vista) {
            return;
        }
        if (vista.lookup("#login-email") instanceof TextField email && !email.getText().isEmpty()) {
            vista.lookup("#login-password").requestFocus();
        } else if (vista.lookup(".soft-field") instanceof TextField campo) {
            campo.requestFocus();
        }
    }

    private void ligarEcra(BorderPane vista, String ecra, String origem, Scene cena, boolean autenticado) {
        Consumer<String> navegar = destino -> this.navegar(destino, cena);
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
                if (conta.usaPersistencia()) propostas.ligar(vista, ecra, origem, navegar);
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
            case "entrar" -> ligarEntrada(vista, navegar, autenticado);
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
            case "help" -> ligarAjuda(vista, autenticado);
            case "movements" -> ligarMovimentos(vista, navegar);
            case "registar-movimento" -> movimentos.ligarFormulario(vista, navegar);
            case "movimento-detalhe" -> movimentos.ligarDetalhe(vista, navegar);
            case "ocr-preview" -> {
                if (movimentos.temFaturaParaRever()) {
                    movimentos.ligarLeitura(vista, navegar);
                } else {
                    mostrarIndisponivel(vista, ecra);
                }
            }
            case "dashboard" -> movimentos.ligarPainel(vista, navegar, orcamentos);
            case "analysis" -> orcamentos.ligarAnalise(vista, navegar);
            case "goals" -> movimentos.ligarPoupanca(vista);
            case "budget" -> orcamentos.ligarResumo(vista, navegar);
            case "orcamento-detalhe" -> orcamentos.ligarDetalhe(vista, navegar);
            case "orcamento-exportar" -> orcamentos.ligarExportacao(vista);
            case "fecho" -> orcamentos.ligarFechos(vista, navegar);
            case "settings" -> ligarDefinicoes(vista, navegar);
            case "recuperar-senha" -> {
                if (conta.usaPersistencia()) RecuperacaoView.ligar(vista, navegar);
                else mostrarIndisponivel(vista, ecra);
            }
            case "rubricas" -> movimentos.ligarCatalogo(vista);
            case "integracoes" -> definicoes.ligarIntegracoes(vista);
            default -> mostrarIndisponivel(vista, ecra);
        }
    }

    private void ligarEntrada(BorderPane vista, Consumer<String> navegar, boolean autenticado) {
        if (autenticado) {
            Button voltar = (Button) vista.lookup("#login-submit");
            voltar.setText("Voltar à sessão");
            definirTexto(vista, "#login-status", "Já tens sessão iniciada.");
            ControlosView.acao(voltar, () -> navegar.accept("dashboard"));
            vista.lookup("#login-email").setDisable(true);
            vista.lookup("#login-password").setDisable(true);
            vista.lookup("#go-criar-conta").setDisable(true);
        } else {
            conta.ligarEntrada(vista, navegar);
        }
    }

    private void ligarAjuda(BorderPane vista, boolean autenticado) {
        if (!autenticado) {
            vista.setLeft(null);
            Node atalhos = vista.lookup(".page-header-actions");
            atalhos.setManaged(false);
            atalhos.setVisible(false);
            definirTexto(vista, "#page-subtitle", "Respostas rápidas e formas de pedir apoio");
        }
        ajuda.ligar(vista, conta);
    }

    private void ligarDefinicoes(BorderPane vista, Consumer<String> navegar) {
        definirTexto(vista, "#page-subtitle", "Preferências financeiras, avisos e segurança da conta");
        Node atalho = vista.lookup(conta.administrador() ? "#go-membros" : "#go-utilizadores-admin");
        ((GridPane) atalho.getParent()).getChildren().remove(atalho);
        if (conta.administrador()) {
            definirTexto(vista, "#page-subtitle", "Administração e segurança da conta");
            for (String seletor : List.of("#settings-financial", ".settings-risk")) {
                Node bloco = vista.lookup(seletor);
                bloco.setVisible(false);
                bloco.setManaged(false);
            }
        } else {
            definicoes.ligarPreferencias(vista, contextoAgregado);
            conta.ligarDesativacao(vista, navegar);
        }
        ligarSaida(vista, navegar);
    }

    private void ligarMovimentos(BorderPane vista, Consumer<String> navegar) {
        movimentos.ligarHistorico(vista, navegar);
        ControlosView.acao((Button) vista.lookup("#go-fecho"), () -> {
            orcamentos.selecionarMesAtual();
            navegar.accept("fecho");
        });
    }

    private void ligarSaida(BorderPane vista, Consumer<String> navegar) {
        ControlosView.acao((Button) vista.lookup("#logout"), () -> {
            Alert aviso = new Alert(Alert.AlertType.CONFIRMATION);
            ControlosView.prepararConfirmacao(vista, aviso, "Terminar sessão");
            aviso.setTitle("Terminar sessão");
            aviso.setHeaderText("Queres terminar a sessão?");
            aviso.setContentText("As alterações que ainda não guardaste serão perdidas.");
            Button sair = (Button) aviso.getDialogPane().lookupButton(ButtonType.OK);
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
        Long id = conta.sessao().orElseThrow().getUtilizador().getId();
        return PreferenciaFechoView.daConta(id == null ? 0L : id, conta.usaPersistencia());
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
        FlowPane acoes = new javafx.scene.layout.FlowPane(12, 8);
        HashSet<String> rotas = new java.util.HashSet<String>();
        for (Node elemento : corpo.lookupAll(".button")) {
            if (elemento instanceof Button modelo && modelo.getId() != null && modelo.getId().startsWith("go-")
                    && modelo.getOnAction() != null && rotas.add(modelo.getId())) {
                Button botao = new Button(modelo.getText());
                botao.getStyleClass().setAll(modelo.getStyleClass());
                botao.setOnAction(modelo.getOnAction());
                acoes.getChildren().add(botao);
            }
        }
        VBox cartao = new VBox(10, ControlosView.mensagem(motivo), acoes);
        cartao.getStyleClass().add("card");
        if (incluiCabecalho) {
            Node cabecalho = corpo.getChildren().get(0);
            corpo.getChildren().setAll(cabecalho, cartao);
        } else {
            corpo.getChildren().setAll(cartao);
        }
    }

    private void definirTitulo(BorderPane vista, String nomeEcra) {
        Label titulo = (Label) vista.lookup("#page-title");
        if (titulo == null) {
            return;
        }
        titulo.setText(switch (nomeEcra) {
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
            case "propostas" -> "Rascunhos e propostas";
            case "proposta-detalhe" -> "Rever proposta de orçamento";
            case "proposta-criar" -> "Distribuir rendimento";
            case "orcamento-detalhe" -> "Detalhe do orçamento";
            case "registar-movimento" -> "Registar movimento";
            case "movimento-detalhe" -> "Detalhe do movimento";
            case "fecho" -> "Fecho de períodos";
            case "rubricas" -> "Gestão de categorias";
            case "orcamento-exportar" -> "Exportar orçamento";
            case "ocr-preview" -> "Rever dados do PDF";
            case "integracoes" -> "Integrações";
            case "utilizadores-admin" -> "Utilizadores e permissões";
            default -> "Margem";
        });
        if (nomeEcra.equals("criar-conta")) {
            definirTexto(vista, "#auth-headline", "Não precisas de uma conta bancária.");
        } else if (nomeEcra.equals("recuperar-senha")) {
            definirTexto(vista, "#auth-headline", "Volta a aceder à tua conta.");
        }
        definirSubtitulo(vista, nomeEcra);
    }

    private void definirSubtitulo(BorderPane vista, String nomeEcra) {
        Label subtitulo = (Label) vista.lookup("#page-subtitle");
        if (subtitulo != null) {
            subtitulo.setText(switch (nomeEcra) {
                case "membros" -> "Agregado Casa · convites e membros de demonstração";
                case "proposta-detalhe" -> "Proposta equilibrada · criada por Sebastian · dados de demonstração";
                case "proposta-criar" -> "Define valores anuais por categoria · dados de demonstração";
                case "settings" -> "Preferências pessoais, avisos e segurança da conta · dados de demonstração";
                case "help" -> "Respostas rápidas e formas de pedir apoio";
                case "entrar" -> "Consulta o teu orçamento e acompanha os movimentos pessoais e do agregado.";
                case "criar-conta" -> "Regista os teus movimentos e planeia o teu orçamento. Podes completar o perfil mais tarde.";
                case "recuperar-senha" -> "Recebe instruções no endereço de e-mail associado à tua conta.";
                case "perfil" -> "Dados demonstrativos · o NIF é opcional e guardar ainda não altera a conta";
                case "propostas" -> "Planeamento anual por categoria · valores de exemplo";
                case "orcamento-detalhe" -> "2026 · orçamento anual por categoria e média mensal";
                case "budget" -> "Plano anual por categoria · dados de demonstração";
                case "registar-movimento" -> "Dados de exemplo · o PDF é opcional e não é enviado nem guardado";
                case "movimento-detalhe" -> "Dados de demonstração · os valores não são guardados";
                case "fecho" -> "Fecho mensal e anual são ações separadas";
                case "rubricas" -> "Classifica cada categoria como gasto ou rendimento · gravação ainda desligada";
                case "orcamento-exportar" -> "Resumo anual · formato e conteúdos";
                case "ocr-preview" -> "Pré-visualização fictícia · revê os valores antes de continuar";
                case "integracoes" -> "Estado dos serviços ligados · nenhum segredo é apresentado";
                case "utilizadores-admin" -> "Administração de utilizadores · dados de demonstração";
                default -> subtitulo.getText();
            });
            if (!List.of("group", "membros", "entrar", "criar-conta", "recuperar-senha").contains(nomeEcra)) {
                String nomeContexto = "Pessoal";
                if (contextoAgregado) {
                    nomeContexto = demonstracao ? "Agregado Casa" : "Agregado";
                }
                String subtituloAtual = subtitulo.getText().replaceFirst("^(Pessoal|Agregado Casa) · ", "");
                subtitulo.setText(nomeContexto + " · " + subtituloAtual);
            }
        }
    }

    private void definirContextoAgregado(BorderPane vista) {
        definirTexto(vista, "#context-short", "Agregado");
        Label titulo = (Label) vista.lookup("#context-title");
        Label subtitulo = (Label) vista.lookup("#context-subtitle");
        if (titulo != null) {
            titulo.setText(demonstracao ? "AGREGADO · CASA" : "AGREGADO");
        }
        if (subtitulo != null) {
            subtitulo.setText("Finanças partilhadas");
        }
    }

    private void marcarNavegacao(BorderPane vista, String nomeEcra) {
        String selecionado = switch (nomeEcra) {
            case "dashboard", "group" -> "nav-dashboard";
            case "membros" -> "nav-group";
            case "utilizadores-admin" -> "nav-users";
            case "movements", "registar-movimento", "movimento-detalhe", "ocr-preview" -> "nav-movements";
            case "budget", "propostas", "proposta-detalhe", "proposta-criar", "orcamento-detalhe", "orcamento-exportar" -> "nav-budget";
            case "goals" -> "nav-goals";
            case "analysis", "fecho" -> "nav-analysis";
            case "help" -> "nav-help";
            default -> "";
        };

        for (String id : List.of("nav-dashboard", "nav-movements", "nav-budget", "nav-goals", "nav-analysis", "nav-group", "nav-users", "nav-help")) {
            Node item = vista.lookup("#" + id);
            if (item != null) {
                item.getStyleClass().remove("nav-selected");
                if (id.equals(selecionado)) {
                    item.getStyleClass().add("nav-selected");
                }
            }
        }
    }

    private MenuItem destinoMenu(String texto, String destino, Scene cena) {
        MenuItem item = new MenuItem(texto);
        item.setOnAction(e -> navegar(destino, cena));
        return item;
    }

    private Node iconeMenu(String caminho) {
        SVGPath forma = new javafx.scene.shape.SVGPath();
        forma.setContent(caminho);
        forma.setFill(null);
        forma.setStroke(javafx.scene.paint.Color.web("#005b55"));
        forma.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        forma.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
        double escala = 16 / forma.getLayoutBounds().getHeight();
        forma.setStrokeWidth(1.6 / escala);
        forma.setScaleX(escala);
        forma.setScaleY(escala);
        StackPane caixa = new javafx.scene.layout.StackPane(new javafx.scene.Group(forma));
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
                Bounds limites = alvo.localToScreen(alvo.getLayoutBounds());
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

    private void ligarNavegacao(BorderPane vista, Scene cena) {
        Node seletor = vista.lookup("#active-context");
        if (seletor != null) {
            seletor.setAccessibleText(contextoAgregado
                    ? "Agregado · mudar para Pessoal" : "Pessoal · mudar para Agregado");
            Tooltip.install(seletor, new Tooltip(seletor.getAccessibleText()));
            ligarCliqueETeclado(seletor, () -> alternarContexto(cena));
        }

        ligarMenus(vista, cena);
        for (Map.Entry<String, String> atalho : destinosNavegacao().entrySet()) {
            String id = atalho.getKey();
            String destino = atalho.getValue();
            for (Node item : vista.lookupAll("#" + id)) {
                ligarDestino(item, id, destino, cena);
            }
        }
    }

    private void ligarDestino(Node item, String id, String destino, Scene cena) {
        if (propostaIndisponivel(destino)) {
            item.setVisible(false);
            item.setManaged(false);
            return;
        }
        item.setFocusTraversable(true);
        if (item.getAccessibleText() != null && !(item instanceof Button)) {
            Tooltip dica = new Tooltip(item.getAccessibleText());
            dica.setShowDelay(javafx.util.Duration.millis(250));
            Tooltip.install(item, dica);
        }
        if (!demonstracao && item instanceof Button botao) {
            botao.setOnAction(evento -> navegar(destino, cena));
            return;
        }
        ligarCliqueETeclado(item, () -> {
            if (destino.equals("movimento-detalhe")) {
                movimentoSelecionado = id;
            }
            navegar(destino, cena);
        });
    }

    static void ligarCliqueETeclado(Node elemento, Runnable acao) {
        elemento.setOnMouseClicked(evento -> acao.run());
        elemento.setOnKeyPressed(evento -> {
            if (evento.getCode() == KeyCode.ENTER || evento.getCode() == KeyCode.SPACE) {
                acao.run();
            }
        });
    }

    private void ligarMenus(BorderPane vista, Scene cena) {
        if (vista.lookup("#header-profile") != null) {
            MenuItem preferencias = destinoMenu("Definições", "settings", cena);
            MenuItem perfil = destinoMenu("Perfil", "perfil", cena);
            perfil.setGraphic(iconeMenu("M12 3a4 4 0 1 0 0 8a4 4 0 1 0 0 -8 M4 21v-2a5 5 0 0 1 5 -5h6a5 5 0 0 1 5 5v2"));
            preferencias.setGraphic(iconeMenu("M10 2h4l.6 2.5 2 .9 2.3-1.2 2.9 2.9-1.2 2.3.9 2 2.5.6v4l-2.5.6-.9 2 1.2 2.3-2.9 2.9-2.3-1.2-2 .9L14 26h-4l-.6-2.5-2-.9-2.3 1.2-2.9-2.9 1.2-2.3-.9-2L0 16v-4l2.5-.6.9-2-1.2-2.3 2.9-2.9 2.3 1.2 2-.9Z M12 10a4 4 0 1 0 0 8a4 4 0 1 0 0 -8"));
            ligarMenu(vista.lookup("#header-profile"), new ContextMenu(perfil, preferencias));
            MenuItem mais = destinoMenu("Ver mais", "notifications", cena);
            ContextMenu recentes = new ContextMenu(mais);
            recentes.setOnShowing(e -> movimentos.mostrarRecentes(vista, recentes, mais));
            ligarMenu(vista.lookup("#header-alerts"), recentes);
        }
        if (vista.lookup(".page-header-actions") != null && !demonstracao && conta.administrador()) {
            Node alertas = vista.lookup("#header-alerts");
            alertas.setManaged(false);
            alertas.setVisible(false);
        }
    }

    private Map<String, String> destinosNavegacao() {
        Map<String, String> destinos = Map.ofEntries(
                Map.entry("nav-dashboard", contextoAgregado ? "group" : "dashboard"),
                Map.entry("nav-movements", "movements"),
                Map.entry("nav-budget", "budget"),
                Map.entry("nav-goals", "goals"),
                Map.entry("nav-analysis", "analysis"),
                Map.entry("nav-group", "membros"),
                Map.entry("nav-users", "utilizadores-admin"),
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
            destinos = new HashMap<>(destinos);
            for (String id : PreVisualizacao.identificadoresMovimentos()) {
                destinos.put(id, "movimento-detalhe");
            }
        }
        return destinos;
    }

    void alternarContexto(Scene cena) {
        navegar(contextoAgregado ? "dashboard" : "group", cena);
    }

    private void configurarControlos(BorderPane vista) {
        definirOpcoes(vista, "member-role", List.of("Gestor", "Membro", "Criança"), "Membro");
        definirOpcoes(vista, "member-worker-type", List.of(
                "Trabalhador por conta de outrem", "Trabalhador independente"), "Trabalhador por conta de outrem");
        definirOpcoes(vista, "movement-period-filter", List.of(
                "Este mês", "Novembro de 2026", "Últimos 3 meses", "Ano 2026"), "Novembro de 2026");
        definirOpcoes(vista, "movement-category-filter", List.of(
                "Todas", "Alimentação", "Habitação", "Transportes", "Serviços", "Trabalho"), "Todas");
        if (demonstracao) {
            definirOpcoes(vista, "budget-year", List.of("2025", "2026", "2027"), "2026");
            if (vista.lookup("#budget-year") instanceof ComboBox<?> periodo) {
                periodo.setDisable(true);
            }
        }
        definirOpcoes(vista, "movement-type", List.of(TipoRubrica.GASTO, TipoRubrica.RENDIMENTO), null);
        definirOpcoes(vista, "movement-rubric", List.of(
                "Alimentação", "Habitação", "Transportes", "Serviços"), null);
        definirOpcoes(vista, "movement-recurrence", List.of(
                "Não se repete", "Semanal", "Mensal", "Anual"), "Não se repete");
        definirOpcoes(vista, "movement-split", List.of(
                "Divisão igual", "Por percentagem", "Por valor"), "Divisão igual");
        definirOpcoes(vista, "settings-worker-type", List.of(
                "Conta de outrem", "Trabalhador independente"), "Conta de outrem");
        definirOpcoes(vista, "budget-alert-mode", List.of("Ativados", "Desativados"), "Ativados");
        definirOpcoes(vista, "proposal-year", List.of("2025", "2026", "2027"), "2026");
        definirOpcoes(vista, "rubric-type", List.of(TipoRubrica.GASTO, TipoRubrica.RENDIMENTO), TipoRubrica.GASTO);
        definirOpcoes(vista, "export-format", List.of("CSV", "PDF", "Excel"), "CSV");

        configurarValidacoes(vista);
        ligarCamposMovimento(vista);
    }

    private void configurarValidacoes(BorderPane vista) {
        ValidacaoCampos.configurarData(vista, "movement-date", null);
        ValidacaoCampos.configurarData(vista, "ocr-date", null);
        ValidacaoCampos.configurarData(vista, "movement-end-date", null);
        ValidacaoCampos.configurarData(vista, "goal-deadline", null);

        List<String> camposMontante = List.of(
                "movement-amount", "member-income", "ocr-amount", "proposal-income-annual",
                "proposal-housing-annual", "proposal-food-annual", "proposal-transport-annual",
                "proposal-other-annual", "goal-target", "settings-income");
        for (String id : camposMontante) {
            boolean exigeValorPositivo = List.of("movement-amount", "ocr-amount", "goal-target").contains(id);
            BigDecimal maximo = id.equals("movement-amount") ? ValidacaoCampos.MAXIMO_MOVIMENTO : null;
            ValidacaoCampos.configurarCampoNumerico(vista, id, true, 12, maximo,
                    exigeValorPositivo ? ValidacaoCampos.CENTIMO : BigDecimal.ZERO, exigeValorPositivo);
        }
        for (String id : List.of("budget-warning-percent", "budget-warning-euros")) {
            ValidacaoCampos.configurarCampoNumerico(vista, id, false, 10,
                    BigDecimal.valueOf(Integer.MAX_VALUE), BigDecimal.ONE, true);
        }
        ValidacaoCampos.configurarCampoNif(vista);
    }

    private void ligarCamposMovimento(BorderPane vista) {
        CheckBox partilha = (CheckBox) vista.lookup("#movement-share-toggle");
        ComboBox<?> divisao = (ComboBox<?>) vista.lookup("#movement-split");
        if (demonstracao && partilha != null && divisao != null) {
            partilha.setSelected(contextoAgregado);
            divisao.setDisable(!partilha.isSelected());
            partilha.selectedProperty().addListener((propriedade, valorAnterior, selecionado) -> divisao.setDisable(!selecionado));
        }

        CheckBox necessario = (CheckBox) vista.lookup("#movement-necessary");
        ComboBox<?> tipoMovimento = (ComboBox<?>) vista.lookup("#movement-type");
        if (necessario != null && tipoMovimento != null) {
            necessario.setDisable(TipoRubrica.RENDIMENTO.equals(tipoMovimento.getValue()));
            tipoMovimento.valueProperty().addListener((propriedade, valorAnterior, novoValor) ->
                    necessario.setDisable(TipoRubrica.RENDIMENTO.equals(novoValor)));
        }

        @SuppressWarnings("unchecked")
        ComboBox<String> rubrica = (ComboBox<String>) vista.lookup("#movement-rubric");
        if (demonstracao && rubrica != null && tipoMovimento != null) {
            tipoMovimento.valueProperty().addListener((propriedade, valorAnterior, novoValor) -> {
                boolean rendimento = TipoRubrica.RENDIMENTO.equals(novoValor);
                rubrica.getItems().setAll(rendimento
                        ? List.of("Trabalho")
                        : List.of("Alimentação", "Habitação", "Transportes", "Serviços"));
                rubrica.setValue(rendimento ? "Trabalho" : "Alimentação");
            });
        }

        ComboBox<?> recorrencia = (ComboBox<?>) vista.lookup("#movement-recurrence");
        DatePicker dataFim = (DatePicker) vista.lookup("#movement-end-date");
        if (recorrencia != null && dataFim != null) {
            ValidacaoCampos.atualizarDataRecorrencia(recorrencia, dataFim);
            recorrencia.valueProperty().addListener((propriedade, valorAnterior, novoValor) ->
                    ValidacaoCampos.atualizarDataRecorrencia(recorrencia, dataFim));
        }
    }

    static void definirTexto(Node raiz, String seletor, String valor) {
        if (raiz.lookup(seletor) instanceof Label rotulo) {
            rotulo.setText(valor);
        }
    }

    private void definirOpcoes(BorderPane vista, String id, List<String> opcoes, String selecionado) {
        if (vista.lookup("#" + id) instanceof ComboBox<?> elemento) {
            @SuppressWarnings("unchecked")
            ComboBox<String> escolha = (ComboBox<String>) elemento;
            escolha.getItems().setAll(opcoes);
            escolha.setValue(selecionado);
        }
    }

    private void desativarAcoesSemLigacao(BorderPane vista) {
        for (Node elemento : vista.lookupAll(".button")) {
            if (elemento instanceof Button botao
                    && (botao.getId() == null || !botao.getId().startsWith("go-"))) {
                botao.setDisable(true);
                botao.setTooltip(new Tooltip(demonstracao ? "Ação visual da demonstração." : "Ação ainda indisponível."));
                botao.setAccessibleText(botao.getText() + ". Ação indisponível.");
            }
        }
    }

    void navegar(String destino, Scene cena) {
        orcamentos.antesDeSair(vistaAtiva, () -> mudarEcra(destino, cena));
    }

    private void mudarEcra(String destino, Scene cena) {
        BorderPane vistaAnterior = vistaAtiva;
        String ecraAnterior = ecraAtivo;
        Membro membroAnterior = movimentos.partilhado();
        boolean contextoAnterior = contextoAgregado;
        try {
            mostrarEcra(destino, cena);
            if (vistaAtiva.lookup(".page-header") instanceof VBox cabecalho) orcamentos.mostrarAviso(cabecalho);
        } catch (DaoException | SecurityException erro) {
            // Evita deixar os controlos do ecrã anterior ligados a outro agregado.
            vistaAtiva = vistaAnterior;
            ecraAtivo = ecraAnterior;
            contextoAgregado = contextoAnterior;
            if (movimentos.partilhado() != membroAnterior) movimentos.selecionarAgregado(membroAnterior);
            Alert alerta = new Alert(Alert.AlertType.ERROR);
            ControlosView.prepararAviso(vistaAnterior, alerta, "Fechar");
            alerta.setTitle("Margem");
            alerta.setHeaderText("Não foi possível abrir o ecrã.");
            alerta.setContentText(erro instanceof SecurityException ? erro.getMessage()
                    : "Verifica a ligação e tenta novamente.");
            alerta.showAndWait();
        } catch (IOException erro) {
            throw new IllegalStateException("Não foi possível abrir o ecrã " + destino, erro);
        }
    }

    // O modo --check começa cada captura no contexto pessoal.
    void prepararCaptura(String nomeEcra, Scene cena) throws IOException {
        contextoAgregado = false;
        mostrarEcra(nomeEcra, cena);
    }

    String getEcraAtivo() {
        return ecraAtivo;
    }

    boolean isContextoAgregado() {
        return contextoAgregado;
    }

    static void carregarFontes() throws IOException {
        for (String ficheiro : new String[] {
                "Inter-Regular.ttf", "Inter-SemiBold.ttf",
                "PlusJakartaSans-SemiBold.ttf", "Poppins-SemiBold.ttf"
        }) {
            try (InputStream fonte = AplicacaoPda.class.getResourceAsStream("fonts/" + ficheiro)) {
                if (fonte == null || Font.loadFont(fonte, 16) == null) {
                    throw new IOException("Não foi possível carregar a fonte " + ficheiro);
                }
            }
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
