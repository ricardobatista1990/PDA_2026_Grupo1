package com.gestaofinanceira.view;

import javafx.concurrent.Task;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;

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

    static void acao(Button botao, Runnable acao) {
        botao.setDisable(false);
        botao.setTooltip(null);
        botao.setAccessibleText(null);
        botao.setOnAction(e -> acao.run());
    }

    static <T> void executar(BorderPane vista, Button botao, Label estado,
                             Callable<T> operacao, Consumer<T> sucesso) {
        executar(vista, botao, estado, operacao, sucesso, false);
    }

    static <T> void executarConta(BorderPane vista, Button botao, Label estado,
                                  Callable<T> operacao, Consumer<T> sucesso) {
        executar(vista, botao, estado, operacao, sucesso, true);
    }

    private static <T> void executar(BorderPane vista, Button botao, Label estado,
                                     Callable<T> operacao, Consumer<T> sucesso, boolean bloquearVista) {
        var tarefa = new Task<T>() {
            @Override
            protected T call() throws Exception {
                return operacao.call();
            }
        };
        botao.setDisable(true);
        if (bloquearVista) {
            vista.setDisable(true);
        }
        estado.setText("A processar…");
        tarefa.setOnSucceeded(e -> {
            botao.setDisable(false);
            if (bloquearVista) {
                vista.setDisable(false);
            }
            if (vista.getScene() != null && vista.getScene().getRoot() == vista) {
                estado.setText("");
                sucesso.accept(tarefa.getValue());
            }
        });
        tarefa.setOnFailed(e -> {
            botao.setDisable(false);
            if (bloquearVista) {
                vista.setDisable(false);
            }
            if (vista.getScene() != null && vista.getScene().getRoot() == vista) {
                Throwable erro = tarefa.getException();
                String mensagem = erro instanceof IllegalArgumentException || erro instanceof SecurityException
                        || erro instanceof IllegalStateException && erro.getCause() == null
                        ? erro.getMessage() : "Não foi possível concluir a operação. Verifica a ligação e tenta novamente.";
                estado.setText(mensagem);
            }
        });
        EXECUTOR.execute(tarefa);
    }

    static Label mensagem(String texto) {
        var label = new Label(texto);
        label.setWrapText(true);
        label.getStyleClass().addAll("small", "muted");
        return label;
    }
}
