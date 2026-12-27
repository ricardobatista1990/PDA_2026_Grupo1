package com.gestaofinanceira.view;

import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.exportarmovimentos.FiltroMovimentos;

import java.util.List;
import java.util.function.Function;

import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Opções adicionais do histórico, limitadas aos movimentos visíveis para o membro. */
final class FiltrosHistorico {
    static final String INTERVALO = "Intervalo de datas";
    private boolean aLimpar;
    private final Button limparDatas = new Button("Limpar datas");
    private final Button limpar = new Button("Limpar filtros");
    private final TitledPane mais = new TitledPane();
    private final DatePicker inicio = data("movement-start", "Desde");
    private final DatePicker fim = data("movement-end", "Até");
    private final ComboBox<Utilizador> autor = opcao("movement-author", "Todos os autores", Utilizador::getNome);
    private final ComboBox<Fornecedor> fornecedor = opcao("movement-supplier", "Todos os fornecedores",
            empresa -> empresa.getDenominacao() + " · " + empresa.getNif());
    private final ComboBox<String> tipo = opcao("movement-kind", "Todos os tipos", texto -> texto);
    private final ComboBox<Boolean> necessario = opcao("movement-required", "Qualquer necessidade",
            valor -> valor ? "Necessário" : "Não necessário");

    FiltrosHistorico(VBox painel, ComboBox<String> periodo, List<Movimento> movimentos) {
        for (Movimento movimento : movimentos) {
            adicionar(autor, movimento.getUtilizador());
            adicionar(fornecedor, movimento.getFornecedor());
            adicionar(tipo, movimento.getRubrica().getTipoRubrica().getDesignacao());
        }
        necessario.getItems().addAll(true, false);
        limpar.setId("movement-clear");
        limpar.getStyleClass().add("text-link");
        limparDatas.getStyleClass().add("text-link");
        FlowPane datas = new FlowPane(10, 8, inicio, fim, limparDatas);
        datas.visibleProperty().bind(periodo.valueProperty().isEqualTo(INTERVALO));
        datas.managedProperty().bind(datas.visibleProperty());
        FlowPane opcoes = new FlowPane(10, 8, autor, fornecedor, tipo, necessario);
        mais.setText("Mais filtros");
        mais.getStyleClass().add("optional-section");
        mais.setContent(opcoes);
        mais.setId("movement-more");
        mais.setAnimated(false);
        mais.setExpanded(false);
        HBox acoes = new HBox(8, mais, limpar);
        HBox.setHgrow(mais, Priority.ALWAYS);
        painel.getChildren().addAll(datas, acoes);
    }

    void ligar(TextField pesquisa, ComboBox<String> periodo, ComboBox<?> categoria, Runnable filtrar) {
        Runnable atualizar = () -> {
            if (aLimpar) return;
            boolean ativo = autor.getValue() != null || fornecedor.getValue() != null
                    || tipo.getValue() != null || necessario.getValue() != null;
            mais.setText(ativo ? "Mais filtros · em uso" : "Mais filtros");
            filtrar.run();
        };
        for (ComboBox<?> caixa : List.of(periodo, categoria, autor, fornecedor, tipo, necessario)) {
            caixa.setOnAction(e -> atualizar.run());
        }
        inicio.setOnAction(e -> atualizar.run());
        fim.setOnAction(e -> atualizar.run());
        pesquisa.setOnAction(e -> atualizar.run());
        limparDatas.setOnAction(e -> {
            aLimpar = true;
            inicio.setValue(null);
            fim.setValue(null);
            aLimpar = false;
            atualizar.run();
        });
        limpar.setOnAction(e -> {
            // Evita uma consulta por cada campo reposto.
            aLimpar = true;
            pesquisa.clear();
            periodo.getSelectionModel().selectFirst();
            for (ComboBox<?> caixa : List.of(categoria, autor, fornecedor, tipo, necessario)) {
                caixa.setValue(null);
            }
            inicio.setValue(null);
            fim.setValue(null);
            mais.setExpanded(false);
            aLimpar = false;
            atualizar.run();
        });
    }

    FiltroMovimentos ler(boolean intervalo) {
        FiltroMovimentos filtro = new FiltroMovimentos().autor(autor.getValue()).fornecedor(fornecedor.getValue())
                .tipo(tipo.getValue()).necessario(necessario.getValue());
        if (intervalo) filtro.periodo(inicio.getValue(), fim.getValue());
        return filtro;
    }

    private static <T> void adicionar(ComboBox<T> caixa, T valor) {
        if (valor != null && !caixa.getItems().contains(valor)) caixa.getItems().add(valor);
    }

    private static DatePicker data(String id, String titulo) {
        DatePicker campo = new DatePicker();
        campo.setId(id);
        campo.setPromptText(titulo);
        campo.setAccessibleText(titulo);
        campo.setEditable(false);
        campo.getStyleClass().add("soft-field");
        return campo;
    }

    private static <T> ComboBox<T> opcao(String id, String todos, Function<T, String> nome) {
        ComboBox<T> caixa = new ComboBox<T>();
        caixa.setId(id);
        caixa.setPromptText(todos);
        caixa.setAccessibleText(todos);
        caixa.setPrefWidth(220);
        caixa.getStyleClass().add("soft-field");
        caixa.getItems().add(null);
        caixa.setCellFactory(lista -> celula(todos, nome));
        caixa.setButtonCell(celula(todos, nome));
        return caixa;
    }

    private static <T> ListCell<T> celula(String todos, Function<T, String> nome) {
        return new ListCell<>() {
            @Override
            protected void updateItem(T valor, boolean vazio) {
                super.updateItem(valor, vazio);
                setText(vazio ? null : valor == null ? todos : nome.apply(valor));
            }
        };
    }
}
