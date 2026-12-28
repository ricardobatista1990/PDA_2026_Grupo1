package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.orcamento.RascunhoOrcamento;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Os controlos só trabalham com o rascunho local. Não há consultas ao mudar de campo. */
final class CamposOrcamento {
    private static final String AJUDA = "Aplica o valor com ✓, Enter ou ao sair do campo. Na tabela, usa o lápis.";
    private final RascunhoOrcamento rascunho;
    private final Label estado;
    private final ValidacaoFormulario validacao;
    private final Consumer<Rubrica> atualizar;
    private final Runnable situacao;
    private final List<Rubrica> catalogo = new ArrayList<>();
    private final ComboBox<String> tipo = new ComboBox<>();
    private final ComboBox<Rubrica> categorias = new ComboBox<>();
    private final TextField valor = new TextField();
    private final Button aplicarValor = ControlosView.botao("✓", this::aplicar);
    private final Label estadoValor = ControlosView.mensagem(AJUDA);
    private final Button retirar = ControlosView.botao("Retirar categoria", this::retirar);
    private Rubrica selecionada;
    private boolean aSelecionar;
    private EdicaoLinha edicao;

    private record EdicaoLinha(Rubrica categoria, HBox linha, Button botao, TextField campo,
                               ValidacaoFormulario validacao) {}

