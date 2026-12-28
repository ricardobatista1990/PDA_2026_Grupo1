package com.gestaofinanceira.view;

import javafx.beans.NamedArg;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.control.skin.TextFieldSkin;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

/** Mantém um único campo para a edição, o foco e os avisos de validação. */
public final class CampoSenha extends VBox {
    private final ToggleButton olho = new ToggleButton();
    private final SVGPath icone = new SVGPath();
    private final PasswordField campo = new PasswordField() {
        @Override
        public void clear() {
            super.clear();
            olho.setSelected(false);
        }
    };

    public CampoSenha(@NamedArg("campoId") String campoId, @NamedArg("titulo") String titulo,
                      @NamedArg("ajuda") String ajuda) {
        super(6);
        Label rotulo = new Label(titulo);
        rotulo.getStyleClass().add("field-label");
        rotulo.setLabelFor(campo);
        campo.setId(campoId);
        campo.setPromptText(ajuda);
        campo.getStyleClass().addAll("soft-field", "password-input");

        olho.setId(campoId + "-toggle");
        olho.getStyleClass().add("password-toggle");
        olho.setGraphic(icone);
        olho.setAccessibleHelp(titulo);
        olho.disableProperty().bind(campo.disableProperty());
        olho.setOnAction(e -> {
            campo.requestFocus();
            campo.end();
        });
        olho.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ENTER) {
                e.consume();
                olho.fire();
            }
        });
        atualizarBotao(false);
        olho.selectedProperty().addListener((obs, antes, visivel) -> mostrarSenha(visivel));
        StackPane.setAlignment(olho, Pos.CENTER_RIGHT);
        getChildren().addAll(rotulo, new StackPane(campo, olho));
    }

    PasswordField campo() {
        return campo;
    }

    private void mostrarSenha(boolean visivel) {
        atualizarBotao(visivel);
        // Desliga a apresentação anterior antes de ligar a nova ao mesmo campo.
        campo.setSkin(null);
        campo.setSkin(new TextFieldSkin(campo) {
            @Override
            protected String maskText(String texto) {
                return visivel ? texto : super.maskText(texto);
            }
        });
    }

    private void atualizarBotao(boolean visivel) {
        String acao = visivel ? "Ocultar palavra-passe" : "Mostrar palavra-passe";
        olho.setAccessibleText(acao);
        olho.setTooltip(new Tooltip(acao));
        icone.setContent("M1 10 Q10 -3 19 10 Q10 23 1 10 Z M7 10 A3 3 0 1 1 13 10 A3 3 0 1 1 7 10"
                + (visivel ? " M2 2 L18 18" : ""));
    }
}
