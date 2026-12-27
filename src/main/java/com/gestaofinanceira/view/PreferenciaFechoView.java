package com.gestaofinanceira.view;

import java.util.prefs.Preferences;

import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

/** Preferência de apresentação local. Não altera fechos nem permissões do agregado. */
final class PreferenciaFechoView {
    private final Preferences preferencias;
    private static final String CHAVE = "fechoManual";

    PreferenciaFechoView(Preferences preferencias) {
        this.preferencias = preferencias;
    }

    static PreferenciaFechoView daConta(long utilizador, boolean persistente) {
        // Preserva o caminho das contas normais sem reutilizar a escolha nos ambientes de demonstração.
        String ambiente = !persistente ? "memoria/" :
                com.gestaofinanceira.dao.DatabaseConnection.demonstracaoLocal() ? "demo/" : "";
        return new PreferenciaFechoView(Preferences.userNodeForPackage(PreferenciaFechoView.class)
                .node(ambiente + "contas/" + utilizador));
    }

    boolean ativa() {
        return preferencias.getBoolean(CHAVE, false);
    }

    void ligar(BorderPane vista, String ecra, boolean gestor) {
        if (vista.lookup("#settings-close") instanceof CheckBox opcao) {
            opcao.setSelected(ativa());
            opcao.setOnAction(e -> preferencias.putBoolean(CHAVE, opcao.isSelected()));
        }
        if (!(vista.lookup("#go-fecho") instanceof Button fechar)) return;
        if (!gestor) {
            fechar.setManaged(false);
            fechar.setVisible(false);
            return;
        }
        mostrar(fechar);
        if (!ecra.equals("movements") || preferencias.get(CHAVE, null) != null) return;
        Platform.runLater(() -> {
            if (vista.getScene() == null || vista.getScene().getRoot() != vista) return;
            Alert aviso = new Alert(Alert.AlertType.CONFIRMATION);
            ControlosView.prepararConfirmacao(vista, aviso, "Ativar fecho manual");
            aviso.setTitle("Fecho de períodos");
            aviso.setHeaderText(null);
            Label titulo = new javafx.scene.control.Label("Queres usar o fecho mensal?");
            titulo.getStyleClass().add("section-title");
            titulo.setWrapText(true);
            aviso.getDialogPane().setPrefWidth(460);
            aviso.getDialogPane().setContent(new VBox(12, titulo,
                    ControlosView.mensagem("Depois de o mês terminar, o gestor pode fechá-lo para bloquear alterações aos movimentos. Nenhum mês fecha automaticamente."),
                    ControlosView.mensagem("Esta escolha só muda os teus atalhos neste dispositivo. Outros gestores podem fechar períodos. Podes mudar a opção em Definições.")));
            Button nao = (Button) aviso.getDialogPane().lookupButton(ButtonType.CANCEL);
            nao.setText("Não usar");
            nao.setDefaultButton(true);
            ((Button) aviso.getDialogPane().lookupButton(ButtonType.OK)).setDefaultButton(false);
            aviso.setOnShown(e -> nao.requestFocus());
            preferencias.putBoolean(CHAVE, aviso.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK);
            mostrar(fechar);
        });
    }

    private void mostrar(Button botao) {
        botao.setManaged(ativa());
        botao.setVisible(ativa());
    }
}
