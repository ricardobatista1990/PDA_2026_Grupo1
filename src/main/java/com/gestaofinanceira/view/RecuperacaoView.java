package com.gestaofinanceira.view;

import com.gestaofinanceira.service.recuperarPassword.RecuperacaoPasswordService;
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
        var painel = (VBox) vista.lookup(".prototype-card");
        var campos = painel.getChildren();
        var ajuda = (Label) campos.get(1);
        var email = (TextField) campos.get(2);
        var enviar = (Button) campos.get(3);
        ajuda.setText("Indica o e-mail da conta. Para contas de criança, pede ajuda ao gestor.");
        var estado = mensagem("");
        campos.add(4, estado);
        enviar.setText("Enviar código");
        acao(enviar, () -> {
            String endereco = email.getText().strip();
            if (!endereco.contains("@")) {
                estado.setText("Indica um endereço de e-mail válido.");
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
                    ((PasswordField) vista.lookup("#recovery-code")).clear();
                    estado.setText("Consulta o e-mail mais recente.");
                    return;
                }
                email.setEditable(false);
                enviar.setText("Reenviar código");
                var codigo = campo("recovery-code", "Código recebido por e-mail");
                var nova = campo("recovery-password", "Nova palavra-passe");
                var confirmar = campo("recovery-confirm", "Confirmar palavra-passe");
                var guardar = new Button("Redefinir palavra-passe");
                guardar.getStyleClass().add("action-button");
                campos.addAll(3, java.util.List.of(codigo, nova, confirmar, guardar));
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

    private static PasswordField campo(String id, String titulo) {
        var campo = new PasswordField();
        campo.setId(id);
        campo.setPromptText(titulo);
        campo.getStyleClass().add("soft-field");
        return campo;
    }
}
