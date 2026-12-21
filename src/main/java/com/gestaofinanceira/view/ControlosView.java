package com.gestaofinanceira.view;

import com.gestaofinanceira.dao.DatabaseConnection;
import javafx.concurrent.Task;
import javafx.scene.Node;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.control.ScrollPane;
import javafx.util.Duration;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

final class ControlosView {
    private static final java.util.concurrent.Executor EXECUTOR =
            java.util.concurrent.Executors.newSingleThreadExecutor(acao -> {
                Thread thread = new Thread(acao, "pda-servicos");
                thread.setDaemon(true);
                return thread;
            });

    private ControlosView() {
    }

    static HBox linhaValores(String nome, String valor) {
        var espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        var montante = new Label(valor);
        montante.setMinWidth(Region.USE_PREF_SIZE);
        var linha = new HBox(8, mensagem(nome), espaco, montante);
        linha.getStyleClass().add("data-row");
        return linha;
    }

    static void detalhe(Node elemento, String texto) {
        elemento.setAccessibleHelp(texto);
        if (elemento.getProperties().get("margem.detalhe") instanceof Tooltip existente) {
            existente.setText(texto);
            return;
        }
        var dica = new Tooltip(texto);
        elemento.getProperties().put("margem.detalhe", dica);
        dica.setWrapText(true);
        dica.setMaxWidth(310);
        dica.setShowDelay(Duration.millis(300));
        Tooltip.install(elemento, dica);
    }

