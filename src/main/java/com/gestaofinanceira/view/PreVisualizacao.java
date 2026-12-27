package com.gestaofinanceira.view;

import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.util.List;
import java.util.Map;

import javafx.scene.Node;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.chart.XYChart.Series;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;

/** Exemplos usados pelos modos --preview e --check. */
final class PreVisualizacao {
    private PreVisualizacao() {
    }

    private static final Map<String, MovimentoDemo> MOVIMENTOS_DEMO = Map.ofEntries(
            Map.entry("movement-row-market", new MovimentoDemo(
                    "Mercado Central", TipoRubrica.GASTO, "17 nov 2026", "−42,50 €", "Alimentação", "Sem anexo", "Não partilhada")),
            Map.entry("dashboard-transaction-market", new MovimentoDemo(
                    "Mercado Central", TipoRubrica.GASTO, "17 nov 2026", "−42,50 €", "Alimentação", "Sem anexo", "Não partilhada")),
            Map.entry("movement-row-salary", new MovimentoDemo(
                    "Salário", TipoRubrica.RENDIMENTO, "15 nov 2026", "+1.200,00 €", "Trabalho", "Sem anexo", "Não partilhada")),
            Map.entry("dashboard-transaction-salary", new MovimentoDemo(
                    "Salário", TipoRubrica.RENDIMENTO, "15 nov 2026", "+1.200,00 €", "Trabalho", "Sem anexo", "Não partilhada")),
            Map.entry("movement-row-transport", new MovimentoDemo(
                    "Transportes", TipoRubrica.GASTO, "12 nov 2026", "−18,00 €", "Transportes", "Sem anexo", "Não partilhada")),
            Map.entry("movement-row-subscription", new MovimentoDemo(
                    "Subscrição", TipoRubrica.GASTO, "10 nov 2026", "−9,99 €", "Serviços", "Sem anexo", "Não partilhada")),
            Map.entry("shared-expense-market", new MovimentoDemo(
                    "Compras para casa", TipoRubrica.GASTO, "18 nov 2026", "−60,00 €", "Habitação", "Sem anexo", "Partilhada · Ana · Pendente")),
            Map.entry("shared-expense-home", new MovimentoDemo(
                    "Luz e água", TipoRubrica.GASTO, "16 nov 2026", "−96,00 €", "Habitação", "Sem anexo", "Partilhada · Ryan · Aceite")));

    private record MovimentoDemo(
            String nome, String tipo, String data, String montante, String categoria, String documento, String partilha) { }

    static Iterable<String> identificadoresMovimentos() {
        return MOVIMENTOS_DEMO.keySet();
    }

    static void ligarSelecaoMembro(BorderPane vista) {
        Node ryan = vista.lookup("#member-row-ryan");
        Node sebastian = vista.lookup("#member-row-sebastian");
        if (ryan == null || sebastian == null) {
            return;
        }
        AplicacaoPda.ligarCliqueETeclado(ryan, () -> selecionarMembro(vista, "Ryan Possan Rubi", null, ""));
        AplicacaoPda.ligarCliqueETeclado(sebastian, () -> selecionarMembro(
                vista, "Sebastian", "Trabalhador por conta de outrem", "1250,00"));
    }

    private static void selecionarMembro(BorderPane vista, String nome, String tipoTrabalhador, String rendimento) {
        AplicacaoPda.definirTexto(vista, "#member-detail-title", "Dados de " + nome);
        Node ryan = vista.lookup("#member-row-ryan");
        Node sebastian = vista.lookup("#member-row-sebastian");
        if (ryan != null) {
            ryan.getStyleClass().remove("member-selected");
        }
        if (sebastian != null) {
            sebastian.getStyleClass().remove("member-selected");
        }
        Node selecionado = nome.equals("Sebastian") ? sebastian : ryan;
        if (selecionado != null) {
            selecionado.getStyleClass().add("member-selected");
        }
        if (vista.lookup("#member-worker-type") instanceof ComboBox<?> seletor) {
            @SuppressWarnings("unchecked")
            ComboBox<String> tipo = (ComboBox<String>) seletor;
            tipo.setValue(tipoTrabalhador);
        }
        if (vista.lookup("#member-income") instanceof TextField campo) {
            campo.setText(rendimento);
        }
    }

    static void preencherGraficosDemo(BorderPane vista) {
        if (!(vista.lookup("#analysis-flows") instanceof javafx.scene.layout.VBox painel)) {
            return;
        }

        LineChart<String, Number> grafico = GraficosAnalise.graficoMensal(vista);
        XYChart.Series<String, Number> gastos = new XYChart.Series<>();
        gastos.setName("Gastos");
        gastos.getData().addAll(List.of(
                new XYChart.Data<>("Jun", 980),
                new XYChart.Data<>("Jul", 1120),
                new XYChart.Data<>("Ago", 1040),
                new XYChart.Data<>("Set", 1320),
                new XYChart.Data<>("Out", 1190),
                new XYChart.Data<>("Nov", 1215)));
        GraficosAnalise.totais(vista, "novembro de 2026", java.math.BigDecimal.valueOf(2400),
                java.math.BigDecimal.valueOf(1215));
        GraficosAnalise.resumoMensal(grafico, gastos);
        var barras = GraficosAnalise.comparacaoMensal(painel);
        Series<String, Number> entradas = new Series<>();
        Series<String, Number> saidas = new Series<>();
        entradas.setName("Rendimentos");
        saidas.setName("Gastos");
        for (var ponto : gastos.getData()) {
            entradas.getData().add(new XYChart.Data<>(ponto.getXValue(), 2400));
            saidas.getData().add(new XYChart.Data<>(ponto.getXValue(), ponto.getYValue()));
        }
        barras.getData().setAll(List.of(entradas, saidas));
        ControlosView.detalhesGrafico(entradas);
        ControlosView.detalhesGrafico(saidas);
    }

