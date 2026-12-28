package com.gestaofinanceira.view;

import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.DespesaDivididaService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Function;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** A divisão é preparada no próprio formulário, antes de rever o movimento. */
final class DivisaoView {
    // Conserva também os campos incompletos quando se vai escolher ou substituir o PDF.
    record Selecao(String metodo, Map<Long, String> campos) {}
    record Escolha(List<Utilizador> pessoas, Map<Utilizador, BigDecimal> percentagens, String resumo) {}
    private record Linha(Utilizador pessoa, CheckBox incluir, TextField percentagem, Label valor) {}

    private final VBox lista;
    private final Label aviso;
    private final ComboBox<String> metodo;
    private final TextField montante;
    private final Function<BigDecimal, String> moeda;
    private final List<Linha> linhas = new ArrayList<>();
    private boolean carregado;

    DivisaoView(Node opcoes, CheckBox dividir, ComboBox<String> metodo, TextField montante,
                Function<BigDecimal, String> moeda) {
        this.metodo = metodo;
        this.montante = montante;
        this.moeda = moeda;
        lista = (VBox) opcoes.lookup("#split-rows");
        aviso = (Label) opcoes.lookup("#split-status");
        Node painel = opcoes.lookup("#movement-split-panel");
        Node repetir = opcoes.lookup("#movement-repeat-panel");
        painel.visibleProperty().bind(dividir.selectedProperty());
        painel.managedProperty().bind(painel.visibleProperty());
        repetir.visibleProperty().bind(dividir.selectedProperty().not());
        repetir.managedProperty().bind(repetir.visibleProperty());
        metodo.valueProperty().addListener((campo, antes, agora) -> atualizar());
        montante.textProperty().addListener((campo, antes, agora) -> atualizar());
    }

    void limpar() {
        carregado = false;
        linhas.clear();
        lista.getChildren().clear();
        aviso.setText("");
    }

    void carregar(BorderPane vista, Callable<List<Membro>> consultar, Selecao anterior) {
        limpar();
        Label espera = ControlosView.mensagem("");
        lista.getChildren().add(espera);
        ControlosView.carregar(vista, espera, consultar, membros -> {
            // Ao mudar de agregado, a lista anterior já não pertence ao formulário.
            if (!lista.getChildren().remove(espera)) return;
            for (Membro membro : membros) adicionar(membro.getUtilizador(), anterior);
            carregado = true;
            atualizar();
        });
    }

    private void adicionar(Utilizador pessoa, Selecao anterior) {
        CheckBox incluir = new CheckBox(pessoa.getNome());
        incluir.setWrapText(true);
        incluir.setMinWidth(0);
        incluir.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(incluir, Priority.ALWAYS);
        TextField campo = new TextField();
        campo.setAccessibleText("Percentagem de " + pessoa.getNome());
        campo.setPromptText("0,00");
        campo.getStyleClass().add("soft-field");
        campo.setPrefWidth(78);
        campo.setMinWidth(70);
        campo.setAlignment(Pos.CENTER_RIGHT);
        HBox percentagem = new HBox(4, campo, new Label("%"));
        percentagem.setAlignment(Pos.CENTER_LEFT);
        percentagem.setMinWidth(Region.USE_PREF_SIZE);
        percentagem.visibleProperty().bind(metodo.valueProperty().isEqualTo("Por percentagem"));
        percentagem.managedProperty().bind(percentagem.visibleProperty());
        percentagem.disableProperty().bind(incluir.selectedProperty().not());
        Label valor = new Label("—");
        valor.setMinWidth(Region.USE_PREF_SIZE);
        HBox linha = new HBox(10, incluir, percentagem, valor);
        linha.setAlignment(Pos.CENTER_LEFT);
        linha.getStyleClass().add("data-row");
        lista.getChildren().add(linha);
        linhas.add(new Linha(pessoa, incluir, campo, valor));
        if (anterior != null && anterior.campos().containsKey(pessoa.getId())) {
            incluir.setSelected(true);
            campo.setText(anterior.campos().get(pessoa.getId()));
        }
        incluir.selectedProperty().addListener((obs, antes, agora) -> atualizar());
        campo.textProperty().addListener((obs, antes, agora) -> atualizar());
    }

    Selecao selecao() {
        Map<Long, String> campos = new LinkedHashMap<>();
        for (Linha linha : linhas) {
            if (linha.incluir().isSelected()) campos.put(linha.pessoa().getId(), linha.percentagem().getText());
        }
        return new Selecao(metodo.getValue(), campos);
    }

    private void atualizar() {
        if (!carregado) return;
        for (Linha linha : linhas) linha.valor().setText("—");
        aviso.getStyleClass().remove("feedback-error");
        try {
            String texto = montante.getText();
            if (ValidacaoCampos.erroMontante(texto, ValidacaoCampos.CENTIMO, ValidacaoCampos.MAXIMO_MOVIMENTO, true) != null) {
                aviso.setText("Indica o valor do gasto para ver as parcelas.");
                return;
            }
            calcular(new BigDecimal(texto.replace(',', '.')));
        } catch (IllegalArgumentException erro) {
            aviso.setText(erro.getMessage());
        }
    }

    Escolha rever(BigDecimal total) {
        try {
            return calcular(total);
        } catch (IllegalArgumentException erro) {
            ControlosView.erro(aviso, erro.getMessage());
            return null;
        }
    }

    private Escolha calcular(BigDecimal total) {
        if (!carregado) throw new IllegalArgumentException("Aguarda pela lista. Se a consulta falhar, volta a ativar a divisão.");
        List<Utilizador> pessoas = new ArrayList<>();
        Map<Utilizador, BigDecimal> percentagens = new LinkedHashMap<>();
        for (Linha linha : linhas) {
            if (!linha.incluir().isSelected()) continue;
            pessoas.add(linha.pessoa());
            if ("Por percentagem".equals(metodo.getValue())) {
                String texto = linha.percentagem().getText().strip().replace(',', '.');
                if (!texto.matches("[0-9]{1,3}(?:\\.[0-9]{1,2})?")) {
                    throw new IllegalArgumentException("Indica a percentagem de " + linha.pessoa().getNome() + " (até duas casas decimais).");
                }
                percentagens.put(linha.pessoa(), new BigDecimal(texto));
            }
        }
        List<BigDecimal> valores = DespesaDivididaService.simularParcelas(total, pessoas.size(), percentagens);
        StringBuilder resumo = new StringBuilder(metodo.getValue());
        int indice = 0;
        for (Linha linha : linhas) {
            if (!linha.incluir().isSelected()) continue;
            String parcela = moeda.apply(valores.get(indice++));
            linha.valor().setText(parcela);
            resumo.append("\n").append(linha.pessoa().getNome()).append(" · ");
            if (!percentagens.isEmpty()) resumo.append(linha.percentagem().getText().strip()).append(" % · ");
            resumo.append(parcela);
        }
        aviso.setText((percentagens.isEmpty() ? "Total" : "Total · 100 %") + " · " + moeda.apply(total));
        return new Escolha(pessoas, percentagens, resumo.toString());
    }
}
