package com.gestaofinanceira.view;

import com.gestaofinanceira.service.recuperarpassword.RecuperacaoPasswordService;

import java.util.function.Consumer;

import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

import static com.gestaofinanceira.view.ControlosView.*;

final class RecuperacaoView {
    private final BorderPane vista;
    private final Consumer<String> navegar;
    private final ObservableList<Node> campos;
    private final Label ajuda;
    private final TextField email;
    private final Button enviar;
    private final Label estado;
    private RecuperacaoPasswordService recuperacao;
    private ValidacaoFormulario redefinicao;

    static void ligar(BorderPane vista, Consumer<String> navegar) {
        RecuperacaoView formulario = new RecuperacaoView(vista, navegar);
        formulario.prepararEnvio();
    }

    private RecuperacaoView(BorderPane vista, Consumer<String> navegar) {
        this.vista = vista;
        this.navegar = navegar;
        VBox painel = (VBox) vista.lookup(".page-body");
        campos = painel.getChildren();
        ajuda = (Label) vista.lookup("#recovery-help");
        email = (TextField) vista.lookup("#recovery-email");
        enviar = (Button) vista.lookup("#recovery-send");
        estado = (Label) vista.lookup("#recovery-status");
    }

    private void prepararEnvio() {
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        ajuda.setText("Indica o e-mail da conta. Para contas de criança, pede ajuda ao gestor.");
        email.setOnAction(e -> enviar.fire());
        ValidacaoFormulario envio = new ValidacaoFormulario(estado);
        ContaController.validarEmail(envio, email);
        acao(enviar, () -> {
            if (!envio.validar()) return;
            String endereco = email.getText().strip();
            executarConta(vista, enviar, estado, () -> pedirCodigo(endereco),
                    servico -> mostrarRedefinicao(servico, endereco));
        });
    }

    private RecuperacaoPasswordService pedirCodigo(String endereco) {
        RecuperacaoPasswordService servico = RecuperacaoPasswordService.paraMySql();
        servico.pedirRecuperacaoPersistida(endereco);
        return servico;
    }

    private void mostrarRedefinicao(RecuperacaoPasswordService servico, String endereco) {
        recuperacao = servico;
        ajuda.setText("Enviámos um código para o teu e-mail. Tens "
                + RecuperacaoPasswordService.VALIDADE_MINUTOS_PADRAO + " minutos para o utilizar.");
        if (!email.isEditable()) {
            PasswordField codigo = (PasswordField) vista.lookup("#recovery-code");
            redefinicao.limpar();
            codigo.clear();
            ((PasswordField) vista.lookup("#recovery-password")).clear();
            ((PasswordField) vista.lookup("#recovery-confirm")).clear();
            codigo.requestFocus();
            estado.setText("Consulta o e-mail mais recente.");
            return;
        }
        email.setEditable(false);
        enviar.setText("Reenviar código");
        enviar.getStyleClass().remove("action-button");
        enviar.getStyleClass().add("outline-button");
        PasswordField codigo = campo("recovery-code", "Código recebido por e-mail");
        CampoSenha novaSenha = new CampoSenha("recovery-password", "Nova palavra-passe", "Pelo menos 8 caracteres");
        CampoSenha confirmacao = new CampoSenha("recovery-confirm", "Confirmar palavra-passe", "Repete a palavra-passe");
        PasswordField nova = novaSenha.campo();
        PasswordField confirmar = confirmacao.campo();
        Button guardar = new Button("Redefinir palavra-passe");
        guardar.getStyleClass().add("action-button");
        guardar.setMaxWidth(Double.MAX_VALUE);
        campos.addAll(campos.indexOf(enviar), java.util.List.of(
                comRotulo(codigo), novaSenha, confirmacao, guardar));
        email.setOnAction(e -> codigo.requestFocus());
        codigo.setOnAction(e -> nova.requestFocus());
        nova.setOnAction(e -> confirmar.requestFocus());
        confirmar.setOnAction(e -> guardar.fire());
        codigo.requestFocus();
        redefinicao = new ValidacaoFormulario(estado);
        int tamanho = RecuperacaoPasswordService.TAMANHO_CODIGO;
        redefinicao.adicionar(codigo, () -> codigo.getText().strip().matches("[0-9]{" + tamanho + "}")
                ? null : "Indica os " + tamanho + " algarismos do código recebido.");
        ContaController.validarSenhaEConfirmacao(redefinicao, nova, confirmar);
        acao(guardar, () -> {
            if (!redefinicao.validar()) return;
            String texto = codigo.getText().strip();
            String senha = nova.getText();
            String repetida = confirmar.getText();
            nova.clear();
            confirmar.clear();
            executarConta(vista, guardar, estado,
                    () -> recuperacao.redefinirPalavraPassePersistida(endereco, texto, senha, repetida),
                    conta -> navegar.accept("entrar"));
        });
    }

    private static VBox comRotulo(PasswordField campo) {
        Label rotulo = new Label(campo.getPromptText());
        rotulo.getStyleClass().add("field-label");
        rotulo.setLabelFor(campo);
        return new VBox(6, rotulo, campo);
    }

    private static PasswordField campo(String id, String titulo) {
        PasswordField campo = new PasswordField();
        campo.setId(id);
        campo.setPromptText(titulo);
        campo.getStyleClass().add("soft-field");
        return campo;
    }
}
