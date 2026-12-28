package com.gestaofinanceira.view;

import com.gestaofinanceira.dao.DatabaseConnection;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import javafx.concurrent.Task;
import javafx.scene.Node;
import javafx.scene.chart.XYChart;
import javafx.scene.chart.XYChart.Data;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

final class ControlosView {
    // Uma tarefa de cada vez, sem bloquear a interface nem impedir o fecho da aplicação.
    private static final Executor EXECUTOR = Executors.newSingleThreadExecutor(acao -> {
        Thread tarefa = new Thread(acao, "pda-servicos");
        tarefa.setDaemon(true);
        return tarefa;
    });

    private ControlosView() {
    }

    static HBox linhaValores(String nome, String valor) {
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        Label montante = new Label(valor);
        montante.setMinWidth(Region.USE_PREF_SIZE);
        HBox linha = new HBox(8, mensagem(nome), espaco, montante);
        linha.getStyleClass().add("data-row");
        return linha;
    }

    static void detalhe(Node elemento, String texto) {
        elemento.setAccessibleHelp(texto);
        if (elemento.getProperties().get("margem.detalhe") instanceof Tooltip existente) {
            existente.setText(texto);
            return;
        }
        Tooltip dica = new Tooltip(texto);
        elemento.getProperties().put("margem.detalhe", dica);
        dica.setWrapText(true);
        dica.setMaxWidth(310);
        dica.setShowDelay(Duration.millis(300));
        Tooltip.install(elemento, dica);
    }

    static void detalhesGrafico(XYChart.Series<String, Number> serie) {
        NumberFormat moeda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-PT"));
        for (Data<String, Number> ponto : serie.getData()) {
            String nome = serie.getName();
            String prefixo = "";
            if (nome != null && !nome.isBlank()) prefixo = nome + " · ";
            String texto = prefixo + ponto.getXValue() + " · " + moeda.format(ponto.getYValue());
            if (ponto.getNode() != null) {
                detalhe(ponto.getNode(), texto);
            } else {
                // O JavaFX pode desenhar o ponto só depois de receber os dados.
                ponto.nodeProperty().addListener((campo, anterior, pontoDesenhado) -> {
                    if (pontoDesenhado != null) detalhe(pontoDesenhado, texto);
                });
            }
        }
    }

    static void executarEmSegundoPlano(Task<?> tarefa) {
        EXECUTOR.execute(tarefa);
    }

    static void acao(Button botao, Runnable acao) {
        botao.setDisable(false);
        botao.setTooltip(null);
        botao.setAccessibleText(null);
        botao.setOnAction(e -> acao.run());
    }

    /** Oculta os exemplos do FXML até dispor dos dados da sessão atual. */
    static <T> void carregarPagina(BorderPane vista, Callable<T> consulta, Consumer<T> mostrar) {
        carregarPagina(vista, false, consulta, mostrar);
    }

    /** As leituras do ecrã podem partilhar a ligação sem bloquear a barra de navegação. */
    static <T> void carregarPagina(BorderPane vista, boolean mysql, Callable<T> consulta, Consumer<T> mostrar) {
        StackPane camada = obterCamada(vista);
        Node conteudo = camada.getChildren().get(0);
        conteudo.setVisible(false);
        conteudo.setManaged(false);

        Label estado = mensagem("");
        estado.setId("page-load-status");
        VBox espera = criarPainelDeEspera(estado);
        camada.getChildren().add(espera);

        Callable<T> leitura = consulta;
        if (mysql) {
            leitura = () -> DatabaseConnection.inTransaction(consulta::call);
        }
        Consumer<T> aoConcluir = resultado -> {
            camada.getChildren().remove(espera);
            conteudo.setManaged(true);
            conteudo.setVisible(true);
            mostrar.accept(resultado);
        };
        Runnable repetir = () -> {
            camada.getChildren().remove(espera);
            carregarPagina(vista, mysql, consulta, mostrar);
        };
        executar(vista, null, estado, leitura, aoConcluir, false,
                () -> mostrarNovaTentativa(espera, estado, repetir));
    }