    static void preencherDetalheMovimento(BorderPane vista, String movimentoSelecionado) {
        MovimentoDemo movimento = MOVIMENTOS_DEMO.getOrDefault(
                movimentoSelecionado, MOVIMENTOS_DEMO.get("movement-row-market"));
        AplicacaoPda.definirTexto(vista, "#movement-detail-name", movimento.nome());
        AplicacaoPda.definirTexto(vista, "#movement-detail-type", movimento.tipo());
        AplicacaoPda.definirTexto(vista, "#movement-detail-date", movimento.data());
        AplicacaoPda.definirTexto(vista, "#movement-detail-amount", movimento.montante());
        AplicacaoPda.definirTexto(vista, "#movement-detail-category", movimento.categoria());
        AplicacaoPda.definirTexto(vista, "#movement-detail-document", movimento.documento());
        AplicacaoPda.definirTexto(vista, "#movement-detail-sharing", movimento.partilha());
        if (vista.lookup("#movement-detail-amount") instanceof Label montante) {
            montante.getStyleClass().removeAll("negative", "positive");
            montante.getStyleClass().add(movimento.tipo().equals(TipoRubrica.RENDIMENTO) ? "positive" : "negative");
        }
    }

    static void painelDemo(BorderPane vista, boolean agregado) {
        ComboBox<?> periodo = (ComboBox<?>) vista.lookup("#dashboard-period");
        if (!agregado) {
            ComboBox<?> ano = (ComboBox<?>) vista.lookup("#dashboard-calendar-year");
            ano.setPromptText("2026");
            ano.setDisable(true);
            ano.setVisible(true);
            ano.setManaged(true);
        }
        periodo.setPromptText(agregado ? "Ano de 2026 · demonstração" : "Ano completo");
        periodo.setDisable(true);
        Label sinal = (Label) vista.lookup("#traffic-light-value");
        sinal.setText(agregado ? "95,88%" : "71,67%");
        sinal.getParent().getStyleClass().add(agregado ? "warning" : "positive");
        ControlosView.detalhe(sinal.getParent(), "Execução dos gastos · " + sinal.getText());
        Series<String, Number> serie = new XYChart.Series<String, Number>();
        int[] saldos = {1280, 1480, 1150, 1330, 1405, 1420, 1280, 1360, 1080, 1210, 1185, 0};
        if (agregado) {
            // O exemplo da Casa tem movimentos em novembro e 3 400 € de gastos orçamentados.
            periodo.setPrefWidth(260);
            saldos = new int[] {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1540, 0};
            AplicacaoPda.definirTexto(vista, "#dashboard-difference", "+140,00 €");
            AplicacaoPda.definirTexto(vista, "#dashboard-income", "4 800,00 €");
            AplicacaoPda.definirTexto(vista, "#dashboard-expenses", "3 260,00 €");
            AplicacaoPda.definirTexto(vista, "#dashboard-balance", "1 540,00 €");
            AplicacaoPda.definirTexto(vista, "#dashboard-savings", "32,08%");
            AplicacaoPda.definirTexto(vista, "#dashboard-forecast-title", "Gasto orçamentado");
            AplicacaoPda.definirTexto(vista, "#dashboard-forecast", "3 400,00 €");
            despesaDemo(vista.lookup("#dashboard-transaction-market"), "shared-expense-market", "Ana");
            despesaDemo(vista.lookup("#dashboard-transaction-salary"), "shared-expense-home", "Ryan");
        }
        for (int mes = 0; mes < saldos.length; mes++) {
            serie.getData().add(new XYChart.Data<>(MovimentosController.MESES_PAINEL.get(mes), saldos[mes]));
        }
        MovimentosController.colunasPainel(vista, serie);
    }

    private static void despesaDemo(Node linha, String id, String autor) {
        MovimentoDemo movimento = MOVIMENTOS_DEMO.get(id);
        linha.setId(id);
        linha.setAccessibleText("Abrir detalhe de " + movimento.nome() + " · " + autor);
        Node icone = linha.lookup(".transaction-icon");
        icone.setVisible(false);
        icone.setManaged(false);
        AplicacaoPda.definirTexto(linha, ".small", movimento.nome());
        AplicacaoPda.definirTexto(linha, ".caption", movimento.data().replace(" 2026", "") + " · " + autor);
        Label valor = (Label) linha.lookup(".transaction-value");
        valor.setText(movimento.montante());
        valor.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        valor.getStyleClass().remove("positive");
        valor.getStyleClass().add("negative");
    }

}
