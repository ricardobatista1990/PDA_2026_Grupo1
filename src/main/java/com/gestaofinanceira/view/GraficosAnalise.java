package com.gestaofinanceira.view;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart.Data;
import javafx.scene.chart.XYChart.Series;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

final class GraficosAnalise {
    private GraficosAnalise() {}

    @SuppressWarnings("unchecked")
    static LineChart<String, Number> graficoMensal(BorderPane vista) {
        // Antes de mostrar a página, o conteúdo ainda não faz parte da árvore visual do ScrollPane.
        ScrollPane janela = (ScrollPane) vista.lookup("#monthly-scroll");
        return (LineChart<String, Number>) janela.getContent();
    }

    static BarChart<String, Number> comparacaoMensal(VBox painel) {
        BarChart<String, Number> barras = new BarChart<>(new CategoryAxis(), new NumberAxis());
        barras.setAnimated(false);
        barras.setMinWidth(0);
        barras.setPrefHeight(230);
        barras.setAccessibleText("Rendimentos e gastos reais por mês");
        barras.getStyleClass().add("margem-chart");
        painel.getChildren().add(barras);
        return barras;
    }

    @SuppressWarnings("unchecked")
    static void totais(BorderPane vista, String periodo, BigDecimal rendimentos, BigDecimal gastos) {
        BarChart<String, Number> grafico = (BarChart<String, Number>) vista.lookup("#analysis-totals");
        Series<String, Number> serie = new Series<>();
        serie.setName(periodo);
        serie.getData().add(new Data<>("Rendimentos", rendimentos));
        serie.getData().add(new Data<>("Gastos", gastos));
        grafico.getData().setAll(List.of(serie));
        ControlosView.detalhesGrafico(serie);
        NumberFormat moeda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-PT"));
        String saldo = moeda.format(rendimentos.subtract(gastos));
        ((Label) vista.lookup("#analysis-actuals-title")).setText("Movimentos reais · " + periodo);
        ((Label) vista.lookup("#actual-income")).setText(moeda.format(rendimentos));
        ((Label) vista.lookup("#actual-expenses")).setText(moeda.format(gastos));
        ((Label) vista.lookup("#actual-balance")).setText(saldo);
        grafico.setAccessibleText(periodo + " · Rendimentos " + moeda.format(rendimentos)
                + " · Gastos " + moeda.format(gastos) + " · Saldo " + saldo);
        Label vazio = (Label) vista.lookup("#actual-empty");
        vazio.setVisible(rendimentos.signum() == 0 && gastos.signum() == 0);
        vazio.setManaged(vazio.isVisible());
    }

    static void resumoMensal(LineChart<String, Number> grafico, Series<String, Number> serie) {
        NumberFormat moeda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-PT"));
        int largura = 54;
        int indice = 0;
        for (Data<String, Number> ponto : serie.getData()) {
            String texto = moeda.format(ponto.getYValue());
            largura = Math.max(largura, 7 * texto.length() + 6);
            // Nas descidas, um mínimo local tem mais espaço por baixo da linha.
            double valor = ponto.getYValue().doubleValue();
            boolean minimo = indice > 0 && indice + 1 < serie.getData().size()
                    && valor < serie.getData().get(indice - 1).getYValue().doubleValue()
                    && valor < serie.getData().get(indice + 1).getYValue().doubleValue();
            ponto.setNode(new PontoComValor(texto, minimo, grafico));
            indice++;
        }
        // Em janelas estreitas, a deslocação horizontal preserva cada valor junto ao seu mês.
        grafico.setMinWidth(100 + largura * serie.getData().size());
        grafico.getData().setAll(List.of(serie));
        ControlosView.detalhesGrafico(serie);
    }

    private static final class PontoComValor extends StackPane {
        private final Label valor;
        private final boolean minimo;
        private final LineChart<String, Number> grafico;

        PontoComValor(String texto, boolean minimo, LineChart<String, Number> grafico) {
            this.minimo = minimo;
            this.grafico = grafico;
            valor = new Label(texto);
            valor.getStyleClass().add("point-amount");
            valor.setMouseTransparent(true);
            valor.setManaged(false);
            getChildren().add(valor);
            // O gráfico reposiciona o ponto quando os eixos ou a janela mudam.
            layoutYProperty().addListener((campo, antes, agora) -> requestLayout());
        }

        @Override
        protected void layoutChildren() {
            valor.autosize();
            boolean cabeEmBaixo = getLayoutY() + getHeight() + valor.getHeight() + 4 < grafico.getYAxis().getHeight();
            boolean emBaixo = getLayoutY() < valor.getHeight() + 4 || (minimo && cabeEmBaixo);
            double y = emBaixo ? getHeight() + 3 : -valor.getHeight() - 3;
            valor.relocate((getWidth() - valor.getWidth()) / 2, y);
        }
    }
}
