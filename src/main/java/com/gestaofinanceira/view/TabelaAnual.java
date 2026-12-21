package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.analise.AnaliseService;
import com.gestaofinanceira.controller.orcamento.OrcamentoService;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Consumer;

/** Os campos seguem a linha ao ordenar. Nunca se altera a linha persistida durante a revisão. */
final class TabelaAnual extends VBox {
    private final GridPane grelha = new GridPane();
    private final List<LinhaOrcamento> ordem;
    private final Map<LinhaOrcamento, TextField> campos = new IdentityHashMap<>();
    private final Map<LinhaOrcamento, Label> medias = new IdentityHashMap<>();
    private final Label estado = ControlosView.mensagem("");
    private final Label totais = ControlosView.mensagem("");
    private final ComboBox<String> mes = new ComboBox<>();
    private final Button guardar = new Button("Guardar alterações");
    private final javafx.beans.property.BooleanProperty pendente = new javafx.beans.property.SimpleBooleanProperty();
    javafx.beans.property.ReadOnlyBooleanProperty pendenteProperty() { return pendente; }
    private LinhaOrcamento atual;

    TabelaAnual(List<LinhaOrcamento> linhas, boolean editar, Consumer<LinhaOrcamento> selecionar,
                java.util.function.BiConsumer<Map<LinhaOrcamento, BigDecimal>, Label> gravar) {
        ordem = new ArrayList<>(linhas);
        setSpacing(12);
        getStyleClass().add("card");
        setId("budget-table");
        grelha.setHgap(8);
        grelha.setVgap(6);
        for (int largura : new int[]{22, 32, 24, 22}) {
            var coluna = new ColumnConstraints();
            coluna.setPercentWidth(largura);
            grelha.getColumnConstraints().add(coluna);
        }
        var categoria = new Label("Categoria");
        var nome = new Button("Rubrica ↕");
        nome.getStyleClass().add("text-link");
        nome.setId("budget-sort-name");
        nome.setAccessibleText("Ordenar por rubrica");
        nome.setOnAction(e -> {
            Comparator<LinhaOrcamento> comparar = Comparator.comparing(l -> l.getRubrica().getNome(),
                    java.text.Collator.getInstance(Locale.forLanguageTag("pt-PT")));
            boolean asc = !nome.getText().endsWith("↑");
            ordem.sort(asc ? comparar : comparar.reversed());
            nome.setText(asc ? "Rubrica ↑" : "Rubrica ↓");
            distribuir();
            focar();
        });
        var anual = new Label("Anual (€)");
        var mensal = new Label("Média mensal");
        for (var titulo : List.of(anual, mensal)) {
            titulo.setAlignment(Pos.CENTER_RIGHT);
            titulo.setMaxWidth(Double.MAX_VALUE);
            titulo.setWrapText(true);
        }
        grelha.addRow(0, categoria, nome, anual, mensal);
        for (var linha : linhas) {
            var campo = new TextField(linha.getValorPrevisto().toPlainString().replace('.', ','));
            campo.setId("annual-value-" + linha.getId());
            campo.setAccessibleText("Valor anual em euros · " + linha.getRubrica().getNome());
            campo.setMinWidth(0);
            campo.setAlignment(Pos.CENTER_RIGHT);
            campo.setEditable(editar);
            campo.getStyleClass().add(editar ? "soft-field" : "annual-readonly");
            campo.setOnKeyPressed(e -> {
                if (e.getCode() == javafx.scene.input.KeyCode.ESCAPE && editar) {
                    campo.setText(linha.getValorPrevisto().toPlainString().replace('.', ','));
                    e.consume();
                }
            });
            campo.focusedProperty().addListener((o, antes, foco) -> {
                if (foco) selecionar.accept(linha);
            });
            campo.textProperty().addListener((o, antes, texto) -> {
                if (linha != atual) selecionar.accept(linha);
                atualizar();
            });
            campos.put(linha, campo);
            var media = new Label();
            media.setAlignment(Pos.CENTER_RIGHT);
            media.setMaxWidth(Double.MAX_VALUE);
            media.setWrapText(true);
            medias.put(linha, media);
        }
        distribuir();
        for (var m : java.time.Month.values()) mes.getItems().add(m.getDisplayName(
                java.time.format.TextStyle.FULL, Locale.forLanguageTag("pt-PT")));
        mes.getSelectionModel().selectFirst();
        mes.setAccessibleText("Mês do resumo previsto");
        mes.getStyleClass().add("soft-field");
        mes.setOnAction(e -> atualizar());
        guardar.setId("budget-save-values");
        guardar.getStyleClass().add("action-button");
        guardar.setOnAction(e -> {
            var alteradas = new LinkedHashMap<LinhaOrcamento, BigDecimal>();
            for (var linha : ordem) {
                var valor = copia(linha).getValorPrevisto();
                if (valor.compareTo(linha.getValorPrevisto()) != 0) alteradas.put(linha, valor);
            }
            if (!alteradas.isEmpty()) gravar.accept(alteradas, estado);
        });
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        var titulo = new Label(editar ? "Valores anuais por rubrica" : "Previsão por rubrica");
        titulo.getStyleClass().add("section-title");
        getChildren().addAll(titulo, ControlosView.mensagem("O valor anual é repartido por 12 meses. Os cêntimos restantes entram nos primeiros meses."),
                new FlowPane(12, 8, mes, totais), grelha, estado);
        if (editar) {
            var repor = new Button("Repor valores guardados");
            repor.getStyleClass().add("text-link");
            repor.visibleProperty().bind(pendente);
            repor.managedProperty().bind(pendente);
            repor.setOnAction(e -> {
                var selecionada = atual;
                for (var linha : ordem) campos.get(linha).setText(linha.getValorPrevisto().toPlainString().replace('.', ','));
                if (selecionada != null) selecionar.accept(selecionada);
                focar();
            });
            getChildren().add(new FlowPane(12, 8, guardar, repor));
        }
        atualizar();
    }

