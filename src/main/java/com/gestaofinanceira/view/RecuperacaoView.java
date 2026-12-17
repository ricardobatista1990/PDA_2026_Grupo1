package com.gestaofinanceira.view;

import com.gestaofinanceira.service.recuperarpassword.RecuperacaoPasswordService;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

import static com.gestaofinanceira.view.ControlosView.*;

final class RecuperacaoView {
    static void ligar(BorderPane vista, Consumer<String> navegar) {
        var painel = (VBox) vista.lookup(".page-body");
        var campos = painel.getChildren();
        var ajuda = (Label) vista.lookup("#recovery-help");
        var email = (TextField) vista.lookup("#recovery-email");
        var enviar = (Button) vista.lookup("#recovery-send");
        var estado = (Label) vista.lookup("#recovery-status");
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        ajuda.setText("Indica o e-mail da conta. Para contas de criança, pede ajuda ao gestor.");
        email.setOnAction(e -> enviar.fire());
        acao(enviar, () -> {
            String endereco = email.getText().strip();
            if (!endereco.contains("@")) {
                erro(estado, "Indica um endereço de e-mail válido.");
                email.requestFocus();
                return;
            }
            executarConta(vista, enviar, estado, () -> {
                try {
                    var servico = RecuperacaoPasswordService.paraMySql();
                    servico.pedirRecuperacaoPersistida(endereco);
                    return servico;
                } catch (IllegalArgumentException | IllegalStateException erro) {
                    throw new IllegalStateException("Recuperação indisponível. Tenta novamente mais tarde ou contacta o administrador.");
                }
            }, servico -> {
                ajuda.setText("Se a conta permitir recuperação, receberás um código por e-mail.");
                if (!email.isEditable()) {
                    var codigo = (PasswordField) vista.lookup("#recovery-code");
                    codigo.clear();
                    codigo.requestFocus();
                    estado.setText("Consulta o e-mail mais recente.");
                    return;
                }
                email.setEditable(false);
                enviar.setText("Reenviar código");
                enviar.getStyleClass().remove("action-button");
                enviar.getStyleClass().add("outline-button");
                var codigo = campo("recovery-code", "Código recebido por e-mail");
                var nova = campo("recovery-password", "Nova palavra-passe");
                var confirmar = campo("recovery-confirm", "Confirmar palavra-passe");
                var guardar = new Button("Redefinir palavra-passe");
                guardar.getStyleClass().add("action-button");
                guardar.setMaxWidth(Double.MAX_VALUE);
                campos.addAll(campos.indexOf(enviar), java.util.List.of(
                        comRotulo(codigo), comRotulo(nova), comRotulo(confirmar), guardar));
                email.setOnAction(e -> codigo.requestFocus());
                codigo.setOnAction(e -> nova.requestFocus());
                nova.setOnAction(e -> confirmar.requestFocus());
                confirmar.setOnAction(e -> guardar.fire());
                codigo.requestFocus();
                acao(guardar, () -> {
                    String texto = codigo.getText().strip();
                    String senha = nova.getText();
                    String repetida = confirmar.getText();
                    executarConta(vista, guardar, estado,
                            () -> servico.redefinirPalavraPassePersistida(endereco, texto, senha, repetida),
                            conta -> navegar.accept("entrar"));
                });
            });
        });
    }

    private static VBox comRotulo(PasswordField campo) {
        var rotulo = new Label(campo.getPromptText());
        rotulo.getStyleClass().add("field-label");
        rotulo.setLabelFor(campo);
        return new VBox(6, rotulo, campo);
    }

    private static PasswordField campo(String id, String titulo) {
        var campo = new PasswordField();
        campo.setId(id);
        campo.setPromptText(titulo);
        campo.getStyleClass().add("soft-field");
        return campo;
    }
}
