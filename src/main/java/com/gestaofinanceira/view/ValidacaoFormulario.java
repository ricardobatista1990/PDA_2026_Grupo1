package com.gestaofinanceira.view;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.beans.Observable;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Control;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextInputControl;

/** Validação local em ordem visual. Só a tentativa de avançar desloca o foco. */
final class ValidacaoFormulario {
    private record Campo(Control controlo, Supplier<String> regra) {}

    private final List<Campo> campos = new ArrayList<>();
    private final Label estado;
    private String aviso;
    private boolean emCorrecao;
    private final InvalidationListener aoEditar = evento -> {
        if (emCorrecao) verificar(false);
    };

    /** Para formulários curtos que mostram os erros apenas junto aos campos. */
    ValidacaoFormulario() {
        this(null);
    }

    ValidacaoFormulario(Label estado) {
        this.estado = estado;
    }

    /** Cada regra devolve a mensagem de erro ou null. Pode depender de outros campos. */
    void adicionar(Control campo, Supplier<String> regra, Observable... dependencias) {
        campos.add(new Campo(campo, regra));
        campo.getProperties().put(ValidacaoFormulario.class, this);
        if (campo instanceof TextInputControl texto) texto.textProperty().addListener(aoEditar);
        if (campo instanceof ComboBoxBase<?> lista) lista.valueProperty().addListener(aoEditar);
        if (campo instanceof DatePicker data) data.getEditor().textProperty().addListener(aoEditar);
        if (campo instanceof CheckBox opcao) opcao.selectedProperty().addListener(aoEditar);
        campo.disabledProperty().addListener(aoEditar);
        campo.visibleProperty().addListener(aoEditar);
        for (Observable dependencia : dependencias) dependencia.addListener(aoEditar);
    }

    static boolean emCorrecao(Control campo) {
        return campo.getProperties().get(ValidacaoFormulario.class) instanceof ValidacaoFormulario grupo
                && grupo.emCorrecao;
    }

    boolean validar() {
        emCorrecao = !verificar(true);
        return !emCorrecao;
    }

    void limpar() {
        emCorrecao = false;
        for (Campo campo : campos) ValidacaoCampos.mostrarErro(campo.controlo(), null);
        limparAviso();
    }

    private boolean verificar(boolean avancar) {
        Control primeiro = null;
        String mensagem = null;
        int erros = 0;
        for (Campo campo : campos) {
            Control controlo = campo.controlo();
            String erro = controlo.isDisabled() || !controlo.isVisible() ? null : campo.regra().get();
            ValidacaoCampos.mostrarErro(controlo, erro);
            if (erro == null) continue;
            erros++;
            if (primeiro == null) {
                primeiro = controlo;
                mensagem = erro;
            }
        }
        if (primeiro == null) {
            limparAviso();
            return true;
        }
        if (estado != null) {
            aviso = erros == 1 ? mensagem : erros + " campos por corrigir. " + mensagem;
            ControlosView.erro(estado, aviso);
        }
        if (avancar) focar(primeiro);
        return false;
    }

    private void limparAviso() {
        // Não apagar mensagens do servidor ou de uma consulta posterior.
        if (aviso != null && aviso.equals(estado.getText())) {
            estado.setText("");
            estado.getStyleClass().remove("feedback-error");
        }
        aviso = null;
    }

    private static void focar(Control campo) {
        campo.requestFocus();
        // O tamanho da página muda quando os avisos aparecem.
        Platform.runLater(() -> {
            if (campo.getScene() == null || !campo.getStyleClass().contains("input-invalid")) return;
            if (campo.getScene().getFocusOwner() != campo && !campo.isFocused()) return;
            for (Node pai = campo.getParent(); pai != null; pai = pai.getParent()) {
                if (!(pai instanceof ScrollPane pagina)) continue;
                pagina.applyCss();
                pagina.layout();
                Node conteudo = pagina.getContent();
                double altura = pagina.getViewportBounds().getHeight();
                double excesso = conteudo.getLayoutBounds().getHeight() - altura;
                if (excesso <= 0) return;
                double topo = conteudo.sceneToLocal(campo.localToScene(0, 0)).getY();
                double inicio = pagina.getVvalue() * excesso;
                if (topo - 36 < inicio || topo + campo.getHeight() + 48 > inicio + altura) {
                    pagina.setVvalue(Math.max(0, Math.min(1, (topo - 40) / excesso)));
                }
                return;
            }
        });
    }
}