    private void distribuir() {
        grelha.getChildren().remove(4, grelha.getChildren().size());
        int i = 1;
        for (var linha : ordem) {
            boolean gasto = TipoRubrica.GASTO.equals(linha.getRubrica().getTipoRubrica().getDesignacao());
            var tipo = new Label(gasto ? "↘ Gasto" : "↗ Rendimento");
            tipo.getStyleClass().add(gasto ? "negative" : "positive");
            tipo.setWrapText(true);
            var catalogo = linha.getRubrica().getCategoriaCatalogo();
            if (!catalogo.isBlank() && !catalogo.equalsIgnoreCase(linha.getRubrica().getTipoRubrica().getDesignacao()))
                tipo.setText(tipo.getText() + " · " + catalogo);
            grelha.addRow(i++, tipo, ControlosView.mensagem(linha.getRubrica().getNome()),
                    campos.get(linha), medias.get(linha));
        }
    }

    private LinhaOrcamento copia(LinhaOrcamento linha) {
        var texto = campos.get(linha).getText().strip().replace(',', '.');
        if (!texto.matches("[0-9]+([.][0-9]{1,2})?")) throw new NumberFormatException();
        var valor = new BigDecimal(texto);
        return new LinhaOrcamento(linha.getId(), linha.getOrcamentoAnual(), linha.getRubrica(), valor,
                linha.getPercentagemRendimento());
    }

    private void atualizar() {
        var revistas = new ArrayList<LinhaOrcamento>();
        String erro = "";
        boolean mudou = false;
        for (var linha : ordem) {
            var campo = campos.get(linha);
            campo.getStyleClass().remove("input-invalid");
            try {
                var revista = copia(linha);
                revistas.add(revista);
                mudou |= revista.getValorPrevisto().compareTo(linha.getValorPrevisto()) != 0;
                medias.get(linha).setText(OrcamentosController.moeda(revista.getValorMensal()));
            } catch (IllegalArgumentException ex) {
                campo.getStyleClass().add("input-invalid");
                medias.get(linha).setText("—");
                if (erro.isEmpty()) erro = linha.getRubrica().getNome() + " · "
                        + (ex instanceof NumberFormatException ? "Indica um valor anual válido." : ex.getMessage());
            }
        }
        boolean invalido = !erro.isEmpty();
        guardar.setDisable(!mudou || invalido);
        pendente.set(mudou || invalido);
        estado.getStyleClass().remove("feedback-error");
        if (invalido) ControlosView.erro(estado, erro);
        else estado.setText(mudou ? "Guarda as alterações antes de confirmar ou modificar as rubricas." : "");
        totais.setText("Revê os valores para ver o resumo mensal.");
        if (!invalido && !ordem.isEmpty()) {
            var plano = ordem.get(0).getOrcamentoAnual();
            var resumo = new AnaliseService().doMes(plano.getAgregado(),
                    YearMonth.of(plano.getAno(), mes.getSelectionModel().getSelectedIndex() + 1), List.of(), revistas);
            totais.setText("↗ Rendimentos " + OrcamentosController.moeda(resumo.ganhosOrcamentados())
                    + "    ↘ Gastos " + OrcamentosController.moeda(resumo.gastosOrcamentados())
                    + "    Saldo " + OrcamentosController.moeda(resumo.saldoOrcamentado()));
        }
    }

    void gravada() { pendente.set(false); }
    void selecionar(LinhaOrcamento linha) {
        if (atual != null) campos.get(atual).getStyleClass().remove("annual-selected");
        atual = linha;
        if (linha != null) campos.get(linha).getStyleClass().add("annual-selected");
    }
    void focar() { if (atual != null) campos.get(atual).requestFocus(); }

    // Compatibilidade temporária com develop anterior à introdução de alterarValores.
    static void gravar(OrcamentoService servico, Long plano, Map<Long, BigDecimal> valores) {
        if (valores.isEmpty()) return;
        if (valores.size() == 1) {
            var entrada = valores.entrySet().iterator().next();
            servico.alterarValor(plano, entrada.getKey(), entrada.getValue());
            return;
        }
        try {
            OrcamentoService.class.getMethod("alterarValores", Long.class, Map.class).invoke(servico, plano, valores);
        } catch (java.lang.reflect.InvocationTargetException erro) {
            if (erro.getCause() instanceof RuntimeException causa) throw causa;
            throw new IllegalStateException(erro);
        } catch (ReflectiveOperationException erro) {
            throw new IllegalStateException("Esta versão só permite guardar uma linha de cada vez. Nenhum valor foi gravado.");
        }
    }
}