    private static StackPane obterCamada(BorderPane vista) {
        // Ao tentar de novo, a camada inicial já pode estar dentro do ScrollPane.
        Node centro = vista.getCenter();
        if (centro instanceof ScrollPane scroll && scroll.getContent() instanceof StackPane camada) {
            return camada;
        }
        if (centro instanceof StackPane camada) return camada;

        vista.setCenter(null);
        StackPane camada = new StackPane(centro);
        vista.setCenter(camada);
        return camada;
    }

    private static VBox criarPainelDeEspera(Label estado) {
        Region primeira = new Region();
        primeira.setMaxWidth(180);
        Region ultima = new Region();
        ultima.setMaxWidth(280);
        VBox linhas = new VBox(12, primeira, new Region(), ultima);
        linhas.getStyleClass().add("loading-lines");
        for (Node linha : linhas.getChildren()) linha.getStyleClass().add("loading-line");
        VBox espera = new VBox(16, linhas, estado);
        espera.getStyleClass().add("loading-panel");
        espera.setMaxSize(460, Region.USE_PREF_SIZE);
        return espera;
    }

    private static void mostrarNovaTentativa(VBox espera, Label estado, Runnable repetir) {
        Button novaTentativa = botao("Tentar novamente", repetir);
        novaTentativa.setId("page-retry");
        espera.getChildren().setAll(estado, novaTentativa);
    }

    /** Leitura inicial sem botão. O resultado só se aplica à vista que fez o pedido. */
    static <T> void carregar(BorderPane vista, Label estado, Callable<T> consulta, Consumer<T> sucesso) {
        executar(vista, null, estado, consulta, sucesso, false, null);
    }

    static <T> void executar(BorderPane vista, Button botao, Label estado,
                             Callable<T> operacao, Consumer<T> sucesso) {
        executar(vista, botao, estado, operacao, sucesso, false, null);
    }

    static <T> void executarConta(BorderPane vista, Button botao, Label estado,
                                  Callable<T> operacao, Consumer<T> sucesso) {
        executar(vista, botao, estado, operacao, sucesso, true, null);
    }

    private static <T> void executar(BorderPane vista, Button botao, Label estado,
                                     Callable<T> operacao, Consumer<T> sucesso, boolean bloquearVista,
                                     Runnable aoFalhar) {
        Task<T> tarefa = new Task<T>() {
            @Override
            protected T call() throws Exception {
                return operacao.call();
            }
        };
        definirBloqueio(vista, botao, bloquearVista, true);
        estado.getStyleClass().remove("feedback-error");
        estado.setText(botao == null ? "A carregar…" : "A processar…");

        // A operação corre em segundo plano. Só atualizamos o ecrã de origem se continuar aberto.
        tarefa.setOnSucceeded(evento -> {
            definirBloqueio(vista, botao, bloquearVista, false);
            if (!vistaAtual(vista)) return;
            estado.setText("");
            sucesso.accept(tarefa.getValue());
        });
        tarefa.setOnFailed(evento -> {
            definirBloqueio(vista, botao, bloquearVista, false);
            if (!vistaAtual(vista)) return;
            erro(estado, mensagemErro(tarefa.getException()));
            if (aoFalhar != null) aoFalhar.run();
        });
        executarEmSegundoPlano(tarefa);
    }

    private static void definirBloqueio(BorderPane vista, Button botao, boolean bloquearVista, boolean ocupado) {
        if (botao != null) botao.setDisable(ocupado);
        if (bloquearVista) vista.setDisable(ocupado);
    }

    private static boolean vistaAtual(BorderPane vista) {
        return vista.getScene() != null && vista.getScene().getRoot() == vista;
    }