    CamposOrcamento(RascunhoOrcamento rascunho, List<Rubrica> ativas, Label estado,
                    Consumer<Rubrica> atualizar, Runnable situacao) {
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
        HBox.setHgrow(valor, Priority.ALWAYS);
        aplicarValor.setId("budget-line-apply");
        aplicarValor.setAccessibleText("Aplicar valor anual ao rascunho");
        ControlosView.detalhe(aplicarValor, "Aplica o valor desta categoria sem confirmar o orçamento.");
        HBox montante = new HBox(8, valor, aplicarValor);
        montante.setAlignment(Pos.CENTER_LEFT);
        estadoValor.setId("budget-line-status");
        retirar.setId("budget-line-remove");
        retirar.getStyleClass().setAll("button", "danger-button");
        ControlosView.detalhe(retirar, "Retira a categoria e o respetivo valor apenas deste rascunho.");
        retirar.managedProperty().bind(retirar.visibleProperty());
        Label rotulo = new Label("Valor anual (€)");
        rotulo.setLabelFor(valor);
        editor.getChildren().addAll(tipo, categorias, rotulo, montante, estadoValor, retirar);
        ValidacaoCampos.configurarCampoNumerico(valor, true, 12, null, BigDecimal.ZERO, false);
        validacao.adicionar(valor, () -> formularioAlterado() ? erroValor(valor) : null);
        valor.setOnAction(e -> aplicar());
        valor.focusedProperty().addListener((obs, antes, foco) -> {
            if (!foco && edicao == null) aplicar();
        });
        // Um clique num texto ou num espaço vazio nem sempre muda o foco no JavaFX.
        vista.addEventFilter(MouseEvent.MOUSE_PRESSED, evento -> {
            if (edicao == null) return;
            TextField campo = edicao.campo();
            if (campo.contains(campo.sceneToLocal(evento.getSceneX(), evento.getSceneY()))) return;
            // Uma linha inválida impede editar outro valor, mas permite deslocar a página ou descartar.
            if (!aplicar() && valor.contains(valor.sceneToLocal(evento.getSceneX(), evento.getSceneY()))) evento.consume();
        });
        valor.textProperty().addListener((obs, antes, agora) -> {
            atualizarAplicacao();
            situacao.run();
        });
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

    private String valorAtual(Rubrica categoria) {
        LinhaOrcamento linha = rascunho.linha(categoria);
        return linha == null ? "" : linha.getValorPrevisto().toPlainString().replace('.', ',');
    }

    void mostrarValor() {
        validacao.limpar();
        valor.setDisable(selecionada == null);
        valor.setText(valorAtual(selecionada));
        atualizarAplicacao();
        retirar.setVisible(rascunho.linha(selecionada) != null);
        situacao.run();
    }

    private void atualizarAplicacao() {
        aplicarValor.setDisable(!formularioAlterado());
        if (!AJUDA.equals(estadoValor.getText())) {
            estadoValor.setText(AJUDA);
            estadoValor.getStyleClass().setAll("label", "small", "muted");
        }
    }

    boolean pendente() {
        return formularioAlterado() || edicao != null && !valorAtual(edicao.categoria()).equals(edicao.campo().getText());
    }

    private boolean formularioAlterado() {
        return selecionada != null && !valorAtual(selecionada).equals(valor.getText());
    }

    boolean temValor() {
        return selecionada != null && !valor.getText().isBlank();
    }

    private String erroValor(TextField campo) {
        if (campo.getText().isBlank()) return campo == valor
                ? "Indica o valor ou escolhe «Retirar categoria»." : "Indica o valor anual ou prime Esc para cancelar.";
        return ValidacaoCampos.erroMontante(campo.getText(), BigDecimal.ZERO, LinhaOrcamento.VALOR_MAXIMO, true);
    }

    void editarNaTabela(Rubrica categoria, HBox linha, Button botao) {
        if (!aplicar()) return;
        atualizarAplicacao();
        TextField campo = new TextField(valorAtual(categoria));
        campo.setId("budget-row-value");
        campo.setAccessibleText("Valor anual de " + categoria.getNome() + " em euros");
        campo.getStyleClass().addAll("soft-field", "budget-amount");
        ValidacaoCampos.configurarCampoNumerico(campo, true, 12, LinhaOrcamento.VALOR_MAXIMO, BigDecimal.ZERO, true);
        ValidacaoFormulario regras = new ValidacaoFormulario(estado);
        regras.adicionar(campo, () -> erroValor(campo));
        edicao = new EdicaoLinha(categoria, linha, botao, campo, regras);
        linha.getChildren().set(linha.getChildren().indexOf(botao), campo);
        campo.setOnAction(e -> {
            if (aplicar()) botao.requestFocus();
            e.consume();
        });
        campo.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                e.consume();
                terminarEdicao();
                botao.requestFocus();
            }
        });
        campo.focusedProperty().addListener((obs, antes, foco) -> {
            if (!foco && edicao != null && edicao.campo() == campo) aplicar();
        });
        campo.textProperty().addListener((obs, antes, agora) -> situacao.run());
        campo.requestFocus();
        campo.selectAll();
    }

    private void terminarEdicao() {
        if (edicao == null) return;
        EdicaoLinha anterior = edicao;
        edicao = null; // Retirar o campo pode disparar a perda de foco.
        anterior.validacao().limpar();
        var filhos = anterior.linha().getChildren();
        filhos.set(filhos.indexOf(anterior.campo()), anterior.botao());
        ValidacaoCampos.retirarAviso(anterior.campo());
        situacao.run();
    }

    boolean aplicar() {
        if (!pendente()) {
            terminarEdicao();
            return true;
        }
        Rubrica categoria = edicao == null ? selecionada : edicao.categoria();
        TextField campo = edicao == null ? valor : edicao.campo();
        ValidacaoFormulario regras = edicao == null ? validacao : edicao.validacao();
        if (!regras.validar()) return false;
        try {
            rascunho.definir(categoria, new BigDecimal(campo.getText().replace(',', '.')));
        } catch (IllegalArgumentException | IllegalStateException erro) {
            ControlosView.erro(estado, erro.getMessage());
            return false;
        }
        terminarEdicao();
        estado.setText("");
        mostrarValor();
        atualizar.accept(categoria);
        estadoValor.setText("Valor aplicado ao rascunho · " + categoria.getNome());
        estadoValor.getStyleClass().setAll("label", "small", "positive");
        return true;
    }

    private void retirar() {
        if (edicao != null && !aplicar()) return;
        rascunho.retirar(selecionada);
        estado.setText("");
        mostrarValor();
        atualizar.accept(selecionada);
    }
}