    static void detalhesGrafico(XYChart.Series<String, Number> serie) {
        var moeda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-PT"));
        for (var ponto : serie.getData()) {
            String nome = serie.getName();
            String texto = (nome == null || nome.isBlank() ? "" : nome + " · ")
                    + ponto.getXValue() + " · " + moeda.format(ponto.getYValue());
            if (ponto.getNode() != null) detalhe(ponto.getNode(), texto);
            else ponto.nodeProperty().addListener((obs, anterior, no) -> {
                if (no != null) detalhe(no, texto);
            });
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
        // Na primeira leitura ainda não existe ScrollPane. Nas seguintes, reutiliza a camada.
        Node centro = vista.getCenter();
        if (centro instanceof ScrollPane scroll && scroll.getContent() instanceof StackPane) {
            centro = scroll.getContent();
        }
        StackPane camada;
        if (centro instanceof StackPane existente) {
            camada = existente;
        } else {
            vista.setCenter(null);
            camada = new StackPane(centro);
            vista.setCenter(camada);
        }
        var conteudo = camada.getChildren().get(0);
        conteudo.setVisible(false);
        conteudo.setManaged(false);
        var estado = mensagem("");
        estado.setId("page-load-status");
        var linhas = new VBox(12, new Region(), new Region(), new Region());
        linhas.getStyleClass().add("loading-lines");
        for (var linha : linhas.getChildren()) linha.getStyleClass().add("loading-line");
        ((Region) linhas.getChildren().get(0)).setMaxWidth(180);
        ((Region) linhas.getChildren().get(2)).setMaxWidth(280);
        var espera = new VBox(16, linhas, estado);
        espera.getStyleClass().add("loading-panel");
        espera.setMaxSize(460, Region.USE_PREF_SIZE);
        camada.getChildren().add(espera);
        Callable<T> leitura = mysql ? () -> DatabaseConnection.inTransaction(consulta::call) : consulta;
        executar(vista, null, estado, leitura, resultado -> {
            camada.getChildren().remove(espera);
            conteudo.setManaged(true);
            conteudo.setVisible(true);
            mostrar.accept(resultado);
        }, false, erro -> {
            var repetir = botao("Tentar novamente", () -> {
                camada.getChildren().remove(espera);
                carregarPagina(vista, mysql, consulta, mostrar);
            });
            repetir.setId("page-retry");
            espera.getChildren().setAll(estado, repetir);
        });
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

    static <T> void executarConta(BorderPane vista, Button botao, Label estado,
                                  Callable<T> operacao, Consumer<T> sucesso, Consumer<Throwable> aoFalhar) {
        executar(vista, botao, estado, operacao, sucesso, true, aoFalhar);
    }

    private static <T> void executar(BorderPane vista, Button botao, Label estado,
                                     Callable<T> operacao, Consumer<T> sucesso, boolean bloquearVista,
                                     Consumer<Throwable> aoFalhar) {
        var tarefa = new Task<T>() {
            @Override
            protected T call() throws Exception {
                return operacao.call();
            }
        };
        if (botao != null) botao.setDisable(true);
        if (bloquearVista) {
            vista.setDisable(true);
        }
        estado.getStyleClass().remove("feedback-error");
        estado.setText(botao == null ? "A carregar…" : "A processar…");
        tarefa.setOnSucceeded(e -> {
            if (botao != null) botao.setDisable(false);
            if (bloquearVista) {
                vista.setDisable(false);
            }
            if (vista.getScene() != null && vista.getScene().getRoot() == vista) {
                estado.setText("");
                sucesso.accept(tarefa.getValue());
            }
        });
        tarefa.setOnFailed(e -> {
            if (botao != null) botao.setDisable(false);
            if (bloquearVista) {
                vista.setDisable(false);
            }
            if (vista.getScene() != null && vista.getScene().getRoot() == vista) {
                Throwable erro = tarefa.getException();
                String mensagem = erro instanceof IllegalArgumentException || erro instanceof SecurityException
                        || erro instanceof IllegalStateException && erro.getCause() == null
                        ? erro.getMessage() : "Não foi possível concluir a operação. Verifica a ligação e tenta novamente.";
                erro(estado, mensagem);
                if (aoFalhar != null) aoFalhar.accept(erro);
            }
        });
        executarEmSegundoPlano(tarefa);
    }

    static void erro(Label estado, String texto) {
        if (!estado.getStyleClass().contains("feedback-error")) estado.getStyleClass().add("feedback-error");
        estado.setText(texto);
    }

    static Button botao(String texto, Runnable acao) {
        var botao = new Button(texto);
        botao.getStyleClass().add("outline-button");
        acao(botao, acao);
        return botao;
    }

    static void prepararConfirmacao(BorderPane vista, javafx.scene.control.Alert aviso, String acao) {
        aviso.initOwner(vista.getScene().getWindow());
        var painel = aviso.getDialogPane();
        painel.getStylesheets().add(ControlosView.class.getResource("margem.css").toExternalForm());
        painel.getStyleClass().add("margem");
        if (vista.getStyleClass().contains("agregado")) painel.getStyleClass().add("agregado");
        aviso.setGraphic(null);
        var confirmar = (Button) painel.lookupButton(javafx.scene.control.ButtonType.OK);
        confirmar.setText(acao);
        confirmar.getStyleClass().add("action-button");
        var cancelar = (Button) painel.lookupButton(javafx.scene.control.ButtonType.CANCEL);
        cancelar.setText("Cancelar");
        cancelar.getStyleClass().add("outline-button");
    }

    static Button confirmar(BorderPane vista, Label estado, String texto, String pergunta,
                            Runnable operacao, Runnable sucesso) {
        var botao = new Button(texto);
        botao.getStyleClass().add("outline-button");
        acao(botao, () -> {
            var aviso = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION);
            prepararConfirmacao(vista, aviso, "Confirmar");
            aviso.setHeaderText(pergunta);
            if (aviso.showAndWait().orElse(null) == javafx.scene.control.ButtonType.OK) {
                executarConta(vista, botao, estado, () -> {
                    operacao.run();
                    return true;
                }, resultado -> sucesso.run());
            }
        });
        return botao;
    }

    static Label mensagem(String texto) {
        var label = new Label(texto);
        label.setWrapText(true);
        label.getStyleClass().addAll("small", "muted");
        return label;
    }
}