    private static String mensagemErro(Throwable erro) {
        if (erro instanceof IllegalArgumentException || erro instanceof SecurityException) {
            return erro.getMessage();
        }
        if (erro instanceof IllegalStateException && erro.getCause() instanceof java.nio.file.FileSystemException) {
            return "Não foi possível guardar o ficheiro. Verifica a pasta e tenta novamente.";
        }
        if (erro instanceof IllegalStateException && erro.getCause() == null) {
            return erro.getMessage();
        }
        return "Não foi possível concluir a operação. Verifica a ligação e tenta novamente.";
    }

    static void erro(Label estado, String texto) {
        if (!estado.getStyleClass().contains("feedback-error")) estado.getStyleClass().add("feedback-error");
        estado.setText(texto);
    }

    static Button botao(String texto, Runnable acao) {
        Button botao = new Button(texto);
        botao.getStyleClass().add("outline-button");
        acao(botao, acao);
        return botao;
    }

    static void prepararConfirmacao(BorderPane vista, Alert aviso, String acao) {
        prepararAviso(vista, aviso, acao);
        Button cancelar = (Button) aviso.getDialogPane().lookupButton(ButtonType.CANCEL);
        cancelar.setText("Cancelar");
        cancelar.getStyleClass().add("outline-button");
    }

    static void prepararAviso(BorderPane vista, Alert aviso, String acao) {
        aviso.initOwner(vista.getScene().getWindow());
        aviso.setTitle(acao);
        DialogPane painel = aviso.getDialogPane();
        painel.getStylesheets().add(ControlosView.class.getResource("margem.css").toExternalForm());
        painel.getStyleClass().add("margem");
        if (vista.getStyleClass().contains("agregado")) painel.getStyleClass().add("agregado");
        if (vista.getStyleClass().contains("crianca")) painel.getStyleClass().add("crianca");
        aviso.setGraphic(null);
        Button confirmar = (Button) painel.lookupButton(ButtonType.OK);
        confirmar.setText(acao);
        confirmar.getStyleClass().add("action-button");
    }

    /** A tecla Enter não deve confirmar por engano uma ação destrutiva. */
    static void destacarPerigo(Alert aviso, String textoDaAcao) {
        DialogPane painel = aviso.getDialogPane();
        Button acao = (Button) painel.lookupButton(ButtonType.OK);
        acao.setText(textoDaAcao);
        acao.getStyleClass().remove("action-button");
        acao.getStyleClass().add("danger-button");
        acao.setDefaultButton(false);
        Button cancelar = (Button) painel.lookupButton(ButtonType.CANCEL);
        if (textoDaAcao.startsWith("Cancelar ")) cancelar.setText("Voltar");
        cancelar.setDefaultButton(true);
        aviso.setOnShown(e -> cancelar.requestFocus());
    }

    static Button confirmarPerigo(BorderPane vista, Label estado, String texto, String pergunta,
                                   Runnable operacao, Runnable sucesso) {
        return confirmar(vista, estado, texto, pergunta, operacao, sucesso, true);
    }

    static Button confirmar(BorderPane vista, Label estado, String texto, String pergunta,
                            Runnable operacao, Runnable sucesso) {
        return confirmar(vista, estado, texto, pergunta, operacao, sucesso, false);
    }

    private static Button confirmar(BorderPane vista, Label estado, String texto, String pergunta,
                                    Runnable operacao, Runnable sucesso, boolean perigo) {
        Button botao = new Button(texto);
        botao.getStyleClass().add(perigo ? "danger-button" : "outline-button");
        acao(botao, () -> {
            Alert aviso = new Alert(Alert.AlertType.CONFIRMATION);
            prepararConfirmacao(vista, aviso, texto);
            if (perigo) destacarPerigo(aviso, texto);
            aviso.setHeaderText(pergunta);
            if (aviso.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

            executarConta(vista, botao, estado, () -> {
                operacao.run();
                return true;
            }, resultado -> sucesso.run());
        });
        return botao;
    }

    static Label mensagem(String texto) {
        Label label = new Label(texto);
        label.setWrapText(true);
        label.getStyleClass().addAll("small", "muted");
        return label;
    }
}
