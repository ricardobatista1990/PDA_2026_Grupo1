package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.orcamento.RascunhoOrcamento;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

/** Os controlos só trabalham com o rascunho local. Não há consultas ao mudar de campo. */
final class CamposOrcamento {
    private final RascunhoOrcamento rascunho;
    private final Label estado;
    private final ValidacaoFormulario validacao;
    private final Runnable atualizar, situacao;
    private final List<Rubrica> catalogo = new ArrayList<>();
    private final ComboBox<String> tipo = new ComboBox<>();
    private final ComboBox<Rubrica> categorias = new ComboBox<>();
    private final TextField valor = new TextField();
    private final Button retirar = ControlosView.botao("Retirar categoria", this::retirar);
    private Rubrica selecionada;
    private boolean aSelecionar;

    CamposOrcamento(RascunhoOrcamento rascunho, List<Rubrica> ativas, Label estado, Runnable atualizar, Runnable situacao) {
        this.rascunho = rascunho;
        this.estado = estado;
        this.validacao = new ValidacaoFormulario(estado);
        this.atualizar = atualizar;
        this.situacao = situacao;
        // As categorias inativas já usadas permanecem disponíveis no respetivo plano.
        for (LinhaOrcamento linha : rascunho.linhas()) catalogo.add(linha.getRubrica());
        for (Rubrica rubrica : ativas) if (!catalogo.contains(rubrica)) catalogo.add(rubrica);
    }

    void montar(BorderPane vista, VBox editor) {
        tipo.setId("budget-line-type");
        tipo.setPromptText("Tipo");
        tipo.setAccessibleText("Tipo");
        tipo.getItems().addAll(TipoRubrica.GASTO, TipoRubrica.RENDIMENTO);
        tipo.getStyleClass().add("soft-field");
        tipo.setMaxWidth(Double.MAX_VALUE);
        categorias.setId("budget-line-rubric");
        categorias.setAccessibleText("Categoria");
        categorias.getStyleClass().add("soft-field");
        categorias.setMaxWidth(Double.MAX_VALUE);
        categorias.setDisable(true);
        MovimentosController.prepararRubricas(categorias, "Categoria");
        valor.setId("budget-line-value");
        valor.setPromptText("0,00");
        valor.getStyleClass().add("soft-field");
        retirar.setId("budget-line-remove");
        retirar.getStyleClass().setAll("button", "text-link", "danger-title");
        ControlosView.detalhe(retirar, "Retira a categoria e o respetivo valor apenas deste rascunho.");
        retirar.managedProperty().bind(retirar.visibleProperty());
        Label rotulo = new Label("Valor anual (€)");
        rotulo.setLabelFor(valor);
        editor.getChildren().addAll(tipo, categorias, rotulo, valor,
                ControlosView.mensagem("Sai do campo ou prime Enter para atualizar o resumo."), retirar);
        ValidacaoCampos.configurarCampoNumerico(vista, "budget-line-value", true, 12, null, BigDecimal.ZERO, false);
        validacao.adicionar(valor, this::erroValor);
        valor.setOnAction(e -> aplicar());
        valor.focusedProperty().addListener((obs, antes, foco) -> {
            if (!foco) aplicar();
        });
        valor.textProperty().addListener((obs, antes, agora) -> situacao.run());
        tipo.valueProperty().addListener((obs, antes, agora) -> mudarTipo(antes, agora));
        categorias.valueProperty().addListener((obs, antes, agora) -> mudarCategoria(agora));
        mostrarValor();
        if (!rascunho.linhas().isEmpty()) {
            Rubrica primeira = rascunho.linhas().get(0).getRubrica();
            tipo.setValue(primeira.getTipoRubrica().getDesignacao());
            categorias.setValue(primeira);
        }
        if (catalogo.isEmpty()) estado.setText("O catálogo não tem categorias ativas.");
    }

    private void mudarTipo(String antes, String agora) {
        if (aSelecionar) return;
        aSelecionar = true;
        try {
            if (!aplicar()) {
                tipo.setValue(antes);
                return;
            }
            selecionada = null;
            categorias.setValue(null);
            categorias.getItems().setAll(catalogo.stream()
                    .filter(r -> r.getTipoRubrica().getDesignacao().equals(agora)).toList());
            categorias.setDisable(categorias.getItems().isEmpty());
            mostrarValor();
        } finally {
            aSelecionar = false;
        }
    }

    private void mudarCategoria(Rubrica nova) {
        if (aSelecionar) return;
        // A ComboBox já mudou. O montante que falta aplicar ainda pertence à seleção anterior.
        if (!aplicar()) {
            aSelecionar = true;
            try {
                categorias.setValue(selecionada);
            } finally {
                aSelecionar = false;
            }
            return;
        }
        selecionada = nova;
        mostrarValor();
    }

    private String valorAtual() {
        LinhaOrcamento linha = rascunho.linha(selecionada);
        return linha == null ? "" : linha.getValorPrevisto().toPlainString().replace('.', ',');
    }

    void mostrarValor() {
        validacao.limpar();
        valor.setDisable(selecionada == null);
        valor.setText(valorAtual());
        retirar.setVisible(rascunho.linha(selecionada) != null);
        situacao.run();
    }

    boolean pendente() {
        return selecionada != null && !valorAtual().equals(valor.getText());
    }

    boolean temValor() {
        return selecionada != null && !valor.getText().isBlank();
    }

    private String erroValor() {
        if (!pendente()) return null;
        if (valor.getText().isBlank()) return "Indica o valor ou escolhe «Retirar categoria».";
        return ValidacaoCampos.erroMontante(valor.getText(), BigDecimal.ZERO, LinhaOrcamento.VALOR_MAXIMO, true);
    }

    boolean aplicar() {
        if (!pendente()) return true;
        if (!validacao.validar()) return false;
        try {
            rascunho.definir(selecionada, new BigDecimal(valor.getText().replace(',', '.')));
        } catch (IllegalArgumentException | IllegalStateException erro) {
            ControlosView.erro(estado, erro.getMessage());
            return false;
        }
        estado.setText("");
        mostrarValor();
        atualizar.run();
        return true;
    }

    private void retirar() {
        rascunho.retirar(selecionada);
        estado.setText("");
        mostrarValor();
        atualizar.run();
    }
}
